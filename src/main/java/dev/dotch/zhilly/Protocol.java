package dev.dotch.zhilly;

import java.security.SecureRandom;
import java.util.*;
import org.json.*;

final class Protocol {
    static final String OTA = "https://api.tenclass.net/xiaozhi/ota/";

    static JSONObject obj(Object... pairs) {
        JSONObject out = new JSONObject();
        try {
            for (int i=0; i<pairs.length; i+=2) out.put((String)pairs[i], pairs[i+1]);
        } catch (JSONException e) { throw new IllegalArgumentException(e); }
        return out;
    }

    static String newId() {
        byte[] b = new byte[6];
        new SecureRandom().nextBytes(b);
        b[0] = (byte)((b[0] & 0xfc) | 2);
        return String.format(Locale.ROOT, "%02x:%02x:%02x:%02x:%02x:%02x",
                b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    static JSONObject ota(String id, String client) {
        // Same virtual device profile as Zhilly-PC. Never use a hardware MAC.
        return obj("version",2,"language","tr-TR","flash_size",8388608,
            "minimum_free_heap_size",4194304,"mac_address",id,"uuid",client,
            "chip_model_name","esp32s3","application",obj("name","xiaozhi","version","1.0.0"),
            "board",obj("type","m5stack-cardputer","name","m5stack-cardputer"));
    }

    static JSONObject hello() {
        return obj("type","hello","version",1,"transport","websocket","features",obj("mcp",true),
            "audio_params",obj("format","opus","sample_rate",16000,"channels",1,"frame_duration",60));
    }
    static JSONObject listen(String sid, String text) {
        if (text == null) return obj("session_id",sid,"type","listen","state","start","mode","auto");
        return obj("session_id",sid,"type","listen","state","detect","text",text);
    }
    static boolean farewell(String text) {
        String s = text.toLowerCase(new Locale("tr"));
        return s.contains("görüşürüz") || s.contains("hoşça kal") || s.contains("uykuya geç");
    }
    static int rate(JSONObject hello) {
        JSONObject p = hello.optJSONObject("audio_params");
        int rate = p==null ? 24000 : p.optInt("sample_rate",24000);
        return switch(rate) { case 8000,12000,16000,24000,48000 -> rate; default -> 24000; };
    }
}
