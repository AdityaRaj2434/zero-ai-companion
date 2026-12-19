package dev.zero.companion;
import org.json.*;
import java.util.*;

/** Jev-style typed decision layer, implemented locally (no external API, no cost).
 *  Jev (TypeSafe System One) answers typed questions: Choice / Score / Noul with calibrated
 *  confidence. Zero mirrors that interface here with rules + lexicon cues, so a hosted
 *  Jev provider can plug into DecisionProvider later if Aditya ever gets a key.
 *  Confidence thresholds gate autonomy: low confidence -> ask, never guess on commitments. */
final class DecisionEngine {
    interface DecisionProvider {
        /** Typed decision: kind = choice|score|noul. Implementations must return confidence 0..1. */
        JSONObject decide(String question,JSONObject context)throws Exception;
    }
    static final double ACT_ALONE_CONFIDENCE=0.75;
    static final double ASK_CONFIDENCE=0.45;

    static JSONObject choice(String value,double confidence,String reason)throws JSONException{
        return new JSONObject().put("kind","choice").put("choice",value)
            .put("confidence",round(confidence)).put("reason",reason);
    }
    static JSONObject score(double value,double confidence,String reason)throws JSONException{
        return new JSONObject().put("kind","score").put("score",round(Math.max(-1,Math.min(1,value))))
            .put("confidence",round(confidence)).put("reason",reason);
    }
    static JSONObject noul(boolean value,double probability,String reason)throws JSONException{
        return new JSONObject().put("kind","noul").put("noul",value)
            .put("probability",round(Math.max(0,Math.min(1,probability)))).put("reason",reason);
    }
    private static double round(double v){return Math.round(v*100.0)/100.0;}

    /** Autonomy gate: Choice(minor|confirm|stop). Policy is deterministic, confidence is high. */
    static JSONObject autonomy(String tool,JSONObject args)throws JSONException{
        OperatorPolicy.Tier tier=OperatorPolicy.classify(tool,args);
        String value=tier==OperatorPolicy.Tier.MINOR?"minor":tier==OperatorPolicy.Tier.CONFIRM?"confirm":"stop";
        return choice(value,0.98,"OperatorPolicy tier for "+tool);
    }
    static JSONObject shouldConfirm(String tool,JSONObject args)throws JSONException{
        OperatorPolicy.Tier tier=OperatorPolicy.classify(tool,args);
        return noul(tier!=OperatorPolicy.Tier.MINOR,tier==OperatorPolicy.Tier.MINOR?0.05:0.97,
            tier==OperatorPolicy.Tier.STOP?"Hard stop: "+OperatorPolicy.stopReason(tool,args):"Tier="+tier);
    }
    /** Intent routing for scrambled Hinglish/English commands. */
    static JSONObject intent(String raw)throws JSONException{
        String text=raw==null?"":raw.toLowerCase(Locale.ROOT).trim();
        if(text.isEmpty())return choice("unknown",0.1,"Empty input");
        if(matches(text,"no,? not like that|nahi,? aise nahi|galat|correction|seekho|yaad rakho aise|purana wala|naya wala|galti meri"))
            return choice("correction",0.9,"Correction phrasing");
        if(matches(text,"whatsapp|message|msg|text kar|bhej|send")&&matches(text,"ko|him|her|use|ajay|friend|bhai|didi|mummy|papa|client"))
            return choice("message_contact",0.82,"Messaging verb + person");
        if(matches(text,"call|phone kar|phone mila|ring|baat kara"))
            return choice("call_contact",0.8,"Call verb");
        if(matches(text,"remind|yaad dila|alarm|laga dena|laga do"))
            return choice("reminder",0.85,"Reminder verb");
        if(matches(text,"note|likh lo|save kar|yaad rakhna"))
            return choice("note",0.8,"Note verb");
        if(matches(text,"meeting|milna|plan kar|schedule"))
            return choice("meeting_plan",0.72,"Meeting words");
        if(matches(text,"open|kholo|khol|chalu kar|start kar"))
            return choice("open_app",0.85,"Open verb");
        if(matches(text,"search|dhund|google|pata kar|latest|news|score kya|net pe dekh|dekh le"))
            return choice("search",0.75,"Search words");
        if(matches(text,"sad|dukhi|tension|stress|pareshan|thak gaya|akela|rona|bhaari|kaanp|khushi|garam hai|kamaal|shukriya|yaad aa|neend ud|garv|sharminda|confuse|chain ki|jhooth|bhaag jau|achha nahi lag"))
            return choice("emotion_support",0.78,"Emotion words");
        if(matches(text,"\\b(hello|hi|namaste|hey|pranam|suprabhat)\\b|kaise ho|kaise hain"))
            return choice("greeting",0.85,"Greeting");
        return choice("chat",0.4,"No strong intent signal; treat as conversation");
    }
    /** Emotion Score: -1 (distressed) .. +1 (joyful), with cue-based confidence. */
    static JSONObject emotion(String raw)throws JSONException{
        String text=raw==null?"":raw.toLowerCase(Locale.ROOT);
        String[] positive={"khush","khushi","happy","great","badhiya","mast","awesome","love","thank","shukriya","😊","😂","❤","proud","garv","excited","kamaal","chain ki","suprabhat","pranam","milna tay","haal puch","score kya","yaad aa rahi"};
        String[] negative={"sad","dukhi","tension","stress","pareshan","gussa","garam hai","angry","thak","akela","rona","hurt","dard","😢","😭","frustrat","bhaari","kaanp","neend ud","sharminda","confuse","jhooth","purana wala","galti meri","achha nahi"};
        int pos=0,neg=0;
        for(String w:positive)if(text.contains(w))pos++;
        for(String w:negative)if(text.contains(w))neg++;
        if(pos==0&&neg==0)return score(0,0.3,"No emotion cues found");
        double value=(double)(pos-neg)/(pos+neg);
        double confidence=Math.min(0.9,0.45+0.15*(pos+neg));
        return score(value,confidence,pos+" positive, "+neg+" negative cues");
    }
    static JSONObject isSensitive(String raw)throws JSONException{
        String text=raw==null?"":raw.toLowerCase(Locale.ROOT);
        boolean hit=matches(text,"password|otp|cvv|upi pin|bank|payment|paytm|phonepe|aadhaar|card number");
        return noul(hit,hit?0.95:0.08,hit?"Sensitive keyword present":"No sensitive keyword");
    }
    /** Gate: may Zero act alone on this decision? */
    static boolean mayActAlone(JSONObject decision){
        return decision.optDouble("confidence",0)>=ACT_ALONE_CONFIDENCE
            &&!"stop".equals(decision.optString("choice"))
            &&!"confirm".equals(decision.optString("choice"));
    }
    private static boolean matches(String text,String regex){
        return java.util.regex.Pattern.compile(regex).matcher(text).find();
    }
    /** Local provider: the seam where a hosted Jev provider would plug in later. */
    static final class LocalProvider implements DecisionProvider{
        public JSONObject decide(String question,JSONObject context)throws Exception{
            String q=question==null?"":question.toLowerCase(Locale.ROOT);
            String text=context==null?"":context.optString("text","");
            if(q.contains("intent"))return intent(text);
            if(q.contains("emotion"))return emotion(text);
            if(q.contains("sensitive"))return isSensitive(text);
            if(q.contains("confirm"))return shouldConfirm(context.optString("tool",""),context.optJSONObject("args"));
            if(q.contains("autonomy"))return autonomy(context.optString("tool",""),context.optJSONObject("args"));
            return choice("unknown",0.1,"No local rule for this question");
        }
    }
}
