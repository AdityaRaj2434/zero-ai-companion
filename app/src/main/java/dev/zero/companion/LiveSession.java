package dev.zero.companion;

import android.content.Context;
import android.media.*;
import android.media.audiofx.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import okhttp3.*;
import okio.ByteString;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Full-duplex PCM transport. Raw audio is streamed, never written to storage. */
final class LiveSession {
    interface Listener {void status(String status);void transcript(String role,String text);void level(double rms);void action(JSONObject a);void ended(String reason);void research(JSONObject result,long epoch);}
    private final Context context;private final Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final OkHttpClient client=new OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(0,TimeUnit.MILLISECONDS).pingInterval(20,TimeUnit.SECONDS).build();
    private final ExecutorService lookupWorker=Executors.newSingleThreadExecutor();private final ResearchClient lookup=new ResearchClient();private String lookupKey="",lookupModel="gemini-3.8-live";private String responseLanguage="en";private int lookupCount=0;private final java.util.Set<String> cancelledTools=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String,Boolean>());
    private WebSocket socket;private AudioRecord mic;private AudioTrack output;
    private AudioManager audio;private AudioFocusRequest focus;private int oldMode;private boolean oldSpeaker;
    private AcousticEchoCanceler echo;private NoiseSuppressor noise;
    private volatile boolean closed=false,ready=false,muted=false;private volatile long playbackEpoch=0;
    private final BlockingQueue<byte[]> chunks=new ArrayBlockingQueue<>(150);
    private final Object outputLock=new Object();
    private Thread captureThread,playThread;private long lastMeter=0;
    private volatile long lastActivity=SystemClock.uptimeMillis();private volatile boolean checkIns=true,waitingCheckIn=false,checkInTurn=false;private int checkInCount=0;
    private final Runnable checkInTick=new Runnable(){public void run(){
        if(closed)return;
        if(checkIns&&ready&&!muted&&!waitingCheckIn&&checkInCount<3&&chunks.isEmpty()&&SystemClock.uptimeMillis()-lastActivity>180000){
            try{sendText("[Optional companion check-in: the user enabled occasional questions and has been quiet. In their current language, ask ONE brief, light question about their interests or day. Do not invent facts or call any tools. No reminders, notes or memory proposals. Do not repeat an earlier question.]");waitingCheckIn=true;checkInTurn=true;checkInCount++;}catch(Exception ignored){}
        }
        main.postDelayed(this,10000);
    }};
    void setCheckIns(boolean value){checkIns=value;lastActivity=SystemClock.uptimeMillis();}

    LiveSession(Context c,Listener l){context=c;listener=l;}
    void start(String key,JSONObject settings,JSONArray memories) throws Exception {
        if(key.isEmpty())throw new IllegalStateException("Add your Gemini API key in Settings first.");
        lookupKey=key;responseLanguage=LanguagePolicy.selected(settings);lookupModel=settings.optString("researchModel","gemini-3.8-live");
        final JSONObject setup=LiveProtocol.setup(settings,memories);checkIns=settings.optBoolean("checkIns",true);main.postDelayed(checkInTick,10000);
        audio=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        oldMode=audio.getMode();oldSpeaker=audio.isSpeakerphoneOn();
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener(change->{if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)finish("Voice paused because another app needs audio. Start a new session when ready.");}).build();
        if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)throw new IllegalStateException("Another app is using audio. Try again when it finishes.");
        audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
        if(!audio.isWiredHeadsetOn()&&!audio.isBluetoothScoOn())audio.setSpeakerphoneOn(true);
        listener.status("Connecting voice…");
        Request request=new Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .header("x-goog-api-key",key).build();
        socket=client.newWebSocket(request,new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response){if(closed){ws.close(1000,"Stopped");return;}ws.send(setup.toString());}
            @Override public void onMessage(WebSocket ws,String text){message(text);}
            @Override public void onMessage(WebSocket ws,ByteString bytes){message(bytes.utf8());}
            @Override public void onFailure(WebSocket ws,Throwable t,Response r){finish(r!=null&&(r.code()==401||r.code()==403)?"Gemini denied Live access. Check your key and API project.":"Voice connection failed. Check your internet, Live model access, and API quota.");}
            @Override public void onClosing(WebSocket ws,int code,String reason){ws.close(code,null);finish(code==1000?"Voice session ended. Tap Start live to reconnect.":"Voice session closed ("+code+"). Check your Live model and quota, then reconnect.");}
        });
        main.postDelayed(()->{if(!closed&&!ready)finish("The voice connection timed out. Check your Live model and API key.");},25000);
        main.postDelayed(()->{if(!closed)finish("The 15-minute session limit was reached. Start another session when ready.");},15*60*1000L);
    }
    private void message(String text){
        if(closed)return;
        try{
            JSONObject data=new JSONObject(text);
            if(data.has("setupComplete")&&!ready){ready=true;beginAudio();listener.status("Listening · English / Hindi");}
            JSONObject server=data.optJSONObject("serverContent");
            if(server!=null){
                if(server.optBoolean("interrupted")){interruptOutput();listener.status(muted?"Microphone paused":"Listening…");}
                JSONObject input=server.optJSONObject("inputTranscription");if(input!=null){userActivity(input.optString("text"));listener.transcript("user",input.optString("text"));}
                JSONObject transcript=server.optJSONObject("outputTranscription");if(transcript!=null){lastActivity=SystemClock.uptimeMillis();listener.transcript("assistant",transcript.optString("text"));}
                JSONObject turn=server.optJSONObject("modelTurn");
                if(turn!=null){JSONArray parts=turn.optJSONArray("parts");if(parts!=null)for(int i=0;i<parts.length();i++){
                    JSONObject blob=parts.getJSONObject(i).optJSONObject("inlineData");
                    if(blob!=null&&blob.optString("mimeType").startsWith("audio/pcm")){
                        byte[] pcm=Base64.decode(blob.getString("data"),Base64.DEFAULT);
                        if(pcm.length>192000 || !chunks.offer(pcm)){finish("Voice playback fell behind. Please restart the session.");return;}
                    }
                }}
                if(server.optBoolean("turnComplete"))listener.transcript("end","");
            }
            JSONObject cancellation=data.optJSONObject("toolCallCancellation");if(cancellation!=null){JSONArray ids=cancellation.optJSONArray("ids");if(ids!=null)for(int i=0;i<ids.length();i++)cancelledTools.add(ids.optString(i));}
            JSONObject tools=data.optJSONObject("toolCall");
            if(tools!=null){JSONArray calls=tools.optJSONArray("functionCalls");if(calls!=null)for(int i=0;i<calls.length();i++){
                JSONObject call=calls.getJSONObject(i);String id=call.optString("id"),name=call.optString("name");
                if(name.equals("get_time")){toolResult(id,name,new JSONObject().put("localTime",new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z",java.util.Locale.US).format(new java.util.Date())).put("timezone",java.util.TimeZone.getDefault().getID()));continue;}
                if(name.equals("web_lookup")){
                    if(checkInTurn||lookupCount>=3){toolResult(id,name,new JSONObject().put("error","Lookup not allowed for an idle check-in, or 3-lookup session limit reached."));continue;}
                    final String query;
                    try{query=AgentProtocol.limited(call.getJSONObject("args").optString("query"),1000);}
                    catch(Exception invalid){toolResult(id,name,new JSONObject().put("error","A non-empty search query of at most 1,000 characters is required."));continue;}
                    lookupCount++;final long storeEpoch=ResearchStore.epoch();
                    lookupWorker.execute(()->{try{if(closed||cancelledTools.contains(id))return;if(!ResearchStore.current(storeEpoch)){toolResult(id,name,new JSONObject().put("error","Lookup cancelled because history or credentials changed."));return;}JSONObject evidence=lookup.search(lookupKey,lookupModel,query,responseLanguage);if(!closed&&!cancelledTools.contains(id)){if(ResearchStore.current(storeEpoch)){listener.research(evidence,storeEpoch);toolResult(id,name,ResearchEvidence.forModel(evidence));}else toolResult(id,name,new JSONObject().put("error","Lookup cancelled because history or credentials changed."));}}catch(Exception e){try{toolResult(id,name,new JSONObject().put("error","Lookup failed. Do not claim a verified current answer."));}catch(Exception ignored){}}});continue;
                }
                String result="unsupported";
                if(name.equals("propose_action")&&!checkInTurn)try{listener.action(LiveProtocol.validateAction(call.getJSONObject("args")));result="awaiting_user_confirmation_on_screen";}catch(Exception e){result="invalid_action";}
                socket.send(new JSONObject().put("toolResponse",new JSONObject().put("functionResponses",new JSONArray().put(new JSONObject().put("id",id).put("name",name).put("response",new JSONObject().put("status",result))))).toString());
            }}
            if(data.has("goAway"))finish("The voice service is ending this session. Tap Start live to reconnect.");
            if(data.has("error"))finish("Gemini could not start this Live session. Check the selected model, key access, and quota.");
        }catch(Exception e){finish("Voice data could not be processed. Please restart the session.");}
    }
    private void toolResult(String id,String name,JSONObject result)throws JSONException{if(!closed&&socket!=null&&!cancelledTools.contains(id))socket.send(new JSONObject().put("toolResponse",new JSONObject().put("functionResponses",new JSONArray().put(new JSONObject().put("id",id).put("name",name).put("response",result)))).toString());}
    private synchronized void beginAudio() throws Exception {
        if(closed)return;
        int inputBuffer=Math.max(6400,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT));
        mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,inputBuffer);
        if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Microphone unavailable.");
        if(AcousticEchoCanceler.isAvailable()){echo=AcousticEchoCanceler.create(mic.getAudioSessionId());if(echo!=null)echo.setEnabled(true);}
        if(NoiseSuppressor.isAvailable()){noise=NoiseSuppressor.create(mic.getAudioSessionId());if(noise!=null)noise.setEnabled(true);}
        int outputBuffer=Math.max(9600,AudioTrack.getMinBufferSize(24000,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT));
        output=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(outputBuffer).setTransferMode(AudioTrack.MODE_STREAM).build();
        output.play();mic.startRecording();
        captureThread=new Thread(()->{
            byte[] bytes=new byte[1600];
            while(!closed){
                if(muted){try{Thread.sleep(50);}catch(InterruptedException ignored){}continue;}
                int count=mic.read(bytes,0,bytes.length,AudioRecord.READ_BLOCKING);
                if(count<0){if(muted)continue;finish("The microphone stopped. Please start another session.");break;}
                if(muted||count==0)continue;
                double energy=0;for(int i=0;i+1<count;i+=2){short sample=(short)((bytes[i]&255)|(bytes[i+1]<<8));energy+=(double)sample*sample;}if(Math.sqrt(energy/Math.max(1,count/2))>1200)lastActivity=SystemClock.uptimeMillis();
                try{if(socket.queueSize()>256000){finish("Your connection cannot keep up with live audio.");break;}
                    socket.send(new JSONObject().put("realtimeInput",new JSONObject().put("audio",new JSONObject().put("mimeType","audio/pcm;rate=16000").put("data",Base64.encodeToString(bytes,0,count,Base64.NO_WRAP)))).toString());
                }catch(Exception e){finish("The microphone stream stopped.");break;}
            }
        },"zero-microphone");
        playThread=new Thread(()->{
            try{while(!closed){byte[] bytes=chunks.poll(100,TimeUnit.MILLISECONDS);if(bytes==null){listener.level(0);continue;}
                long epoch=playbackEpoch;listener.status("Speaking · you can interrupt");
                for(int offset=0;offset<bytes.length&&!closed&&epoch==playbackEpoch;){
                    int length=Math.min(960,bytes.length-offset),written;
                    synchronized(outputLock){if(closed||epoch!=playbackEpoch)break;written=output.write(bytes,offset,length,AudioTrack.WRITE_BLOCKING);}
                    if(written<0){finish("Audio playback stopped. Restart the session.");break;}
                    if(written==0)continue;
                    double sum=0;for(int j=offset;j+1<offset+written;j+=2){short sample=(short)((bytes[j]&255)|(bytes[j+1]<<8));sum+=(double)sample*sample;}
                    long now=SystemClock.uptimeMillis();if(now-lastMeter>45){listener.level(Math.min(1,Math.sqrt(sum/Math.max(1,written/2))/6500.0));lastMeter=now;}
                    offset+=written;
                }
                if(chunks.isEmpty()){listener.level(0);listener.status(muted?"Microphone paused":"Listening…");}
            }}catch(InterruptedException ignored){}catch(Exception e){if(!closed)finish("Audio playback became unavailable.");}
        },"zero-speaker");
        captureThread.start();playThread.start();
    }
    void setMuted(boolean value){
        if(!ready||closed)return;lastActivity=SystemClock.uptimeMillis();
        if(value){muted=true;if(mic!=null)try{mic.stop();}catch(Exception ignored){}interruptOutput();try{if(socket!=null)socket.send(new JSONObject().put("realtimeInput",new JSONObject().put("audioStreamEnd",true)).toString());}catch(Exception ignored){}}
        else{if(mic!=null)try{mic.startRecording();}catch(Exception e){finish("Microphone could not resume.");return;}muted=false;}
        listener.status(value?"Microphone paused":"Listening…");
    }
    boolean isMuted(){return muted;}
    private void userActivity(String text){lastActivity=SystemClock.uptimeMillis();waitingCheckIn=false;checkInTurn=false;String lower=text.toLowerCase(java.util.Locale.ROOT);if(lower.matches("(?s).*(be quiet|stay quiet|stop asking|do not disturb|don't disturb|chup raho|chup ho|शांत रहो|चुप रहो).*") )checkIns=false;}
    void sendText(String text) throws Exception {
        if(!ready||closed)throw new IllegalStateException("Wait for the voice connection to be ready.");
        userActivity(text);text=text.trim();if(text.isEmpty()||text.length()>6000)throw new IllegalArgumentException("Enter a message up to 6,000 characters.");
        if(!socket.send(new JSONObject().put("clientContent",new JSONObject().put("turns",new JSONArray().put(new JSONObject().put("role","user").put("parts",new JSONArray().put(new JSONObject().put("text",text))))).put("turnComplete",true)).toString()))throw new IllegalStateException("The live connection is closed.");
    }
    void actionResult(String result){try{if(socket!=null&&!closed)socket.send(new JSONObject().put("clientContent",new JSONObject().put("turns",new JSONArray().put(new JSONObject().put("role","user").put("parts",new JSONArray().put(new JSONObject().put("text","Application action result: "+result))))).put("turnComplete",true)).toString());}catch(Exception ignored){}}
    private void interruptOutput(){playbackEpoch++;chunks.clear();synchronized(outputLock){if(output!=null&&!closed){try{output.pause();output.flush();output.play();}catch(Exception ignored){}}}listener.level(0);}
    private void finish(String reason){main.post(()->{if(!closed){close();listener.ended(reason);}});}
    synchronized void close(){
        if(closed)return;closed=true;ready=false;main.removeCallbacksAndMessages(null);chunks.clear();
        lookup.close();lookupWorker.shutdownNow();lookupKey="";
        if(socket!=null)socket.cancel();
        if(mic!=null)try{mic.stop();}catch(Exception ignored){}
        if(captureThread!=null)captureThread.interrupt();if(playThread!=null)playThread.interrupt();
        synchronized(outputLock){if(output!=null){try{output.pause();output.flush();output.release();}catch(Exception ignored){}}}
        // Capture is unblocked by stop(); release after it exits, off the UI thread.
        AudioRecord oldMic=mic;Thread oldCapture=captureThread;
        new Thread(()->{try{if(oldCapture!=null)oldCapture.join(800);}catch(InterruptedException ignored){}if(oldMic!=null)try{oldMic.release();}catch(Exception ignored){}},"zero-audio-cleanup").start();
        if(echo!=null)echo.release();if(noise!=null)noise.release();
        if(audio!=null){if(focus!=null)audio.abandonAudioFocusRequest(focus);audio.setMode(oldMode);audio.setSpeakerphoneOn(oldSpeaker);}
        client.dispatcher().executorService().shutdown();client.connectionPool().evictAll();listener.level(0);
    }
}
