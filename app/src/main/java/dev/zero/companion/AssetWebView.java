package dev.zero.companion;

import android.graphics.Color;
import android.webkit.*;
import android.net.Uri;
import android.content.Context;
import java.io.*;
import java.util.*;

/** Serves only bundled assets from a secure local origin; no remote page can use the bridge. */
final class AssetWebView {
    static final String ORIGIN="https://zero.local/";
    static void configure(WebView web,Object bridge,String bridgeName,String page){
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(false);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setBlockNetworkLoads(true);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(r.hasGesture()&&"https".equals(r.getUrl().getScheme())&&!"zero.local".equals(r.getUrl().getHost()))try{v.getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(AgentProtocol.publicUrl(r.getUrl().toString()))).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception ignored){}
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri uri=r.getUrl();
                String path=uri.getPath()==null?"":uri.getPath().substring(1);
                if("https".equals(uri.getScheme())&&"zero.local".equals(uri.getHost())&&path.matches("[A-Za-z0-9_./-]+")&&!path.contains("..")){
                    try{
                        String mime=path.endsWith(".html")?"text/html":path.endsWith(".js")?"text/javascript":path.endsWith(".css")?"text/css":path.endsWith(".png")?"image/png":path.endsWith(".vrm")?"model/gltf-binary":"application/octet-stream";
                        return new WebResourceResponse(mime,"UTF-8",200,"OK",Collections.singletonMap("Access-Control-Allow-Origin",ORIGIN.substring(0,ORIGIN.length()-1)),web.getContext().getAssets().open(path));
                    }catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","UTF-8",404,"Not found",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
        });
        web.addJavascriptInterface(bridge,bridgeName);web.loadUrl(ORIGIN+page);
    }
}
