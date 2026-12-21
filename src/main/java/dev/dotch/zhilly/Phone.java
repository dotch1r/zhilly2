package dev.dotch.zhilly;

import android.app.*;
import android.content.*;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.*;
import android.view.KeyEvent;
import android.widget.*;

final class Phone {
    static void torch(Context c,boolean on)throws Exception{
        CameraManager m=c.getSystemService(CameraManager.class);
        for(String id:m.getCameraIdList()){
            if(Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){
                m.setTorchMode(id,on);return;
            }
        }
        throw new IllegalStateException();
    }
    static String brightness(Context c,int pct){
        if(!Settings.System.canWrite(c)){
            c.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,Uri.parse("package:"+c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "İzin verdikten sonra yeniden dene.";
        }
        ContentResolver r=c.getContentResolver();
        Settings.System.putInt(r,Settings.System.SCREEN_BRIGHTNESS_MODE,Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
        return Settings.System.putInt(r,Settings.System.SCREEN_BRIGHTNESS,Math.max(3,255*pct/100))?"Parlaklık ayarlandı.":"Ayar değiştirilemedi.";
    }
    static Intent alarm(int hour,int minute){return new Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR,hour).putExtra(AlarmClock.EXTRA_MINUTES,minute).putExtra(AlarmClock.EXTRA_SKIP_UI,false);}
    static Intent draft(String body){return new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:")).putExtra("sms_body",body);}
    static void media(Context c,String key){
        int code=switch(key){
            case "pause"->KeyEvent.KEYCODE_MEDIA_PAUSE;
            case "play"->KeyEvent.KEYCODE_MEDIA_PLAY;
            case "previous"->KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            case "next"->KeyEvent.KEYCODE_MEDIA_NEXT;
            default->throw new IllegalArgumentException();
        };
        AudioManager m=c.getSystemService(AudioManager.class);
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
    }
    static void menu(MainActivity a){
        String[] names={"Feneri aç","Feneri kapat","Ekran parlaklığı","Müziği başlat","Duraklat","Önceki parça","Sonraki parça","Alarm kur","SMS taslağı","Uygulama aç"};
        new AlertDialog.Builder(a).setTitle("Telefon").setItems(names,(dialog,i)->{
            try{
                switch(i){
                    case 0,1 -> {
                        if(a.checkSelfPermission(android.Manifest.permission.CAMERA)!=0){
                            a.requestPermissions(new String[]{android.Manifest.permission.CAMERA},66);return;
                        }
                        torch(a,i==0);
                    }
                    case 2->{
                        SeekBar seek=new SeekBar(a);seek.setMax(99);seek.setProgress(49);
                        new AlertDialog.Builder(a).setTitle("Manuel parlaklık").setView(seek)
                            .setMessage("Otomatik parlaklık kapanır.").setPositiveButton("Uygula",(d,x)->{
                                try{a.toast(brightness(a,1+seek.getProgress()));}catch(Exception ex){a.toast("Ayar desteklenmiyor.");}
                            }).setNegativeButton("İptal",null).show();
                    }
                    case 3,4,5,6 -> media(a,new String[]{"play","pause","previous","next"}[i-3]);
                    case 7 -> new TimePickerDialog(a,(v,h,m)->a.open(alarm(h,m)),7,0,true).show();
                    case 8 -> a.open(draft(a.input.getText().toString()));
                    case 9 -> {
                        var pm=a.getPackageManager();
                        Intent start=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                        var apps=pm.queryIntentActivities(start,0);
                        apps.sort(new android.content.pm.ResolveInfo.DisplayNameComparator(pm));
                        String[] labels=new String[apps.size()];
                        for(int j=0;j<labels.length;j++)labels[j]=apps.get(j).loadLabel(pm).toString();
                        new AlertDialog.Builder(a).setTitle("Uygulama seç").setItems(labels,(d,j)->{
                            var info=apps.get(j).activityInfo;a.open(start.setClassName(info.packageName,info.name));
                        }).show();
                    }
                }
            }catch(Exception e){a.toast("Bu işlem cihazda kullanılamıyor.");}
        }).show();
    }
}
