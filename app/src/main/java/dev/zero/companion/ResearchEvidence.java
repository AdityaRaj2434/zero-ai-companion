package dev.zero.companion;
import org.json.*;import java.util.*;
final class ResearchEvidence {
 static JSONObject make(String query,String answer,JSONObject metadata)throws Exception {
  JSONArray sources=new JSONArray(),segments=new JSONArray();JSONArray chunks=metadata.optJSONArray("groundingChunks");
  if(chunks!=null)for(int i=0;i<Math.min(20,chunks.length());i++){JSONObject web=chunks.getJSONObject(i).optJSONObject("web");if(web==null)continue;try{sources.put(new JSONObject().put("index",i).put("title",web.optString("title","Web source")).put("url",AgentProtocol.publicUrl(web.optString("uri"))));}catch(IllegalArgumentException ignored){}}
  JSONArray supports=metadata.optJSONArray("groundingSupports");if(supports!=null)for(int i=0;i<Math.min(40,supports.length());i++){JSONObject item=supports.getJSONObject(i);JSONObject segment=item.optJSONObject("segment");if(segment!=null&&segment.optString("text").length()>0)segments.put(new JSONObject().put("text",segment.optString("text")).put("indices",item.optJSONArray("groundingChunkIndices")));}
  boolean verified=sources.length()>0&&answer.trim().length()>0;
  String widget=metadata.optJSONObject("searchEntryPoint")==null?"":metadata.getJSONObject("searchEntryPoint").optString("renderedContent");if(widget.length()>100000)widget="";
  return new JSONObject().put("id",UUID.randomUUID().toString()).put("query",query).put("verified",verified).put("answer",verified?answer:"The search did not return verifiable source links. I cannot confirm a current answer. Try a narrower query.")
    .put("sources",sources).put("segments",segments).put("suggestionsHtml",widget).put("retrievedAt",System.currentTimeMillis()).put("status",verified?"sourced":"unverified");
 }
 static JSONObject forModel(JSONObject evidence)throws JSONException {JSONObject copy=new JSONObject(evidence.toString());copy.remove("suggestionsHtml");return copy;}
}
