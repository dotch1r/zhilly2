#pragma once
#include "Notes.hpp"
#include <cstdint>

namespace nv {
constexpr uint16_t aqua=0x57bf,ice=0xefdf,mint=0x66f5,faint=0x7c76,night=0x0022;
struct Canvas {
    uint16_t* pixels;
    static uint16_t bus(uint16_t v){return (v>>8)|(v<<8);}
    void box(int x,int y,int w,int h,uint16_t col){
        int a=std::max(0,x),b=std::min(320,x+w);
        if(a>=b)return;
        for(int j=std::max(0,y);j<std::min(170,y+h);j++)
            std::fill(pixels+j*320+a,pixels+j*320+b,bus(col));
    }
    void pill(int x,int y,int w,int h,int r,uint16_t col){
        r=std::min({r,w/2,h/2});
        for(int j=0;j<h;j++){
            int dy=std::max(0,r-1-std::min(j,h-j-1)),dx=0;
            while((r-dx)*(r-dx)+dy*dy>r*r)dx++;
            box(x+dx,y+j,w-2*dx,1,col);
        }
    }
    void label(int x,int y,const string& text,uint16_t color,int scale=2){
        static const char alphabet[]="ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-./:?!+_><";
        static const uint8_t glyphs[][5]={
          {126,9,9,9,126},{127,73,73,73,54},{62,65,65,65,34},{127,65,65,34,28},
          {127,73,73,73,65},{127,9,9,9,1},{62,65,73,73,122},{127,8,8,8,127},
          {65,65,127,65,65},{32,64,65,63,1},{127,8,20,34,65},{127,64,64,64,64},
          {127,2,12,2,127},{127,4,8,16,127},{62,65,65,65,62},{127,9,9,9,6},
          {62,65,81,33,94},{127,9,25,41,70},{38,73,73,73,50},{1,1,127,1,1},
          {63,64,64,64,63},{31,32,64,32,31},{127,32,24,32,127},{99,20,8,20,99},
          {3,4,120,4,3},{97,81,73,69,67},
          {62,81,73,69,62},{0,66,127,64,0},{98,81,73,73,70},{34,65,73,73,54},
          {24,20,18,127,16},{39,69,69,69,57},{62,73,73,73,50},{1,113,9,5,3},
          {54,73,73,73,54},{38,73,73,73,62},
          {8,8,8,8,8},{0,96,96,0,0},{64,32,16,8,4},{0,54,54,0,0},
          {2,1,81,9,6},{0,0,95,0,0},{8,8,62,8,8},{64,64,64,64,64},
          {0,65,34,20,8},{8,20,34,65,0}};
        static_assert(sizeof(alphabet)-1==sizeof(glyphs)/5);
        for(char c:text){
            if(x+5*scale>320)break;
            auto p=c?std::strchr(alphabet,c):nullptr;
            if(p)for(int i=0;i<5;i++)for(int j=0;j<7;j++)
                if(glyphs[p-alphabet][i]&(1<<j))box(x+i*scale,y+j*scale,scale,scale,color);
            x+=6*scale;
        }
    }
    void center(int y,string text,uint16_t col,int size=2){
        text=text.substr(0,320/(6*size));
        label((320-int(text.size())*6*size)/2,y,text,col,size);
    }
    void eyes(int64_t t,const string& mood,bool listening,bool speaking){
        int blink=int(t%3880);
        int h=blink<160?8+std::abs(blink-80)*64/80:72;
        int gaze=(t/2300)%3==1?7:((t/2300)%3==2?-6:0);
        bool grin=mood=="happy"||mood=="laughing"||mood=="loving";
        bool sad=mood=="sad"||mood=="crying";
        bool angry=mood=="angry";
        bool alert=mood=="shocked"||mood=="surprised";
        uint16_t col=listening?mint:angry?0xfb65:sad?0x84ff:speaking?0xfeb3:aqua;
        for(int side:{-1,1}){
            int x=160+side*61+gaze;
            int height=(mood=="sleepy"||(mood=="winking"&&side==1))?9:h;
            if(mood=="thinking"||mood=="confused")height=std::max(8,height+side*11);
            if(alert)height=std::min(92,height+18);
            if(grin&&height>34){
                pill(x-31,59,62,46,23,col);pill(x-33,76,66,44,22,night);
                pill(x-24,113,48,5,2,0xfbd5);
            }else{
                int y=82-height/2;
                pill(x-24,y-2,48,height+4,21,0x11cc);
                pill(x-22,y,44,height,20,col);
                if(height>42){
                    pill(x-12,y+9,13,9,4,0xffff);
                    if(angry||sad)for(int u=-23;u<24;u++)
                        box(x+u,y-3,1,17+(angry?-side:side)*u/2,night);
                }
            }
        }
        if(listening||speaking){
            for(int i=0;i<7;i++){
                int v=2+std::abs(int((t/58+i*3)%15)-7)*2;
                pill(133+i*8,121-v/2,5,v,2,col);
            }
        }
    }
};
}
