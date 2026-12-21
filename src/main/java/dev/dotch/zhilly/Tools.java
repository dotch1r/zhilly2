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
    final MainActivity a;
    AlertDialog dialog;
    Tools(MainActivity activity){a=activity;}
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
            .put(tool("media_volume","Onayla medya ses düzeyini ayarla.","percent","integer","0-100"));
    }
    void handle(Session s, JSONObject p) {
        Object id=p.opt("id"); if(id==null) return;
        String method=p.optString("method");
        JSONObject result;
        switch(method) {
            case "initialize" -> result=obj("protocolVersion","2024-11-05","capabilities",obj("tools",obj()),
                "serverInfo",obj("name","zhilly-android","version","1.0.0"));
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
        if(!a.visible || dialog!=null && dialog.isShowing()) {respond(s,id,"Onay alınamadı.",true);return;}
        dialog=new AlertDialog.Builder(a).setTitle("İzin veriyor musun?").setMessage(message)
            .setNegativeButton("Hayır",(d,i)->respond(s,id,"Kullanıcı reddetti.",true))
            .setOnCancelListener(d->respond(s,id,"İptal edildi.",true))
            .setPositiveButton("Evet",(d,i)->{
                if(s!=a.session || !a.visible) return;
                try {respond(s,id,op.run(),false);}
                catch(Exception ex){respond(s,id,"İşlem yapılamadı.",true);a.toast("İşlem yapılamadı.");}
            }).show();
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
                a.getSystemService(ActivityManager.class).getMemoryInfo(m);
                int battery=a.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                value="Pil %"+battery+", kullanılabilir RAM "+m.availMem/1048576+" MB";
            }
            case "add_note" -> {
                String text=args.optString("text").trim();
                if(text.isEmpty() || text.length()>2000) {respond(s,id,"Geçersiz not.",true);return;}
                confirm(s,id,"Notlara eklensin mi?\n\n"+text,()->{
                    String both=(a.prefs.getString("notes","")+"\n"+text).trim();
                    if(both.length()>16000) throw new IllegalArgumentException();
                    a.prefs.edit().putString("notes",both).apply();return "Not kaydedildi.";
                });return;
            }
            case "read_notes" -> {
                confirm(s,id,"Tüm Zhilly notlarını bu yanıt için XiaoZhi sunucusuna gönder?",()->a.prefs.getString("notes",""));return;
            }
            case "set_timer" -> {
                int seconds=args.optInt("seconds",-1);
                if(seconds<1 || seconds>86400) {respond(s,id,"Geçersiz süre.",true);return;}
                confirm(s,id,seconds+" saniyelik zamanlayıcı için Saat uygulamasını aç?",()->{
                    a.startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,seconds));
                    return "Saat açıldı.";
                });return;
            }
            case "open_app" -> {
                String app=args.optString("app").trim();
                confirm(s,id,app+" uygulamasını aç?",()->{
                    PackageManager pm=a.getPackageManager();
                    Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                    for(ResolveInfo info:pm.queryIntentActivities(home,0)){
                        if(info.loadLabel(pm).toString().equalsIgnoreCase(app)){
                            a.startActivity(home.setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name)));
                            return "Açıldı.";
                        }
                    }
                    throw new ActivityNotFoundException();
                });return;
            }
            case "search_web" -> {
                String q=args.optString("query");
                confirm(s,id,"Tarayıcıda ara?\n\n"+q,()->{
                    a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://duckduckgo.com/?q="+Uri.encode(q))));
                    return "Arama açıldı.";
                });return;
            }
            case "media_volume" -> {
                int percent=args.optInt("percent",-1);
                if(percent<0 || percent>100) {respond(s,id,"Geçersiz düzey.",true);return;}
                confirm(s,id,"Medya sesi %"+percent+" olsun mu?",()->{
                    AudioManager m=a.getSystemService(AudioManager.class);
                    m.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(m.getStreamMaxVolume(AudioManager.STREAM_MUSIC)*percent/100f),AudioManager.FLAG_SHOW_UI);
                    return "Ses ayarlandı.";
                });return;
            }
            default -> {respond(s,id,"Araç desteklenmiyor.",true);return;}
        }
        respond(s,id,value,false);
    }
}
