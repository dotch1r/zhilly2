package dev.dotch.zhilly;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.media.projection.*;
import android.hardware.display.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.io.*;
import java.nio.ByteBuffer;

/** Exactly one user-approved frame, never an ongoing recording. */
public final class Capture extends Service {
    static final String RESULT="dev.dotch.zhilly.v2.CAPTURE_READY";
    Handler h=new Handler(Looper.getMainLooper());
    MediaProjection projection;
    VirtualDisplay display;
    ImageReader reader;
    boolean done;
    static File output(Context c){return new File(c.getCacheDir(),"one-frame.png");}
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null || "stop".equals(i.getAction())){finish(false);return START_NOT_STICKY;}
        try{
            startForeground(28,Island.notice(this,"Ekran","5 saniye sonra tek görüntü alınacak",Capture.class));
            Intent consent=i.getParcelableExtra("permission");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
            projection.registerCallback(new MediaProjection.Callback(){
                public void onStop(){finish(false);}
            },h);
            h.postDelayed(this::take,5000);h.postDelayed(()->finish(false),12000);
        }catch(Exception e){finish(false);}
        return START_NOT_STICKY;
    }
    void take(){
        try{
            DisplayMetrics dm=new DisplayMetrics();
            getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
            float scale=Math.min(1,2048f/Math.max(dm.widthPixels,dm.heightPixels));
            int w=(int)(dm.widthPixels*scale),height=(int)(dm.heightPixels*scale);
            reader=ImageReader.newInstance(w,height,PixelFormat.RGBA_8888,2);
            reader.setOnImageAvailableListener(r->{
                if(done)return;
                try(Image image=r.acquireLatestImage()){
                    if(image==null)return;
                    Image.Plane p=image.getPlanes()[0];
                    ByteBuffer source=p.getBuffer();
                    ByteBuffer tight=ByteBuffer.allocateDirect(w*height*4);
                    for(int y=0;y<height;y++){
                        int start=y*p.getRowStride();
                        source.limit(start+w*4);source.position(start);tight.put(source);
                    }
                    tight.flip();
                    Bitmap frame=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);
                    frame.copyPixelsFromBuffer(tight);
                    try(FileOutputStream stream=new FileOutputStream(output(this))){
                        frame.compress(Bitmap.CompressFormat.PNG,100,stream);
                    }
                    frame.recycle();
                }catch(Exception e){finish(false);return;}
                finish(true);
            },h);
            display=projection.createVirtualDisplay("Zhilly",w,height,dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,h);
        }catch(Exception e){finish(false);}
    }
    void release(){
        h.removeCallbacksAndMessages(null);
        if(display!=null){display.release();display=null;}
        if(reader!=null){reader.close();reader=null;}
        if(projection!=null){projection.stop();projection=null;}
    }
    void finish(boolean ok){
        if(done)return;
        done=true;release();
        getSharedPreferences("zhilly",0).edit().putLong("frame",ok?System.currentTimeMillis():-1).apply();
        if(!ok)output(this).delete();
        sendBroadcast(new Intent(RESULT).setPackage(getPackageName()));
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    public void onDestroy(){done=true;release();super.onDestroy();}
}
