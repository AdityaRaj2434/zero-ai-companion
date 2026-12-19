package dev.zero.companion;

import android.app.Activity;
import android.content.*;
import android.graphics.PixelFormat;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.nio.ByteBuffer;

/** Opt-in screen capture for local geometric placement only. No persistence, OCR, or network output. */
final class ScreenPlacement {
    interface Listener {void frame(int[] luma,int width,int height);void stopped(String reason);}
    private final Listener listener;private final Handler main=new Handler(Looper.getMainLooper());
    private final HandlerThread worker=new HandlerThread("zero-local-placement");private Handler handler;
    private MediaProjection projection;private VirtualDisplay display;private ImageReader reader;private volatile boolean closed=false;private long lastFrame=0;
    ScreenPlacement(Listener l){listener=l;}
    void start(Context c,int result,Intent data)throws Exception {
        if(result!=Activity.RESULT_OK||data==null)throw new IllegalArgumentException("Screen permission was not granted.");
        worker.start();handler=new Handler(worker.getLooper());
        projection=((MediaProjectionManager)c.getSystemService(Context.MEDIA_PROJECTION_SERVICE)).getMediaProjection(result,data);
        projection.registerCallback(new MediaProjection.Callback(){
            @Override public void onStop(){stopFromSystem("Screen placement stopped by Android.");}
            @Override public void onCapturedContentResize(int w,int h){ // Stop rather than reuse a capture token after rotation.
                if(reader!=null&&Math.abs((double)w/h-(double)reader.getWidth()/reader.getHeight())>.12)stopFromSystem("Screen changed shape. Re-enable placement for this orientation.");
            }
        },main);
        DisplayMetrics metrics=new DisplayMetrics();((WindowManager)c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(metrics);
        int width=256,height=Math.max(128,Math.round(256f*metrics.heightPixels/metrics.widthPixels));
        reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);
        reader.setOnImageAvailableListener(r->{Image frame=null;try{
            frame=r.acquireLatestImage();if(frame==null||closed)return;
            long now=SystemClock.uptimeMillis();if(now-lastFrame<3000)return;lastFrame=now;
            Image.Plane p=frame.getPlanes()[0];ByteBuffer buf=p.getBuffer();int stride=p.getRowStride(),pixel=p.getPixelStride();int[] luma=new int[width*height];
            for(int y=0;y<height;y++)for(int x=0;x<width;x++){int offset=y*stride+x*pixel;int red=buf.get(offset)&255,green=buf.get(offset+1)&255,blue=buf.get(offset+2)&255;luma[y*width+x]=(red*77+green*150+blue*29)>>8;}
            main.post(()->{if(!closed)listener.frame(luma,width,height);});
        }catch(Exception e){main.post(()->stopFromSystem("Screen placement could not read this screen."));}finally{if(frame!=null)frame.close();}},handler);
        display=projection.createVirtualDisplay("Zero local empty-space placement",width,height,metrics.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
        main.postDelayed(()->stopFromSystem("Screen placement ended after 15 minutes. Re-enable when needed."),15*60*1000L);
    }
    private void stopFromSystem(String reason){if(closed)return;close();listener.stopped(reason);}
    void close(){if(closed)return;closed=true;main.removeCallbacksAndMessages(null);if(display!=null)display.release();if(reader!=null){reader.setOnImageAvailableListener(null,null);reader.close();}if(projection!=null)projection.stop();worker.quitSafely();}
}
