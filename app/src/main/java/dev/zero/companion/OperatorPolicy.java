package dev.zero.companion;
import org.json.*;
import java.util.*;
import java.util.regex.*;

/** Autonomy tiers and hard stops for the operator layer. Pure logic: unit-tested on the JVM.
 *  MINOR = Zero may act alone. CONFIRM = exact preview + Aditya's approval first.
 *  STOP = never in this version (money, delete, passwords/OTP, banking/payment screens). */
final class OperatorPolicy {
    enum Tier { MINOR, CONFIRM, STOP }
    static final Set<String> MINOR_TOOLS=new HashSet<>(Arrays.asList(
        "operator_snapshot","operator_home","operator_back","operator_open_app",
        "operator_tap_text","operator_type_text","operator_scroll"));
    static final Set<String> CONFIRM_TOOLS=new HashSet<>(Arrays.asList("operator_send"));
    // Packages Zero must never operate: banking, payments, authenticators, password managers.
    private static final String[] BLOCKED_PACKAGE_PARTS={
        "bank","paytm","phonepe","bhim","upi","wallet","authenticator","password","1password",
        "lastpass","bitwarden","keepass","gpay","paisa","cred.club","razorpay","paypal","coinbase","binance"};
    private static final Pattern SENSITIVE_TAP=Pattern.compile(
        "(?i)^(pay|pay now|buy|buy now|place order|confirm payment|send money|transfer|delete|delete account|remove account|confirm|proceed to pay|enter otp|enter password|enter pin|upi pin|cvv|checkout)$");
    private static final Pattern BLOCKED_SCREEN=Pattern.compile(
        "(?i)(enter (your )?(password|otp|pin|upi pin|cvv|card number)|one[- ]time password|authentication code|verify your identity to pay)");
    static boolean blockedPackage(String pkg){
        if(pkg==null)return false;String p=pkg.toLowerCase(Locale.ROOT);
        for(String part:BLOCKED_PACKAGE_PARTS)if(p.contains(part))return true;
        return false;
    }
    static boolean blockedScreenText(String text){
        return text!=null&&BLOCKED_SCREEN.matcher(text).find();
    }
    static Tier classify(String tool,JSONObject args){
        if(args==null)args=new JSONObject();
        if(tool==null)return Tier.STOP;
        if(tool.equals("operator_open_app")){
            String app=args.optString("app","").toLowerCase(Locale.ROOT);
            if(blockedPackage(app))return Tier.STOP;
            if(app.matches(".*(bank|paytm|phonepe|google pay|gpay|wallet|authenticator).*"))return Tier.STOP;
            return Tier.MINOR;
        }
        if(tool.equals("operator_tap_text")){
            String text=args.optString("text","").trim();
            if(SENSITIVE_TAP.matcher(text).matches())return Tier.STOP;
            if(blockedScreenText(text))return Tier.STOP;
            // Tapping "Send" is a commitment: it must go through operator_send confirmation.
            if(text.equalsIgnoreCase("send"))return Tier.CONFIRM;
            return Tier.MINOR;
        }
        if(tool.equals("operator_type_text")){
            // Drafting text is minor; the service still refuses password fields at runtime.
            return Tier.MINOR;
        }
        if(CONFIRM_TOOLS.contains(tool))return Tier.CONFIRM;
        if(MINOR_TOOLS.contains(tool))return Tier.MINOR;
        if(AgentProtocol.READ.contains(tool))return Tier.MINOR;
        if(AgentProtocol.WRITE.contains(tool))return Tier.CONFIRM;
        return Tier.STOP;
    }
    static String stopReason(String tool,JSONObject args){
        if(tool!=null&&tool.equals("operator_open_app"))return "Zero does not open banking, payment, wallet or authenticator apps.";
        if(tool!=null&&tool.equals("operator_tap_text"))return "Zero does not tap payment, delete, password or OTP controls. That step is yours.";
        return "That action is outside Zero's allowed tools.";
    }
    /** Local command parser for the Operator panel (works without Gemini). English + Hinglish. */
    static JSONObject parseCommand(String raw)throws JSONException{
        String text=raw==null?"":raw.trim();
        String low=text.toLowerCase(Locale.ROOT).replaceAll("[.!?]+$","");
        if(low.isEmpty())throw new IllegalArgumentException("Type a command first, like: open WhatsApp");
        if(low.matches("(go )?home|home (jao|screen)|ghar jao"))return action("operator_home",new JSONObject());
        if(low.matches("back|go back|wapas|peeche"))return action("operator_back",new JSONObject());
        if(low.matches("scroll( down| neeche)?|neeche scroll( karo)?"))return action("operator_scroll",new JSONObject().put("direction","down"));
        if(low.matches("scroll up|upar scroll( karo)?"))return action("operator_scroll",new JSONObject().put("direction","up"));
        if(low.matches("snapshot|what is on (the )?screen|screen (dikhao|batao)"))return action("operator_snapshot",new JSONObject());
        Matcher m;
        if((m=Pattern.compile("(?i)^open (.+?)( kholo| karo)?$").matcher(text)).matches())
            return action("operator_open_app",new JSONObject().put("app",cleanApp(m.group(1))));
        if((m=Pattern.compile("(?i)^(.+?) (kholo|open karo)$").matcher(text)).matches())
            return action("operator_open_app",new JSONObject().put("app",cleanApp(m.group(1))));
        if((m=Pattern.compile("(?i)^(tap|click|press) (.+)$").matcher(text)).matches())
            return action("operator_tap_text",new JSONObject().put("text",m.group(2).trim()));
        if((m=Pattern.compile("(?i)^type (.+)$",Pattern.DOTALL).matcher(text)).matches())
            return action("operator_type_text",new JSONObject().put("text",m.group(1).trim()));
        throw new IllegalArgumentException("I did not understand that command. Try: open WhatsApp · tap Ajay · type hello · scroll down · back · home");
    }
    private static String cleanApp(String app){return app.trim().replaceAll("(?i)\\s+(app|application)$","");}
    private static JSONObject action(String tool,JSONObject args)throws JSONException{
        return new JSONObject().put("tool",tool).put("args",args);
    }
    /** The WhatsApp draft sequence, as data, so simulations can verify it stops before send. */
    static JSONArray whatsappDraftPlan(String contact,String message)throws JSONException{
        return new JSONArray()
            .put(new JSONObject().put("step","open_app").put("app","WhatsApp").put("tier","minor"))
            .put(new JSONObject().put("step","tap_search").put("tier","minor"))
            .put(new JSONObject().put("step","type_contact").put("text",contact).put("tier","minor"))
            .put(new JSONObject().put("step","tap_contact").put("text",contact).put("tier","minor").put("ambiguous","stop_and_ask"))
            .put(new JSONObject().put("step","type_message").put("text",message).put("tier","minor"))
            .put(new JSONObject().put("step","stop_before_send").put("tier","confirm")
                .put("preview","Send to "+contact+": "+message));
    }
}
