package dev.zero.companion;
import org.json.*;
public class DecisionEngineTest {
 static int checks;
 static void check(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  JSONObject d=DecisionEngine.autonomy("operator_open_app",new JSONObject().put("app","WhatsApp"));
  check(d.getString("kind").equals("choice")&&d.getString("choice").equals("minor"),"Autonomy minor choice");
  check(DecisionEngine.mayActAlone(d),"Minor high-confidence may act alone");
  d=DecisionEngine.autonomy("operator_send",new JSONObject());
  check(d.getString("choice").equals("confirm")&&!DecisionEngine.mayActAlone(d),"Send cannot act alone");
  d=DecisionEngine.autonomy("operator_open_app",new JSONObject().put("app","Paytm"));
  check(d.getString("choice").equals("stop"),"Payment app stops");
  check(DecisionEngine.shouldConfirm("operator_tap_text",new JSONObject().put("text","Send")).getBoolean("noul"),"Noul confirm send");
  check(!DecisionEngine.shouldConfirm("operator_home",new JSONObject()).getBoolean("noul"),"Noul home no confirm");
  check(DecisionEngine.intent("ajay ko whatsapp kar meeting plan karna hai").getString("choice").equals("message_contact"),"Scrambled Hinglish intent");
  check(DecisionEngine.intent("whatsapp kholo").getString("choice").equals("open_app"),"Open intent");
  check(DecisionEngine.intent("no, not like that, pehle naam check karo").getString("choice").equals("correction"),"Correction intent");
  check(DecisionEngine.intent("bahut tension hai yaar").getString("choice").equals("emotion_support"),"Emotion support intent");
  check(DecisionEngine.emotion("aaj bahut khush hu, mast din tha").getDouble("score")>0,"Positive emotion score");
  check(DecisionEngine.emotion("bahut dukhi aur pareshan hu").getDouble("score")<0,"Negative emotion score");
  check(DecisionEngine.emotion("theek hai").getDouble("confidence")<0.5,"No cues = low confidence");
  check(DecisionEngine.isSensitive("mera otp kya hai").getBoolean("noul"),"Sensitive noul");
  DecisionEngine.DecisionProvider provider=new DecisionEngine.LocalProvider();
  check(provider.decide("What is the intent?",new JSONObject().put("text","mummy ko call karo")).getString("choice").equals("call_contact"),"Provider seam intent");
  System.out.println("PASS: "+checks+" typed-decision checks (choice/score/noul, autonomy gate, Hinglish intent, emotion).");
 }
}
