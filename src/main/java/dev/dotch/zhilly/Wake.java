package dev.dotch.zhilly;

import android.content.Intent;
import android.os.*;
import android.speech.*;
import java.util.*;

final class Wake implements RecognitionListener {
    final MainActivity a;
    final Handler ui=new Handler(Looper.getMainLooper());
    SpeechRecognizer recognizer;
    boolean enabled, running;
    int failures;
    Wake(MainActivity activity) { a=activity; }

    void enable() {
        if(Build.VERSION.SDK_INT<31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(a)) {
            a.toast("Cihazda çevrimdışı ses tanıma yok. Gözlere dokunarak başlatabilirsin."); return;
        }
        enabled=true; failures=0; restart();
        a.toast("Uygulama ön plandayken “Zilli” diyebilirsin.");
    }
    void disable() { enabled=false;stop();if(a.session==null) a.state("idle","Hazır"); }
    void stop() {
        ui.removeCallbacksAndMessages(null);
        running=false;
        if(recognizer!=null) { recognizer.cancel();recognizer.destroy();recognizer=null; }
        a.root.setKeepScreenOn(a.session!=null);
    }
    void restart() {
        if(!enabled || !a.visible || a.session!=null || Build.VERSION.SDK_INT<31) return;
        ui.removeCallbacksAndMessages(null);
        ui.postDelayed(()->{
            if(!enabled || !a.visible || a.session!=null) return;
            try {
                if(recognizer==null) {
                    recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(a);
                    recognizer.setRecognitionListener(this);
                }
                running=true;
                a.state("idle","“Zilli” bekleniyor");
                recognizer.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR")
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM));
            } catch(Exception e){ unavailable(); }
        },650);
    }
    void unavailable(){disable();a.toast("Çevrimdışı Türkçe tanıma kullanılamıyor.");}
    boolean detected(Bundle b) {
        if(!running || b==null || !a.visible || a.session!=null) return false;
        ArrayList<String> words=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if(words!=null) for(String s:words) {
            if(s.toLowerCase(new Locale("tr")).matches(".*\\b(zilli|zhilly|zili)\\b.*")){
                stop(); a.begin(null); return true;
            }
        }
        return false;
    }
    public void onReadyForSpeech(Bundle b) {}
    public void onBeginningOfSpeech() {}
    public void onRmsChanged(float v) {}
    public void onBufferReceived(byte[] b) {}
    public void onEndOfSpeech() {}
    public void onError(int code) {
        if(!running) return;
        running=false;
        if(code!=SpeechRecognizer.ERROR_NO_MATCH && code!=SpeechRecognizer.ERROR_SPEECH_TIMEOUT && ++failures>=3) unavailable();
        else restart();
    }
    public void onResults(Bundle b) { if(running && !detected(b)) { failures=0;running=false;restart(); } }
    public void onPartialResults(Bundle b) {detected(b);}
    public void onEvent(int n,Bundle b) {}
}
