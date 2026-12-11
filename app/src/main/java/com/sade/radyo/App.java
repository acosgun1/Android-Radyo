package com.sade.radyo;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
        applyTheme(getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", "system"));
    }

    /** "system" | "dark" | "light" | "winamp" */
    static void applyTheme(String mode) {
        AppCompatDelegate.setDefaultNightMode(("dark".equals(mode) || "winamp".equals(mode)) ? AppCompatDelegate.MODE_NIGHT_YES
                : "light".equals(mode) ? AppCompatDelegate.MODE_NIGHT_NO
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }
}
