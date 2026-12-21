package dev.dotch.zhilly;

import android.app.*;
import android.os.*;
import android.view.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.*;
import android.content.res.Configuration;
import android.provider.Settings;
import android.widget.*;
import android.animation.ValueAnimator;
import java.io.*;
import java.lang.ref.WeakReference;

public class Island extends Service implements Host {
    static WeakReference<MainActivity> front=new WeakReference<>(null);
    static Island live;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Listener ear=new Listener();
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout bubble;
    private Mini mini;
    private TextView caption;
    private ValueAnimator animation;
    private Session session;
    private Tools tools;
    private String mode="idle",line="Hazır";
    private boolean expanded,attached,working,show,listen;
    private PowerManager.WakeLock cpu;

    static void foreground(MainActivity activity){
        front=new WeakReference<>(activity);
        if(live!=null)live.refresh();
    }
    static void background(MainActivity activity){
        if(front.get()==activity)front.clear();
        if(live!=null)live.refresh();
    }
    static void off(Context c){
        if(live!=null)live.halt();
        c.stopService(new Intent(c,Island.class));
    }
    static Notification notice(Context c,String channel,String text,Class<?> owner) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(channel,"Zhilly · "+channel,NotificationManager.IMPORTANCE_LOW));
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent stop=PendingIntent.getService(c,42,new Intent(c,owner).setAction("stop"),flags);
        PendingIntent home=PendingIntent.getActivity(c,10,new Intent(c,MainActivity.class),flags);
        return new Notification.Builder(c,channel).setSmallIcon(R.drawable.zhilly)
            .setContentTitle("Zhilly").setContentText(text).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(home)
            .addAction(new Notification.Action.Builder(null,"Durdur",stop).build()).build();
    }
    public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i==null || "stop".equals(i.getAction())){halt();stopSelf();return START_NOT_STICKY;}
        show=i.getBooleanExtra("bubble",true);
        listen=i.getBooleanExtra("wake",false);
        try {
            startForeground(27,notice(this,"Asistan",listen?"Uyandırma açık · "+prefs().getString("wakeName","Zhilly"):"Yüzen asistan açık",Island.class));
            wm=getSystemService(WindowManager.class);
            tools=new Tools(this);working=true;live=this;
            if(listen && cpu==null){
                cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"zhilly:keyword");
                cpu.setReferenceCounted(false);
            }
            refresh();
        }catch(Exception e){halt();stopSelf();Toast.makeText(this,"Arka plan izni alınamadı.",0).show();}
        return START_NOT_STICKY;
    }
    void halt(){
        working=false;ui.removeCallbacksAndMessages(null);ear.stop();
        if(cpu!=null && cpu.isHeld())cpu.release();
        if(session!=null)session.close();session=null;
        if(tools!=null)tools.dismiss();
        remove();
        if(live==this)live=null;
        stopForeground(STOP_FOREGROUND_REMOVE);
    }
    @Override public void onDestroy(){halt();super.onDestroy();}
    @Override public void onTaskRemoved(Intent i){halt();stopSelf();}
    public SharedPreferences prefs(){return getSharedPreferences("zhilly",MODE_PRIVATE);}
    public Tools tools(){return tools;}
    public String mode(){return mode;}
    public boolean visible(){return attached && !getSystemService(KeyguardManager.class).isKeyguardLocked();}
    public boolean canInterrupt(){return listen && working;}
    public Session current(){return session;}
    public void skin(int n){prefs().edit().putInt("theme",n).apply();if(attached)caption.setTextColor(accent());}
    public void setQuiet(boolean q){prefs().edit().putBoolean("quiet",q).apply();if(q && session!=null)session.muteNow();}
    public void emotion(String e){if(mini!=null)mini.happy=e.equals("happy")||e.equals("laughing");}
    public void pair(String code){finishSession("Eşleştirme için uygulamayı aç");}
    public void state(String next,String s){mode=next;line=s;if(attached){caption.setText(s);if(!mode.equals("idle"))expand(true);}}
    public void user(String text){if(attached)caption.setText(text);}
    public void answer(String text){if(attached)caption.setText(text.substring(Math.max(0,text.length()-78)));}
    public void finishSession(String error){
        if(session!=null)session.close();session=null;
        tools.dismiss();emotion("neutral");
        state("idle",error.isEmpty()?"Hazır":error);
        if(!error.isEmpty())Toast.makeText(this,error,Toast.LENGTH_SHORT).show();
        later();
    }
    private void refresh(){
        ear.stop();ui.removeCallbacksAndMessages(null);
        if(!working)return;
        if(front.get()!=null){
            if(cpu!=null && cpu.isHeld())cpu.release();
            if(session!=null)session.close();session=null;mode="idle";line="Hazır";
            tools.dismiss();remove();return;
        }
        if(show && !attached && Settings.canDrawOverlays(this))attach();
        if(working && listen && cpu!=null && !cpu.isHeld())cpu.acquire();
        later();
    }
    private void later(){
        ui.removeCallbacksAndMessages(null);
        ui.postDelayed(()->{if(session==null && attached)expand(false);},3300);
        if(listen && working && front.get()==null && session==null)
            ui.postDelayed(this::arm,850);
    }
    private void arm(){
        if(!working || front.get()!=null || session!=null)return;
        try{
            Keyword k=Keyword.load(Wake.file(this));
            float sensitivity=prefs().getFloat("sensitivity",1f);
            ear.start(v->k.matches(v,sensitivity),v->action(),()->{
                Toast.makeText(this,"Uyandırma durdu. Mikrofonu kontrol et.",0).show();halt();stopSelf();
            });
        }catch(IOException e){halt();stopSelf();}
    }
    private void action(){
        if(front.get()!=null || !working)return;
        if(getSystemService(KeyguardManager.class).isKeyguardLocked()){
            Toast.makeText(this,"Önce ekran kilidini aç.",0).show();later();return;
        }
        if(session!=null){
            if(mode.equals("listening")) session.submit();
            else if(mode.equals("connecting")) finishSession("");
            else session.interrupt(null);
            return;
        }
        ear.stop();ui.removeCallbacksAndMessages(null);
        state("connecting","Bağlanıyor…");session=new Session(this,null);session.start();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private int accent(){return Visor.colors[prefs().getInt("theme",0)];}
    private void attach(){
        bubble=new LinearLayout(this);bubble.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xf51b2837,0xfb060a12});
        bg.setCornerRadius(dp(32));bg.setStroke(dp(1),0x666995ab);bubble.setBackground(bg);
        mini=new Mini();bubble.addView(mini,dp(70),dp(52));
        caption=new TextView(this);caption.setTextSize(13);caption.setMaxLines(2);caption.setTextColor(accent());caption.setText(line);
        bubble.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
        TextView end=new TextView(this);end.setText("×");end.setTextSize(26);end.setTextColor(Color.WHITE);
        end.setGravity(Gravity.CENTER);end.setOnClickListener(v->{if(session!=null)finishSession("");else{halt();stopSelf();}});
        bubble.addView(end,dp(45),dp(52));
        lp=new WindowManager.LayoutParams(dp(70),dp(52),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        lp.x=prefs().getInt("x",(getResources().getDisplayMetrics().widthPixels-dp(70))/2);lp.y=prefs().getInt("y",dp(12));
        expanded=false;
        GestureDetector taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onDoubleTap(MotionEvent e){action();return true;}
            public boolean onSingleTapConfirmed(MotionEvent e){if(attached){if(expanded)action();else{expand(true);later();}}return true;}
            public void onLongPress(MotionEvent e){if(attached)startActivity(new Intent(Island.this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
        });
        bubble.setOnTouchListener(new View.OnTouchListener(){
            float dx,dy;boolean moving;
            public boolean onTouch(View v,MotionEvent e){
                if(!attached)return true;
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN){dx=lp.x-e.getRawX();dy=lp.y-e.getRawY();moving=false;}
                if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
                    int x=(int)(dx+e.getRawX()),y=(int)(dy+e.getRawY());
                    if(moving || Math.abs(lp.x-x)+Math.abs(lp.y-y)>dp(6)){moving=true;lp.x=x;lp.y=y;position();}
                }
                if(e.getActionMasked()==MotionEvent.ACTION_UP && moving)
                    prefs().edit().putInt("x",lp.x).putInt("y",lp.y).apply();
                taps.onTouchEvent(e);return true;
            }
        });
        try{wm.addView(bubble,lp);attached=true;position();}
        catch(Exception e){Toast.makeText(this,"Yüzen pencere iznini kontrol et.",0).show();halt();stopSelf();}
    }
    private void expand(boolean yes){
        if(!attached || expanded==yes)return;
        expanded=yes;
        if(animation!=null)animation.cancel();
        int target=yes?Math.min(dp(302),getResources().getDisplayMetrics().widthPixels-dp(12)):dp(70);
        int center=lp.x+lp.width/2;
        animation=ValueAnimator.ofInt(lp.width,target);animation.setDuration(225);
        animation.addUpdateListener(v->{lp.width=(int)v.getAnimatedValue();lp.x=center-lp.width/2;position();});animation.start();
    }
    private void position(){
        if(!attached)return;
        android.util.DisplayMetrics d=getResources().getDisplayMetrics();
        lp.x=Math.max(0,Math.min(lp.x,d.widthPixels-lp.width));
        lp.y=Math.max(0,Math.min(lp.y,d.heightPixels-dp(112)));
        try{wm.updateViewLayout(bubble,lp);}catch(Exception ignored){}
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);position();}
    private void remove(){
        if(animation!=null)animation.cancel();
        if(attached){attached=false;try{wm.removeViewImmediate(bubble);}catch(Exception ignored){}}
    }
    final class Mini extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);boolean happy;
        Mini(){super(Island.this);setContentDescription("Zhilly");}
        protected void onDraw(Canvas c){
            float t=(SystemClock.uptimeMillis()%100000)/1000f,blink=Math.min(1,.09f+Math.abs(t%4-3.7f)*9);
            p.setColor(accent());
            float h=dp(happy?6:10)*blink;
            for(int i=0;i<2;i++){
                float x=dp(24+i*21)+dp(2)*(float)Math.sin(t);
                c.drawRoundRect(x-dp(6),dp(24)-h,x+dp(6),dp(24)+h,dp(6),dp(6),p);
            }
            if(session!=null)for(int j=0;j<9;j++){
                float v=dp(1)+session.level()*dp(6)*(float)Math.abs(Math.sin(j+t*8));
                c.drawRoundRect(dp(18+j*4),dp(42)-v,dp(20+j*4),dp(42)+v,3,3,p);
            }
            postInvalidateDelayed(session!=null?42:85);
        }
    }
}
