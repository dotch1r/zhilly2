package dev.dotch.zhilly;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Locale;

final class Visor extends View {
    static final String[] themes={"cyber","classic","jarvis","kitt","matrix","anime","stealth","aurora","pixel","solar","ocean","nova","iris","plasma","luna"};
    static final int[] colors={0xff69f2db,0xff8aceff,0xffffc57d,0xffff5569,0xff68fb99,0xffffa2d8,0xffcad1ec,0xff9cf8bf,0xffe3fa78,0xffff984f,0xff54c9ff,0xffa891ff,0xff98facf,0xffff72ce,0xffe3edff};
    final MainActivity app;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    int theme;
    String emotion="neutral";
    float volume,lookX,lookY,tx,ty;
    long touched;
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        if(e.getActionMasked()==0 || e.getActionMasked()==2){
            touched=SystemClock.uptimeMillis();
            tx=30*(e.getX()/Math.max(1,getWidth())-.5f);
            ty=26*(e.getY()/Math.max(1,getHeight())-.5f);
        }
        return super.onTouchEvent(e);
    }
    private int lastWidth, lastHeight, lastTheme=-1;
    private Shader glow;
    Visor(MainActivity a) {
        super(a); app=a;
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        setContentDescription("Zhilly gözleri");
        setOnClickListener(v->app.action());
    }
    int color(){ return colors[theme]; }
    private void ink(int c,int alpha,float width) {
        p.setShader(null); p.setShadowLayer(0,0,0,0); p.setColor(c); p.setAlpha(alpha);
        p.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        p.setStrokeWidth(width); p.setStrokeCap(Paint.Cap.ROUND);
    }
    private void eye(Canvas c, int side,float blink,float t) {
        int color=color();
        String e=emotion.toLowerCase(Locale.ROOT);
        boolean joy=e.matches("happy|laughing|funny|love|excited|smile");
        boolean sad=e.matches("sad|cry|crying|embarrassed");
        boolean wow=e.matches("surprised|shocked|wow|scared");
        boolean wink=e.startsWith("wink") && side==1;
        c.save();
        c.translate(side*51,0);
        if(sad || e.equals("angry")) c.rotate(side*(sad?18:-18));
        if(e.equals("confused") && side==1) c.translate(0,-10);
        c.scale(1,wink?.065f:blink);
        float w=theme==1?18:23, h=wow?40:32;
        if(theme==6) h=12;
        if(theme==4) {w=21;h=28;}
        ink(color,250,0);p.setShadowLayer(17,0,0,(color & 0xffffff)|0x77000000);
        if(joy) {
            p.setStrokeWidth(11);p.setStyle(Paint.Style.STROKE);
            c.drawArc(-w,-14,w,25,193,154,false,p);
        } else if(theme==7 || theme==10 || theme==12 || theme==14){
            float a=theme==14?28:22;
            c.drawOval(-a,-30,a,30,p);
            ink(0xff09111e,255,0);
            c.drawOval(-a+4,-26,a-4,26,p);
            ink(color,255,0);
            if(theme==10 || theme==7) {
                c.drawRoundRect(-a+5,-3+5*(float)Math.cos(t*3),a-5,23,15,14,p);
                if(theme==7){ink(0xffb094ff,210,0);c.drawCircle(-2,10,8,p);}
            }else{
                c.drawCircle(0,0,theme==12?15:19,p);
                ink(0xff09111e,255,0);c.drawCircle(theme==12?0:6,theme==12?0:-5,theme==12?10:16,p);
            }
            ink(Color.WHITE,235,0);c.drawCircle(-8,-11,4,p);
        } else if(theme==8){
            for(int j=-3;j<=3;j++){
                float size=Math.abs(j)==3?11:19;
                c.drawRect(-size,j*8-3,size,j*8+3,p);
            }
        } else if(theme==9 || theme==11 || theme==13) {
            int count=theme==9?14:theme==11?4:6;
            c.rotate(theme==9?t*14:0);
            for(int j=0;j<count;j++){
                c.rotate(360f/count);
                c.drawRoundRect(-3,-32,3,theme==9?-24:-4,3,3,p);
            }
            if(theme==9)c.drawCircle(0,0,19,p);
            if(theme==13){ink(color,190,2);c.drawCircle(0,0,28+3*(float)Math.sin(t*4),p);}
        } else if(theme==2) {
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            c.drawCircle(0,0,25,p); c.drawArc(-32,-32,32,32,side*t*80,225,false,p);
            ink(color,255,0);c.drawCircle(0,0,12,p);
        } else if(theme==4) {
            for(int y=-27;y<=26;y+=8) for(int x=-17;x<=17;x+=8) {
                p.setAlpha((int)(190+65*Math.sin(y*.19-t*4+x*.03)));
                c.drawRect(x,y,x+6,y+6,p);
            }
        } else {
            float r=theme==1?10:theme==6?6:22;
            c.drawRoundRect(-w,-h,w,h,r,r,p);
            if(theme==5) {
                ink(0xff331a36,255,0);c.drawOval(-16,-19,16,26,p);
                ink(Color.WHITE,255,0);c.drawCircle(-8,-11,8,p);c.drawCircle(8,11,4,p);
            } else if(theme==0) {
                ink(0xffedffff,180,0);c.drawRoundRect(-w+9,-h+7,w-9,-h+11,2,2,p);
            }
        }
        c.restore();
    }
    @Override protected void onDraw(Canvas c) {
        int w=getWidth(), h=getHeight();
        if(w<2 || h<2) return;
        float t=(SystemClock.uptimeMillis()%120000)/1000f;
        int color=color();
        boolean active=app.session!=null;
        if(lastWidth!=w || lastHeight!=h || lastTheme!=theme) {
            lastWidth=w; lastHeight=h; lastTheme=theme;
            glow = new RadialGradient(w*.5f,h*.46f,Math.min(w,h*1.48f)*.5f,
                (color & 0xffffff)|0x23000000,color & 0xffffff,Shader.TileMode.CLAMP);
        }
        ink(color,255,0); p.setShader(glow); c.drawRect(0,0,w,h,p);
        c.save(); c.translate(w*.5f,h*.48f);
        float scale=Math.min(w/342f,h/225f);
        c.scale(scale,scale);
        volume+=((active?app.session.level():0)-volume)*.24f;
        if(theme!=1 && theme!=5) {
            for(int x=-145;x<=145;x+=10) for(int y=-85;y<=85;y+=10) {
                ink(color,19,0); c.drawCircle(x,y,.72f,p);
            }
            for(int side:new int[]{-1,1}) {
                c.save(); c.scale(side,1);ink(color,100,1.5f);
                c.drawLine(115,-55,126,-55,p);c.drawLine(126,-55,126,-44,p);
                c.drawLine(115,55,126,55,p);c.drawLine(126,55,126,44,p);
                ink(color,145,2);c.drawLine(126,-3,126,3,p);c.restore();
            }
        }
        c.save();
        boolean recent=SystemClock.uptimeMillis()-touched<850;
        lookX+=((recent?tx:active?0:8*(float)Math.sin(t*.86f)+4*(float)Math.sin(t*1.7f))-lookX)*.24f;
        lookY+=((recent?ty:4*(float)Math.sin(t*1.9))-lookY)*.24f;
        c.translate(lookX,lookY);
        if(recent){float pop=1+.08f*(float)Math.sin(Math.min(1,(SystemClock.uptimeMillis()-touched)/400f)*Math.PI);c.scale(pop,pop);}
        float blink=Math.min(1,.07f+Math.abs(t%4.5f-4.2f)*9);
        if(app.mode.equals("thinking") || app.mode.equals("connecting")) c.rotate(6*(float)Math.sin(t*3));
        if(theme==3) {
            for(int j=-8;j<=8;j++) {
                float d=Math.abs(j-7*(float)Math.sin(t*3));
                ink(color,(int)(38+215*Math.exp(-.33f*d*d)),0);
                c.drawRoundRect(j*12-4,-15*blink,j*12+4,15*blink,3,3,p);
            }
        } else {
            eye(c,-1,blink,t);eye(c,1,blink,t);
            if(theme==5){ink(color,220,3);c.drawArc(-9,19,9,32,10,160,false,p);}
        }
        c.restore();
        for(int j=-20;j<=20;j++){
            float pulse=(float)Math.abs(Math.cos(j*.49+t*5)*Math.sin(j*.35-t*4));
            float height=1.2f+(1-Math.abs(j)/21f)*(2+volume*22)*pulse;
            ink(color,Math.max(32,210-Math.abs(j)*9),2.5f);
            c.drawLine(j*5,81-height,j*5,81+height,p);
        }
        c.restore();
        if(app.desk){
            ink(color,205,0);p.setTextSize(Math.min(w,h)*.042f);p.setTextAlign(Paint.Align.CENTER);
            c.drawText(app.status.getText().toString(),w*.5f,h*.94f,p);
        }
        postInvalidateDelayed(active?32:55);
    }
}
