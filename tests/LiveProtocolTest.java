package dev.zero.companion;
import org.json.*;
public final class LiveProtocolTest {
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void rejects(JSONObject a) throws Exception {try{LiveProtocol.validateAction(a);throw new AssertionError("Accepted invalid action");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args)throws Exception {
        JSONObject setup=LiveProtocol.setup(new JSONObject(),new JSONArray().put("Prefer Hindi")).getJSONObject("setup");
        check(setup.getString("model").equals("models/gemini-3.8-live"),"Live model");
        check(setup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0).equals("AUDIO"),"Audio response");
        check(setup.has("inputAudioTranscription")&&setup.has("outputAudioTranscription"),"Transcriptions");
        check(setup.getJSONObject("systemInstruction").toString().contains("Prefer Hindi"),"Approved memory");
        check(setup.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations").length()==3,"Three allowlisted tools");
        check(LiveProtocol.setup(new JSONObject().put("liveVoice","unknown").put("liveLanguage","hi"),new JSONArray()).toString().contains("Aoede"),"Voice fallback");
        JSONObject timer=new JSONObject().put("type","timer").put("text","Check tea").put("minutes",1);
        check(LiveProtocol.validateAction(timer).getInt("minutes")==1,"Minimum timer");
        rejects(new JSONObject(timer.toString()).put("minutes",0));rejects(new JSONObject(timer.toString()).put("minutes",10081));rejects(new JSONObject(timer.toString()).put("minutes",1.5));
        rejects(new JSONObject().put("type","shell").put("text","arbitrary"));
        rejects(new JSONObject().put("type","memory").put("text",new String(new char[501]).replace('\0','a')));
        rejects(new JSONObject().put("type","note").put("text"," "));
        try{LiveProtocol.setup(new JSONObject().put("liveModel","../secret"),new JSONArray());throw new AssertionError("Accepted model path");}catch(IllegalArgumentException expected){}
        System.out.println("PASS: Live setup, audio modality, approved context, voice fallback, action allowlist, size and timer bounds.");
    }
}
