// NEXUS Voice for the 320x170 T-Embed CC1101 Plus.
#include "wifi_board.h"
#include "application.h"
#include "audio/codecs/no_audio_codec.h"
#include "board.h"
#include "mcp_server.h"
#include "button.h"
#include "knob.h"
#include "backlight.h"
#include "driver/gpio.h"
#include "driver/spi_master.h"
#include "esp_lcd_panel_io.h"
#include "esp_lcd_panel_ops.h"
#include "esp_lcd_panel_vendor.h"
#include "esp_timer.h"
#include "Panel.hpp"

class NexusVoice final : public WifiBoard {
    Button center_{GPIO_NUM_0};
    Button power_{GPIO_NUM_6};
    Knob dial_{GPIO_NUM_4, GPIO_NUM_5};
    nv::Panel* display_ = nullptr;
    Backlight* light_ = nullptr;
    int64_t last_press_ = -200000;
    void screen() {
        spi_bus_config_t bus{};
        bus.mosi_io_num = 9;
        bus.miso_io_num = 10;
        bus.sclk_io_num = 11;
        bus.quadwp_io_num = bus.quadhd_io_num = -1;
        bus.max_transfer_sz = 320 * 170 * 2;
        ESP_ERROR_CHECK(spi_bus_initialize(SPI2_HOST, &bus, SPI_DMA_CH_AUTO));
        esp_lcd_panel_io_handle_t io = nullptr;
        esp_lcd_panel_io_spi_config_t link{};
        link.cs_gpio_num = 41;
        link.dc_gpio_num = 16;
        link.pclk_hz = 26000000;
        auto sem=xSemaphoreCreateBinary();
        ESP_ERROR_CHECK(sem?ESP_OK:ESP_ERR_NO_MEM);
        link.user_ctx=sem;
        link.on_color_trans_done=[](esp_lcd_panel_io_handle_t,esp_lcd_panel_io_event_data_t*,void* user)->bool{
            BaseType_t wake=pdFALSE;
            xSemaphoreGiveFromISR(static_cast<SemaphoreHandle_t>(user),&wake);
            return wake==pdTRUE;
        };
        link.trans_queue_depth = 10;
        link.lcd_cmd_bits = link.lcd_param_bits = 8;
        ESP_ERROR_CHECK(esp_lcd_new_panel_io_spi(SPI2_HOST, &link, &io));
        esp_lcd_panel_handle_t panel = nullptr;
        esp_lcd_panel_dev_config_t cfg{};
        cfg.reset_gpio_num = -1;
        cfg.rgb_ele_order = LCD_RGB_ELEMENT_ORDER_RGB;
        cfg.bits_per_pixel = 16;
        ESP_ERROR_CHECK(esp_lcd_new_panel_st7789(io, &cfg, &panel));
        ESP_ERROR_CHECK(esp_lcd_panel_reset(panel));
        ESP_ERROR_CHECK(esp_lcd_panel_init(panel));
        ESP_ERROR_CHECK(esp_lcd_panel_invert_color(panel,true));
        ESP_ERROR_CHECK(esp_lcd_panel_set_gap(panel,0,35));
        ESP_ERROR_CHECK(esp_lcd_panel_swap_xy(panel,true));
        ESP_ERROR_CHECK(esp_lcd_panel_mirror(panel,false,true));
        ESP_ERROR_CHECK(esp_lcd_panel_disp_on_off(panel,true));
        light_ = new nv::PulseLight();
        display_ = new nv::Panel(panel,sem);
    }
    void tools(){
        auto& m=McpServer::GetInstance();
        m.AddTool("self.notes.search","Find a .txt or .md note by approximate filename in SD subfolders. Show matches locally. Do not claim a result without checking the screen.",
            PropertyList({Property("name",kPropertyTypeString)}),
            [this](const PropertyList& p)->ReturnValue{
                return display_->post(nv::Find,p["name"].value<std::string>()) ? std::string("Arama ekranda baslatildi") : std::string("Ekran mesgul");
            });
        m.AddTool("self.remote.read_nec","Display the next NEC television remote key locally for ten seconds.",PropertyList(),
            [this](const PropertyList&)->ReturnValue{return display_->post(nv::Receive);});
        m.AddTool("self.tag.read_note","Display a personal NFC NTAG21x text note on this screen. Does not return tag contents.",PropertyList(),
            [this](const PropertyList&)->ReturnValue{return display_->post(nv::TagRead);});
        m.AddTool("self.tag.prepare_note","Request a short NFC text note on a blank personal tag. Requires physical confirmation. Never claim it has been written.",
            PropertyList({Property("text",kPropertyTypeString)}),
            [this](const PropertyList& p)->ReturnValue{
                auto text=p["text"].value<std::string>();
                if(text.empty()||text.size()>96)return std::string("Metin 1-96 bayt olmali");
                return display_->post(nv::TagWrite,text)?std::string("Yazilmadi. Ekranda fiziksel onay gerekiyor."):std::string("Ekran mesgul");
            });
    }
public:
    NexusVoice() {
        for (gpio_num_t pin : {GPIO_NUM_13, GPIO_NUM_12, GPIO_NUM_41, GPIO_NUM_15}) {
            ESP_ERROR_CHECK(gpio_set_direction(pin,GPIO_MODE_OUTPUT));
            ESP_ERROR_CHECK(gpio_set_level(pin,1));
        }
        vTaskDelay(pdMS_TO_TICKS(100));
        screen();
        tools();
        display_->startTask();
        center_.OnPressDown([this]() {
            const auto now = esp_timer_get_time();
            if (now - last_press_ < 160000) return;
            last_press_ = now;
            display_->post(nv::Click);
        });
        power_.OnClick([this](){display_->post(nv::Side);});
        power_.OnLongPress([this](){ EnterWifiConfigMode(); });
        dial_.OnRotate([this](bool right){display_->post(right?nv::Right:nv::Left);});
    }
    Display* GetDisplay() override { return display_; }
    Backlight* GetBacklight() override { return light_; }
    AudioCodec* GetAudioCodec() override {
        static NoAudioCodecSimplexPdm audio(16000,24000,GPIO_NUM_46,GPIO_NUM_40,
                                           GPIO_NUM_7,GPIO_NUM_39,GPIO_NUM_42);
        return &audio;
    }
};
DECLARE_BOARD(NexusVoice)
