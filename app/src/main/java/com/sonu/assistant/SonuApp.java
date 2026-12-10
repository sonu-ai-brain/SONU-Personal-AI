package com.sonu.assistant;

import android.app.Application;
import android.content.Intent;
import android.os.Build;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Catches crashes and shows the stack trace on screen so it can be copied and reported. */
public class SonuApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 28) {
            String process = Application.getProcessName();
            if (process != null && process.endsWith(":crash")) return;
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter writer = new StringWriter();
                error.printStackTrace(new PrintWriter(writer));
                String trace = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ") "
                        + Build.MANUFACTURER + " " + Build.MODEL + "\n\n" + writer;
                if (trace.length() > 30000) trace = trace.substring(0, 30000);
                Intent intent = new Intent(this, CrashActivity.class);
                intent.putExtra("trace", trace);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                Thread.sleep(600);
            } catch (Throwable ignored) { }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        });
    }
}
