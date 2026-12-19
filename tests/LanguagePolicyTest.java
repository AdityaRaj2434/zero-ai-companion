package dev.zero.companion;
import org.json.*;
public class LanguagePolicyTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception {
  JSONObject hi=new JSONObject().put("preferred_response_language","hi").put("liveLanguage","en").put("language","en-IN");
  check(LanguagePolicy.selected(hi).equals("hi"));check(LanguagePolicy.locale(LanguagePolicy.selected(hi)).equals("hi-IN"));
  check(LanguagePolicy.selected(new JSONObject().put("language","hi-IN")).equals("hi"));check(LanguagePolicy.selected(new JSONObject()).equals("en"));
  check(LanguagePolicy.instruction("hi").contains("Hindi in Devanagari"));check(LanguagePolicy.clarification("hi").contains("माफ़"));
  check(LanguagePolicy.lowConfidence(.2f));check(!LanguagePolicy.lowConfidence(null));check(!LanguagePolicy.lowConfidence(-1f));check(!LanguagePolicy.lowConfidence(.8f));
  String live=LiveProtocol.setup(hi,new JSONArray()).getJSONObject("setup").getJSONObject("systemInstruction").toString();check(live.contains("Hindi in Devanagari"));check(!live.contains("Follow the user's language"));
  String task=AgentProtocol.request("Please use Telugu input",new JSONArray(),hi).getJSONObject("systemInstruction").toString();check(task.contains("Hindi in Devanagari"));
  check(LanguagePolicy.personality(new JSONObject().put("personality",new JSONObject().put("warmth",10).put("humor",-1))).contains("\"warmth\":1"));
  System.out.println("PASS: persisted language priority, independent input, TTS locale, clarification, confidence and Live/task prompts.");
 }
}
