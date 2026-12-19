package com.sonu.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Foreground service (microphone type) that keeps the SONU process alive while hands-free listening is on,
 * so voice keeps working with the screen off or the app in the background. Android requires the visible
 * notification; the service is started only when the user turns hands-free on and stopped when it is turned off.
 */
public class VoiceKeepAliveService extends Service {
    private static final String CHANNEL = "sonu_voice";
    private static final int NOTIFICATION_ID = 4201;
    /** True only while the foreground service is actually running (read by the UI status chip). */
    public static volatile boolean running = false;

    public static void start(Context c) {
        try {
            Intent i = new Intent(c, VoiceKeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) { /* Android may refuse background starts; in-app listening still works. */ }
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, VoiceKeepAliveService.class)); } catch (Exception ignored) { }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "সোনু ভয়েস", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("সোনু শুনছে")
                .setContentText("হ্যান্ডস-ফ্রি চালু। বন্ধ করতে অ্যাপ খুলে হ্যান্ডস-ফ্রি বন্ধ করুন।")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(NOTIFICATION_ID, n);
            running = true;
        } catch (Exception e) {
            running = false;
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
