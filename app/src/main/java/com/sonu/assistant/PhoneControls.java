package com.sonu.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.provider.Settings;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Phone controls that Android allows an ordinary app to perform: battery status, volume,
 * and opening the correct Settings screen (Wi-Fi, Bluetooth, location, display, data, battery saver).
 * Android does NOT let apps toggle Wi-Fi/Bluetooth or take screenshots silently, so SONU says so honestly.
 */
public final class PhoneControls {
    private PhoneControls() { }

    public static final String BATTERY_STATUS = "battery_status";
    public static final String BATTERY_SETTINGS = "battery_settings";
    public static final String VOLUME = "volume";
    public static final String WIFI = "wifi";
    public static final String BLUETOOTH = "bluetooth";
    public static final String LOCATION = "location";
    public static final String DISPLAY = "display";
    public static final String DATA = "data";
    public static final String SCREENSHOT = "screenshot";

    private static final int F = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern HOW = Pattern.compile("(কীভাবে|কিভাবে|কেন|কী কারণে|how to|how does|why)", F);
    private static final Pattern ACTION = Pattern.compile("(খোল|খুল|চালু|বন্ধ|অন |অফ|সেটিং|সংযোগ|কানেক্ট|open|turn|switch|enable|disable|settings| on| off)", F);
    private static final Pattern BATTERY_WORD = Pattern.compile("(ব্যাটারি|battery|চার্জ)", F);
    private static final Pattern BATTERY_ASK = Pattern.compile("(কত|কতটুকু|স্ট্যাটাস|status|percent|শতাংশ|level|কেমন|আছে|দেখাও|বলো|বল |how much)", F);
    private static final Pattern BATTERY_SET = Pattern.compile("(সেটিং|settings|সেভার|saver)", F);
    private static final Pattern VOLUME_WORD = Pattern.compile("(ভলিউম|volume|আওয়াজ|সাউন্ড)", F);
    private static final Pattern VOLUME_ACT = Pattern.compile("(বাড়া|কমা|কম কর|সর্বোচ্চ|ফুল|max|মিউট|mute|louder|lower|increase|decrease|volume up|volume down|up|down)", F);
    private static final Pattern WIFI_WORD = Pattern.compile("(ওয়াই\\s*ফাই|ওয়াইফাই|wi-?fi)", F);
    private static final Pattern BT_WORD = Pattern.compile("(ব্লুটুথ|bluetooth)", F);
    private static final Pattern LOC_WORD = Pattern.compile("(লোকেশন|location|জিপিএস|gps)", F);
    private static final Pattern DISPLAY_WORD = Pattern.compile("(উজ্জ্বলতা|ব্রাইটনেস|brightness)", F);
    private static final Pattern DATA_WORD = Pattern.compile("(মোবাইল ডেটা|মোবাইল ডাটা|mobile data)", F);
    private static final Pattern SHOT_WORD = Pattern.compile("(স্ক্রিন\\s*শট|screenshot|screen shot)", F);
    private static final Pattern SHOT_ACT = Pattern.compile("(নাও|নিন|নিতে|তোল|কর|take|capture)", F);

    /** Pure text classification (unit-testable). Returns one of the constants above, or null. */
    public static String classify(String text) {
        if (text == null) return null;
        String q = text.toLowerCase(Locale.ROOT).trim() + " ";
        if (HOW.matcher(q).find()) return null;
        if (BATTERY_WORD.matcher(q).find()) {
            if (BATTERY_SET.matcher(q).find()) return BATTERY_SETTINGS;
            if (BATTERY_ASK.matcher(q).find()) return BATTERY_STATUS;
        }
        if (VOLUME_WORD.matcher(q).find() && VOLUME_ACT.matcher(q).find()) return VOLUME;
        if (SHOT_WORD.matcher(q).find() && SHOT_ACT.matcher(q).find()) return SCREENSHOT;
        boolean act = ACTION.matcher(q).find();
        if (act && WIFI_WORD.matcher(q).find()) return WIFI;
        if (act && BT_WORD.matcher(q).find()) return BLUETOOTH;
        if (act && LOC_WORD.matcher(q).find()) return LOCATION;
        if (DISPLAY_WORD.matcher(q).find() && (act || Pattern.compile("(বাড়া|কমা)", F).matcher(q).find())) return DISPLAY;
        if (act && DATA_WORD.matcher(q).find()) return DATA;
        return null;
    }

