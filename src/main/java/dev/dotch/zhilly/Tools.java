package dev.dotch.zhilly;

import static dev.dotch.zhilly.Protocol.obj;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.AlarmClock;
import java.util.*;
import org.json.*;

final class Tools {
    final Host a;
    final Context ctx;
    AlertDialog dialog;
    Tools(Host activity){a=activity;ctx=(Context)activity;}
    void dismiss(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    JSONObject tool(String name,String summary,String prop,String type,String help) {
        JSONObject schema=prop==null?obj("type","object","properties",obj()):
            obj("type","object","properties",obj(prop,obj("type",type,"description",help)),
                "required",new JSONArray().put(prop));
        return obj("name",name,"description",summary,"inputSchema",schema);
    }
    JSONArray list(){
        return new JSONArray()
            .put(tool("enter_sleep","Konuşmayı bitir ve bekle.",null,null,null))
            .put(tool("set_emotion","Göz ifadesini değiştir.","emotion","string","happy, sad, angry, surprised, confused, winking, neutral"))
            .put(tool("set_eye_theme","Göz temasını değiştir.","theme","string",String.join(", ",Visor.themes)))
            .put(tool("quiet_mode","Sesli yanıtları kapat veya aç.","enabled","boolean","Sessiz için true"))
            .put(tool("system_info","Pil ve kullanılabilir bellek.",null,null,null))
            .put(tool("add_note","Onayla yerel not ekle.","text","string","Not metni"))
            .put(tool("read_notes","Onayla Zhilly notlarını oku.",null,null,null))
            .put(tool("open_app","Onayla uygulama aç.","app","string","Uygulamanın tam adı"))
            .put(tool("search_web","Onayla tarayıcıda ara.","query","string","Aranacak metin"))
            .put(tool("set_timer","Onayla telefon saatinde zamanlayıcı aç.","seconds","integer","1-86400 saniye"))
            .put(tool("flashlight","Fener aç veya kapat.","enabled","boolean","Açmak için true"))
            .put(tool("brightness","Ekran parlaklığını değiştir.","percent","integer","1-100"))
            .put(tool("media_key","Müzik kontrolü.","action","string","play, pause, previous, next"))
            .put(tool("set_alarm","Yerel saatte alarm kur.","time","string","HH:mm · 24 saat"))
            .put(tool("sms_draft","SMS taslağını aç. Gönderime kullanıcı karar verir.","body","string","Mesaj metni, alıcıyı kullanıcı seçecek"))
            .put(tool("remember","Onayla kalıcı hafızaya ekle.","text","string","Hatırlanacak bilgi"))
            .put(tool("media_volume","Onayla medya ses düzeyini ayarla.","percent","integer","0-100"));
    }
    void handle(Session s, JSONObject p) {
        Object id=p.opt("id"); if(id==null) return;
        String method=p.optString("method");
        JSONObject result;
        switch(method) {
            case "initialize" -> result=obj("protocolVersion","2024-11-05","capabilities",obj("tools",obj()),
                "serverInfo",obj("name","zhilly-android","version","2.0.0"));
            case "tools/list" -> result=obj("tools",list());
            case "tools/call" -> {
                JSONObject params=p.optJSONObject("params");
                if(params==null){respond(s,id,"Eksik parametre.",true);return;}
                JSONObject args=params.optJSONObject("arguments");
                call(s,id,params.optString("name"),args==null?obj():args);return;
            }
            default -> {s.respond(obj("jsonrpc","2.0","id",id,"error",obj("code",-32601,"message","Unknown method")));return;}
        }
        s.respond(obj("jsonrpc","2.0","id",id,"result",result));
    }
    void respond(Session s,Object id,String msg,boolean error) {
        s.respond(obj("jsonrpc","2.0","id",id,"result",obj("content",new JSONArray()
            .put(obj("type","text","text",msg)),"isError",error)));
    }
    interface Operation { String run() throws Exception; }
    void confirm(Session s,Object id,String message,Operation op) {
        if(!a.visible() || dialog!=null && dialog.isShowing()) {respond(s,id,"Onay alınamadı.",true);return;}
        dialog=new AlertDialog.Builder(new android.view.ContextThemeWrapper(ctx,android.R.style.Theme_Material_Dialog_Alert)).setTitle("İzin veriyor musun?").setMessage(message)
            .setNegativeButton("Hayır",(d,i)->respond(s,id,"Kullanıcı reddetti.",true))
            .setOnCancelListener(d->respond(s,id,"İptal edildi.",true))
            .setPositiveButton("Evet",(d,i)->{
                if(s!=a.current() || !a.visible()) return;
                try {respond(s,id,op.run(),false);}
                catch(Exception ex){respond(s,id,"İşlem yapılamadı.",true);android.widget.Toast.makeText(ctx,"İşlem yapılamadı.",0).show();}
            }).create();
        if(a instanceof Island) dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        try{dialog.show();}catch(Exception e){respond(s,id,"Ekran onayı açılamadı.",true);}
    }
    void launch(Intent i){
        if(a instanceof Island)i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }
    void call(Session s,Object id,String name,JSONObject args) {
        String value="Tamam";
        switch(name) {
            case "enter_sleep" -> s.rest();
            case "set_emotion" -> {
                String e=args.optString("emotion");
                if(e.length()<=24) a.emotion(e);
            }
            case "set_eye_theme" -> {
                int n=Arrays.asList(Visor.themes).indexOf(args.optString("theme").toLowerCase(Locale.ROOT));
                if(n<0){respond(s,id,"Geçersiz tema.",true);return;}
                a.skin(n);
            }
            case "quiet_mode" -> a.setQuiet(args.optBoolean("enabled",true));
            case "system_info" -> {
                ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
                ctx.getSystemService(ActivityManager.class).getMemoryInfo(m);
                int battery=ctx.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                value="Pil %"+battery+", kullanılabilir RAM "+m.availMem/1048576+" MB";
            }
            case "add_note" -> {
                String text=args.optString("text").trim();
                if(text.isEmpty() || text.length()>2000) {respond(s,id,"Geçersiz not.",true);return;}
                confirm(s,id,"Notlara eklensin mi?\n\n"+text,()->{
                    String both=(a.prefs().getString("notes","")+"\n"+text).trim();
                    if(both.length()>16000) throw new IllegalArgumentException();
                    a.prefs().edit().putString("notes",both).apply();return "Not kaydedildi.";
                });return;
            }
            case "read_notes" -> {
                confirm(s,id,"Tüm Zhilly notlarını bu yanıt için XiaoZhi sunucusuna gönder?",()->a.prefs().getString("notes",""));return;
            }
            case "set_timer" -> {
                int seconds=args.optInt("seconds",-1);
                if(seconds<1 || seconds>86400) {respond(s,id,"Geçersiz süre.",true);return;}
                confirm(s,id,seconds+" saniyelik zamanlayıcı için Saat uygulamasını aç?",()->{
                    launch(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,seconds));
                    return "Saat açıldı.";
                });return;
            }
            case "open_app" -> {
                String app=args.optString("app").trim();
                confirm(s,id,app+" uygulamasını aç?",()->{
                    PackageManager pm=ctx.getPackageManager();
                    Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                    for(ResolveInfo info:pm.queryIntentActivities(home,0)){
                        if(info.loadLabel(pm).toString().equalsIgnoreCase(app)){
                            launch(home.setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name)));
                            return "Açıldı.";
                        }
                    }
                    throw new ActivityNotFoundException();
                });return;
            }
            case "search_web" -> {
                String q=args.optString("query");
                confirm(s,id,"Tarayıcıda ara?\n\n"+q,()->{
                    launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://duckduckgo.com/?q="+Uri.encode(q))));
                    return "Arama açıldı.";
                });return;
            }
            case "flashlight" -> {
                boolean on=args.optBoolean("enabled");
                confirm(s,id,on?"Fener açılsın mı?":"Fener kapatılsın mı?",()->{
                    if(ctx.checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
                        if(a instanceof MainActivity m)m.requestPermissions(new String[]{android.Manifest.permission.CAMERA},66);
                        return "Kamera izninden sonra tekrar dene.";
                    }
                    Phone.torch(ctx,on);return "Tamam.";
                });return;
            }
            case "brightness" -> {
                int pct=args.optInt("percent",0);
                if(pct<1||pct>100){respond(s,id,"Geçersiz değer.",true);return;}
                confirm(s,id,"Otomatik parlaklığı kapatıp ekranı %"+pct+" yap?",()->Phone.brightness(ctx,pct));return;
            }
            case "media_key" -> {
                String key=args.optString("action");
                confirm(s,id,"Müzik komutu uygulansın mı? "+key,()->{Phone.media(ctx,key);return "Komut gönderildi.";});return;
            }
            case "set_alarm" -> {
                String time=args.optString("time");
                if(!time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")){respond(s,id,"Saat geçersiz.",true);return;}
                confirm(s,id,time+" için saati aç?",()->{launch(Phone.alarm(Integer.parseInt(time.substring(0,2)),Integer.parseInt(time.substring(3))));return "Alarm ekranı açıldı.";});return;
            }
            case "sms_draft" -> {
                String body=args.optString("body");
                confirm(s,id,"Mesajlar’da taslak aç? Alıcıyı sen seçip göndereceksin.\n\n"+body,()->{launch(Phone.draft(body));return "Taslak açıldı.";});return;
            }
            case "remember" -> {
                String text=args.optString("text").trim();
                confirm(s,id,"Hafızaya kaydet? Kişiselleştirme açıksa sonraki sorularla XiaoZhi’ye gider.\n\n"+text,()->{
                    String all=(a.prefs().getString("memory","")+"\n"+text).trim();
                    if(text.isEmpty() || all.length()>1400)throw new IllegalArgumentException();
                    a.prefs().edit().putString("memory",all).apply();return "Kaydedildi.";
                });return;
            }
            case "media_volume" -> {
                int percent=args.optInt("percent",-1);
                if(percent<0 || percent>100) {respond(s,id,"Geçersiz düzey.",true);return;}
                confirm(s,id,"Medya sesi %"+percent+" olsun mu?",()->{
                    AudioManager m=ctx.getSystemService(AudioManager.class);
                    m.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(m.getStreamMaxVolume(AudioManager.STREAM_MUSIC)*percent/100f),AudioManager.FLAG_SHOW_UI);
                    return "Ses ayarlandı.";
                });return;
            }
            default -> {respond(s,id,"Araç desteklenmiyor.",true);return;}
        }
        respond(s,id,value,false);
    }
}
