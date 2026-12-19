package dev.zero.companion;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.*;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private WebView web;
    private Vault vault;
    private TextToSpeech tts;
    private boolean ttsReady=false, foreground=false, destroyed=false;
    private STTProvider stt;
    private String listenCall=null, utterance="", screenCall=null;
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    private final AtomicBoolean researchBusy=new AtomicBoolean(false);private final ResearchClient researchClient=new ResearchClient();private volatile int dataEpoch=0;
    private final AtomicBoolean busy=new AtomicBoolean(false);
    private static final String PAGE="file:///android_asset/index.html";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        vault=new Vault(this);stt=new AndroidSTTProvider(this);
        ReminderReceiver.channel(this);
        try { ReminderReceiver.restore(this); } catch(Exception ignored) { /* UI reports unreadable storage on bootstrap. */ }
        FrameLayout frame=new FrameLayout(this);
        frame.setBackgroundColor(Color.rgb(16,21,31));
        web=new WebView(this);
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1));
        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets sys=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(sys.left,sys.top,sys.right,sys.bottom);
            } else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return Build.VERSION.SDK_INT>=30 ? WindowInsets.CONSUMED : insets.consumeSystemWindowInsets();
        });
        AssetWebView.configure(web,new Bridge(),"ZeroNative","index.html");
        if(Build.VERSION.SDK_INT>=33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::handleBack);
        tts=new TextToSpeech(this,status->{
            ttsReady=status==TextToSpeech.SUCCESS;
            if(ttsReady) {
                tts.setLanguage(Locale.forLanguageTag("en-IN"));
                tts.setPitch(1f);
                tts.setSpeechRate(0.9f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                    @Override public void onStart(String id) { if(id.equals(utterance)) emit("speech","speaking"); }
                    @Override public void onDone(String id) { if(id.equals(utterance)) emit("speech","idle"); }
                    @Override public void onError(String id) { if(id.equals(utterance)) emit("speech","error"); }
                    @Override public void onStop(String id,boolean interrupted) { if(id.equals(utterance)) emit("speech","idle"); }
                });
            }
            emit("voices","ready");
        });
    }
    @Override protected void onResume(){ super.onResume(); foreground=true; emit("resume","ready"); }
    @Override protected void onPause(){
        foreground=false;
        if(tts!=null) tts.stop();
        cancelListening("Listening stopped when Zero moved to the background.");
        emit("speech","idle");
        super.onPause();
    }
    @Override protected void onDestroy(){
        destroyed=true;
        if(stt!=null) stt.close();
        if(tts!=null){tts.stop();tts.shutdown();}
        researchClient.close();network.shutdownNow();
        web.removeJavascriptInterface("ZeroNative");
        web.destroy();
        super.onDestroy();
    }
    private void handleBack(){ web.evaluateJavascript("window.ZeroApp && window.ZeroApp.back()",result->{if(!"true".equals(result)) finish();}); }
    @Override public void onBackPressed(){ handleBack(); }
    private void resolve(String id,Object result,String error){
        try {
            JSONObject payload=new JSONObject().put("id",id).put("ok",error==null).put("data",result==null?JSONObject.NULL:result).put("error",error==null?JSONObject.NULL:error);
            runOnUiThread(()->{if(!destroyed) web.evaluateJavascript("window.ZeroBridge && window.ZeroBridge.resolve("+payload.toString()+")",null);});
        }catch(JSONException ignored){}
    }
    private void emit(String event,String value){
        runOnUiThread(()->{if(!destroyed && web!=null)web.evaluateJavascript("window.ZeroBridge && window.ZeroBridge.event("+JSONObject.quote(event)+","+JSONObject.quote(value)+")",null);});
    }
    private JSONArray voices(){
        JSONArray result=new JSONArray();
        if(ttsReady && tts.getVoices()!=null) {
            ArrayList<Voice> list=new ArrayList<>(tts.getVoices());
            list.sort(Comparator.comparing(v->v.getLocale().toLanguageTag()+v.getName()));
            for(Voice voice:list) try{
                String language=voice.getLocale().getLanguage();
                if(language.equals("en")||language.equals("hi")||language.equals("te"))result.put(new JSONObject()
                    .put("id",voice.getName()).put("label",voice.getLocale().getDisplayName()+" · "+voice.getName())
                    .put("language",voice.getLocale().toLanguageTag()).put("network",voice.isNetworkConnectionRequired()));
            }catch(JSONException ignored){}
        }
        return result;
    }
    private class Bridge {
        @JavascriptInterface public void call(String id,String method,String raw){
            if(id==null || id.length()>100 || raw==null || raw.length()>600000) return;
            runOnUiThread(()->dispatch(id,method,raw));
        }
    }
    private void dispatch(String id,String method,String raw){
        try {
            JSONObject arg=new JSONObject(raw);
            switch(method) {
                case "bootstrap":
                    resolve(id,new JSONObject().put("state",new JSONObject(vault.get("state","{}")))
                        .put("keyConfigured",!vault.get("apiKey","").isEmpty()).put("voices",voices())
                        .put("reminders",ReminderReceiver.list(this)).put("research",ResearchStore.list(this)).put("lexicon",lexicon()).put("native",true),null);break;
                case "save":
                    synchronized(Vault.class){
                        JSONObject next=arg.getJSONObject("state"), current=new JSONObject(vault.get("state","{}"));
                        if(next.optLong("revision",0)!=current.optLong("revision",0))throw new IllegalStateException("Saved data changed in the companion. Reopen this screen and try again.");
                        next.put("revision",current.optLong("revision",0)+1);vault.put("state",next.toString());resolve(id,next,null);
                    }break;
                case "setKey":
                    String key=arg.optString("key").trim();
                    if(!key.isEmpty() && (key.length()<20 || key.length()>200 || !key.matches("[A-Za-z0-9_-]+"))) throw new IllegalArgumentException("That does not look like a Gemini API key.");
                    dataEpoch++;ResearchStore.invalidate();researchClient.cancel();if(CompanionService.instance!=null){CompanionService.instance.cancelAgent();CompanionService.instance.stopLive();}
                    vault.put("apiKey",key);resolve(id,!key.isEmpty(),null);break;
                case "liveStatus": resolve(id,CompanionService.current(),null);break;
                case "liveStart": startLiveWithConsent(id);break;
                case "liveStop": if(CompanionService.instance!=null)CompanionService.instance.stopLive();resolve(id,true,null);break;
                case "liveMute": if(CompanionService.instance!=null)CompanionService.instance.toggleMute();resolve(id,true,null);break;
                case "liveText":
                    if(CompanionService.instance==null)throw new IllegalStateException("Start a live session first.");
                    CompanionService.instance.sendText(arg.optString("text"));resolve(id,true,null);break;
                case "liveAction":
                    if(CompanionService.instance==null)throw new IllegalStateException("The session has ended.");
                    resolve(id,CompanionService.instance.decide(arg.optBoolean("accept")),null);break;
                case "overlayPermission":
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));resolve(id,true,null);break;
                case "overlayShow":
                    if(!foreground)throw new IllegalStateException("Open Zero to show the companion.");
                    if(!Settings.canDrawOverlays(this))throw new IllegalStateException("Allow Display over other apps first, then tap Show companion.");
                    startForegroundService(new Intent(this,CompanionService.class).setAction(CompanionService.SHOW));resolve(id,true,null);break;
                case "overlayResize":
                    if(CompanionService.instance==null)throw new IllegalStateException("Show the companion first.");
                    CompanionService.instance.resize(arg.optInt("size",180),(float)arg.optDouble("opacity",.78));resolve(id,true,null);break;
                case "liveCheckIns": if(CompanionService.instance!=null)CompanionService.instance.checkIns(arg.optBoolean("enabled",true));resolve(id,true,null);break;
                case "screenPlacement": startScreenPlacement(id);break;
                case "screenPlacementStop": if(CompanionService.instance!=null)CompanionService.instance.stopPlacement("Screen access stopped.");resolve(id,true,null);break;
                case "overlayPose": if(CompanionService.instance!=null)CompanionService.instance.pose(arg.optBoolean("sitting"));resolve(id,true,null);break;
                case "overlayPlayful": if(CompanionService.instance!=null)CompanionService.instance.playful(arg.optBoolean("playful",true));resolve(id,true,null);break;
                case "companionStop": stopService(new Intent(this,CompanionService.class));resolve(id,true,null);break;
                case "agentStart":
                    if(!foreground)throw new IllegalStateException("Open Zero to start a task.");
                    AgentProtocol.limited(arg.optString("goal"),3000);if(vault.get("apiKey","").isEmpty())throw new IllegalStateException("Add your Gemini API key first.");if(CompanionService.instance!=null&&CompanionService.instance.agentSnapshot().optString("status").matches("running|waiting|applying"))throw new IllegalStateException("Cancel or finish the current task first.");
                    startForegroundService(new Intent(this,CompanionService.class).setAction(CompanionService.AGENT).putExtra("goal",arg.getString("goal")));resolve(id,true,null);break;
                case "agentStatus":
                    JSONObject task=CompanionService.instance==null?new JSONObject(vault.get("agentCurrent","{}")):CompanionService.instance.agentSnapshot();
                    if(CompanionService.instance==null&&Arrays.asList("running","waiting","applying").contains(task.optString("status")))task.put("status","interrupted").remove("pending");
                    resolve(id,new JSONObject().put("task",task).put("history",new JSONArray(vault.get("agentHistory","[]"))).put("research",ResearchStore.list(this)),null);break;
                case "agentCancel":if(CompanionService.instance!=null)CompanionService.instance.cancelAgent();resolve(id,true,null);break;
                case "agentApprove":
                    if(!foreground||CompanionService.instance==null)throw new IllegalStateException("Open Zero to review this task.");
                    CompanionService.instance.approveAgent(arg.optString("taskId"),arg.optString("approvalId"),arg.optBoolean("accept"),this);resolve(id,true,null);break;
                case "operatorStatus":resolve(id,OperatorService.status(this),null);break;
                case "operatorSettings":
                    try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
                    catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
                    resolve(id,true,null);break;
                case "operatorStop":OperatorService.requestStop();if(CompanionService.instance!=null)CompanionService.instance.cancelAgent();resolve(id,true,null);break;
                case "operatorCommand":operatorAsync(id,()->{
                    JSONObject parsed=OperatorPolicy.parseCommand(arg.optString("text",""));
                    if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off. Tap Enable operator and turn on Zero Operator in Accessibility settings.");
                    OperatorService.clearStop();
                    return OperatorService.instance.execute(parsed.getString("tool"),parsed.getJSONObject("args"));
                });break;
                case "operatorAction":operatorAsync(id,()->{
                    if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off. Tap Enable operator and turn on Zero Operator in Accessibility settings.");
                    OperatorService.clearStop();
                    return OperatorService.instance.execute(arg.optString("tool",""),arg.optJSONObject("args")==null?new JSONObject():arg.getJSONObject("args"));
                });break;
                case "operatorWhatsAppDraft":operatorAsync(id,()->{
                    if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off. Tap Enable operator and turn on Zero Operator in Accessibility settings.");
                    return OperatorService.instance.whatsappDraft(arg.optString("contact",""),arg.optString("message",""));
                });break;
                case "operatorConfirmSend":operatorAsync(id,()->{
                    if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off, so nothing was sent.");
                    OperatorService.clearStop();
                    return OperatorService.instance.execute("operator_send",new JSONObject().put("contact",arg.optString("contact","")).put("text",arg.optString("message","")));
                });break;
                case "webLookup":webLookup(id,arg.optString("query"));break;
                case "viewEvidence":ResearchStore.get(this,arg.optString("id"));startActivity(new Intent(this,EvidenceActivity.class).putExtra("evidenceId",arg.getString("id")));resolve(id,true,null);break;
                case "openSource":startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(AgentProtocol.publicUrl(arg.optString("url")))));resolve(id,true,null);break;
                case "clearAgentHistory":if(CompanionService.instance!=null)CompanionService.instance.clearAgentHistory();else{vault.put("agentCurrent","{}");vault.put("agentHistory","[]");ResearchStore.clear(this);}dataEpoch++;researchClient.cancel();resolve(id,true,null);break;
                case "chat":
                    chat(id,arg);break;
                case "listen":
                    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);
                        resolve(id,null,"Allow the microphone, then tap Talk again.");
                    } else startListening(id,arg.optString("responseLanguage","en"));
                    break;
                case "stopListen": cancelListening("Listening stopped.");resolve(id,true,null);break;
                case "speak":
                    if(!ttsReady)throw new IllegalStateException("No voice is ready. Choose or install a voice in Android text-to-speech settings.");
                    if(!foreground){resolve(id,false,null);break;}
                    String voiceId=arg.optString("voice");
                    String responseLocale=arg.optString("language","en-IN");int support=tts.setLanguage(Locale.forLanguageTag(responseLocale));if(support<0)throw new IllegalStateException(responseLocale.startsWith("hi")?"इस फ़ोन पर हिन्दी आवाज़ उपलब्ध नहीं है। Android voice settings में आवाज़ जोड़ें।":"The selected language voice is unavailable. Install it in Android voice settings.");
                    if(!voiceId.isEmpty() && tts.getVoices()!=null)for(Voice v:tts.getVoices())if(v.getName().equals(voiceId)){if(!v.getLocale().getLanguage().equals(Locale.forLanguageTag(responseLocale).getLanguage()))throw new IllegalArgumentException("Choose a voice matching your selected response language.");tts.setVoice(v);}
                    tts.setPitch(1f);
                    tts.setSpeechRate((float)Math.max(0.65,Math.min(1.15,arg.optDouble("rate",0.9))));
                    String speech=arg.optString("text");
                    if(speech.length()>3500)speech=speech.substring(0,3500);
                    utterance=UUID.randomUUID().toString();
                    if(tts.speak(speech,TextToSpeech.QUEUE_FLUSH,null,utterance)==TextToSpeech.ERROR)throw new IllegalStateException("Your phone could not play that voice.");
                    resolve(id,true,null);break;
                case "stopSpeech": if(tts!=null)tts.stop();emit("speech","idle");resolve(id,true,null);break;
                case "voices": resolve(id,voices(),null);break;
                case "reminders": resolve(id,ReminderReceiver.list(this),null);break;
                case "remind":
                    if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);
                        resolve(id,null,"Allow notifications, then set your reminder again.");break;
                    }
                    if(!((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).areNotificationsEnabled())throw new IllegalStateException("Enable Zero notifications in Android settings first.");
                    String title=arg.optString("title").trim();
                    if(title.isEmpty()||title.length()>200)throw new IllegalArgumentException("Use a reminder title between 1 and 200 characters.");
                    resolve(id,ReminderReceiver.add(this,title,arg.getInt("minutes")),null);break;
                case "cancelReminder": ReminderReceiver.remove(this,arg.getInt("id"));resolve(id,true,null);break;
                case "search":
                    String query=arg.optString("query").trim();
                    if(query.isEmpty()||query.length()>1000)throw new IllegalArgumentException("Enter a shorter search.");
                    startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q="+Uri.encode(query))));
                    resolve(id,true,null);break;
                case "voiceSettings": startActivity(new Intent("com.android.settings.TTS_SETTINGS"));resolve(id,true,null);break;
                case "reset":
                    dataEpoch++;ResearchStore.invalidate();researchClient.cancel();if(CompanionService.instance!=null)CompanionService.instance.shutdownWork();
                    stopService(new Intent(this,CompanionService.class));
                    try {
                        JSONArray reminders=ReminderReceiver.list(this);
                        for(int i=0;i<reminders.length();i++)ReminderReceiver.remove(this,reminders.getJSONObject(i).getInt("id"));
                    } catch(Exception ignored) { /* Also allow recovery from unreadable local data. */ }
                    vault.clear();resolve(id,true,null);break;
                default: resolve(id,null,"This action is not available.");
            }
        } catch(Exception e){resolve(id,null,e.getMessage()==null?"Zero could not complete that action.":e.getMessage());}
    }
    private JSONObject lexicon(){
        try(java.io.InputStream in=getAssets().open("zero-lexicon.json")){
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
            return new JSONObject(bytes.toString("UTF-8"));
        }catch(Exception e){return new JSONObject();}
    }
    private interface OperatorCall{JSONObject run()throws Exception;}
    private void operatorAsync(String id,OperatorCall call){
        network.execute(()->{try{resolve(id,call.run(),null);}
            catch(InterruptedException e){resolve(id,null,"Stopped by you.");}
            catch(Exception e){resolve(id,null,e.getMessage()==null?"Operator action failed.":e.getMessage());}});
    }
    private void webLookup(String id,String query)throws Exception{
        AgentProtocol.limited(query,1000);String key=vault.get("apiKey","");JSONObject state=new JSONObject(vault.get("state","{}"));JSONObject settings=state.optJSONObject("settings");String model=settings==null?"gemini-3.8-live":settings.optString("researchModel","gemini-3.8-live");
        if(!researchBusy.compareAndSet(false,true))throw new IllegalStateException("Wait for the current lookup.");
        final int epoch=dataEpoch;final long storeEpoch=ResearchStore.epoch();network.execute(()->{try{JSONObject result=researchClient.search(key,model,query,LanguagePolicy.selected(settings));runOnUiThread(()->{try{if(destroyed)return;if(epoch!=dataEpoch||!ResearchStore.saveIfCurrent(this,result,storeEpoch)){resolve(id,null,"Lookup cancelled because data or credentials changed.");return;}resolve(id,result,null);}catch(Exception e){resolve(id,null,"Could not save lookup evidence.");}});}catch(Exception e){resolve(id,null,e.getMessage()==null?"Current lookup failed.":e.getMessage());}finally{researchBusy.set(false);}});
    }
    private void startScreenPlacement(String id)throws Exception {
        if(!foreground)throw new IllegalStateException("Open Zero to enable screen placement.");
        if(!Settings.canDrawOverlays(this))throw new IllegalStateException("Allow display over other apps first.");
        if(screenCall!=null)throw new IllegalStateException("A screen permission request is already open.");
        if(CompanionService.instance!=null&&CompanionService.current().optBoolean("screenAware")){resolve(id,true,null);return;}
        new AlertDialog.Builder(this).setTitle("Let Zero look for a quiet corner?")
            .setMessage("Android will ask to share your screen. While enabled, Zero samples low-resolution screen pixels on this phone to estimate less crowded areas. Pixels are not saved, sent to Gemini, or uploaded. This does not recognize logos, read text, or control apps. It can still cover useful content. Stops on screen lock, rotation, after 15 minutes, or when you stop it. Dragging pauses automatic moves for a minute; sitting pins the character. You can use the character without this feature.")
            .setPositiveButton("Continue",(dialog,which)->{
                screenCall=id;android.media.projection.MediaProjectionManager manager=(android.media.projection.MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
                Intent request=Build.VERSION.SDK_INT>=34?manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()):manager.createScreenCaptureIntent();
                try{startActivityForResult(request,43);}catch(Exception e){screenCall=null;resolve(id,null,"Android could not open screen permission.");}
            }).setNegativeButton("Cancel",(dialog,which)->resolve(id,false,null)).setOnCancelListener(dialog->resolve(id,false,null)).show();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);if(requestCode!=43)return;
        String call=screenCall;screenCall=null;
        if(resultCode!=RESULT_OK||data==null){if(call!=null)resolve(call,false,null);return;}
        try{startForegroundService(new Intent(this,CompanionService.class).setAction(CompanionService.SCREEN).putExtra("captureResult",resultCode).putExtra("captureData",data));if(call!=null)resolve(call,true,null);}catch(Exception e){if(call!=null)resolve(call,null,"Screen placement could not start. Try again with Zero open.");}
    }
    private void startLiveWithConsent(String id) throws Exception {
        if(!foreground)throw new IllegalStateException("Open Zero to start microphone access.");
        if(vault.get("apiKey","").isEmpty())throw new IllegalStateException("Add your Gemini API key first.");
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);resolve(id,null,"Allow microphone access, then tap Start live again.");return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);resolve(id,null,"Allow notifications for visible voice controls, then tap Start live again.");return;}
        Runnable begin=()->{try{
            if(tts!=null)tts.stop();cancelListening("Live conversation started.");
            startForegroundService(new Intent(this,CompanionService.class).setAction(CompanionService.LIVE));resolve(id,true,null);
        }catch(Exception e){resolve(id,null,"Android could not start the voice session. Keep Zero open and try again.");}};
        if(vault.get("liveConsentV2","false").equals("true")){begin.run();return;}
        new AlertDialog.Builder(this).setTitle("Start a live microphone session?")
            .setMessage("While this session is active, microphone audio is continuously sent to Google Gemini, including when you use other apps. Nearby speech may also be captured. Approved memories are sent at session start. Raw audio is not saved by Zero. A persistent notification and mute/stop controls stay available. Optional gentle check-ins can speak after a few minutes of quiet; disable them in Live settings anytime. Sessions stop after 15 minutes. Provider quotas and data terms apply.")
            .setPositiveButton("Start live",(dialog,which)->{try{vault.put("liveConsentV2","true");begin.run();}catch(Exception e){resolve(id,null,"Consent could not be saved.");}})
            .setNegativeButton("Cancel",(dialog,which)->resolve(id,false,null)).setOnCancelListener(dialog->resolve(id,false,null)).show();
    }
    private void startListening(String id,String language) {
        if(listenCall!=null){resolve(id,null,"Already listening.");return;}
        if(tts!=null)tts.stop();listenCall=id;
        stt.start(language,new STTProvider.Listener(){
            public void state(String value){emit("listening",value.equals("thinking")?"processing":"ready");}
            public void result(String text,String detected,Float confidence){try{String call=listenCall;listenCall=null;if(call!=null)resolve(call,new JSONObject().put("text",text).put("detectedLanguage",detected==null?JSONObject.NULL:detected).put("confidence",confidence==null?JSONObject.NULL:confidence),null);}catch(Exception e){error(LanguagePolicy.clarification(language));}}
            public void error(String message){String call=listenCall;listenCall=null;if(call!=null)resolve(call,null,message);}
        });
    }
    private void cancelListening(String why){String id=listenCall;listenCall=null;if(stt!=null)stt.cancel();if(id!=null)resolve(id,null,why);}
    private void chat(String id,JSONObject arg) throws Exception {
        String key=vault.get("apiKey","");
        if(key.isEmpty()){resolve(id,null,"Add your Gemini API key in Settings to enable AI conversation.");return;}
        String model=arg.optString("model","gemini-2.5-flash-lite");
        if(!model.matches("gemini-[A-Za-z0-9.-]{3,80}"))throw new IllegalArgumentException("Use a valid Gemini model name.");
        String body=arg.getJSONObject("request").toString();
        if(body.length()>220000)throw new IllegalArgumentException("This conversation is too large. Start a new chat.");
        if(!busy.compareAndSet(false,true)){resolve(id,null,"Please wait for the current reply.");return;}
        network.execute(()->{
            HttpURLConnection connection=null;
            try {
                connection=(HttpURLConnection)new URL("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent").openConnection();
                connection.setConnectTimeout(15000);connection.setReadTimeout(45000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST");connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                connection.setRequestProperty("x-goog-api-key",key);
                try(OutputStream out=connection.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}
                int status=connection.getResponseCode();
                if(status==429)throw new IOException("The API quota is reached. Wait and try again; Zero will not switch to a paid service.");
                if(status==400||status==401||status==403)throw new IOException("Gemini rejected this request. Check your API key, project access, and model in Settings.");
                if(status==404)throw new IOException("That Gemini model is unavailable. Choose an available model in Settings.");
                if(status<200||status>=300)throw new IOException("Gemini is unavailable right now ("+status+"). Try again later.");
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=connection.getInputStream()){
                    byte[] buffer=new byte[8192];int count;
                    while((count=in.read(buffer))!=-1){if(bytes.size()+count>1048576)throw new IOException("The reply was too large.");bytes.write(buffer,0,count);}
                }
                JSONObject response=new JSONObject(bytes.toString("UTF-8"));
                JSONArray candidates=response.optJSONArray("candidates");
                if(candidates==null||candidates.length()==0)throw new IOException("Gemini did not return a reply. Try rephrasing your message.");
                JSONObject candidate=candidates.getJSONObject(0);
                JSONObject content=candidate.optJSONObject("content");
                if(content==null)throw new IOException("Gemini could not answer that request. Try rephrasing it.");
                JSONArray parts=content.getJSONArray("parts");StringBuilder reply=new StringBuilder();
                for(int i=0;i<parts.length();i++){JSONObject part=parts.getJSONObject(i);if(!part.optBoolean("thought",false))reply.append(part.optString("text",""));}
                resolve(id,new JSONObject().put("text",reply.toString()),null);
            }catch(SocketTimeoutException e){resolve(id,null,"The connection timed out. Your message is saved; you can try again.");}
            catch(Exception e){resolve(id,null,e instanceof IOException?e.getMessage():"The reply could not be read. Please try again.");}
            finally{busy.set(false);if(connection!=null)connection.disconnect();}
        });
    }
}
