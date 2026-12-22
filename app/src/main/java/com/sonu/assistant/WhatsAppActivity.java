package com.sonu.assistant;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;

public class WhatsAppActivity extends Activity {
    private static final int REQUEST_SEND = 9001;
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backendUrl, accessKey;
    private LinearLayout container;
    private ScrollView scroll;
    private EditText numberInput, messageInput;
    private LinearLayout messagesList;
    private Switch autoReplySwitch;
    private EditText autoReplyTextInput;
    private TextView statusText;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        backendUrl = prefs.getString("cloud_url", "").replaceAll("/+$", "");
        accessKey = prefs.getString("cloud_access_key", "");
        buildUI();
        loadSettings();
        loadMessages();
    }

    private int dp(int d) { return (int)(d * getResources().getDisplayMetrics().density); }
    private GradientDrawable panel(int bg, int stroke, int r) {
        GradientDrawable d = new GradientDrawable(); d.setColor(bg); d.setStroke(dp(2), stroke); d.setCornerRadius(dp(r)); return d;
    }

    private void buildUI() {
        getWindow().setStatusBarColor(Color.rgb(4, 8, 42));
        getWindow().setNavigationBarColor(Color.rgb(4, 8, 42));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4, 12, 55), Color.rgb(13, 12, 75), Color.rgb(3, 8, 38)}));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(8));
        header.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 20));

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextSize(28);
        back.setTextColor(Color.WHITE);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(10), 0, dp(10), 0);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(50), dp(50)));

        TextView title = new TextView(this);
        title.setText("💬 WhatsApp মেসেজ");
        title.setTextSize(20);
        title.setTextColor(Color.rgb(255, 220, 115));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.setMargins(dp(10), 0, 0, 0);
        header.addView(title, tp);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Send message section
        LinearLayout sendSection = new LinearLayout(this);
        sendSection.setOrientation(LinearLayout.VERTICAL);
        sendSection.setPadding(dp(12), dp(10), dp(12), 0);
        sendSection.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams ssParams = new LinearLayout.LayoutParams(-1, -2);
        ssParams.setMargins(dp(10), dp(10), dp(10), dp(10));

        TextView sendTitle = new TextView(this);
        sendTitle.setText("নuevo মেসেজ পাঠান");
        sendTitle.setTextSize(16);
        sendTitle.setTextColor(Color.rgb(255, 220, 115));
        sendTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        sendSection.addView(sendTitle);

        numberInput = new EditText(this);
        numberInput.setHint("ফোন নম্বর (যেমন: +8801XXXXXXXXX)");
        numberInput.setTextColor(Color.WHITE);
        numberInput.setHintTextColor(Color.rgb(150, 170, 200));
        numberInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        numberInput.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
        LinearLayout.LayoutParams niParams = new LinearLayout.LayoutParams(-1, -2);
        niParams.setMargins(0, dp(6), 0, 0);
        sendSection.addView(numberInput, niParams);

        messageInput = new EditText(this);
        messageInput.setHint("মেসেজ লিখুন...");
        messageInput.setTextColor(Color.WHITE);
        messageInput.setHintTextColor(Color.rgb(150, 170, 200));
        messageInput.setMinLines(3);
        messageInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        messageInput.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
        LinearLayout.LayoutParams miParams = new LinearLayout.LayoutParams(-1, dp(120));
        miParams.setMargins(0, dp(6), 0, 0);
        sendSection.addView(messageInput, miParams);

        Button sendBtn = new Button(this);
        sendBtn.setText("মেসেজ পাঠান");
        sendBtn.setTextColor(Color.WHITE);
        sendBtn.setAllCaps(false);
        sendBtn.setBackground(panel(Color.rgb(0, 150, 100), Color.rgb(0, 255, 180), 20));
        LinearLayout.LayoutParams sbParams = new LinearLayout.LayoutParams(-1, dp(48));
        sbParams.setMargins(0, dp(8), 0, 0);
        sendSection.addView(sendBtn, sbParams);
        sendBtn.setOnClickListener(v -> sendMessage());

        root.addView(sendSection, ssParams);

        // Auto-reply section
        LinearLayout autoSection = new LinearLayout(this);
        autoSection.setOrientation(LinearLayout.VERTICAL);
        autoSection.setPadding(dp(12), dp(10), dp(12), 0);
        autoSection.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams asParams = new LinearLayout.LayoutParams(-1, -2);
        asParams.setMargins(dp(10), 0, dp(10), dp(10));

        TextView autoTitle = new TextView(this);
        autoTitle.setText("অনুপস্থিতিতে অটো-রিপ্লাই");
        autoTitle.setTextSize(16);
        autoTitle.setTextColor(Color.rgb(255, 220, 115));
        autoTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        autoSection.addView(autoTitle);

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView autoLabel = new TextView(this);
        autoLabel.setText("অটো-রিপ্লাই চালু:");
        autoLabel.setTextColor(Color.WHITE);
        autoLabel.setTextSize(15);
        autoReplySwitch = new Switch(this);
        autoReplySwitch.setTextColor(Color.WHITE);
        switchRow.addView(autoLabel);
        switchRow.addView(autoReplySwitch);
        LinearLayout.LayoutParams srParams = new LinearLayout.LayoutParams(-1, -2);
        srParams.setMargins(0, dp(8), 0, 0);
        autoSection.addView(switchRow, srParams);

        autoReplyTextInput = new EditText(this);
        autoReplyTextInput.setHint("অটো-রিপ্লাই মেসেজ (যেমন: আমি এখন অনুপস্থিত, পরে উত্তর দেব)");
        autoReplyTextInput.setTextColor(Color.WHITE);
        autoReplyTextInput.setHintTextColor(Color.rgb(150, 170, 200));
        autoReplyTextInput.setMinLines(2);
        autoReplyTextInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        autoReplyTextInput.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(-1, dp(90));
        artParams.setMargins(0, dp(8), 0, 0);
        autoSection.addView(autoReplyTextInput, artParams);

        Button saveSettingsBtn = new Button(this);
        saveSettingsBtn.setText("অটো-রিপ্লাই সেটিংস সংরক্ষণ");
        saveSettingsBtn.setTextColor(Color.WHITE);
        saveSettingsBtn.setAllCaps(false);
        saveSettingsBtn.setBackground(panel(Color.rgb(0, 105, 175), Color.rgb(70, 200, 255), 20));
        LinearLayout.LayoutParams sstParams = new LinearLayout.LayoutParams(-1, dp(48));
        sstParams.setMargins(0, dp(8), 0, 0);
        autoSection.addView(saveSettingsBtn, sstParams);
        saveSettingsBtn.setOnClickListener(v -> saveSettings());

        root.addView(autoSection, asParams);

        // Messages list section
        LinearLayout msgSection = new LinearLayout(this);
        msgSection.setOrientation(LinearLayout.VERTICAL);
        msgSection.setPadding(dp(12), dp(10), dp(12), dp(10));
        msgSection.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams msParams = new LinearLayout.LayoutParams(-1, 0, 1);
        msParams.setMargins(dp(10), 0, dp(10), dp(10));

        TextView msgTitle = new TextView(this);
        msgTitle.setText("মেসেজ তালিকা");
        msgTitle.setTextSize(16);
        msgTitle.setTextColor(Color.rgb(255, 220, 115));
        msgTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        msgSection.addView(msgTitle);

        statusText = new TextView(this);
        statusText.setText("মেসেজ লোড হচ্ছে...");
        statusText.setTextSize(13);
        statusText.setTextColor(Color.rgb(150, 170, 200));
        LinearLayout.LayoutParams stParams = new LinearLayout.LayoutParams(-1, -2);
        stParams.setMargins(0, dp(6), 0, dp(6));
        msgSection.addView(statusText, stParams);

        messagesList = new LinearLayout(this);
        messagesList.setOrientation(LinearLayout.VERTICAL);
        ScrollView msgScroll = new ScrollView(this);
        msgScroll.addView(messagesList);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(240));
        msgSection.addView(msgScroll, scrollParams);

        Button refreshBtn = new Button(this);
        refreshBtn.setText("মেসেজ রিফ্রেশ করুন");
        refreshBtn.setTextColor(Color.WHITE);
        refreshBtn.setAllCaps(false);
        refreshBtn.setBackground(panel(Color.rgb(0, 105, 175), Color.rgb(70, 200, 255), 18));
        LinearLayout.LayoutParams rbParams = new LinearLayout.LayoutParams(-1, dp(44));
        rbParams.setMargins(0, dp(8), 0, 0);
        msgSection.addView(refreshBtn, rbParams);
        refreshBtn.setOnClickListener(v -> loadMessages());

        root.addView(msgSection, msParams);

        setContentView(root);
    }

    private void sendMessage() {
        String number = numberInput.getText().toString().trim();
        String message = messageInput.getText().toString().trim();
        if (number.isEmpty() || message.isEmpty()) {
            Toast.makeText(this, "নম্বর ও মেসেজ উভয় লিখুন", Toast.LENGTH_SHORT).show();
            return;
        }
        if (backendUrl.isEmpty() || accessKey.isEmpty()) {
            Toast.makeText(this, "ক্লাউড সেটিংস সম্পূর্ণ করুন", Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/whatsapp/send");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                JSONObject body = new JSONObject();
                body.put("contact_number", number);
                body.put("content", message);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.close();

                int code = conn.getResponseCode();
                BufferedReader br = new BufferedReader(new InputStreamReader(
                        code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream()));
                StringBuilder resp = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) resp.append(line);
                br.close();
                conn.disconnect();

                handler.post(() -> {
                    if (code >= 200 && code < 300) {
                        Toast.makeText(this, "মেসেজ পাঠানো হয়েছে", Toast.LENGTH_SHORT).show();
                        numberInput.setText("");
                        messageInput.setText("");
                        loadMessages();
                    } else {
                        Toast.makeText(this, "পাঠাতে সমস্যা: " + resp.toString(), Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(this, "ত্রুটি: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void loadMessages() {
        statusText.setText("মেসেজ লোড হচ্ছে...");
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/whatsapp/messages?limit=30");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder resp = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) resp.append(line);
                reader.close();
                conn.disconnect();

                JSONArray arr = new JSONArray(resp.toString());

                handler.post(() -> {
                    messagesList.removeAllViews();
                    if (arr.length() == 0) {
                        TextView empty = new TextView(this);
                        empty.setText("কোনো মেসেজ নেই।");
                        empty.setTextColor(Color.rgb(150, 170, 200));
                        empty.setPadding(dp(10), dp(20), dp(10), dp(20));
                        empty.setGravity(Gravity.CENTER);
                        messagesList.addView(empty);
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        try {
                            JSONObject m = arr.getJSONObject(i);
                            String contact = m.optString("contact_number", "অজানা");
                            String name = m.optString("contact_name", "");
                            String content = m.optString("content", "");
                            String direction = m.optString("direction", "incoming");
                            String status = m.optString("status", "");

                            LinearLayout card = new LinearLayout(this);
                            card.setOrientation(LinearLayout.VERTICAL);
                            card.setPadding(dp(10), dp(8), dp(10), dp(8));
                            card.setBackground(panel(
                                    "outgoing".equals(direction) ? Color.rgb(0, 80, 40) : Color.rgb(80, 20, 20),
                                    "outgoing".equals(direction) ? Color.rgb(0, 255, 120) : Color.rgb(255, 100, 100), 10));
                            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
                            cp.setMargins(0, 0, 0, dp(6));
                            card.addView(cp);

                            TextView headerTv = new TextView(this);
                            headerTv.setText((name.isEmpty() ? contact : name + " (" + contact + ")")
                                    + " • " + ("outgoing".equals(direction) ? "পাঠানো" : "প্রाप्त"));
                            headerTv.setTextSize(14);
                            headerTv.setTextColor(Color.WHITE);
                            headerTv.setTypeface(null, android.graphics.Typeface.BOLD);
                            card.addView(headerTv);

                            TextView contentTv = new TextView(this);
                            contentTv.setText(content);
                            contentTv.setTextSize(15);
                            contentTv.setTextColor(Color.rgb(235, 240, 255));
                            LinearLayout.LayoutParams ctParams = new LinearLayout.LayoutParams(-1, -2);
                            ctParams.setMargins(0, dp(4), 0, 0);
                            card.addView(contentTv, ctParams);

                            TextView statusTv = new TextView(this);
                            statusTv.setText("স্ট্যাটাস: " + status);
                            statusTv.setTextSize(11);
                            statusTv.setTextColor(Color.rgb(160, 180, 210));
                            card.addView(statusTv);

                            messagesList.addView(card);
                        } catch (Exception ignored) {}
                    }
                    statusText.setText(arr.length() + "টি মেসেজ");
                });
            } catch (Exception e) {
                handler.post(() -> statusText.setText("লোড ত্রুটি: " + e.getMessage()));
            }
        }).start();
    }

    private void loadSettings() {
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/whatsapp/settings");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);

                int code = conn.getResponseCode();
                if (code == 404) {
                    // no settings yet, use defaults
                    return;
                }
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder resp = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) resp.append(line);
                reader.close();
                conn.disconnect();

                JSONObject obj = new JSONObject(resp.toString());
                boolean enabled = obj.optBoolean("auto_reply_enabled", false);
                String text = obj.optString("auto_reply_text", "");

                handler.post(() -> {
                    autoReplySwitch.setChecked(enabled);
                    autoReplyTextInput.setText(text);
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private void saveSettings() {
        boolean enabled = autoReplySwitch.isChecked();
        String text = autoReplyTextInput.getText().toString().trim();
        if (text.isEmpty()) text = "আমি এখন অনুপস্থিত। মেসেজ পেয়েছি, শীঘ্রই উত্তর দিচ্ছি।";

        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/whatsapp/settings");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);

                JSONObject body = new JSONObject();
                body.put("auto_reply_enabled", enabled);
                body.put("auto_reply_text", text);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.close();

                int code = conn.getResponseCode();
                conn.disconnect();

                handler.post(() -> {
                    if (code >= 200 && code < 300) {
                        Toast.makeText(this, "অটো-রিপ্লাই সেটিংস সংরক্ষিত", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "সংরক্ষণ ব্যর্থ (HTTP " + code + ")", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(this, "ত্রুটি: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}
