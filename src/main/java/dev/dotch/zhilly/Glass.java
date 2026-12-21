package dev.dotch.zhilly;

import android.graphics.*;
import android.graphics.drawable.*;

final class Glass {
    static Drawable panel(int tint,int radius,int edge) {
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xd3293a4c,0xb01a2737,0xc5141c2c});
        g.setCornerRadius(radius);g.setStroke(2,edge==0?0x3affffff:0x40c6ebff);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4095eae8),g,null);
    }
    static final class Sky extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int tint;
        Sky(int c){tint=c;}
        public void draw(Canvas c) {
            Rect b=getBounds();float w=b.width(),h=b.height();
            if(w<2||h<2)return;
            c.drawColor(0xff080e19);
            spot(c,.15f*w,.06f*h,.68f*h,0x246476ec);
            spot(c,.87f*w,.39f*h,.63f*h,(tint&0xffffff)|0x22000000);
            spot(c,.26f*w,h,.5f*h,0x222e95ce);
        }
        void spot(Canvas c,float x,float y,float r,int color){
            p.setShader(new RadialGradient(x,y,r,color,color&0xffffff,Shader.TileMode.CLAMP));
            c.drawCircle(x,y,r,p);
        }
        public void setAlpha(int alpha){p.setAlpha(alpha);}
        public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        public int getOpacity(){return PixelFormat.OPAQUE;}
    }
}
