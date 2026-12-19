package dev.zero.companion;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.input.InputManager;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;

/** A pass-through render surface and a small independent body touch target. No full-screen window. */
final class FloatingCharacter {
    interface Actions {void mute();void open();void stop();void decide(boolean accept);void stopPlacement();}
    private final Context context;private final WindowManager wm;private final Vault vault;private final Actions actions;
    private final Handler main=new Handler(Looper.getMainLooper());
    private WebView avatar;private FrameLayout hit;private TextView badge;private LinearLayout panel;
    private TextView caption,proposal;private Button micButton,sitButton,quietButton;private LinearLayout actionRow;
    private WindowManager.LayoutParams drawParams,hitParams,panelParams;
    private int height=180;private float opacity=.78f;private boolean sitting=false,playful=true,touchThrough=false,destroyed=false,dragging=false;
    private String status="Ready",placement="Corner placement",mode="idle";private JSONObject pending;private boolean live,muted,screenAware;
    private double level;private long manuallyPlacedUntil=0;private int panelGeneration=0;private String lastPaint="";
    FloatingCharacter(Context c,Vault v,Actions a){context=c;vault=v;actions=a;wm=(WindowManager)c.getSystemService(Context.WINDOW_SERVICE);}
    private int dp(float value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    private WindowManager.LayoutParams params(int width,int height,boolean passive){
        int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if(passive)flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.TOP|Gravity.LEFT;p.setTitle(passive?"Zero character":"Zero controls");return p;
    }
    float maxOpacity(){return Build.VERSION.SDK_INT>=31?Math.min(.8f,((InputManager)context.getSystemService(Context.INPUT_SERVICE)).getMaximumObscuringOpacityForTouch()):.8f;}
    Rect bounds(){
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(m);
        Rect r=new Rect(dp(6),dp(34),m.widthPixels-dp(6),m.heightPixels-dp(70));
        if(Build.VERSION.SDK_INT>=30){WindowMetrics metrics=wm.getCurrentWindowMetrics();android.graphics.Insets i=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());r=new Rect(Math.max(dp(6),i.left),Math.max(dp(6),i.top),metrics.getBounds().width()-Math.max(dp(6),i.right),metrics.getBounds().height()-Math.max(dp(54),i.bottom));}
        return r;
    }
    void show() throws Exception {
        if(avatar!=null)return;
        JSONObject pref=new JSONObject(vault.get("overlay","{}"));boolean modern=pref.optInt("schema",0)>=3;
        height=modern?Math.max(120,Math.min(260,pref.optInt("size",180))):180;
        opacity=Math.min(maxOpacity(),(float)pref.optDouble("opacity",.78));playful=pref.optBoolean("playful",true);sitting=pref.optBoolean("sitting",false);
        avatar=new WebView(context);AssetWebView.configure(avatar,new AvatarBridge(),"ZeroAvatarNative","avatar.html");
        avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        drawParams=params(dp(height*.72f),dp(height),true);drawParams.alpha=opacity;
        Rect safe=bounds();drawParams.x=modern?pref.optInt("x",safe.right-drawParams.width):safe.right-drawParams.width;drawParams.y=modern?pref.optInt("y",safe.bottom-drawParams.height):safe.bottom-drawParams.height;
        clamp();wm.addView(avatar,drawParams);
        hit=new FrameLayout(context);hit.setBackgroundColor(Color.TRANSPARENT);hit.setContentDescription("Zero. Tap for controls, drag to move.");hit.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        badge=new TextView(context);badge.setText("•");badge.setTextColor(0xFFFFC66D);badge.setTextSize(25);badge.setGravity(Gravity.TOP|Gravity.RIGHT);badge.setVisibility(View.GONE);hit.addView(badge,new FrameLayout.LayoutParams(-1,-1));
        hitParams=params(dp(44),dp(64),false);syncHit();wm.addView(hit,hitParams);
        final float[] start=new float[2];final int[] origin=new int[2];
        hit.setOnTouchListener((v,e)->{switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:start[0]=e.getRawX();start[1]=e.getRawY();origin[0]=drawParams.x;origin[1]=drawParams.y;dragging=false;hidePanel();return true;
            case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-start[0],dy=e.getRawY()-start[1];if(Math.abs(dx)+Math.abs(dy)>dp(7))dragging=true;if(dragging){manuallyPlacedUntil=SystemClock.uptimeMillis()+60000;drawParams.x=origin[0]+Math.round(dx);drawParams.y=origin[1]+Math.round(dy);clamp();updateWindows();}return true;
            case MotionEvent.ACTION_UP:if(dragging){save();gesture("wave");}else{v.performClick();showPanel();}dragging=false;return true;
            case MotionEvent.ACTION_CANCEL:dragging=false;return true;default:return false;}});
        hit.setOnClickListener(v->{});paint();save();
    }
    private void syncHit(){if(hitParams==null||drawParams==null)return;hitParams.width=Math.min(dp(44),drawParams.width);hitParams.height=Math.min(dp(64),Math.round(drawParams.height*.36f));hitParams.x=drawParams.x+(drawParams.width-hitParams.width)/2;hitParams.y=drawParams.y+Math.round(drawParams.height*(sitting?.28f:.24f));}
    private void clamp(){Rect safe=bounds();drawParams.width=Math.min(drawParams.width,safe.width());drawParams.height=Math.min(drawParams.height,safe.height());drawParams.x=Math.max(safe.left,Math.min(drawParams.x,safe.right-drawParams.width));drawParams.y=Math.max(safe.top,Math.min(drawParams.y,safe.bottom-drawParams.height));}
    private void updateWindows(){if(destroyed||avatar==null)return;wm.updateViewLayout(avatar,drawParams);syncHit();if(hit!=null&&!touchThrough)wm.updateViewLayout(hit,hitParams);}
    void resize(int requested,float alpha){height=Math.max(120,Math.min(260,requested));opacity=Math.max(.35f,Math.min(maxOpacity(),alpha));if(avatar!=null){drawParams.width=dp(height*.72f);drawParams.height=dp(height);drawParams.alpha=opacity;clamp();updateWindows();}save();}
    void setPlayful(boolean value){playful=value;paint();save();}
    void setSitting(boolean value){sitting=value;manuallyPlacedUntil=SystemClock.uptimeMillis()+60000;syncHit();updateWindows();paint();save();}
    void gesture(String name){if(avatar!=null)avatar.evaluateJavascript("window.ZeroAvatar && window.ZeroAvatar.gesture("+JSONObject.quote(name)+")",null);}
    void dock(){hidePanel();Rect safe=bounds();drawParams.x=(drawParams.x+drawParams.width/2<safe.centerX())?safe.left:safe.right-drawParams.width;drawParams.y=safe.bottom-drawParams.height;clamp();updateWindows();save();gesture("wave");}
    void configureChanged(){hidePanel();clamp();updateWindows();}
    int getHeight(){return height;}float getOpacity(){return opacity;}boolean isSitting(){return sitting;}boolean isPlayful(){return playful;}
    Rect rectangle(){return drawParams==null?new Rect():new Rect(drawParams.x,drawParams.y,drawParams.x+drawParams.width,drawParams.y+drawParams.height);}
    boolean canAutoPlace(){return avatar!=null&&!destroyed&&!dragging&&panel==null&&!sitting&&SystemClock.uptimeMillis()>manuallyPlacedUntil;}
    void autoPlace(float xFraction,float yFraction,int newHeight){if(!canAutoPlace())return;resize(newHeight,opacity);Rect b=bounds();drawParams.x=Math.round(xFraction*(b.right+dp(6)));drawParams.y=Math.round(yFraction*(b.bottom+dp(54)));clamp();updateWindows();save();}
    void setPlacement(String value,boolean enabled){placement=value;screenAware=enabled;if(caption!=null)caption.setText(status+"\n"+placement);}
    void update(String value,double rms,boolean active,boolean paused,JSONObject action){boolean changed=pending==null&&action!=null;status=value;level=rms;live=active;muted=paused;pending=action;if(changed){gesture("wave");Toast.makeText(context,"Zero has an action for you to review. Tap her to see it.",Toast.LENGTH_SHORT).show();}paint();}
    private void paint(){
        if(destroyed)return;if(badge!=null)badge.setVisibility(pending==null?View.GONE:View.VISIBLE);
        if(caption!=null)caption.setText(status+"\n"+placement);
        if(micButton!=null)micButton.setText(!live?"Open voice":muted?"Resume":"Mute");
        if(proposal!=null){proposal.setVisibility(pending==null?View.GONE:View.VISIBLE);actionRow.setVisibility(pending==null?View.GONE:View.VISIBLE);if(pending!=null)proposal.setText("Approve "+pending.optString("type")+": "+pending.optString("text"));}
        mode=level>.03?"speaking":live&&!muted?"listening":"idle";
        String data=String.format(java.util.Locale.US,"%.3f",level)+","+JSONObject.quote(mode)+","+sitting+","+playful;
        if(avatar!=null&&!data.equals(lastPaint)){lastPaint=data;avatar.evaluateJavascript("window.ZeroAvatar && window.ZeroAvatar.update("+data+")",null);}
    }
    private GradientDrawable background(){GradientDrawable d=new GradientDrawable();d.setColor(0xF2222C3A);d.setCornerRadius(dp(18));d.setStroke(dp(1),0x555E7D88);return d;}
    void showPanel(){
        if(destroyed||avatar==null)return;if(panel!=null){hidePanel();return;}
        panel=new LinearLayout(context);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(12),dp(8),dp(12),dp(8));panel.setBackground(background());panel.setElevation(dp(5));
        caption=new TextView(context);caption.setTextColor(0xFFCFDFEA);caption.setTextSize(12);caption.setMaxLines(3);panel.addView(caption);
        proposal=new TextView(context);proposal.setTextColor(Color.WHITE);proposal.setTextSize(13);proposal.setMaxLines(5);panel.addView(proposal);
        actionRow=row();button(actionRow,"Accept",()->actions.decide(true));button(actionRow,"Dismiss",()->actions.decide(false));
        LinearLayout r=row();micButton=button(r,!live?"Open voice":muted?"Resume":"Mute",()->{if(live)actions.mute();else actions.open();});button(r,"Hide menu",this::hidePanel);
        r=row();button(r,"−",()->resize(height-20,opacity));button(r,"+",()->resize(height+20,opacity));sitButton=button(r,sitting?"Stand":"Sit",()->{setSitting(!sitting);sitButton.setText(sitting?"Stand":"Sit");});
        r=row();button(r,"Wave",()->gesture("wave"));button(r,"Dance",()->gesture("dance"));quietButton=button(r,playful?"Calm":"Playful",()->{setPlayful(!playful);quietButton.setText(playful?"Calm":"Playful");});
        r=row();button(r,"Corner",this::dock);button(r,"Touch-through",()->{touchThrough=true;try{wm.removeView(hit);}catch(Exception ignored){}hidePanel();Toast.makeText(context,"All touches pass through. Use Zero's notification Controls to restore dragging.",Toast.LENGTH_LONG).show();});
        if(screenAware){r=row();button(r,"Stop screen placement",()->{actions.stopPlacement();hidePanel();});}
        r=row();button(r,"Open Zero",actions::open);button(r,"Close Zero",actions::stop);
        paint();Rect safe=bounds();int width=Math.min(dp(246),safe.width());panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(safe.height(),View.MeasureSpec.AT_MOST));
        panelParams=params(width,Math.min(panel.getMeasuredHeight(),safe.height()),false);panelParams.x=Math.max(safe.left,Math.min(drawParams.x+drawParams.width/2-width/2,safe.right-width));panelParams.y=Math.max(safe.top,Math.min(drawParams.y-panelParams.height-dp(6),safe.bottom-panelParams.height));
        wm.addView(panel,panelParams);paint();scheduleHide();
    }
    void notificationControls(){if(touchThrough&&hit!=null){touchThrough=false;syncHit();wm.addView(hit,hitParams);}showPanel();}
    private LinearLayout row(){LinearLayout r=new LinearLayout(context);panel.addView(r,new LinearLayout.LayoutParams(-1,dp(43)));return r;}
    private Button button(LinearLayout r,String label,Runnable fn){Button b=new Button(context);b.setText(label);b.setTextSize(11);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(2),0,dp(2),0);b.setTextColor(0xFFA5EFDC);b.setBackgroundColor(Color.TRANSPARENT);b.setOnClickListener(v->{fn.run();scheduleHide();});r.addView(b,new LinearLayout.LayoutParams(0,-1,1));return b;}
    private void scheduleHide(){int generation=++panelGeneration;main.postDelayed(()->{if(generation==panelGeneration)hidePanel();},10000);}
    private void hidePanel(){panelGeneration++;if(panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}panel=null;}caption=null;proposal=null;actionRow=null;micButton=null;sitButton=null;quietButton=null;}
    private void save(){if(drawParams==null)return;try{vault.put("overlay",new JSONObject().put("schema",3).put("size",height).put("opacity",opacity).put("x",drawParams.x).put("y",drawParams.y).put("sitting",sitting).put("playful",playful).toString());}catch(Exception ignored){}}
    private class AvatarBridge {@JavascriptInterface public void ready(){main.post(()->{lastPaint="";paint();gesture("wave");});}}
    void destroy(){destroyed=true;main.removeCallbacksAndMessages(null);hidePanel();if(hit!=null&&!touchThrough)try{wm.removeView(hit);}catch(Exception ignored){}if(avatar!=null){try{wm.removeView(avatar);}catch(Exception ignored){}avatar.removeJavascriptInterface("ZeroAvatarNative");avatar.destroy();avatar=null;}hit=null;}
}