    /** Runs the command. Returns SONU's reply, or null if the text is not a phone-control command. */
    public static String handle(Activity a, String text) {
        String kind = classify(text);
        if (kind == null) return null;
        switch (kind) {
            case BATTERY_STATUS: return battery(a);
            case VOLUME: return volume(a, text.toLowerCase(Locale.ROOT));
            case WIFI: return open(a, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi সেটিংস খুলেছি। Android নিরাপত্তার কারণে অ্যাপ নিজে Wi-Fi চালু/বন্ধ করতে পারে না, ওখানে সুইচটি চাপুন।");
            case BLUETOOTH: return open(a, Settings.ACTION_BLUETOOTH_SETTINGS, "ব্লুটুথ সেটিংস খুলেছি। Android অ্যাপকে নিজে ব্লুটুথ চালু/বন্ধ করতে দেয় না, ওখানে সুইচটি চাপুন।");
            case LOCATION: return open(a, Settings.ACTION_LOCATION_SOURCE_SETTINGS, "লোকেশন সেটিংস খুলেছি।");
            case DISPLAY: return open(a, Settings.ACTION_DISPLAY_SETTINGS, "ডিসপ্লে সেটিংস খুলেছি, এখানে উজ্জ্বলতা বদলাতে পারবেন।");
            case DATA: return open(a, Settings.ACTION_WIRELESS_SETTINGS, "নেটওয়ার্ক সেটিংস খুলেছি। মোবাইল ডেটা সুইচ অ্যাপ থেকে বদলানো যায় না।");
            case BATTERY_SETTINGS: return open(a, Settings.ACTION_BATTERY_SAVER_SETTINGS, "ব্যাটারি সেভার সেটিংস খুলেছি।");
            case SCREENSHOT: return "Android অ্যাপকে নিজে স্ক্রিনশট নিতে দেয় না। পাওয়ার ও ভলিউম-ডাউন বোতাম একসাথে চাপুন।";
            default: return null;
        }
    }

    private static String open(Activity a, String action, String ok) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return ok;
        } catch (Exception e) {
            return "এই ফোনে সেই সেটিংস স্ক্রিন খোলা গেল না।";
        }
    }

    private static String battery(Activity a) {
        try {
            BatteryManager bm = (BatteryManager) a.getSystemService(Context.BATTERY_SERVICE);
            int pct = bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            Intent s = a.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int st = s == null ? -1 : s.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
            if (pct < 0 || pct > 100) return "ব্যাটারির পরিমাণ জানা গেল না।";
            return "ব্যাটারি এখন " + pct + "%" + (charging ? "। চার্জ হচ্ছে।" : "। চার্জ হচ্ছে না।");
        } catch (Exception e) {
            return "ব্যাটারির তথ্য পড়া যায়নি।";
        }
    }

    private static String volume(Activity a, String q) {
        try {
            AudioManager am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "ভলিউম নিয়ন্ত্রণ পাওয়া গেল না।";
            int stream = AudioManager.STREAM_MUSIC;
            int max = am.getStreamMaxVolume(stream);
            int cur = am.getStreamVolume(stream);
            int target;
            if (q.matches(".*(মিউট|mute|বন্ধ).*")) target = 0;
            else if (q.matches(".*(সর্বোচ্চ|ফুল|max).*")) target = max;
            else if (q.matches(".*(কমা|কম কর|lower|decrease|down).*")) target = Math.max(0, cur - Math.max(1, max / 5));
            else target = Math.min(max, cur + Math.max(1, max / 5));
            am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI);
            return "ভলিউম এখন " + Math.round(100f * am.getStreamVolume(stream) / max) + "%।";
        } catch (SecurityException e) {
            return "এই মুহূর্তে ভলিউম বদলানোর অনুমতি নেই (Do Not Disturb চালু থাকতে পারে)।";
        } catch (Exception e) {
            return "ভলিউম বদলানো যায়নি।";
        }
    }
}
