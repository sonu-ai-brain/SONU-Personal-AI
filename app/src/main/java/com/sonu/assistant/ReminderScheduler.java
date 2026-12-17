package com.sonu.assistant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public final class ReminderScheduler {
    private static final java.util.concurrent.atomic.AtomicBoolean SYNC_RUNNING =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private ReminderScheduler() {}

    public static void sync(Context context) {
        Context app = context.getApplicationContext();
        // Startup, permission callbacks and manual sync can overlap. Serialize them
        // so one sync cannot cancel alarms installed by another sync.
        if (!SYNC_RUNNING.compareAndSet(false, true)) return;
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                SharedPreferences prefs = app.getSharedPreferences("sonu_chat", Context.MODE_PRIVATE);
                String base = prefs.getString("cloud_url", "").trim();
                if (base.isEmpty()) return;
                while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
                connection = (HttpURLConnection) new URL(base + "/api/tasks").openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setRequestProperty("x-access-key", prefs.getString("cloud_access_key", ""));
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) return;
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
                JSONArray tasks = new JSONArray(body.toString());
                AlarmManager alarms = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
                if (alarms == null) return;

                java.util.Set<String> oldIds = new java.util.HashSet<>(prefs.getStringSet(
                        "scheduled_task_reminders", java.util.Collections.emptySet()));
                java.util.Set<String> newIds = new java.util.HashSet<>();
                long now = System.currentTimeMillis();

                // Schedule the complete new set before cancelling any existing alarm.
                // If one schedule operation fails, the previous reminders remain active.
                try {
                    for (int i = 0; i < tasks.length(); i++) {
                        JSONObject task = tasks.optJSONObject(i);
                        if (task == null || task.optBoolean("done", false)) continue;
                        String id = task.optString("id", "");
                        String title = task.optString("title", "আপনার একটি কাজ");
                        long when = parseDue(task.optString("due", ""));
                        if (id.isEmpty() || when <= now) continue;
                        String alarmKey = alarmKeyFor(id, when);
                        schedule(app, alarms, id, alarmKey, title, when);
                        newIds.add(alarmKey);

                        // Persist the union while staging, so a later retry can also
                        // clean up alarms created before an interrupted sync.
                        java.util.Set<String> stagedIds = new java.util.HashSet<>(oldIds);
                        stagedIds.addAll(newIds);
                        prefs.edit().putStringSet("scheduled_task_reminders", stagedIds).apply();
                    }
                } catch (Exception scheduleError) {
                    java.util.Set<String> recoverableIds = new java.util.HashSet<>(oldIds);
                    recoverableIds.addAll(newIds);
                    prefs.edit().putStringSet("scheduled_task_reminders", recoverableIds).apply();
                    return;
                }

                // All desired alarms are now installed; only now remove stale ones.
                for (String oldId : oldIds) {
                    if (!newIds.contains(oldId)) cancel(app, alarms, oldId);
                }
                prefs.edit().putStringSet("scheduled_task_reminders", newIds).apply();
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
                SYNC_RUNNING.set(false);
            }
        }, "SONU-Reminder-Sync").start();
    }

    static String alarmKeyFor(String taskId, long dueMillis) {
        return taskId + "|" + dueMillis;
    }

    private static long parseDue(String value) {
        if (value == null || value.trim().isEmpty()) return -1;
        String input = value.trim();

        // Offset-aware ISO timestamps must be converted from their explicit
        // offset, independent of the device timezone (for example +05:30 == Z).
        try {
            return OffsetDateTime.parse(input, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    .toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {}

        // Timestamps without an offset are local device times, matching the
        // reminder UI and the backend's Asia/Kolkata local-time convention.
        try {
            return LocalDateTime.parse(input, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {}

        try {
            DateTimeFormatter localFormat = DateTimeFormatter
                    .ofPattern("uuuu-MM-dd HH:mm:ss", Locale.US)
                    .withResolverStyle(ResolverStyle.STRICT);
            return LocalDateTime.parse(input, localFormat)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {}
        return -1;
    }

    private static void schedule(Context context, AlarmManager alarms, String id,
                                 String alarmKey, String title, long when) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("com.sonu.assistant.REMINDER." + alarmKey);
        intent.putExtra("task_id", id);
        intent.putExtra("task_title", title);
        PendingIntent pending = PendingIntent.getBroadcast(context, alarmKey.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
        } else {
            alarms.set(AlarmManager.RTC_WAKEUP, when, pending);
        }
    }

    private static void cancel(Context context, AlarmManager alarms, String alarmKey) {
        cancelKey(context, alarms, alarmKey);
        // Remove alarms created by earlier app versions, whose key was only the task ID.
        int separator = alarmKey.indexOf('|');
        if (separator > 0) cancelKey(context, alarms, alarmKey.substring(0, separator));
    }

    private static void cancelKey(Context context, AlarmManager alarms, String key) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("com.sonu.assistant.REMINDER." + key);
        PendingIntent pending = PendingIntent.getBroadcast(context, key.hashCode(), intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) alarms.cancel(pending);
    }
}
