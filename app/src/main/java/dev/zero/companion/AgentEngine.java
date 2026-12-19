package dev.zero.companion;
import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.os.Build;import android.net.Uri;import android.provider.CalendarContract;import org.json.*;import java.util.*;import java.util.concurrent.*;

/** A persisted, bounded observe/act loop. Writes and app handoffs require an exact pending approval. */
final class AgentEngine {
 interface Listener{void changed(JSONObject state);}
 private final Context context;private final Vault vault;private final Listener listener;private final ExecutorService worker=Executors.newSingleThreadExecutor();private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
 private final GeminiHttp api=new GeminiHttp();private final ResearchClient research=new ResearchClient();private JSONObject task;private boolean closed=false;private Future<?> future;
 AgentEngine(Context c,Listener l)throws Exception{context=c;vault=new Vault(c);listener=l;task=new JSONObject(vault.get("agentCurrent","{}"));String s=task.optString("status");if(Arrays.asList("running","waiting","applying").contains(s)){task.put("status","interrupted").put("answer","The previous task stopped when Zero's process ended. Review the recorded steps before starting again; pending actions are not replayed.").remove("pending");persist();}}
 synchronized boolean active(){return Arrays.asList("running","waiting","applying").contains(task.optString("status"));}
 synchronized JSONObject snapshot(){try{return new JSONObject(task.toString());}catch(Exception e){return new JSONObject();}}
 synchronized void start(String goal,JSONObject settings)throws Exception{
  if(active())throw new IllegalStateException("Finish or cancel the active task first.");AgentProtocol.limited(goal,3000);if(vault.get("apiKey","").isEmpty())throw new IllegalStateException("Add your Gemini API key first.");
  task=new JSONObject().put("id",UUID.randomUUID().toString()).put("goal",goal).put("status","running").put("startedAt",System.currentTimeMillis()).put("deadline",System.currentTimeMillis()+10*60000L).put("settings",settings).put("steps",0).put("searches",0).put("history",new JSONArray()).put("progress","Planning the task…");persist();schedule();final String expiryId=task.getString("id");timer.schedule(()->expire(expiryId),10,TimeUnit.MINUTES);
 }
 private synchronized void schedule(){final String id=task.optString("id");future=worker.submit(()->run(id));}
 private synchronized boolean running(String id){return !closed&&id.equals(task.optString("id"))&&task.optString("status").equals("running");}
 private void run(String id){
  try{while(running(id)){
    JSONObject state=snapshot();if(System.currentTimeMillis()>state.optLong("deadline")){finish(id,"limited","The task reached its 10-minute limit. Review completed steps before starting another task.");return;}
    JSONObject settings=state.getJSONObject("settings");String model=settings.optString("agentModel",AgentProtocol.MODEL);
    JSONObject response=api.generate(vault.get("apiKey",""),model,AgentProtocol.request(state.getString("goal"),state.getJSONArray("history"),settings));
    JSONObject choice=AgentProtocol.validate(new JSONObject(GeminiHttp.text(response)));if(!running(id))return;
    synchronized(this){if(!running(id))return;task.put("progress",choice.getString("summary"));persist();}
    String kind=choice.getString("kind");if(!kind.equals("tool")){finish(id,kind.equals("finish")?"completed":"needs_input",choice.getString("answer"));return;}
    String tool=choice.getString("tool");
    synchronized(this){if(!running(id))return;if(task.getInt("steps")>=12){finish(id,"limited","Reached the 12-step limit. Completed steps and results remain below.");return;}task.put("steps",task.getInt("steps")+1);
      OperatorPolicy.Tier tier=OperatorPolicy.classify(tool,choice.getJSONObject("args"));
      if(tier==OperatorPolicy.Tier.STOP){task.put("steps",task.getInt("steps"));append(choice,new JSONObject().put("status","blocked").put("error",OperatorPolicy.stopReason(tool,choice.getJSONObject("args"))));continue;}
      if(tier==OperatorPolicy.Tier.CONFIRM||AgentProtocol.WRITE.contains(tool)){choice.put("approvalId",UUID.randomUUID().toString());task.put("pending",choice).put("status","waiting");persist();return;}
      if(tool.equals("web_search")){int count=task.getInt("searches");if(count>=3){append(choice,new JSONObject().put("error","Search limit reached: 3 lookups per task."));continue;}task.put("searches",count+1);}persist();
    }
    JSONObject result;try{result=read(id,tool,choice.getJSONObject("args"),settings);}catch(InterruptedException e){throw e;}catch(Exception e){result=new JSONObject().put("error",safeError(e));}
    synchronized(this){if(!running(id))return;append(choice,result);}
  }}catch(InterruptedException e){Thread.currentThread().interrupt();}catch(Exception e){finish(id,"failed",safeError(e));}
 }
 private JSONObject read(String id,String tool,JSONObject args,JSONObject settings)throws Exception{
  switch(tool){
   case "get_time":return new JSONObject().put("epochMillis",System.currentTimeMillis()).put("localTime",new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z",Locale.US).format(new Date())).put("timezone",TimeZone.getDefault().getID());
   case "calculate":return new JSONObject().put("expression",args.getString("expression")).put("result",SafeCalculator.evaluate(args.getString("expression")));
   case "web_search":long storeEpoch=ResearchStore.epoch();JSONObject e=research.search(vault.get("apiKey",""),settings.optString("researchModel","gemini-3.8-live"),args.getString("query"),LanguagePolicy.selected(settings));synchronized(this){if(!running(id)||Thread.currentThread().isInterrupted()||!ResearchStore.saveIfCurrent(context,e,storeEpoch))throw new InterruptedException();}return ResearchEvidence.forModel(e);
   case "read_notes":case "read_memories":JSONObject state=new JSONObject(vault.get("state","{}"));JSONArray data=state.optJSONArray(tool.equals("read_notes")?"notes":"memories"),items=new JSONArray();String q=args.optString("query").toLowerCase(Locale.ROOT);if(data!=null)for(int i=0;i<data.length()&&items.length()<12;i++){JSONObject item=data.getJSONObject(i);String text=item.optString("text");if(!q.isEmpty()&&!text.toLowerCase(Locale.ROOT).contains(q))continue;items.put(new JSONObject().put("id",item.optString("id")).put("text",text.length()>1500?text.substring(0,1500)+" [truncated]":text));}return new JSONObject().put("items",items).put("limit",12);
   case "list_reminders":return new JSONObject().put("items",ReminderReceiver.list(context));
   case "operator_snapshot":case "operator_home":case "operator_back":case "operator_open_app":
   case "operator_tap_text":case "operator_type_text":case "operator_scroll":
    if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off. Open Zero Tasks and enable Zero Operator in Android Accessibility settings first.");
    return OperatorService.instance.execute(tool,args);
   default:throw new IllegalArgumentException("Unknown read tool.");
  }
 }
 synchronized void approve(String taskId,String approvalId,boolean accept,Activity activity)throws Exception {
  if(!taskId.equals(task.optString("id"))||!task.optString("status").equals("waiting"))throw new IllegalStateException("This task is no longer waiting.");
  JSONObject pending=task.getJSONObject("pending");if(!approvalId.equals(pending.optString("approvalId")))throw new IllegalStateException("That approval is stale. Review the current action.");
  JSONObject checked=accept?AgentProtocol.validate(pending):pending;JSONObject result;
  if(!accept)result=new JSONObject().put("status","denied").put("message","User declined this action. Do not retry or find another route.");
  else {
   if(System.currentTimeMillis()>task.optLong("deadline")){finish(taskId,"limited","The task expired before approval. No pending action was executed.");return;}
   task.put("status","applying");persist(); // A process crash here is marked interrupted, never automatically replayed.
   try{result=write(checked.getString("tool"),checked.getJSONObject("args"),activity);}catch(Exception e){result=new JSONObject().put("status","failed").put("error",safeError(e));}
  }
  task.remove("pending");task.put("status","running");append(checked,result);schedule();
 }
 private JSONObject write(String tool,JSONObject args,Activity activity)throws Exception {
  if(tool.equals("create_note")||tool.equals("remember")){
   String key=tool.equals("remember")?"memories":"notes";synchronized(Vault.class){JSONObject state=new JSONObject(vault.get("state","{}"));JSONArray items=state.optJSONArray(key);if(items==null)items=new JSONArray();if(items.length()>=(key.equals("notes")?60:40))throw new IllegalStateException("Local list is full.");String id=UUID.randomUUID().toString();items.put(new JSONObject().put("id",id).put("text",args.getString("text")).put("at",System.currentTimeMillis()));state.put(key,items).put("revision",state.optLong("revision",0)+1);vault.put("state",state.toString());return new JSONObject().put("status","saved").put("id",id).put("message",key.equals("notes")?"Note saved in Zero.":"Memory saved in Zero.");}
  }
  if(tool.equals("set_reminder")){if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)throw new IllegalStateException("Allow Zero notifications before setting reminders.");if(!((NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled())throw new IllegalStateException("Zero notifications are disabled.");JSONObject r=ReminderReceiver.add(context,args.getString("text"),args.getInt("minutes"));return new JSONObject().put("status","scheduled").put("reminder",r).put("message","Local inexact reminder scheduled; Android may delay delivery.");}
  if(tool.equals("operator_send")){
   if(OperatorService.instance==null)throw new IllegalStateException("Operator access is off, so nothing was sent.");
   return OperatorService.instance.execute("operator_send",args);
  }
  if(activity==null)throw new IllegalStateException("Open Zero to confirm this app handoff.");Intent intent;
  switch(tool){
   case "open_url":intent=new Intent(Intent.ACTION_VIEW,Uri.parse(AgentProtocol.publicUrl(args.getString("url"))));break;
   case "compose_email":String uri="mailto:"+Uri.encode(args.getString("to"))+"?subject="+Uri.encode(args.getString("subject"))+"&body="+Uri.encode(args.getString("text"));intent=new Intent(Intent.ACTION_SENDTO,Uri.parse(uri));break;
   case "calendar_event":intent=new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,args.getString("title")).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,args.getLong("startMillis")).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,args.getLong("endMillis"));break;
   case "share_text":intent=Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,args.getString("text")),"Share this draft");break;
   default:throw new IllegalArgumentException("Unsupported action.");
  }
  activity.startActivity(intent);return new JSONObject().put("status","handed_off").put("message","Opened the requested app/editor. Sending, saving or completion in that app is NOT verified; the user must finish there.");
 }
 private synchronized void append(JSONObject action,JSONObject result)throws Exception{task.getJSONArray("history").put(new JSONObject().put("at",System.currentTimeMillis()).put("tool",action.optString("tool")).put("args",action.optJSONObject("args")).put("result",result));persist();}
 private synchronized void finish(String id,String status,String answer){if(closed||!id.equals(task.optString("id"))||!active())return;try{if(status.equals("completed")){boolean incomplete=false,handoff=false;JSONArray history=task.optJSONArray("history");if(history!=null)for(int i=0;i<history.length();i++){JSONObject r=history.getJSONObject(i).optJSONObject("result");if(r==null)continue;incomplete|=r.has("error")||r.optString("status").matches("failed|denied|unverified")||r.has("verified")&&!r.optBoolean("verified");handoff|=r.optString("status").equals("handed_off");}if(incomplete)status="partial";else if(handoff)status="needs_user";}task.put("status",status).put("answer",answer).put("finishedAt",System.currentTimeMillis());task.remove("pending");persist();}catch(Exception ignored){}}
 private void persist()throws Exception{vault.put("agentCurrent",task.toString());JSONArray old=new JSONArray(vault.get("agentHistory","[]")),out=new JSONArray().put(task);for(int i=0;i<old.length()&&out.length()<10;i++){JSONObject item=old.getJSONObject(i);if(!item.optString("id").equals(task.optString("id")))out.put(item);}vault.put("agentHistory",out.toString());listener.changed(snapshot());}
 synchronized void cancel(){OperatorService.requestStop();if(!active())return;try{task.put("status","cancelled").put("answer","Cancelled. Already completed actions remain recorded; no new actions will run.").put("finishedAt",System.currentTimeMillis());task.remove("pending");persist();}catch(Exception ignored){}api.cancel();research.cancel();if(future!=null)future.cancel(true);}
 private synchronized void expire(String id){if(!id.equals(task.optString("id"))||!active())return;finish(id,"limited","Task reached its 10-minute limit. Pending actions were not executed; completed steps remain recorded.");api.cancel();research.cancel();if(future!=null)future.cancel(true);}
 synchronized void close(){cancel();closed=true;timer.shutdownNow();api.close();research.close();worker.shutdownNow();}
 private static String safeError(Exception e){String text=e.getMessage();return text==null?"Task could not continue. Check connection and model settings.":text.length()>500?text.substring(0,500):text;}
}
