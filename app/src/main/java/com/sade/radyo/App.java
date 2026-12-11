package com.sade.radyo;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
        applyTheme(themeOf(this));
    }

    /** Kayitli tema: "winamp" | "xp". Eski (sistem/acik/koyu) degerler Winamp'a doner. */
    static String themeOf(Context c) {
        String t = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", "winamp");
        return ("xp".equals(t) || "hifi".equals(t) || "braun".equals(t)) ? t : "winamp";
    }

    static int styleOf(String t) {
        return "xp".equals(t) ? R.style.Theme_Radyo_XP : "hifi".equals(t) ? R.style.Theme_Radyo_HiFi
                : "braun".equals(t) ? R.style.Theme_Radyo_Braun : R.style.Theme_Radyo_Winamp;
    }

    static int layoutOf(String t) {
        return "xp".equals(t) ? R.layout.activity_xp : "hifi".equals(t) ? R.layout.activity_hifi
                : "braun".equals(t) ? R.layout.activity_braun : R.layout.activity_winamp;
    }

    static void applyTheme(String mode) {
        AppCompatDelegate.setDefaultNightMode(("xp".equals(mode) || "braun".equals(mode)) ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
    }
}
