package dev.zero.companion;
import android.content.Context;import org.json.*;
final class ResearchStore {
 private static long epoch;
 static long epoch(){synchronized(Vault.class){return epoch;}}
 static boolean current(long expected){synchronized(Vault.class){return expected==epoch;}}
 static void invalidate(){synchronized(Vault.class){epoch++;}}
 static void clear(Context c)throws Exception{synchronized(Vault.class){epoch++;new Vault(c).put("research","[]");}}
 static JSONArray list(Context c)throws Exception{return new JSONArray(new Vault(c).get("research","[]"));}
 static boolean saveIfCurrent(Context c,JSONObject result,long expected)throws Exception{synchronized(Vault.class){if(expected!=epoch)return false;JSONArray all=list(c),next=new JSONArray().put(result);for(int i=0;i<Math.min(9,all.length());i++)next.put(all.getJSONObject(i));new Vault(c).put("research",next.toString());return true;}}
 static JSONObject get(Context c,String id)throws Exception{JSONArray all=list(c);for(int i=0;i<all.length();i++)if(all.getJSONObject(i).optString("id").equals(id))return all.getJSONObject(i);throw new IllegalArgumentException("This evidence is no longer stored.");}
}
