package dev.zero.companion;
import org.json.*;
public class AgentProtocolTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static JSONObject action(String tool,JSONObject args)throws Exception{return new JSONObject().put("kind","tool").put("summary","Next step").put("tool",tool).put("args",args);}
 static void rejects(JSONObject v)throws Exception{try{AgentProtocol.validate(v);throw new AssertionError("Accepted invalid action");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args)throws Exception{
  check(AgentProtocol.WRITE.contains("compose_email"),"Email must require approval");check(!AgentProtocol.READ.contains("compose_email"),"No read bypass");
  rejects(action("shell",new JSONObject().put("text","arbitrary code")));rejects(action("send_email",new JSONObject()));
  rejects(action("compose_email",new JSONObject().put("to","Raj").put("subject","Hi").put("text","Hello")));
  rejects(action("set_reminder",new JSONObject().put("minutes",1.5).put("text","Task")));
  rejects(action("open_url",new JSONObject().put("url","javascript:alert(1)")));rejects(action("open_url",new JSONObject().put("url","https://127.0.0.1/private")));
  rejects(action("open_url",new JSONObject().put("url","https://user:pass@example.com/")));rejects(action("open_url",new JSONObject().put("url","http://example.com")));
  JSONObject approved=AgentProtocol.validate(action("create_note",new JSONObject().put("text","A note").put("execute",true)));check(!approved.getJSONObject("args").has("execute"),"Unknown authority fields stripped");
  check(SafeCalculator.evaluate("(1200 + 300) * 2 / 5")==600,"Arithmetic");check(SafeCalculator.evaluate("-2 + 3 * 4")==10,"Precedence");
  for(String bad:new String[]{"1/0","System.exit(0)","1+","2**4"})try{SafeCalculator.evaluate(bad);throw new AssertionError("Invalid expression accepted");}catch(IllegalArgumentException expected){}
  JSONObject metadata=new JSONObject().put("groundingChunks",new JSONArray().put(new JSONObject().put("web",new JSONObject().put("uri","https://example.com/news").put("title","News"))));
  JSONObject evidence=ResearchEvidence.make("Latest news","Current sourced response",metadata);check(evidence.getBoolean("verified"),"Sources retained");check(evidence.getJSONArray("sources").length()==1,"Source count");check(!ResearchEvidence.forModel(evidence).has("suggestionsHtml"),"Provider HTML not sent to planner");
  JSONObject missing=ResearchEvidence.make("Latest news","Plausible but unsourced answer",new JSONObject());check(!missing.getBoolean("verified"),"No verified status without sources");check(!missing.getString("answer").contains("Plausible"),"Unverified answer must not masquerade as live information");
  JSONObject request=AgentProtocol.request("Compare tools",new JSONArray(),new JSONObject());check(request.has("generationConfig"),"Structured planner response");
  System.out.println("PASS: agent allowlist, approvals classification, URL/recipient validation, argument bounds, calculator and sourced/unverified evidence handling.");
 }
}
