#pragma once
#include "Records.hpp"
#include "esp_vfs_fat.h"
#include "sdmmc_cmd.h"
#include "driver/sdspi_host.h"
#include "driver/i2c_master.h"
#include "driver/rmt_rx.h"
#include "freertos/queue.h"
#include "esp_timer.h"

namespace nv {
inline int64_t ms(){return esp_timer_get_time()/1000;}
inline void pauseMs(int n){vTaskDelay(pdMS_TO_TICKS(n)+1);}
struct Storage {
    sdmmc_card_t* card=nullptr;
    bool mount(){
        if(card) {
            DIR* d=opendir("/sd");
            if(d){closedir(d);return true;}
            esp_vfs_fat_sdcard_unmount("/sd",card);card=nullptr;
        }
        sdmmc_host_t host=SDSPI_HOST_DEFAULT();
        host.slot=SPI2_HOST;host.max_freq_khz=10000;
        sdspi_device_config_t slot=SDSPI_DEVICE_CONFIG_DEFAULT();
        slot.host_id=SPI2_HOST;slot.gpio_cs=GPIO_NUM_13;
        esp_vfs_fat_mount_config_t config{};
        config.format_if_mount_failed=false;config.max_files=4;
        return esp_vfs_fat_sdspi_mount("/sd",&host,&slot,&config,&card)==ESP_OK;
    }
};
class Infrared {
    rmt_channel_handle_t rx=nullptr;
    QueueHandle_t queue=nullptr;
    rmt_symbol_word_t symbols[80]{};
    static bool received(rmt_channel_handle_t,const rmt_rx_done_event_data_t* e,void* ctx){
        BaseType_t wake=pdFALSE;
        xQueueSendFromISR(static_cast<Infrared*>(ctx)->queue,&e->num_symbols,&wake);
        return wake==pdTRUE;
    }
    bool setup(){
        if(rx)return true;
        if(!queue)queue=xQueueCreate(1,sizeof(size_t));
        if(!queue)return false;
        rmt_rx_channel_config_t cfg{};
        cfg.gpio_num=GPIO_NUM_1;cfg.clk_src=RMT_CLK_SRC_DEFAULT;
        cfg.resolution_hz=1000000;cfg.mem_block_symbols=64;
        if(rmt_new_rx_channel(&cfg,&rx)!=ESP_OK){rx=nullptr;return false;}
        rmt_rx_event_callbacks_t cb{};cb.on_recv_done=received;
        if(rmt_rx_register_event_callbacks(rx,&cb,this)!=ESP_OK) {
            rmt_del_channel(rx);rx=nullptr;return false;
        }
        return true;
    }
public:
    template<class Stop> string read(Stop stop){
        if(!setup()||rmt_enable(rx)!=ESP_OK)return "IR alici baslamadi";
        xQueueReset(queue);
        rmt_receive_config_t cfg{};
        cfg.signal_range_min_ns=85000;
        cfg.signal_range_max_ns=14000000;
        auto until=ms()+10000;
        string result="IR sinyali yok";
        while(!stop()&&ms()<until){
            if(rmt_receive(rx,symbols,sizeof(symbols),&cfg)!=ESP_OK){result="IR okuma hatasi";break;}
            size_t count=0;
            while(!stop()&&ms()<until && xQueueReceive(queue,&count,pdMS_TO_TICKS(60))!=pdTRUE){}
            if(count==0)break;
            vector<int> pulses;
            for(size_t i=0;i<count && i<80;i++){
                pulses.push_back(int(symbols[i].duration0));pulses.push_back(int(symbols[i].duration1));
            }
            string msg=decodeNec(pulses);
            if(!msg.empty()){result=msg;break;}
            if(count>4)result="IR algilandi. NEC degil";
        }
        rmt_disable(rx);
        return result;
    }
};
class TagReader {
    i2c_master_bus_handle_t bus=nullptr;
    i2c_master_dev_handle_t dev=nullptr;
    bool waitReady(int timeout) {
        int64_t end=ms()+timeout;
        do {
            uint8_t v=0;
            if(i2c_master_receive(dev,&v,1,60)==ESP_OK && (v&1u))return true;
            pauseMs(10);
        }while(ms()<end);
        return false;
    }
    bool command(const Bytes& args,Bytes& reply,int timeout=600){
        uint8_t n=uint8_t(args.size()+1);
        Bytes tx={0,0,255,n,uint8_t(0-n),0xd4};
        uint8_t sum=0xd4;
        for(auto byte:args){tx.push_back(byte);sum+=byte;}
        tx.push_back(uint8_t(0-sum));tx.push_back(0);
        if(i2c_master_transmit(dev,tx.data(),tx.size(),120)!=ESP_OK||!waitReady(220))return false;
        uint8_t ack[7]{};
        const uint8_t pattern[]={0,0,255,0,255,0};
        if(i2c_master_receive(dev,ack,7,110)!=ESP_OK||memcmp(ack+1,pattern,6)!=0||!waitReady(timeout))return false;
        uint8_t rx[48]{};
        if(i2c_master_receive(dev,rx,sizeof rx,130)!=ESP_OK || !(rx[0]&1))return false;
        unsigned len=rx[4];
        if(rx[1]||rx[2]||rx[3]!=255||len<2||len+8>sizeof rx||uint8_t(len+rx[5])!=0||
           rx[6]!=0xd5||rx[7]!=args[0]+1)return false;
        sum=0;
        for(unsigned i=6;i<=6+len;i++)sum+=rx[i];
        if(sum)return false;
        reply.assign(rx+8,rx+6+len);
        return true;
    }
    bool setup(){
        if(!bus){
            i2c_master_bus_config_t c{};
            c.i2c_port=I2C_NUM_0;c.sda_io_num=GPIO_NUM_8;c.scl_io_num=GPIO_NUM_18;
            c.clk_source=I2C_CLK_SRC_DEFAULT;c.glitch_ignore_cnt=7;c.flags.enable_internal_pullup=1;
            if(i2c_new_master_bus(&c,&bus)!=ESP_OK)return false;
        }
        if(!dev){
            i2c_device_config_t cfg{};cfg.dev_addr_length=I2C_ADDR_BIT_LEN_7;
            cfg.device_address=0x24;cfg.scl_speed_hz=100000;
            if(i2c_master_bus_add_device(bus,&cfg,&dev)!=ESP_OK)return false;
        }
        gpio_set_direction(GPIO_NUM_45,GPIO_MODE_OUTPUT);
        gpio_set_level(GPIO_NUM_45,0);pauseMs(20);gpio_set_level(GPIO_NUM_45,1);pauseMs(115);
        Bytes r;
        return command({0x14,1,0x14,1},r) && command({0x32,5,0xff,1,2},r);
    }
    bool pages(uint8_t page,Bytes& data){
        Bytes r;
        if(!command({0x40,1,0x30,page},r)||r.size()!=17||r[0])return false;
        data.assign(r.begin()+1,r.end());return true;
    }
    bool writePage(uint8_t page,const uint8_t* b){
        if(page<4||page>30)return false;
        Bytes r;
        return command({0x40,1,0xa2,page,b[0],b[1],b[2],b[3]},r) && !r.empty() && !r[0];
    }
public:
    template<class Stop> string handle(const string& text,Stop stop) {
        if(!setup()) return "PN532 baslamadi";
        auto until=ms()+10000;
        bool found=false;
        Bytes r;
        while(!stop()&&ms()<until){
            if(!command({0x4a,1,0},r,1400))return "PN532 yanit vermedi";
            if(r.size()>=6 && r[0]==1 && r[1]==1){
                if(r[4]!=0 || r[5]!=7) return "Yalniz NTAG21x metin";
                found=true;break;
            }
            pauseMs(45);
        }
        if(!found||stop())return "Etiket bulunamadi";
        Bytes cc;
        if(!pages(3,cc)||cc[0]!=0xe1||cc[1]!=0x10||(cc[2]!=0x12&&cc[2]!=0x3e&&cc[2]!=0x6d))
            return "Uyumlu NTAG bulunamadi";
        if(cc[3]!=0 && !text.empty()) return "Etiket yazmaya kapali";
        const unsigned cap=unsigned(cc[2])*8u;
        Bytes data,block;
        for(unsigned i=0;i<cap;i+=16){
            if(stop()||!pages(4+i/4,block))return "Etiket okunamadi";
            data.insert(data.end(),block.begin(),block.end());
        }
        data.resize(cap);
        if(text.empty())return readRecord(data);
        if(!emptyTag(data))return "Dolu etiket. Yazilmadi";
        auto msg=textRecord(text);
        if(msg.empty()||msg.size()>cap||stop())return "Yazilmadi";
        // Publish the TLV length only after the payload is on the tag.
        const uint8_t blank[4]={3,0,0xfe,0};
        if(!writePage(4,blank))return "Yazma hatasi";
        for(size_t i=4;i<msg.size();i+=4)
            if(!writePage(4+i/4,&msg[i]))return "Eksik yazim";
        if(!writePage(4,msg.data()))return "Yazma bitmedi";
        for(size_t i=0;i<msg.size();i+=16){
            size_t count=std::min<size_t>(16,msg.size()-i);
            if(!pages(4+i/4,block)||memcmp(&msg[i],block.data(),count))return "Dogrulama hatasi";
        }
        return "Yazildi ve dogrulandi";
    }
};
}
