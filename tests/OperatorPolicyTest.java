package dev.zero.companion;
import org.json.*;
public class OperatorPolicyTest {
 static int checks;
 static void check(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  // Autonomy tiers
  check(OperatorPolicy.classify("operator_open_app",new JSONObject().put("app","WhatsApp"))==OperatorPolicy.Tier.MINOR,"Open WhatsApp is minor");
  check(OperatorPolicy.classify("operator_type_text",new JSONObject().put("text","hello"))==OperatorPolicy.Tier.MINOR,"Draft typing is minor");
  check(OperatorPolicy.classify("operator_tap_text",new JSONObject().put("text","Ajay"))==OperatorPolicy.Tier.MINOR,"Tap contact is minor");
  check(OperatorPolicy.classify("operator_tap_text",new JSONObject().put("text","Send"))==OperatorPolicy.Tier.CONFIRM,"Tap Send needs confirm");
  check(OperatorPolicy.classify("operator_send",new JSONObject())==OperatorPolicy.Tier.CONFIRM,"Send tool needs confirm");
  check(OperatorPolicy.classify("create_note",new JSONObject())==OperatorPolicy.Tier.CONFIRM,"Existing writes still confirm");
  check(OperatorPolicy.classify("web_search",new JSONObject())==OperatorPolicy.Tier.MINOR,"Reads are minor");
  // Hard stops
  for(String app:new String[]{"Paytm","PhonePe","Google Pay","SBI Bank","Authenticator","com.example.bankapp"})
   check(OperatorPolicy.classify("operator_open_app",new JSONObject().put("app",app))==OperatorPolicy.Tier.STOP,"Blocked app: "+app);
  for(String label:new String[]{"Pay now","Delete","Confirm payment","Buy","Transfer","Enter OTP"})
   check(OperatorPolicy.classify("operator_tap_text",new JSONObject().put("text",label))==OperatorPolicy.Tier.STOP,"Blocked tap: "+label);
  check(OperatorPolicy.classify("shell",new JSONObject())==OperatorPolicy.Tier.STOP,"Unknown tool stops");
  check(OperatorPolicy.blockedPackage("com.phonepe.app"),"Blocked package");
  check(!OperatorPolicy.blockedPackage("com.whatsapp"),"WhatsApp allowed");
  check(OperatorPolicy.blockedScreenText("Enter your password"),"Password screen blocked");
  check(OperatorPolicy.blockedScreenText("Enter OTP sent to your phone"),"OTP screen blocked");
  check(!OperatorPolicy.blockedScreenText("Ajay: payment kal kar dunga"),"Chat mentioning payment is not blocked");
  // Local command parsing (English + Hinglish)
  check(OperatorPolicy.parseCommand("open WhatsApp").getString("tool").equals("operator_open_app"),"Parse open");
  check(OperatorPolicy.parseCommand("WhatsApp kholo").getJSONObject("args").getString("app").equals("WhatsApp"),"Parse Hinglish open");
  check(OperatorPolicy.parseCommand("go home").getString("tool").equals("operator_home"),"Parse home");
  check(OperatorPolicy.parseCommand("back").getString("tool").equals("operator_back"),"Parse back");
  check(OperatorPolicy.parseCommand("scroll down").getJSONObject("args").getString("direction").equals("down"),"Parse scroll");
  check(OperatorPolicy.parseCommand("tap Ajay").getJSONObject("args").getString("text").equals("Ajay"),"Parse tap");
  check(OperatorPolicy.parseCommand("type kal milte hain").getJSONObject("args").getString("text").equals("kal milte hain"),"Parse type");
  try{OperatorPolicy.parseCommand("do something magic");throw new AssertionError("Gibberish parsed");}catch(IllegalArgumentException expected){checks++;}
  // WhatsApp plan stops before send
  JSONArray plan=OperatorPolicy.whatsappDraftPlan("Ajay","Kal meeting plan karein?");
  check(plan.length()==6,"Plan has 6 steps");
  check(plan.getJSONObject(5).getString("step").equals("stop_before_send"),"Plan stops before send");
  check(plan.getJSONObject(5).getString("tier").equals("confirm"),"Send step is confirm tier");
  System.out.println("PASS: "+checks+" operator policy checks (autonomy tiers, blocklist, command parsing, WhatsApp stop-before-send).");
 }
}
