package dev.dotch.zhilly;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.io.*;

final class Wake {
    final MainActivity a;
    final Handler ui=new Handler(Looper.getMainLooper());
    final Listener listener=new Listener();
    boolean running,enabled,training;
    AlertDialog record;
    Wake(MainActivity a){this.a=a;}
    static File file(Context c){return new File(c.getFilesDir(),"zhilly.voice");}
    String word(){return a.prefs.getString("wakeName","Zhilly");}
    void enable(){
        if(!file(a).isFile()){choose();return;}
        enabled=true;restart();
    }
    void disable(){enabled=false;stop();if(a.session==null)a.state("idle","Hazır");}
    void stop(){
        listener.stop();ui.removeCallbacksAndMessages(null);running=false;
        if(record!=null && record.isShowing())record.dismiss();
        a.root.setKeepScreenOn(a.session!=null || a.desk);
    }
    void restart(){
        if(!enabled || !a.visible || a.session!=null || training)return;
        listener.stop();ui.removeCallbacksAndMessages(null);
        ui.postDelayed(()->{
            if(!enabled || !a.visible || a.session!=null)return;
            try{
                Keyword k=Keyword.load(file(a));
                running=true;a.state("idle","“"+word()+"” bekleniyor");
                float sensitivity=a.prefs.getFloat("sensitivity",1);
                listener.start(v->k.matches(v,sensitivity),v->{stop();a.begin(null);},()->{
                    disable();a.toast("Mikrofon kullanılamıyor.");
                });
            }catch(IOException e){disable();a.toast("Uyandırma kelimesini tekrar öğret.");}
        },800);
    }
    void choose(){
        EditText name=new EditText(a);name.setText(word());name.setSingleLine();name.setSelectAllOnFocus(true);
        name.setPadding(a.dp(24),a.dp(12),a.dp(24),a.dp(12));
        new AlertDialog.Builder(a).setTitle("Sesini öğret").setView(name)
            .setMessage("Zhilly, Nexus veya seçtiğin ismi üç kez söyleyeceksin. Her örnekten sonra kısa bir ara ver. Ses kaydı saklanmaz. Eşleşme özellikleri bu cihazda kalır.")
            .setNegativeButton("Vazgeç",null).setPositiveButton("Başla",(d,w)->{
                String s=name.getText().toString().trim();
                if(s.isEmpty() || s.length()>24){a.toast("Kısa bir isim yaz.");return;}
                if(!a.permission(true))return;
                Island.off(a);disable();a.finishSession("");training=true;
                Keyword k=new Keyword();
                record=new AlertDialog.Builder(a).setTitle("Uyandırma kelimesi").setMessage("Hazırlanıyor…")
                    .setNegativeButton("İptal",null).create();
                record.setOnDismissListener(x->{training=false;listener.stop();ui.removeCallbacksAndMessages(null);});
                record.show();
                sample(k,s);
            }).show();
    }
    void sample(Keyword k,String name){
        record.setMessage("Örnek "+(k.refs.size()+1)+" / 3\n\nHazır ol…");
        ui.postDelayed(()->{
            if(!training)return;
            listener.start(v->true,v->{
                if(!k.refs.isEmpty() && Keyword.distance(k.refs.get(0),v)>.54){
                    a.toast("Örnekler farklı geldi. Aynı şekilde tekrarla.");sample(k,name);return;
                }
                k.refs.add(v);
                if(k.refs.size()<3){sample(k,name);return;}
                try{
                    k.save(file(a));a.prefs.edit().putString("wakeName",name).apply();
                    record.dismiss();ui.post(this::enable);a.toast("Hazır. “"+name+"” diyebilirsin.");
                }catch(IOException ex){record.dismiss();a.toast("Örnekler kaydedilemedi.");}
            },()->{record.dismiss();a.toast("Mikrofona erişilemedi.");});
            ui.postDelayed(()->{if(training)record.setMessage("Örnek "+(k.refs.size()+1)+" / 3\n\nŞimdi “"+name+"” de ve sus.");},320);
        },680);
    }
}
