package dev.dotch.zhilly;

import static org.junit.Assert.*;
import static dev.dotch.zhilly.Protocol.*;
import org.junit.Test;
import org.concentus.*;
import org.json.JSONObject;

public class ProtocolTest {
    @Test public void virtualDevice() throws Exception {
        String id=newId();
        assertTrue(id.matches("[a-f0-9][26ae](:[a-f0-9]{2}){5}"));
        assertEquals(id,ota(id,"client").getString("mac_address"));
        assertEquals("client",ota(id,"client").getString("uuid"));
    }
    @Test public void messages() throws Exception {
        assertEquals(60,hello().getJSONObject("audio_params").getInt("frame_duration"));
        assertEquals(24000,rate(obj()));
        assertEquals(48000,rate(obj("audio_params",obj("sample_rate",48000))));
        assertEquals("start",listen("1",null).getString("state"));
        assertEquals("detect",listen("1","Merhaba").getString("state"));
        assertTrue(farewell("Görüşürüz!"));
        assertFalse(farewell("Merhaba"));
    }
    @Test public void opusRoundtrip() throws Exception {
        OpusEncoder enc=new OpusEncoder(16000,1,OpusApplication.OPUS_APPLICATION_VOIP);
        enc.setBitrate(24000); enc.setComplexity(5);
        OpusDecoder dec=new OpusDecoder(24000,1);
        short[] mic=new short[960],out=new short[2880];
        byte[] packet=new byte[4000];
        long power=0;
        for(int j=0;j<5;j++){
            for(int i=0;i<960;i++) mic[i]=(short)(7000*Math.sin(2*Math.PI*440*(i+j*960)/16000));
            int len=enc.encode(mic,0,960,packet,0,packet.length);
            assertTrue(len>0);
            assertEquals(1440,dec.decode(packet,0,len,out,0,out.length,false));
            for(int i=0;i<1440;i++) power+=Math.abs(out[i]);
        }
        assertTrue(power>100000);
    }
}
