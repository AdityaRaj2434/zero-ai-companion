package dev.zero.companion;
import android.app.Activity;import org.json.*;import java.lang.reflect.*;import java.util.concurrent.*;import java.util.function.BooleanSupplier;

/** Runs the actual AgentEngine and ResearchStore with fake transport/storage/Android handoffs. */
public class AgentEngineTest {
 static final Activity context=new Activity();static int checks;
 static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 static void await(BooleanSupplier condition)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);while(!condition.getAsBoolean()){if(System.nanoTime()>end)throw new AssertionError("Timed out waiting for engine state");Thread.sleep(5);}}
 static JSONObject state(AgentEngine e){return e.snapshot();}
 static void status(AgentEngine e,String value)throws Exception{await(()->state(e).optString("status").equals(value));}
 static String tool(String name,JSONObject args)throws Exception{return new JSONObject().put("kind","tool").put("summary","Review this step").put("tool",name).put("args",args).toString();}
 static String finish(){return "{\"kind\":\"finish\",\"summary\":\"Finished planning\",\"answer\":\"Review the recorded results.\"}";}
 static void reply(String json){GeminiHttp.add(json,false);}
 static AgentEngine engine()throws Exception{new Vault(context).clear();new Vault(context).put("apiKey","test-key");GeminiHttp.replies.clear();return new AgentEngine(context,s->{});}
 static int notes()throws Exception{return new JSONObject(new Vault(context).get("state","{}")).optJSONArray("notes")==null?0:new JSONObject(new Vault(context).get("state","{}")).getJSONArray("notes").length();}
 static void approve(AgentEngine e,boolean accept)throws Exception{JSONObject s=state(e);e.approve(s.getString("id"),s.getJSONObject("pending").getString("approvalId"),accept,context);}
 static void close(AgentEngine e)throws Exception{e.close();Field f=AgentEngine.class.getDeclaredField("worker");f.setAccessible(true);check(((ExecutorService)f.get(e)).awaitTermination(4,TimeUnit.SECONDS),"Worker terminates");}
 static void rejectApproval(AgentEngine e,String task,String approval)throws Exception{try{e.approve(task,approval,true,context);throw new AssertionError("Approval should be rejected");}catch(IllegalStateException expected){checks++;}}
 public static void main(String[] args)throws Exception{
  AgentEngine e=engine();
  try{
   reply(tool("create_note",new JSONObject().put("text","Exactly one note")));reply(finish());e.start("Save a note",new JSONObject());status(e,"waiting");
   check(notes()==0,"No write before approval");JSONObject s=state(e);String task=s.getString("id"),approval=s.getJSONObject("pending").getString("approvalId");
   rejectApproval(e,task,"stale");check(notes()==0,"Stale approval does not write");approve(e,true);status(e,"completed");check(notes()==1,"Approved write happens once");rejectApproval(e,task,approval);check(notes()==1,"Duplicate approval does not write");
  }finally{close(e);}
  e=engine();try{reply(tool("create_note",new JSONObject().put("text","Declined note")));reply(finish());e.start("Save a note",new JSONObject());status(e,"waiting");approve(e,false);status(e,"partial");check(notes()==0,"Denied write stays absent");}finally{close(e);}
  e=engine();try{reply(tool("create_note",new JSONObject().put("text","Expired note")));e.start("Save a note",new JSONObject());status(e,"waiting");Field f=AgentEngine.class.getDeclaredField("task");f.setAccessible(true);((JSONObject)f.get(e)).put("deadline",0);approve(e,true);status(e,"limited");check(notes()==0,"Expired approval cannot write");}finally{close(e);}
  e=engine();try{
   GeminiHttp.Reply late=GeminiHttp.add(tool("create_note",new JSONObject().put("text","Old result")),true);
   e.start("Old task",new JSONObject());check(late.entered.await(3,TimeUnit.SECONDS),"Planner entered");e.cancel();status(e,"cancelled");
   reply(tool("create_note",new JSONObject().put("text","New result")));e.start("New task",new JSONObject());late.release.countDown();status(e,"waiting");
   check(state(e).getJSONObject("pending").getJSONObject("args").getString("text").equals("New result"),"Late cancelled result cannot replace new pending action");check(notes()==0,"Cancelled response cannot write");
  }finally{close(e);}
  new Vault(context).clear();new Vault(context).put("agentCurrent","{\"id\":\"crashed-task\",\"status\":\"applying\",\"pending\":{\"tool\":\"create_note\"}}");
  e=new AgentEngine(context,s->{});try{check(state(e).getString("status").equals("interrupted"),"Process interruption is surfaced");check(!state(e).has("pending"),"Interrupted action is not replayed");check(notes()==0,"Restart performs no write");}finally{close(e);}
  e=engine();try{reply(tool("compose_email",new JSONObject().put("to","raj@example.com").put("subject","Review").put("text","Draft only")));reply(finish());e.start("Prepare email draft",new JSONObject());status(e,"waiting");int before=context.openCount;approve(e,true);status(e,"needs_user");check(context.openCount==before+1,"Approved draft opens one editor");check(state(e).getJSONArray("history").getJSONObject(0).getJSONObject("result").getString("status").equals("handed_off"),"Draft is not reported sent");}finally{close(e);}
  e=engine();try{for(int i=0;i<13;i++)reply(tool("calculate",new JSONObject().put("expression","1+1")));e.start("Long task",new JSONObject());status(e,"limited");check(state(e).getJSONArray("history").length()==12,"At most twelve tools execute");}finally{close(e);}
  e=engine();try{ResearchClient.calls=0;ResearchClient.response=ResearchEvidence.make("Current fact","Unverified fact",new JSONObject());for(int i=0;i<4;i++)reply(tool("web_search",new JSONObject().put("query","Current fact")));reply(finish());e.start("Research a current fact",new JSONObject());status(e,"partial");check(ResearchClient.calls==3,"At most three lookups execute");check(!state(e).getJSONArray("history").getJSONObject(0).getJSONObject("result").getBoolean("verified"),"Missing sources stay unverified");}finally{close(e);}
  long old=ResearchStore.epoch();JSONObject evidence=new JSONObject().put("id","old");ResearchStore.clear(context);check(!ResearchStore.saveIfCurrent(context,evidence,old),"Late result rejected after history clear");check(ResearchStore.list(context).length()==0,"Cleared evidence remains empty");
  long current=ResearchStore.epoch();check(ResearchStore.saveIfCurrent(context,new JSONObject().put("id","new"),current),"A new lookup can save after clear");ResearchStore.invalidate();new Vault(context).clear();check(!ResearchStore.saveIfCurrent(context,evidence,current),"Late result rejected after reset/key change");check(ResearchStore.list(context).length()==0,"Reset data remains empty");
  System.out.println("PASS: "+checks+" engine/store checks, including approval, cancellation, interruption, bounds, handoff and stale results.");
 }
}
