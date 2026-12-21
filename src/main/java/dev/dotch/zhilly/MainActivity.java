package dev.dotch.zhilly;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public class MainActivity extends Activity {
    static final int BG=0xff080c13, PANEL=0xff161e2a, LINE=0xff253243, WHITE=0xfff5f8ff, MUTED=0xffa7b4c7;
    SharedPreferences prefs;
    Visor face;
    Session session;
    Tools tools;
    Wake wake;
    String mode="idle";
    boolean quiet, continuous, visible, resumePair, wantWake;
    String pendingPrompt;
    TextView status, message, mine, primary, mute, stop, portal, mark, send;
    EditText input;
    LinearLayout root, body, lower;
    ScrollView transcript;

    int dp(int x) { return Math.round(getResources().getDisplayMetrics().density*x); }
    LinearLayout row(boolean vertical) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    void add(LinearLayout p,View v,int w,int h,float weight,int gap) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h,weight);
        if(p.getOrientation()==LinearLayout.VERTICAL) lp.topMargin=dp(gap); else lp.leftMargin=dp(gap);
        p.addView(v,lp);
    }
    TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this);
        v.setText(s); v.setTextColor(color); v.setTextSize(size); v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return v;
    }
    Drawable box(int color,int radius,int edge) {
        GradientDrawable g=new GradientDrawable();
        g.setCornerRadius(dp(radius)); g.setColor(color);
        if(edge!=0) g.setStroke(dp(1),edge);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),g,null);
    }
    TextView button(String name, Runnable r) {
        TextView v=label(name,15,WHITE,true);
        v.setBackground(box(PANEL,18,LINE)); v.setOnClickListener(x->r.run());
        v.setFocusable(true);
        return v;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs=getSharedPreferences("zhilly",MODE_PRIVATE);
        if(!prefs.contains("device")) prefs.edit().putString("device",Protocol.newId())
            .putString("client",UUID.randomUUID().toString()).apply();
        continuous=prefs.getBoolean("continuous",true);
        quiet=prefs.getBoolean("quiet",false);
        tools=new Tools(this); wake=new Wake(this);
        root=row(true); root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            if(Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets s=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(s.left,s.top,s.right,s.bottom);
            }
            return i;
        });
        if(Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        LinearLayout top=row(false);
        top.setPadding(dp(20),0,dp(18),0);
        mark=label("••",26,0xff69f2db,true); mark.setLetterSpacing(.06f);
        add(top,mark,32,46,0,0);
        TextView brand=label("Zhilly",23,WHITE,true);brand.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        add(top,brand,0,48,1,7);
        TextView notes=button("Notlar",this::notes);
        add(top,notes,76,44,0,0);
        add(top,button("Ayarlar",this::settings),80,44,0,8);
        add(root,top,-1,62,0,0);
        body=row(true); add(root,body,-1,0,1,0);
        face=new Visor(this); face.theme=prefs.getInt("theme",0);
        lower=row(true);
        lower.setPadding(dp(18),0,dp(18),dp(14));
        status=label("",19,WHITE,true);
        add(lower,status,-1,36,0,0);
        transcript=new ScrollView(this);transcript.setFillViewport(true);
        LinearLayout feed=row(true);
        feed.setPadding(dp(8),0,dp(8),dp(6));
        mine=label("",14,MUTED,false);mine.setTextIsSelectable(true);
        message=label("",17,WHITE,false);message.setLineSpacing(dp(3),1);
        message.setTextIsSelectable(true);
        add(feed,mine,-1,-2,0,0);add(feed,message,-1,-2,0,6);
        transcript.addView(feed);
        add(lower,transcript,-1,0,1,2);
        portal=button("xiaozhi.me sayfasını aç",()->open(new Intent(Intent.ACTION_VIEW,Uri.parse("https://xiaozhi.me/"))));
        add(lower,portal,-1,46,0,4);
        LinearLayout controls=row(false);
        mute=button("",()->setQuiet(!quiet));
        primary=button("",this::action);
        stop=button("Bitir",()->finishSession(""));
        add(controls,mute,78,-1,0,0);add(controls,primary,0,-1,1,8);add(controls,stop,65,-1,0,8);
        add(lower,controls,-1,56,0,10);
        LinearLayout compose=row(false);compose.setBackground(box(PANEL,18,LINE));
        input=new EditText(this);input.setBackground(null);input.setHint("Zhilly’ye yaz…");
        input.setTextColor(WHITE);input.setTextSize(16);input.setHintTextColor(MUTED);input.setSingleLine();
        input.setPadding(dp(15),0,dp(4),0);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v,k,e)->{ if(k==EditorInfo.IME_ACTION_SEND || k==EditorInfo.IME_NULL){sendText();return true;}return false;});
        send=button("Gönder",this::sendText);send.setBackground(box(PANEL,18,0));
        add(compose,input,0,-1,1,0);add(compose,send,85,-1,0,0);
        add(lower,compose,-1,54,0,12);
        body.addView(face);body.addView(lower);
        body.addOnLayoutChangeListener((v,l,t,r,bot,ol,ot,or,ob)->arrange(r-l,bot-t));
        setContentView(root);
        skin(face.theme);
        state("idle","Hazır");
        welcome();
    }
    private int lastW,lastH;
    void arrange(int w,int h) {
        if(lastW==w && lastH==h) return;
        lastW=w; lastH=h;
        boolean wide=w>dp(630) && w>h*1.1;
        body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        face.setVisibility(h<dp(365) && !wide?View.GONE:View.VISIBLE);
        face.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1):
            new LinearLayout.LayoutParams(-1,Math.max(0,Math.min((int)(h*.52f),h-dp(272)))));
        lower.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1.14f):
            new LinearLayout.LayoutParams(Math.min(w,dp(590)),0,1));
    }
    void welcome(){
        mine.setVisibility(View.GONE);
        message.setText(prefs.getBoolean("paired",false)?"Gözlere dokun ve konuş ya da aşağıya bir mesaj yaz.":
            "İlk bağlantıda XiaoZhi hesabını eşleştir. Sesin ve mesajların yanıt almak için XiaoZhi’ye gönderilir.");
    }
    void skin(int theme) {
        face.theme=theme; int c=face.color();
        mark.setTextColor(c);status.setTextColor(c);send.setTextColor(c);
        primary.setTextColor(BG);primary.setBackground(box(c,18,0));
        prefs.edit().putInt("theme",theme).apply();face.invalidate();
    }
    void state(String next,String title) {
        mode=next; status.setText(title);
        boolean busy=next.equals("connecting") || next.equals("pair");
        portal.setVisibility(next.equals("pair")?View.VISIBLE:View.GONE);
        stop.setEnabled(session!=null);stop.setAlpha(session==null?.42f:1);
        primary.setText(switch(next) {
            case "connecting","pair" -> "İptal";
            case "listening" -> "Gönder";
            case "thinking","speaking" -> "Sözünü kes";
            default -> prefs.getBoolean("paired",false)?"Konuş":"Bağlan";
        });
        send.setEnabled(!busy);send.setAlpha(busy?.4f:1);
        mute.setText(quiet?"Sessiz":"Sesli");mute.setContentDescription(quiet?"Sesi aç":"Sesi kapat");
        root.setKeepScreenOn(session!=null || wake.running);
    }
    void user(String s) { mine.setText(s);mine.setVisibility(View.VISIBLE);message.setText(""); }
    void answer(String s){ message.setText(s);transcript.post(()->transcript.fullScroll(View.FOCUS_DOWN)); }
    void emotion(String e){ if(!e.isEmpty()) face.emotion=e; }
    void pair(String pin){
        state("pair","Eşleştirme kodu");
        mine.setVisibility(View.VISIBLE);mine.setText("XiaoZhi  /  Agents  /  Add Device");
        message.setText(pin+"\nKodu ekle ve buraya geri dön.");
    }
    void setQuiet(boolean q) {
        quiet=q; prefs.edit().putBoolean("quiet",q).apply();
        if(q && session!=null) session.muteNow();
        state(mode,mode.equals("speaking")?(quiet?"Yanıt yazıyor…":"Konuşuyor"):status.getText().toString());
    }
    void action() {
        if(session==null) begin(null);
        else if(mode.equals("listening")) session.submit();
        else if(mode.equals("thinking") || mode.equals("speaking")) begin(null);
        else finishSession("");
    }
    void sendText(){
        String s=input.getText().toString().trim();
        if(s.isEmpty() || !send.isEnabled()) return;
        input.setText("");input.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        begin(s);
    }
    boolean permission(boolean forWake) {
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) return true;
        wantWake=forWake;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return false;
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] grants) {
        super.onRequestPermissionsResult(request,names,grants);
        if(grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED) {
            if(wantWake) wake.enable(); else root.post(()->begin(null));
        } else toast("Mikrofon izni verilmedi. Yazılı sohbeti kullanabilirsin.");
    }
    void begin(String s) {
        if(s==null && !permission(false)) return;
        wake.stop();
        if(session!=null) { session.interrupt(s);return; }
        pendingPrompt=s;
        session=new Session(this,s);
        state("connecting","XiaoZhi’ye bağlanıyor…");
        mine.setVisibility(View.GONE);message.setText(s==null?"":s);
        session.start();
    }
    void finishSession(String error) {
        if(session!=null) session.close();
        session=null;tools.dismiss();emotion("neutral");
        boolean pairing=mode.equals("pair");
        state("idle",error.isEmpty()?"Hazır":"Bağlantı durdu");
        if(!error.isEmpty()) { message.setText(error); }
        else if(pairing || message.length()==0) welcome();
        if(visible && error.isEmpty() && !pairing) wake.restart();
    }
    @Override protected void onPause(){
        visible=false; wake.stop();
        resumePair=mode.equals("pair");
        if(session!=null) {
            if(resumePair) { session.close(); session=null; root.setKeepScreenOn(false); }
            else finishSession("");
        }
        super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();visible=true;
        if(resumePair) { resumePair=false; begin(pendingPrompt); }
        else if(session==null) wake.restart();
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    void open(Intent i) {
        try {startActivity(i);} catch(Exception e){toast("Uygun uygulama bulunamadı.");}
    }
    void notes() {
        EditText field=new EditText(this);field.setMinLines(4);field.setMaxLines(12);field.setHint("Notunu yaz");
        field.setText(prefs.getString("notes",""));field.setGravity(Gravity.TOP);
        field.setPadding(dp(20),dp(10),dp(20),dp(10));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16000)});
        new AlertDialog.Builder(this).setTitle("Cihazdaki notlar").setView(field).setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet",(d,i)->prefs.edit().putString("notes",field.getText().toString()).apply()).show();
    }
    void settings() {
        String[] items={"Göz teması  ·  "+Visor.themes[face.theme],
            "Sürekli sohbet  ·  "+(continuous?"Açık":"Kapalı"),
            "“Zilli” ile uyandır  ·  "+(wake.enabled?"Açık":"Kapalı"),
            "Kullanım ve gizlilik","Lisanslar","Eşleştirmeyi sıfırla"};
        new AlertDialog.Builder(this).setTitle("Ayarlar").setItems(items,(d,i)->{
            switch(i){
                case 0 -> new AlertDialog.Builder(this).setTitle("Göz teması").setSingleChoiceItems(Visor.themes,face.theme,
                        (dialog,pos)->{ skin(pos);dialog.dismiss(); }).show();
                case 1 -> {continuous=!continuous;prefs.edit().putBoolean("continuous",continuous).apply();
                    toast(continuous?"Yanıttan sonra tekrar dinler.":"Her yanıttan sonra durur.");}
                case 2 -> {if(wake.enabled) wake.disable();else if(permission(true)) wake.enable();}
                case 3 -> info("Zhilly 1.0","Bağlan ile başla. Kod çıkarsa xiaozhi.me üzerinde Agents → Add Device bölümüne gir. Türkçe ses ve MCP’yi asistan ayarlarından seç.\n\nSes ve yazı XiaoZhi’ye gider. Sessiz düğmesi yalnızca yanıt sesini kapatır. Bitir ile mikrofonu kapat. Uyandırma açıksa uygulama ön plandayken cihazda “Zilli” dinlenir.\n\nNotlar cihazda kalır. Uygulama açma, zamanlayıcı ve not işlemleri için önce onay sorulur. Bu sürüm sohbet geçmişini diske kaydetmez.");
                case 4 -> info("Lisanslar","Zhilly-PC · sacriphanius\nAndroid uyarlaması · dotch1r/zhilly2\nhttps://github.com/dotch1r/zhilly2\n\n"+asset("Concentus.txt")+"\n"+asset("COPYING.txt")+"\n"+asset("Apache.txt"));
                case 5 -> new AlertDialog.Builder(this).setMessage("Yeni bir cihaz kimliği üretilecek. XiaoZhi hesabındaki eski cihazı ayrıca kaldırabilirsin.")
                    .setPositiveButton("Sıfırla",(x,y)->{wake.disable();finishSession("");prefs.edit().remove("device").remove("client").remove("paired").apply();recreate();})
                    .setNegativeButton("Vazgeç",null).show();
            }
        }).show();
    }
    String asset(String name){
        try(Scanner sc=new Scanner(getAssets().open(name),"UTF-8")){return sc.useDelimiter("\\A").next();}
        catch(Exception e){return "";}
    }
    void info(String title,String msg){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Tamam",null).show();}
}
