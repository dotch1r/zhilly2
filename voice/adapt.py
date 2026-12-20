from pathlib import Path

def edit(path,old,new):
    p=Path(path)
    text=p.read_text()
    if text.count(old)!=1:
        raise ValueError(f"unexpected source in {p}: {old}")
    p.write_text(text.replace(old,new))

kc='main/Kconfig.projbuild'
cm='main/CMakeLists.txt'
edit(kc,'    config BOARD_TYPE_LILYGO_T_CIRCLE_S3','''    config BOARD_TYPE_NEXUS_VOICE
        bool "Nexus Voice 320x170"
        depends on IDF_TARGET_ESP32S3
    config BOARD_TYPE_LILYGO_T_CIRCLE_S3''')
edit(kc,'|| BOARD_TYPE_ESP_SENSAIRSHUTTLE','|| BOARD_TYPE_ESP_SENSAIRSHUTTLE || BOARD_TYPE_NEXUS_VOICE')
edit(cm,'elseif(CONFIG_BOARD_TYPE_LILYGO_T_CIRCLE_S3)','''elseif(CONFIG_BOARD_TYPE_NEXUS_VOICE)
    set(BOARD_TYPE "nexus-voice")
    set(BUILTIN_TEXT_FONT font_puhui_basic_16_4)
    set(BUILTIN_ICON_FONT font_awesome_16_4)
    set(EMOTE_RESOLUTION "320_240")
    set(DEFAULT_EMOJI_COLLECTION twemoji_32)
elseif(CONFIG_BOARD_TYPE_LILYGO_T_CIRCLE_S3)''')
edit('sdkconfig.defaults','CONFIG_BOOTLOADER_SKIP_VALIDATE_ALWAYS=y','CONFIG_BOOTLOADER_SKIP_VALIDATE_ALWAYS=n')
with open('sdkconfig.defaults','a') as f:
    f.write("""
CONFIG_BOARD_TYPE_NEXUS_VOICE=y
CONFIG_LANGUAGE_TR_TR=y
CONFIG_USE_EMOTE_MESSAGE_STYLE=y
CONFIG_FLASH_NONE_ASSETS=y
CONFIG_FATFS_LFN_HEAP=y
CONFIG_FATFS_API_ENCODING_UTF_8=y
CONFIG_FATFS_MAX_LFN=255
CONFIG_WAKE_WORD_DISABLED=y
""")
# Only process conversational events during an active turn. Do not touch system messages.
app='main/application.cc'
edit(app,'        if (strcmp(type->valuestring, "tts") == 0) {','''        if (!cJSON_IsString(type)) return;
        const auto phase = GetDeviceState();
        if (phase != kDeviceStateListening && phase != kDeviceStateSpeaking &&
            (!strcmp(type->valuestring, "stt") || !strcmp(type->valuestring, "tts") ||
             !strcmp(type->valuestring, "llm"))) return;
        if (strcmp(type->valuestring, "tts") == 0) {''')
edit(app,'                    aborted_ = false;\n                    SetDeviceState(kDeviceStateSpeaking);','''                    if (GetDeviceState() != kDeviceStateListening &&
                        GetDeviceState() != kDeviceStateSpeaking) return;
                    aborted_ = false;
                    SetDeviceState(kDeviceStateSpeaking);''')
edit(app,'''                ESP_LOGI(TAG, ">> %s", text->valuestring);
                Schedule([display, message = std::string(text->valuestring)]() {
                    display->SetChatMessage("user", message.c_str());''','''                Schedule([this, display, message = std::string(text->valuestring)]() {
                    if (GetDeviceState() != kDeviceStateListening &&
                        GetDeviceState() != kDeviceStateSpeaking) return;
                    display->SetChatMessage("user", message.c_str());''')
edit(app,'''    } else if (state == kDeviceStateListening) {
        protocol_->CloseAudioChannel();''','''    } else if (state == kDeviceStateListening) {
        SetDeviceState(kDeviceStateIdle);
        protocol_->CloseAudioChannel();''')

edit(cm,'                        esp_driver_spi','''                        esp_driver_spi
                        esp_driver_sdspi
                        esp_driver_rmt
                        fatfs
                        sdmmc''')
edit(app,'    CheckAssetsVersion();','    // Nexus draws its own faces and does not mount an emote partition.')
