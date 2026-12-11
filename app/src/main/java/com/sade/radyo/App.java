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
        return "xp".equals(t) ? "xp" : "winamp";
    }

    static void applyTheme(String mode) {
        AppCompatDelegate.setDefaultNightMode("xp".equals(mode) ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
    }
}
