package dev.zero.companion;
import org.json.*;
/** One persisted response preference, independent of input detection. */
final class LanguagePolicy {
 static String selected(JSONObject settings){if(settings==null)return "en";String explicit=settings.optString("preferred_response_language");if(explicit.equals("en")||explicit.equals("hi"))return explicit;return settings.optString("liveLanguage").equals("hi")||settings.optString("language").equals("hi-IN")?"hi":"en";}
 static String locale(String selected){return "hi".equals(selected)?"hi-IN":"en-IN";}
 static String clarification(String language){return "hi".equals(language)?"माफ़ करना, मैं तुम्हारी बात ठीक से समझ नहीं पाई। एक बार फिर बोलोगे?":"Sorry, I couldn't understand that clearly. Could you say it again?";}
 static String instruction(String language){return "Always respond in "+("hi".equals(language)?"everyday Hindi in Devanagari, using feminine grammatical forms for yourself":"English")+". Input language is auto and is independent of response language. English, Hindi or Telugu input must not change your response language. Only the saved Settings preference changes it. Necessary proper names, quotations and code can keep their original language. If input is unclear, do not guess; ask for clarification in the selected language: "+clarification(language);}
 static String personality(JSONObject settings){String[] keys={"warmth","humor","curiosity","playfulness","patience","directness","empathy","formality"};double[] defaults={.8,.45,.55,.55,.9,.6,.8,.15};JSONObject values=settings.optJSONObject("personality"),clean=new JSONObject();try{for(int i=0;i<keys.length;i++){double n=values==null?defaults[i]:values.optDouble(keys[i],defaults[i]);clean.put(keys[i],Double.isNaN(n)||Double.isInfinite(n)?defaults[i]:Math.max(0,Math.min(1,n)));}}catch(JSONException ignored){}return "Conversational style (0=low, 1=high): "+clean+". These describe expression, not consciousness. Adapt warmth, humor and questions to these values and the situation. ";}
 static boolean lowConfidence(Float confidence){return confidence!=null&&!Float.isNaN(confidence)&&confidence>=0&&confidence<.55f;}
}
