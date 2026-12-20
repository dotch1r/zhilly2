#pragma once
#include "Canvas.hpp"
#include "Devices.hpp"
#include "display/display.h"
#include "assets/lang_config.h"
#include "application.h"
#include "esp_lcd_panel_ops.h"
#include "esp_heap_caps.h"
#include "esp_rom_sys.h"
#include "backlight.h"
#include <atomic>
#include <mutex>

namespace nv {
// AW9364: a sustained high enables full brightness. Each falling edge advances one step.
class PulseLight final : public Backlight {
    int level=16;
    void SetBrightnessImpl(uint8_t percent) override {
        int next=std::clamp((int(percent)*16+50)/100,1,16);
        for(int i=(level-next+16)%16;i>0;--i) {
            gpio_set_level(GPIO_NUM_21,0);
            esp_rom_delay_us(3);
            gpio_set_level(GPIO_NUM_21,1);
            esp_rom_delay_us(3);
        }
        level=next;
    }
public:
    PulseLight(){
        gpio_set_direction(GPIO_NUM_21,GPIO_MODE_OUTPUT);
        gpio_set_level(GPIO_NUM_21,0);pauseMs(5);
        gpio_set_level(GPIO_NUM_21,1);pauseMs(5);
        target_brightness_=brightness_=100;
    }
};

enum Action {Side,Click,Left,Right,Find,Receive,TagRead,TagWrite};
struct Event { Action a; char arg[161]; };
enum Page {Home,Menu,Results,Note,Waiting,Info,Confirm};
class Panel final : public Display {
    esp_lcd_panel_handle_t panel;
    SemaphoreHandle_t done;
    uint16_t* stripe=nullptr;
    Canvas canvas{};
    QueueHandle_t queue=nullptr;
    std::recursive_mutex lock;
    std::atomic<bool> busy{false},cancelled{false};
    string state="BASLIYOR",mood="neutral",msg;
    int64_t msgEnd=0,confirmEnd=0;
    bool listening=false,speaking=false;
    bool Lock(int) override {lock.lock();return true;}
    void Unlock() override {lock.unlock();}
    Storage sd;
    Notes notes;
    Infrared ir;
    TagReader tags;
    Page page=Home;
    int item=0,idx=0,pos=0;
    string header,body,pending;
    void draw(){
        const auto t=ms();
        auto& c=canvas;
        c.box(0,0,320,170,night);
        if(page==Home){
            std::lock_guard<std::recursive_mutex> guard(lock);
            c.label(12,9,"NEXUS",aqua);
            string top=state.substr(0,17);
            c.label(310-12*int(top.size()),9,top,ice);
            c.eyes(t,mood,listening,speaking);
            string bottom=msgEnd>t?msg:"YAN TUS / MENU";
            if(bottom.size()>25){
                size_t k=(t/275)%(bottom.size()+4);
                bottom=(bottom+"    "+bottom).substr(k,25);
            }
            c.center(144,bottom,msgEnd>t?ice:faint);
        } else if(page==Menu){
            c.label(12,9,"NEXUS / ARACLAR",aqua);
            const char* items[]={"SD NOTLARI","IR KUMANDA OKU","NFC METIN OKU","NFC YAZ / NEXUS","ANA EKRAN"};
            for(int i=0;i<5;++i){
                int y=32+i*26;
                if(i==item)c.pill(8,y,304,24,7,aqua);
                c.label(18,y+5,items[i],i==item?night:ice);
            }
        }else if(page==Results){
            c.label(10,9,string("SD / ")+std::to_string(idx+1)+"/"+std::to_string(notes.hits.size())+(notes.partial?" KISMI":""),aqua);
            int start=std::max(0,idx-1);
            for(int i=start;i<std::min(start+3,int(notes.hits.size()));i++){
                int y=33+(i-start)*26;
                string name=ascii(notes.hits[i].path.substr(notes.hits[i].path.rfind('/')+1));
                if(i==idx)c.pill(8,y,304,24,6,aqua);
                c.label(13,y+5,name.substr(0,24),i==idx?night:ice);
            }
            auto path=ascii(notes.hits[idx].path);
            if(path.size()>48)path=(path+"   "+path).substr((t/230)%(path.size()+3),48);
            c.center(119,path,faint,1);
            c.center(143,"ORTA OKU / YAN GERI",ice);
        } else {
            c.label(10,9,header.substr(0,25),aqua);
            for(int i=0;i<5;i++){
                size_t off=(pos+i)*25;
                if(off<body.size())c.label(10,36+i*20,body.substr(off,25),ice);
            }
            if(page==Confirm)c.center(144,"ORTA YAZ / YAN IPTAL",0xfeb3);
            else if(page==Waiting)c.center(144,"YAN TUS / IPTAL",faint);
            else c.center(144,body.size()>125?"CEVIR / YAN GERI":"YAN TUS / GERI",faint);
        }
        for(int y=0;y<170;y+=10){
            std::memcpy(stripe,c.pixels+y*320,6400);
            if(esp_lcd_panel_draw_bitmap(panel,0,y,320,y+10,stripe)!=ESP_OK)return;
            if(xSemaphoreTake(done,pdMS_TO_TICKS(300))!=pdTRUE){
                ESP_LOGE("NEXUS","LCD transfer timeout");return;
            }
        }
    }
    void show(Page p,const string& title,const string& value){
        page=p;header=ascii(title);body=ascii(value);pos=0;
    }
    void start(Action a,const string& arg){
        if(a==TagWrite){
            if(arg.empty()||arg.size()>96){show(Info,"NFC","1-96 bayt metin gir");return;}
            pending=arg;
            confirmEnd=ms()+20000;
            show(Confirm,"BOS ETIKETE YAZILSIN MI",pending);
            return;
        }
        if(a==Find)show(Waiting,"SD / ARAMA",arg.empty()?"Notlar taraniyor":arg);
        else if(a==Receive)show(Waiting,"IR / NEC","Kumandayi yonelt ve bir  tusa bas");
        else show(Waiting,"NFC / OKU","Etiketi yaklastir");
        run(a,arg);
    }
    void run(Action a,const string& arg){
        cancelled=false;busy=true;
        draw();
        auto stop=[this](){return cancelled.load();};
        if(a==Find){
            if(!sd.mount())show(Info,"SD","Kart takili mi? FAT32    kart ile tekrar dene");
            else {
                notes.scan("/sd",arg,[this](){pauseMs(1);return !cancelled;});
                idx=0;
                if(notes.hits.empty())show(Info,"SD",notes.partial?"Kismi tarama / sonuc yok":"TXT veya MD bulunamadi");
                else if(notes.unique())show(Note,notes.hits[0].path.substr(notes.hits[0].path.rfind('/')+1),notes.preview(0));
                else page=Results;
            }
        }else if(a==Receive) show(Info,"IR / NEC",ir.read(stop));
        else show(Info,"NFC",tags.handle(arg,stop));
        if(cancelled)page=Home;
        busy=false;
    }
    void event(const Event& e){
        if(page==Confirm && ms()>confirmEnd){pending.clear();page=Home;}
        if(e.a==Side){
            pending.clear();
            if(page==Note)page=Results;
            else if(page==Home)page=Menu;
            else page=Home;
            return;
        }
        if(e.a==Left || e.a==Right){
            int delta=e.a==Right?1:-1;
            if(page==Menu)item=(item+5+delta)%5;
            else if(page==Results)idx=std::clamp(idx+delta,0,int(notes.hits.size())-1);
            else if(page==Note||page==Info)pos=std::clamp(pos+delta,0,std::max(0,(int(body.size())+24)/25-5));
            else if(page==Home) Application::GetInstance().Schedule([this,delta](){
                auto* codec=Board::GetInstance().GetAudioCodec();
                int v=codec->output_volume(),n=std::clamp(v+delta*5,0,100);
                if(v!=n)codec->SetOutputVolume(n);
                ShowNotification(("SES "+std::to_string(n)).c_str(),1250);
            });
            return;
        }
        if(e.a!=Click){
            if(page!=Confirm)start(e.a,e.arg);
            return;
        }
        switch(page){
            case Home: Application::GetInstance().ToggleChatState();break;
            case Menu:
                if(item==0)start(Find,"");
                else if(item==1)start(Receive,"");
                else if(item==2)start(TagRead,"");
                else if(item==3)start(TagWrite,"NEXUS");
                else page=Home;
                break;
            case Results:show(Note,notes.hits[idx].path.substr(notes.hits[idx].path.rfind('/')+1),notes.preview(idx));break;
            case Confirm:
                if(ms()<confirmEnd){
                    show(Waiting,"NFC / YAZ","Bos etiketi yaklastir");
                    run(TagWrite,pending);
                }
                pending.clear();break;
            case Note:page=Results;break;
            default:page=Home;break;
        }
    }
    void loop(){
        Event e{};
        for(;;){
            if(page==Confirm && ms()>=confirmEnd){page=Home;pending.clear();}
            if(xQueueReceive(queue,&e,pdMS_TO_TICKS(65))==pdTRUE)event(e);
            draw();
        }
    }
public:
    Panel(esp_lcd_panel_handle_t lcd,SemaphoreHandle_t sem):panel(lcd),done(sem){
        width_=320;height_=170;
        canvas.pixels=(uint16_t*)heap_caps_malloc(320*170*2,MALLOC_CAP_SPIRAM|MALLOC_CAP_8BIT);
        stripe=(uint16_t*)heap_caps_malloc(6400,MALLOC_CAP_DMA|MALLOC_CAP_INTERNAL);
        queue=xQueueCreate(10,sizeof(Event));
        ESP_ERROR_CHECK((canvas.pixels&&stripe&&queue&&done)?ESP_OK:ESP_ERR_NO_MEM);
        draw();
    }
    void startTask(){
        auto ok=xTaskCreate([](void* ptr){static_cast<Panel*>(ptr)->loop();},"nexus_ui",10240,this,3,nullptr);
        ESP_ERROR_CHECK(ok==pdPASS?ESP_OK:ESP_ERR_NO_MEM);
    }
    bool post(Action a,const string& text=""){
        if(busy){if(a==Side)cancelled=true;return false;}
        Event e{};e.a=a;
        if(text.size()>=sizeof e.arg)return false;
        memcpy(e.arg,text.data(),text.size());
        return xQueueSend(queue,&e,0)==pdTRUE;
    }
    void SetStatus(const char* s) override {
        std::lock_guard<std::recursive_mutex> guard(lock);
        if(!s)return;
        listening=!strcmp(s,Lang::Strings::LISTENING);speaking=!strcmp(s,Lang::Strings::SPEAKING);
        if(listening)state="DINLIYOR";
        else if(speaking)state="KONUSUYOR";
        else if(!strcmp(s,Lang::Strings::STANDBY))state="HAZIR";
        else if(!strcmp(s,Lang::Strings::CONNECTING))state="BAGLANIYOR";
        else state=ascii(s);
    }
    void SetEmotion(const char* e) override {
        std::lock_guard<std::recursive_mutex> guard(lock);mood=e?e:"neutral";
    }
    void ShowNotification(const char* text,int duration=3000) override {
        std::lock_guard<std::recursive_mutex> guard(lock);
        msg=ascii(text?string(text, strnlen(text,320)):"");msgEnd=ms()+duration;
    }
    void SetChatMessage(const char* role,const char* text) override {
        if(text && *text)ShowNotification(text,role && !strcmp(role,"system")?18000:6500);
    }
    void ClearChatMessages() override {ShowNotification("",0);}
};
}
