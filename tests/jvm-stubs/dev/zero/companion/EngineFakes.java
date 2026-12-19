package dev.zero.companion;
import android.content.Context;import org.json.*;import java.util.*;import java.util.concurrent.*;
// Test substitutes only. Production builds compile app/src/main/java, never this directory.
final class Vault {
 private static final Map<String,String> values=new HashMap<>();Vault(Context c){}
 String get(String key,String fallback){synchronized(Vault.class){return values.getOrDefault(key,fallback);}}
 void put(String key,String value){synchronized(Vault.class){values.put(key,value);}}
 void clear(){synchronized(Vault.class){values.clear();}}
}
final class GeminiHttp {
 static final BlockingQueue<Reply> replies=new LinkedBlockingQueue<>();
 static final class Reply {
  final String json;final CountDownLatch entered=new CountDownLatch(1),release;
  Reply(String json,boolean block){this.json=json;release=new CountDownLatch(block?1:0);}
 }
 static Reply add(String json,boolean block){Reply r=new Reply(json,block);replies.add(r);return r;}
 JSONObject generate(String key,String model,JSONObject request)throws Exception{
  Reply r=replies.poll(3,TimeUnit.SECONDS);if(r==null)throw new IllegalStateException("Unexpected planner call in test");r.entered.countDown();
  // Deliberately simulate a late transport response even after cancellation.
  boolean done=false;while(!done)try{done=r.release.await(3,TimeUnit.SECONDS);if(!done)throw new IllegalStateException("Test response was never released");}catch(InterruptedException ignored){}
  return new JSONObject().put("text",r.json);
 }
 static String text(JSONObject response)throws Exception{return response.getString("text");}
 void cancel(){}void close(){}
}
final class ResearchClient {
 static int calls;static JSONObject response;
 JSONObject search(String key,String model,String query,String language)throws Exception{calls++;return new JSONObject(response.toString());}
 void cancel(){}void close(){}
}
final class ReminderReceiver {
 static final JSONArray items=new JSONArray();
 static JSONArray list(Context c){return items;}
 static JSONObject add(Context c,String text,int minutes)throws Exception{JSONObject r=new JSONObject().put("text",text).put("minutes",minutes);items.put(r);return r;}
}
final class OperatorService {
 static OperatorService instance;static int calls;static boolean stopped;
 static void requestStop(){stopped=true;}
 JSONObject execute(String tool,JSONObject args)throws Exception{
  calls++;
  if(OperatorPolicy.classify(tool,args)==OperatorPolicy.Tier.STOP)
   return new JSONObject().put("status","blocked").put("message",OperatorPolicy.stopReason(tool,args));
  return new JSONObject().put("status","done").put("message","Fake operator executed "+tool);
 }
}
