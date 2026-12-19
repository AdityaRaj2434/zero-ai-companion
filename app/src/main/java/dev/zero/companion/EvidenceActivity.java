package dev.zero.companion;
import android.app.*;import android.os.*;import android.content.*;import android.graphics.Color;import android.net.Uri;import android.view.*;import android.webkit.*;import android.widget.*;import org.json.*;
/** Provider suggestion HTML is isolated in a bridge-free, script-disabled view. */
public class EvidenceActivity extends Activity {
 private WebView suggestions;
 @Override public void onCreate(Bundle b){super.onCreate(b);try{
  JSONObject e=ResearchStore.get(this,getIntent().getStringExtra("evidenceId"));ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,40,24,40);root.setBackgroundColor(0xFF10151F);scroll.addView(root);setContentView(scroll);
  Button back=new Button(this);back.setText("Back to Zero");back.setOnClickListener(v->finish());root.addView(back);
  add(root,e.optString("query"));add(root,"Retrieved: "+new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss z",java.util.Locale.getDefault()).format(new java.util.Date(e.getLong("retrievedAt"))));add(root,e.optString("answer"));
  JSONArray segments=e.optJSONArray("segments");if(segments!=null&&segments.length()>0){add(root,"Source-linked passages");for(int i=0;i<segments.length();i++){JSONObject part=segments.getJSONObject(i);add(root,part.optString("text")+"  Sources: "+part.optJSONArray("indices"));}}
  JSONArray sources=e.getJSONArray("sources");for(int i=0;i<sources.length();i++){JSONObject src=sources.getJSONObject(i);Button link=new Button(this);link.setAllCaps(false);link.setText("["+src.optInt("index")+"] "+src.optString("title"));link.setOnClickListener(v->open(src.optString("url")));root.addView(link);}
  String html=e.optString("suggestionsHtml");if(!html.isEmpty()){
   add(root,"Google Search suggestions");suggestions=new WebView(this);WebSettings s=suggestions.getSettings();s.setJavaScriptEnabled(false);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);suggestions.setBackgroundColor(Color.TRANSPARENT);
   suggestions.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){if(r.hasGesture())open(r.getUrl().toString());return true;}});
   root.addView(suggestions,new LinearLayout.LayoutParams(-1,400));suggestions.loadDataWithBaseURL("https://zero-evidence.invalid/","<meta name='viewport' content='width=device-width,initial-scale=1'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; form-action 'none'; base-uri 'none'\">"+html,"text/html","UTF-8",null);
  }
 }catch(Exception e){TextView t=new TextView(this);t.setText("Evidence unavailable. Reopen the lookup in Zero.");setContentView(t);}}
 private void add(LinearLayout root,String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(16);t.setPadding(0,12,0,12);t.setTextIsSelectable(true);root.addView(t);}
 private void open(String link){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(AgentProtocol.publicUrl(link))));}catch(Exception e){Toast.makeText(this,"Cannot open this source.",Toast.LENGTH_SHORT).show();}}
 @Override public void onDestroy(){if(suggestions!=null)suggestions.destroy();super.onDestroy();}
}
