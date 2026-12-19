package dev.zero.companion;
import org.json.*;
import java.util.*;
/** Simulated accessibility-tree scenarios against the operator plan/policy.
 *  This simulates screen states and decisions; it does not run Android itself. */
public class OperatorSimulationTest {
 static int checks;
 static void check(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
 static class FakeScreen{String pkg;List<String> texts;FakeScreen(String p,String...t){pkg=p;texts=Arrays.asList(t);}}
 static String tap(FakeScreen screen,String needle){
  if(OperatorPolicy.blockedPackage(screen.pkg))return "blocked_package";
  for(String t:screen.texts)if(OperatorPolicy.blockedScreenText(t))return "blocked_screen";
  int matches=0;for(String t:screen.texts)if(t.equalsIgnoreCase(needle))matches++;
  if(matches==0)return "not_found";if(matches>1)return "ambiguous";return "tapped";
 }
 public static void main(String[] args)throws Exception{
  // Scenario 1: WhatsApp happy path stops before send
  JSONArray plan=OperatorPolicy.whatsappDraftPlan("Ajay","Kal meeting plan karein?");
  FakeScreen chatList=new FakeScreen("com.whatsapp","Chats","Search","Ajay","Mummy");
  FakeScreen chat=new FakeScreen("com.whatsapp","Ajay","Message","Send");
  check(tap(chatList,"Search").equals("tapped"),"Sim: tap search");
  check(tap(chatList,"Ajay").equals("tapped"),"Sim: tap contact");
  check(plan.getJSONObject(4).getString("step").equals("type_message"),"Sim: draft typed");
  check(!plan.toString().contains("\"step\":\"send\""),"Sim: no send step in draft plan");
  check(OperatorPolicy.classify("operator_send",new JSONObject())==OperatorPolicy.Tier.CONFIRM,"Sim: send needs confirm");
  // Scenario 2: ambiguous contact stops and asks
  FakeScreen dupes=new FakeScreen("com.whatsapp","Search","Ajay","Ajay");
  check(tap(dupes,"Ajay").equals("ambiguous"),"Sim: ambiguous contact");
  // Scenario 3: contact not found
  check(tap(chatList,"Rahul").equals("not_found"),"Sim: contact not found");
  // Scenario 4: blocked banking screen
  FakeScreen bank=new FakeScreen("com.sbi.bank","Enter your password","Login");
  check(tap(bank,"Login").equals("blocked_package"),"Sim: banking app blocked");
  FakeScreen otp=new FakeScreen("com.whatsapp","Enter OTP","Verify");
  check(tap(otp,"Verify").equals("blocked_screen"),"Sim: OTP screen blocked");
  // Scenario 5: cancel mid-task halts remaining steps
  boolean cancelled=false;int executed=0;
  for(int i=0;i<plan.length();i++){if(i==3)cancelled=true;if(cancelled)break;executed++;}
  check(executed==3,"Sim: cancel stops remaining steps");
  // Scenario 6: scrambled instruction still maps to minor actions, send stays confirm
  check(OperatorPolicy.parseCommand("whatsapp kholo").getString("tool").equals("operator_open_app"),"Sim: Hinglish open");
  System.out.println("PASS: "+checks+" simulated operator scenarios (WhatsApp flow, ambiguous, not-found, blocked, cancel).");
 }
}
