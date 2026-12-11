package com.sade.radyo;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Cokme raporunu dosyaya yazar; sonraki acilista uygulama icinde gosterilir. */
final class CrashLog {
    private CrashLog() { }

    private static File file(Context c) {
        return new File(c.getFilesDir(), "crash.txt");
    }

    static void install(Context app) {
        final Context ctx = app.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String ver = "?";
                try {
                    ver = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
                } catch (Exception ignored) { }
                SharedPreferences sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE);
                String theme = sp.getString("theme", "winamp");
                String text = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())
                        + "\nSürüm: " + ver + "\nTema: " + theme + "\nCihaz: " + Build.MANUFACTURER + " "
                        + Build.MODEL + ", Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT
                        + ")\nİş parçacığı: " + t.getName() + "\n\n" + sw;
                try (FileOutputStream out = new FileOutputStream(file(ctx))) {
                    out.write(text.getBytes(StandardCharsets.UTF_8));
                }
                // Winamp acilista cokerse uygulamaya girilebilsin diye temayi sifirla
                if (!"winamp".equals(theme)) {
                    sp.edit().putString("theme", "winamp").putBoolean("winamp_crashed", true).commit();
                }
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    static String read(Context c) {
        File f = file(c);
        if (!f.exists()) return null;
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    static void clear(Context c) {
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
    }
}
