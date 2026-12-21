package dev.dotch.zhilly;

import android.media.*;
import android.media.audiofx.*;
import android.os.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.concentus.*;
import okio.ByteString;

/** One session owns the microphone and an ordered, cancellable playback queue. */
final class Voice {
    interface Callback {
        boolean send(ByteString b);
        void error(String s);
        void silence();
    }
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService recorder = Executors.newSingleThreadExecutor();
    private final ExecutorService player = Executors.newSingleThreadExecutor();
    private final Callback callback;
    private final AtomicInteger input = new AtomicInteger(), output = new AtomicInteger();
    private final AtomicInteger pending = new AtomicInteger();
    private volatile float level;
    private volatile boolean closed;
    private AudioTrack track;
    private OpusDecoder decoder;
    private long written;
    int rate = 24000;

    Voice(Callback c) { callback = c; }
    float level() { return level; }

    private void meter(short[] samples,int n) {
        double sum = 0;
        for(int i=0;i<n;i++) sum += (double)samples[i]*samples[i];
        level = (float)Math.min(1, Math.sqrt(sum / Math.max(1,n))/4400);
    }
    void stopMic() { input.incrementAndGet(); level=0; }
    void listen() {
        int gen = input.incrementAndGet();
        recorder.execute(() -> {
            AudioRecord mic=null;
            NoiseSuppressor ns=null;
            AcousticEchoCanceler echo=null;
            try {
                if (gen!=input.get()) return;
                OpusEncoder enc = new OpusEncoder(16000,1,OpusApplication.OPUS_APPLICATION_VOIP);
                enc.setBitrate(24000);
                enc.setComplexity(5);
                int min = AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                    AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,7680));
                if (gen!=input.get()) return;
                try {
                    if(NoiseSuppressor.isAvailable()) {
                        ns=NoiseSuppressor.create(mic.getAudioSessionId());
                        if(ns!=null) ns.setEnabled(true);
                    }
                    if(AcousticEchoCanceler.isAvailable()) {
                        echo=AcousticEchoCanceler.create(mic.getAudioSessionId());
                        if(echo!=null) echo.setEnabled(true);
                    }
                } catch(RuntimeException ignored) {}
                mic.startRecording();
                if (mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException();
                short[] frame = new short[960];
                byte[] packet = new byte[4000];
                int offset=0, silent=0, count=0;
                while (gen==input.get()) {
                    int n=mic.read(frame,offset,frame.length-offset);
                    if(n<=0) throw new IllegalStateException();
                    offset+=n;
                    if(offset!=frame.length) continue;
                    offset=0;
                    meter(frame,960);
                    int bytes=enc.encode(frame,0,960,packet,0,packet.length);
                    if(gen!=input.get()) break;
                    if(!callback.send(ByteString.of(packet,0,bytes))) throw new IllegalStateException();
                    silent = level<0.065f ? silent+1 : 0;
                    if (silent>=250 || ++count>=1500) {
                        main.post(() -> { if(gen==input.get()) callback.silence(); });
                        break;
                    }
                }
            } catch(Exception e) {
                main.post(() -> { if(gen==input.get()) callback.error("Mikrofon başlatılamadı. İzni ve diğer ses uygulamalarını kontrol et."); });
            } finally {
                if(ns!=null) ns.release();
                if(echo!=null) echo.release();
                if(mic!=null) mic.release();
            }
        });
    }
    void play(ByteString bytes) {
        if(closed || bytes.size()==0 || bytes.size()>4096) return;
        int gen=output.get();
        if(pending.incrementAndGet()>1000) {
            pending.decrementAndGet();
            callback.error("Ses kuyruğu doldu.");
            return;
        }
        player.execute(() -> {
            try {
                if(gen!=output.get()) return;
                if(track==null) {
                    decoder=new OpusDecoder(rate,1);
                    int size = AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
                    track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(new AudioFormat.Builder().setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                        .setBufferSizeInBytes(Math.max(size*2,rate/3)).build();
                    track.play();
                }
                short[] pcm=new short[rate*120/1000];
                int n=decoder.decode(bytes.toByteArray(),0,bytes.size(),pcm,0,pcm.length,false);
                meter(pcm,n);
                for(int pos=0; pos<n && gen==output.get();) {
                    int len=track.write(pcm,pos,Math.min(n-pos,rate/50));
                    if(len<=0) throw new IllegalStateException();
                    written+=len;
                    pos+=len;
                }
            } catch(Exception e) {
                main.post(() -> { if(gen==output.get()) callback.error("Yanıt sesi çözülemedi. Sessiz modu deneyebilirsin."); });
            } finally { pending.decrementAndGet(); }
        });
    }
    void drain(Runnable done) {
        int gen=output.get();
        player.execute(() -> {
            long end=SystemClock.elapsedRealtime()+1800;
            while(gen==output.get() && track!=null && (track.getPlaybackHeadPosition() & 0xffffffffL)<written
                    && SystemClock.elapsedRealtime()<end) SystemClock.sleep(15);
            main.post(() -> { if(!closed && gen==output.get()) { level=0; done.run(); } });
        });
    }
    void flush() {
        output.incrementAndGet();
        player.execute(() -> {
            if(track!=null) { track.pause(); track.flush(); track.release(); track=null; }
            written=0; decoder=null; level=0;
        });
    }
    void close() {
        if(closed) return;
        closed=true;
        stopMic(); flush();
        recorder.shutdown(); player.shutdown();
    }
}
