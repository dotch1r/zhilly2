package dev.dotch.zhilly;

import android.app.*;
import android.content.*;
import android.os.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import android.text.*;
import java.util.*;

final class Studio {
    final MainActivity a;
    boolean overlay,background,waiting;
    Studio(MainActivity a){this.a=a;}
    void settings(){
        String[] items={"Göz teması  ·  "+Visor.themes[a.face.theme],"Masaüstü robot modu",
            "Sesle uyandır  ·  "+(a.wake.enabled?a.wake.word():"Kapalı"),
            "Ada ve arka plan","Hafıza ve karakter","Sürekli sohbet  ·  "+(a.continuous?"Açık":"Kapalı"),
            "Kullanım ve gizlilik","Lisanslar","Eşleştirmeyi sıfırla"};
        new AlertDialog.Builder(a).setTitle("Ayarlar").setItems(items,(d,i)->{
            switch(i){
                case 0 -> new AlertDialog.Builder(a).setTitle("Göz teması").setSingleChoiceItems(Visor.themes,a.face.theme,
                    (dialog,n)->{a.skin(n);dialog.dismiss();}).show();
                case 1 -> a.desktop(true);
                case 2 -> wake();
                case 3 -> island();
                case 4 -> profile();
                case 5 -> {
                    a.continuous=!a.continuous;a.prefs.edit().putBoolean("continuous",a.continuous).apply();
                    a.toast(a.continuous?"Yanıt bitince tekrar dinler.":"Tek yanıttan sonra durur.");
                }
                case 6 -> a.info("Zhilly 2","Bağlan ile başla. İlk kodu xiaozhi.me → Agents → Add Device ekranına gir. Türkçe ses ve MCP’yi oradan seç.\n\nSesin ve mesajların XiaoZhi’de işlenir. Sessiz yalnızca yanıt sesini kapatır. Bitir, sohbeti sonlandırır. Sesle uyandırmayı ayrıca kapat.\n\nAda açıkken uygulamadan çık. Sürükleyerek taşı, çift dokunarak konuş, basılı tutarak geri dön. Ada ve arka planı tamamen durdurmak için bildirimi kullan.\n\nGör ile dosyaları cihazda incele. Sadece onayladığın metin gönderilir. Karakter ve hafıza açıksa sorularına kişiselleştirme bilgisi eklenir. Çeviri modu her cümleden sonra çalışır. Oturum sonlanınca kapanır.");
                case 7 -> a.info("Lisanslar","Zhilly-PC · sacriphanius\nAndroid · dotch1r/zhilly2 · GPLv3\nGoogle ML Kit · Görüntü etiketleme ve metin tanıma\nhttps://developers.google.com/ml-kit/terms\n"+a.asset("Concentus.txt")+a.asset("COPYING.txt")+a.asset("Apache.txt"));
                case 8 -> new AlertDialog.Builder(a).setMessage("Yeni kimlik üretilecek. Eski cihaz XiaoZhi hesabında kalır.")
                    .setPositiveButton("Sıfırla",(x,y)->{Island.off(a);a.wake.disable();a.finishSession("");a.prefs.edit().remove("device").remove("client").remove("paired").apply();a.recreate();})
                    .setNegativeButton("Vazgeç",null).show();
            }
        }).show();
    }
    void wake(){
        String[] items={a.wake.enabled?"Ön planda dinlemeyi kapat":"Ön planda dinle","Kelime öğret  ·  "+a.wake.word(),
            "Hassasiyet","Arka planda dinle","Ses örneklerini sil"};
        new AlertDialog.Builder(a).setTitle("Sesle uyandır").setItems(items,(d,i)->{
            switch(i){
                case 0 -> {if(a.wake.enabled)a.wake.disable();else if(a.permission(true))a.wake.enable();}
                case 1 -> {if(a.permission(true))a.wake.choose();}
                case 2 -> new AlertDialog.Builder(a).setTitle("Hassasiyet")
                    .setItems(new String[]{"Düşük · yanlış uyanmayı azalt","Dengeli","Yüksek · daha kolay uyan"},(x,n)->{
                        a.prefs.edit().putFloat("sensitivity",new float[]{.78f,1f,1.24f}[n]).apply();a.wake.restart();
                    }).show();
                case 3 -> island();
                case 4 -> {Island.off(a);a.wake.disable();Wake.file(a).delete();a.prefs.edit().remove("wakeName").apply();a.toast("Örnekler silindi.");}
            }
        }).show();
    }
    void island(){
        if(Island.live!=null){
            new AlertDialog.Builder(a).setTitle("Arka plan açık").setMessage("Ana ekrana dönünce seçtiğin mod çalışacak. Bildirimden de durdurabilirsin.")
                .setPositiveButton("Durdur",(d,i)->{Island.off(a);a.wake.disable();}).setNegativeButton("Kalsın",null).show();return;
        }
        new AlertDialog.Builder(a).setTitle("Yüzen asistan")
            .setItems(new String[]{"Sadece ada · çift dokun ve konuş","Ada ve sesle uyandırma","Sadece arka planda uyandırma"},(d,i)->{
                overlay=i!=2;background=i!=0;
                if(background && !Wake.file(a).isFile()){
                    a.info("Önce kelimeyi öğret","Ayarlar → Sesle uyandır → Kelime öğret ile üç örnek kaydet. Sonra Ada’yı yeniden aç.");return;
                }
                new AlertDialog.Builder(a).setTitle("Arka planda çalıştır?")
                    .setMessage((background?"Mikrofon arka planda uyandırma kelimesini cihazda dinler. Eşleşme sonrası konuşman XiaoZhi’ye iletilir. Bu seçenek pil tüketir.":"Mikrofon çift dokunduğunda sohbete başlar.")+
                        (overlay?"\n\nAda diğer uygulamaların üstünde görünür. Uzun basarak Zhilly’ye dön.":"")+
                        "\n\nBildirimden durdurabilirsin. Kilitliyken yeni sohbet başlamaz.")
                    .setNegativeButton("İptal",null).setPositiveButton("Etkinleştir",(x,y)->permissions()).show();
            }).show();
    }
    void permissions(){
        ArrayList<String> list=new ArrayList<>();
        if(a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0)list.add(android.Manifest.permission.RECORD_AUDIO);
        if(Build.VERSION.SDK_INT>=33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)
            list.add(android.Manifest.permission.POST_NOTIFICATIONS);
        if(list.isEmpty())launch();else a.requestPermissions(list.toArray(new String[0]),73);
    }
    void launch(){
        if(a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){a.toast("Mikrofon izni gerekli.");return;}
        if(!a.visible){a.root.postDelayed(()->{if(a.visible)launch();},450);return;}
        if(overlay && !Settings.canDrawOverlays(a)){
            waiting=true;a.open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+a.getPackageName())));return;
        }
        try{
            a.startForegroundService(new Intent(a,Island.class).putExtra("bubble",overlay).putExtra("wake",background));
            if(background)a.wake.enable();
            a.toast("Hazır. Ana ekrana dönebilirsin.");
        }catch(Exception e){a.toast("Arka plan servisi başlatılamadı.");}
    }
    void resume(){
        if(waiting){waiting=false;if(Settings.canDrawOverlays(a))a.root.post(this::launch);else a.toast("Üstte gösterme izni verilmedi.");}
    }
    void profile(){
        LinearLayout box=a.row(true);box.setPadding(a.dp(22),a.dp(8),a.dp(22),0);
        ScrollView scroll=new ScrollView(a);scroll.addView(box);
        EditText style=new EditText(a);style.setHint("Örn. kısa, esprili ve Türkçe konuş");style.setMaxLines(3);
        style.setText(a.prefs.getString("style",""));style.setFilters(new InputFilter[]{new InputFilter.LengthFilter(400)});
        EditText memory=new EditText(a);memory.setHint("Hatırlamasını istediklerin");memory.setMinLines(3);memory.setMaxLines(7);
        memory.setText(a.prefs.getString("memory",""));memory.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1400)});
        CheckBox share=new CheckBox(a);share.setText("Hafızayı sorulara ekle");share.setChecked(a.prefs.getBoolean("shareMemory",false));
        a.add(box,a.label("Konuşma tarzı",15,MainActivity.WHITE,true),-1,-2,0,0);
        a.add(box,style,-1,-2,0,5);a.add(box,memory,-1,-2,0,10);a.add(box,share,-1,-2,0,4);
        a.add(box,a.label("Tarz ve seçersen hafıza XiaoZhi’ye gönderilir. Gizli bilgi yazma. Alanları boşaltıp kaydederek silebilirsin.",13,MainActivity.MUTED,false),-1,-2,0,4);
        new AlertDialog.Builder(a).setTitle("Hafıza ve karakter").setView(scroll).setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet",(d,i)->a.prefs.edit().putString("style",style.getText().toString().trim())
                .putString("memory",memory.getText().toString().trim()).putBoolean("shareMemory",share.isChecked()).apply()).show();
    }
    void translate(){
        String[] languages={"Türkçe","İngilizce","Almanca","Fransızca","İspanyolca","Arapça","Rusça","Japonca"};
        new AlertDialog.Builder(a).setTitle("Canlı çeviri · hedef dil").setItems(languages,(d,n)->{
            a.finishSession("");a.lang=languages[n];String text=a.input.getText().toString().trim();a.input.setText("");
            a.begin(text.isEmpty()?null:text);
        }).show();
    }
}
