package dev.dotch.zhilly;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Locale;

final class Visor extends View {
    static final String[] themes={"cyber","classic","jarvis","kitt","matrix","anime","stealth"};
    static final int[] colors={0xff69f2db,0xff8aceff,0xffffc57d,0xffff5569,0xff68fb99,0xffffa2d8,0xffcad1ec};
    final MainActivity app;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    int theme;
    String emotion="neutral";
    float volume;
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
        c.translate(active?0:5*(float)Math.sin(t*.9f),4*(float)Math.sin(t*1.9));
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
        postInvalidateDelayed(active?32:55);
    }
}
