package dev.zero.companion;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.net.Uri;
import org.json.*;
import java.util.*;

/** User-started foreground companion. Screen capture and operator accessibility are separate explicit opt-ins; no boot start. */
public class CompanionService extends Service {
    static final String SHOW="dev.zero.SHOW",LIVE="dev.zero.LIVE",STOP="dev.zero.STOP",MUTE="dev.zero.MUTE",CONTROLS="dev.zero.CONTROLS",SCREEN="dev.zero.SCREEN",AGENT="dev.zero.AGENT";
    static volatile CompanionService instance;
    static volatile String lastStatus="Ready for a live conversation";
    private static final String CHANNEL="zero-companion";private static final int NOTIFICATION=420;
    private final Handler main=new Handler(Looper.getMainLooper());
    private FloatingCharacter floating;private ScreenPlacement placement;private boolean capturing=false;
    private LiveSession session;private Vault vault;private AgentEngine agent;
    private String status="Companion ready",userText="",assistantText="",placementStatus="Corner placement · screen access off",lastEvidenceId="",lastTaskNotice="";private boolean nextTurn=true;
    private JSONObject pending;private double level=0;private boolean destroyed=false;private long lastPaint=0,lastMove=0,liveEpoch=0;
    private final BroadcastReceiver screenOff=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){stopPlacement("Screen placement stopped while the phone is locked.");}};
    @Override public void onCreate(){super.onCreate();instance=this;vault=new Vault(this);if(Build.VERSION.SDK_INT>=33)registerReceiver(screenOff,new IntentFilter(Intent.ACTION_SCREEN_OFF),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenOff,new IntentFilter(Intent.ACTION_SCREEN_OFF));
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel(CHANNEL,"Companion session",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        String action=intent.getAction();
        if(STOP.equals(action)){stopSelf();return START_NOT_STICKY;}
        if(MUTE.equals(action)){toggleMute();return START_NOT_STICKY;}
        if(CONTROLS.equals(action)){if(floating!=null)floating.notificationControls();else openApp();return START_NOT_STICKY;}
        try{
            if(SCREEN.equals(action))capturing=true;
            foreground(LIVE.equals(action)||session!=null);
            if(SHOW.equals(action))showOverlay();
            if(LIVE.equals(action))startLive();
            if(AGENT.equals(action))startAgent(intent.getStringExtra("goal"));
            if(SCREEN.equals(action)){showOverlay();startPlacement(intent);}
        }catch(Exception e){status=e.getMessage()==null?"Companion could not start.":e.getMessage();Toast.makeText(this,status,Toast.LENGTH_LONG).show();if(SCREEN.equals(action))stopPlacement(status);else if(!AGENT.equals(action))endLive(status);if(floating==null&&session==null&&!agentActive())stopSelf();}
        return START_NOT_STICKY;
    }
    private void foreground(boolean microphone){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CompanionService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent mute=PendingIntent.getService(this,2,new Intent(this,CompanionService.class).setAction(MUTE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_zero).setContentTitle(agentActive()?"Zero task":microphone?"Zero voice session":"Zero floating companion")
            .setContentText(agentActive()?"Task in progress · open Zero → Tasks":microphone?(session!=null&&session.isMuted()?"Microphone paused · tap to open controls":"Microphone session active · tap to open controls"):(capturing?"Local screen placement active · tap for controls":"Floating character · tap for controls"))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(new Notification.Action.Builder(null,"Stop",stop).build());
        PendingIntent controls=PendingIntent.getService(this,3,new Intent(this,CompanionService.class).setAction(CONTROLS),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        b.addAction(new Notification.Action.Builder(null,"Controls",controls).build());
        if(microphone)b.addAction(new Notification.Action.Builder(null,"Mute / resume",mute).build());
        int type=0;if(Build.VERSION.SDK_INT>=34)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
        if(Build.VERSION.SDK_INT>=30&&microphone)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        if(Build.VERSION.SDK_INT>=29&&capturing)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION,b.build(),type);else startForeground(NOTIFICATION,b.build());
    }
    private void startLive() throws Exception {
        if(session!=null)return;
        JSONObject state=new JSONObject(vault.get("state","{}"));
        JSONObject settings=state.optJSONObject("settings");if(settings==null)settings=new JSONObject();
        JSONArray memories=new JSONArray();JSONArray stored=state.optJSONArray("memories");if(stored!=null)for(int i=0;i<stored.length();i++)memories.put(stored.getJSONObject(i).optString("text"));
        JSONArray corr=state.optJSONArray("corrections");if(corr!=null)for(int i=0;i<corr.length();i++){JSONObject c=corr.getJSONObject(i);memories.put("User correction rule ("+c.optString("context","general")+"): "+c.optString("instruction",""));}
        userText="";assistantText="";pending=null;nextTurn=true;final long epoch=++liveEpoch;
        session=new LiveSession(this,new LiveSession.Listener(){
            public void status(String value){main.post(()->{if(!currentLive(epoch))return;status=value;paint();});}
            public void transcript(String role,String text){main.post(()->{
                if(!currentLive(epoch))return;
                if(role.equals("end")){nextTurn=true;return;}
                if(role.equals("user")){if(nextTurn){userText="";assistantText="";nextTurn=false;}userText=cut(userText+text,6000);}
                if(role.equals("assistant"))assistantText=cut(assistantText+text,6000);
                paint();
            });}
            public void level(double value){main.post(()->{if(!currentLive(epoch))return;level=value;paint();});}
            public void action(JSONObject a){main.post(()->{if(!currentLive(epoch))return;if(pending==null){pending=a;renderProposal();}else if(session!=null)session.actionResult("A proposal is already waiting. No additional action was queued.");});}
            public void research(JSONObject result,long storeEpoch){main.post(()->{try{if(currentLive(epoch)&&ResearchStore.saveIfCurrent(CompanionService.this,result,storeEpoch))lastEvidenceId=result.optString("id");}catch(Exception ignored){}});}
            public void ended(String reason){main.post(()->{if(currentLive(epoch))endLive(reason);});}
        });
        try{session.start(vault.get("apiKey",""),settings,memories);}catch(Exception e){session.close();session=null;throw e;}
        paint();
    }
    private boolean currentLive(long epoch){return !destroyed&&session!=null&&epoch==liveEpoch;}
    private static String cut(String s,int length){return s.length()>length?s.substring(s.length()-length):s;}
    private void endLive(String reason){liveEpoch++;if(session!=null){session.close();session=null;}status=reason;lastStatus=reason;level=0;pending=null;renderProposal();paint();if(!destroyed){if(floating!=null||capturing||agentActive())foreground(false);else stopSelf();}}
    void stopLive(){endLive("Voice ended. Your companion is still here.");if(floating==null&&!capturing&&!agentActive())stopSelf();}
    void toggleMute(){if(session!=null){session.setMuted(!session.isMuted());foreground(true);paint();}}
    void sendText(String text) throws Exception {if(session==null)throw new IllegalStateException("Start a live session first.");session.sendText(text);userText=text;assistantText="";nextTurn=false;paint();}
    JSONObject snapshot(){
        JSONObject out=new JSONObject();try{out.put("running",true).put("live",session!=null).put("muted",session!=null&&session.isMuted())
            .put("overlay",floating!=null).put("lastEvidenceId",lastEvidenceId).put("status",status).put("level",level).put("userText",userText).put("assistantText",assistantText)
            .put("pending",pending==null?JSONObject.NULL:pending).put("size",floating==null?180:floating.getHeight()).put("opacity",floating==null?.78:floating.getOpacity()).put("screenAware",capturing).put("placementStatus",placementStatus);}catch(JSONException ignored){}return out;
    }
    static JSONObject current(){CompanionService s=instance;if(s!=null)return s.snapshot();try{return new JSONObject().put("running",false).put("live",false).put("overlay",false).put("level",0).put("status",lastStatus);}catch(Exception e){return new JSONObject();}}
    private void showOverlay() throws Exception {
        if(!Settings.canDrawOverlays(this))throw new IllegalStateException("Allow Zero to display over other apps first.");
        if(floating!=null)return;
        floating=new FloatingCharacter(this,vault,new FloatingCharacter.Actions(){
            public void mute(){toggleMute();}public void open(){openApp();}public void stop(){stopSelf();}
            public void decide(boolean accept){try{CompanionService.this.decide(accept);}catch(Exception e){Toast.makeText(CompanionService.this,e.getMessage(),Toast.LENGTH_LONG).show();}}
            public void stopPlacement(){CompanionService.this.stopPlacement("Screen access stopped.");}
        });
        try{floating.show();floating.setPlacement(placementStatus,capturing);paint();}catch(Exception e){floating.destroy();floating=null;throw e;}
    }
    private void openApp(){startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
    void resize(int size,float opacity){if(floating!=null)floating.resize(size,opacity);}
    void pose(boolean sitting){if(floating!=null)floating.setSitting(sitting);}
    void checkIns(boolean value){if(session!=null)session.setCheckIns(value);}
    void playful(boolean value){if(floating!=null)floating.setPlayful(value);}
    private void paint(){if(destroyed)return;long now=SystemClock.uptimeMillis();if(now-lastPaint<45)return;lastPaint=now;if(floating!=null)floating.update(status,level,session!=null,session!=null&&session.isMuted(),pending);}
    private void renderProposal(){lastPaint=0;paint();}
    private void startPlacement(Intent intent)throws Exception {
        if(placement!=null)placement.close();
        placementStatus="Local low-detail placement active";
        placement=new ScreenPlacement(new ScreenPlacement.Listener(){
            public void frame(int[] pixels,int w,int h){
                if(floating==null||!floating.canAutoPlace()||SystemClock.uptimeMillis()-lastMove<9000)return;
                android.util.DisplayMetrics m=new android.util.DisplayMetrics();((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);
                android.graphics.Rect r=floating.rectangle();
                int x=r.left*w/m.widthPixels,y=r.top*h/m.heightPixels,cw=r.width()*w/m.widthPixels,ch=r.height()*h/m.heightPixels;
                int desired=Math.round(180*getResources().getDisplayMetrics().density*h/m.heightPixels);
                PlacementPlanner.Choice choice=PlacementPlanner.choose(pixels,w,h,desired,x,y,cw,ch);
                if(Math.abs(choice.x-x)+Math.abs(choice.y-y)<5&&Math.abs(choice.height-ch)<3)return;
                int dpHeight=Math.round((float)choice.height*m.heightPixels/h/getResources().getDisplayMetrics().density);
                floating.autoPlace((float)choice.x/w,(float)choice.y/h,dpHeight);lastMove=SystemClock.uptimeMillis();
            }
            public void stopped(String reason){stopPlacement(reason);}
        });
        Intent data=Build.VERSION.SDK_INT>=33?intent.getParcelableExtra("captureData",Intent.class):(Intent)intent.getParcelableExtra("captureData");
        try{placement.start(this,intent.getIntExtra("captureResult",0),data);if(floating!=null)floating.setPlacement(placementStatus,true);}catch(Exception e){stopPlacement("Screen placement could not start. Grant permission again.");throw e;}
    }
    void stopPlacement(String reason){ScreenPlacement old=placement;placement=null;capturing=false;placementStatus=reason;if(old!=null)old.close();if(floating!=null)floating.setPlacement(reason,false);if(!destroyed){if(floating!=null||session!=null||agentActive())foreground(session!=null);else stopSelf();}}
    String decide(boolean accepted) throws Exception {
        if(pending==null)throw new IllegalStateException("No action is waiting.");JSONObject a=LiveProtocol.validateAction(pending);
        String result="Action dismissed. Nothing was changed.";
        if(accepted){String type=a.getString("type"),text=a.getString("text");
            if(type.equals("note")||type.equals("memory")){
                synchronized(Vault.class){JSONObject state=new JSONObject(vault.get("state","{}"));String key=type.equals("note")?"notes":"memories";JSONArray list=state.optJSONArray(key);if(list==null)list=new JSONArray();
                    if(list.length()>=(type.equals("note")?60:40))throw new IllegalStateException("That list is full. Remove an item in the app first.");
                    list.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("text",text).put("at",System.currentTimeMillis()));state.put(key,list).put("revision",state.optLong("revision",0)+1);vault.put("state",state.toString());}
                result=type.equals("note")?"Note saved.":"Memory saved. It will be included in future sessions.";
            }else if(type.equals("task")){startAgent(text);result="Task started. Open Zero → Tasks to follow progress and approve actions.";
            }else if(type.equals("timer")){
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)throw new IllegalStateException("Enable notifications in the app first.");
                NotificationManager n=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);if(!n.areNotificationsEnabled())throw new IllegalStateException("Enable Zero notifications in Android settings.");
                ReminderReceiver.add(this,text,a.getInt("minutes"));result="Reminder scheduled. Android may delay its delivery.";
            }else if(type.equals("search")){startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q="+Uri.encode(text))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));result="Opened the search in your browser. Search results are not visible to Zero.";}
        }
        pending=null;renderProposal();if(session!=null)session.actionResult(result);return result;
    }
    private boolean agentActive(){return agent!=null&&agent.active();}
    private void ensureAgent()throws Exception{if(agent==null)agent=new AgentEngine(this,state->main.post(()->{
        if(destroyed)return;String value=state.optString("status");String label="Task: "+state.optString("progress",value);
        if(value.equals("waiting"))label="Task needs your approval · open Tasks";
        if(Arrays.asList("completed","needs_input","failed","limited","cancelled","interrupted","partial","needs_user").contains(value))label="Task "+value+" · open Tasks for results";
        if(session==null){status=label;paint();}else if(!agentActive()&&!lastTaskNotice.equals(state.optString("id")+value)){lastTaskNotice=state.optString("id")+value;String answer=state.optString("answer");session.actionResult("Task status: "+value+". "+(answer.length()>1800?answer.substring(0,1800):answer)+". Full steps and search sources are in Tasks. Do not claim external app handoffs were completed.");}foreground(session!=null);if(!agentActive()&&floating==null&&session==null&&!capturing)stopSelf();
    }));}
    void startAgent(String goal)throws Exception{ensureAgent();JSONObject state=new JSONObject(vault.get("state","{}"));JSONObject settings=state.optJSONObject("settings");if(settings==null)settings=new JSONObject();else settings=new JSONObject(settings.toString());
        JSONArray corr=state.optJSONArray("corrections");if(corr!=null)settings.put("_corrections",corr);
        try(java.io.InputStream in=getAssets().open("zero-lexicon.json")){java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)bytes.write(buf,0,n);settings.put("_lexicon",Lexicon.hints(new JSONObject(bytes.toString("UTF-8")),goal,12));}catch(Exception ignored){}
        agent.start(goal,settings);foreground(session!=null);}
    void approveAgent(String taskId,String approvalId,boolean accepted,Activity activity)throws Exception{ensureAgent();agent.approve(taskId,approvalId,accepted,activity);}
    void clearAgentHistory()throws Exception{if(agentActive())throw new IllegalStateException("Cancel the active task first.");if(agent!=null){agent.close();agent=null;}vault.put("agentCurrent","{}");vault.put("agentHistory","[]");ResearchStore.clear(this);lastEvidenceId="";}
    void shutdownWork(){liveEpoch++;if(agent!=null){agent.close();agent=null;}if(session!=null){session.close();session=null;}stopPlacement("Stopped");}
    void cancelAgent(){if(agent!=null)agent.cancel();}
    JSONObject agentSnapshot()throws Exception{return agent==null?new JSONObject(vault.get("agentCurrent","{}")):agent.snapshot();}
    @Override public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);if(floating!=null)floating.configureChanged();if(placement!=null)stopPlacement("Screen rotated. Enable local placement again for this orientation.");}
    @Override public void onDestroy(){destroyed=true;if(agent!=null){agent.close();agent=null;}if(session!=null)session.close();session=null;stopPlacement("Stopped");main.removeCallbacksAndMessages(null);if(floating!=null){floating.destroy();floating=null;}try{unregisterReceiver(screenOff);}catch(Exception ignored){}instance=null;stopForeground(true);super.onDestroy();}
}
