package dev.dotch.zhilly;

import android.content.SharedPreferences;

interface Host {
    SharedPreferences prefs();
    void state(String mode,String text);
    void pair(String code);
    void user(String text);
    void answer(String text);
    void emotion(String name);
    void finishSession(String error);
    void skin(int theme);
    void setQuiet(boolean quiet);
    String mode();
    Session current();
    boolean visible();
    Tools tools();
    default String translation(){return "";}
    default boolean canInterrupt(){return false;}
    default boolean quiet(){return prefs().getBoolean("quiet",false);}
    default boolean continuous(){return prefs().getBoolean("continuous",true);}
    default String details(){
        String style=prefs().getString("style","");
        String memory=prefs().getBoolean("shareMemory",false)?prefs().getString("memory",""):"";
        return (style.isEmpty()?"":"Yanıt tarzı: "+style+"\n")+(memory.isEmpty()?"":"Kullanıcının hatırlamamı istediği bilgiler: "+memory+"\n");
    }
}
