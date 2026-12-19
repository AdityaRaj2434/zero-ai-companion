package dev.zero.companion;
import okhttp3.*;import org.json.*;import java.io.*;import java.util.concurrent.TimeUnit;
final class GeminiHttp {
 private final OkHttpClient client=new OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(55,TimeUnit.SECONDS).callTimeout(65,TimeUnit.SECONDS).followRedirects(false).build();private volatile Call call;
 JSONObject generate(String key,String model,JSONObject body)throws Exception{
  if(key.isEmpty())throw new IOException("Add your Gemini API key first.");
  Request r=new Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/"+AgentProtocol.model(model)+":generateContent").header("x-goog-api-key",key).post(RequestBody.create(body.toString(),MediaType.get("application/json; charset=utf-8"))).build();call=client.newCall(r);
  try(Response response=call.execute()){
   if(response.code()==429)throw new IOException("API quota reached. No paid fallback was selected.");
   if(!response.isSuccessful())throw new IOException("Gemini request failed ("+response.code()+"). Check model access, key and project quota.");
   InputStream in=response.body().byteStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1048576)throw new IOException("Response too large.");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8"));
  }finally{call=null;}
 }
 static String text(JSONObject response)throws Exception{JSONArray c=response.optJSONArray("candidates");if(c==null||c.length()==0)throw new IOException("No model response returned.");JSONArray p=c.getJSONObject(0).getJSONObject("content").getJSONArray("parts");StringBuilder s=new StringBuilder();for(int i=0;i<p.length();i++)if(!p.getJSONObject(i).optBoolean("thought"))s.append(p.getJSONObject(i).optString("text"));if(s.length()==0)throw new IOException("Model returned no text.");return s.toString();}
 void cancel(){Call c=call;if(c!=null)c.cancel();}
 void close(){cancel();client.dispatcher().executorService().shutdown();client.connectionPool().evictAll();}
}
