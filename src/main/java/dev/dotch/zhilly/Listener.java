package dev.dotch.zhilly;

import android.media.*;
import android.os.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Segments short utterances using adaptive noise floor and 20 ms blocks. */
final class Listener {
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile int generation;
    void stop(){generation++;}
    void start(Predicate<float[][]> match,Consumer<float[][]> found,Runnable fail){
        int g=++generation;
        worker.execute(()->{
            if(generation!=g) return;
            AudioRecord r=null;
            try{
                int min=AudioRecord.getMinBufferSize(16000,16,2);
                r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,16,2,Math.max(12800,min*2));
                r.startRecording();
                if(r.getRecordingState()!=3) throw new IllegalStateException();
                short[] data=new short[40000],frame=new short[320],prev=new short[320];
                int n=0,silence=0,frames=0;
                double floor=70;
                boolean longSpeech=false;
                while(generation==g){
                    int size=r.read(frame,0,320);
                    if(size!=320)throw new IllegalStateException();
                    double sum=0;for(short v:frame)sum+=(double)v*v;
                    double rms=Math.sqrt(sum/320);
                    if(frames++<8){floor=Math.min(700,.65*floor+.35*rms);continue;}
                    boolean loud=rms>Math.max(135,Math.min(2600,floor*2.7));
                    if(n==0 && !loud) floor=.96*floor+.04*rms;
                    if(n==0 && loud){System.arraycopy(prev,0,data,0,320);n=320;}
                    if(n>0){
                        if(n+320<=data.length){System.arraycopy(frame,0,data,n,320);n+=320;}
                        else longSpeech=true;
                        silence=loud?0:silence+1;
                        if(silence>=12){
                            int end=n-320*10;
                            if(end>=3520 && end<36500 && !longSpeech){
                                float[][] v=Keyword.extract(data,end);
                                if(match.test(v)){
                                    main.post(()->{if(g==generation)found.accept(v);});
                                    break;
                                }
                            }
                            longSpeech=false;n=0;silence=0;
                        }
                    }
                    System.arraycopy(frame,0,prev,0,320);
                }
            }catch(Exception e){main.post(()->{if(g==generation)fail.run();});}
            finally{if(r!=null)r.release();}
        });
    }
}
