package com.sonu.assistant;

import android.app.Activity;
import android.app.AlertDialog;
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

public class YouTubeDashboardActivity extends Activity {
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backendUrl, accessKey;
    private LinearLayout container;
    private ScrollView scroll;
    private TextView statusText;
    private LinearLayout analyticsContainer;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        backendUrl = prefs.getString("cloud_url", "").replaceAll("/+$", "");
        accessKey = prefs.getString("cloud_access_key", "");
        buildUI();
        loadAnalytics();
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
        title.setText("📺 YouTube Dashboard");
        title.setTextSize(20);
        title.setTextColor(Color.rgb(255, 220, 115));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.setMargins(dp(10), 0, 0, 0);
        header.addView(title, tp);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(12), dp(10), dp(12), dp(10));

        // Analytics summary
        LinearLayout summaryCard = new LinearLayout(this);
        summaryCard.setOrientation(LinearLayout.VERTICAL);
        summaryCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        summaryCard.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams scParams = new LinearLayout.LayoutParams(-1, -2);
        scParams.setMargins(0, 0, 0, dp(10));

        TextView summaryTitle = new TextView(this);
        summaryTitle.setText("📊 Channel Analytics");
        summaryTitle.setTextSize(16);
        summaryTitle.setTextColor(Color.rgb(255, 220, 115));
        summaryTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        summaryCard.addView(summaryTitle);

        statusText = new TextView(this);
        statusText.setText("Analytics লোড হচ্ছে...");
        statusText.setTextSize(13);
        statusText.setTextColor(Color.rgb(150, 170, 200));
        LinearLayout.LayoutParams stParams = new LinearLayout.LayoutParams(-1, -2);
        stParams.setMargins(0, dp(6), 0, dp(6));
        summaryCard.addView(statusText, stParams);

        Button loadBtn = new Button(this);
        loadBtn.setText("🔄 Analytics রিফ্রেশ");
        loadBtn.setTextColor(Color.WHITE);
        loadBtn.setAllCaps(false);
        loadBtn.setBackground(panel(Color.rgb(0, 150, 100), Color.rgb(0, 255, 180), 20));
        LinearLayout.LayoutParams lbParams = new LinearLayout.LayoutParams(-1, dp(44));
        summaryCard.addView(loadBtn, lbParams);
        loadBtn.setOnClickListener(v -> loadAnalytics());

        container.addView(summaryCard, scParams);

        // AI Suggestions section
        LinearLayout aiCard = new LinearLayout(this);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        aiCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        aiCard.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams aiParams = new LinearLayout.LayoutParams(-1, -2);
        aiParams.setMargins(0, 0, 0, dp(10));

        TextView aiTitle = new TextView(this);
        aiTitle.setText("🤖 AI কনটেন্ট সাজেশন");
        aiTitle.setTextSize(16);
        aiTitle.setTextColor(Color.rgb(255, 220, 115));
        aiTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        aiCard.addView(aiTitle);

        EditText topicInput = new EditText(this);
        topicInput.setHint("কনটেন্ট টপিক (যেমন: বাংলা সাহিত্য)");
        topicInput.setTextColor(Color.WHITE);
        topicInput.setHintTextColor(Color.rgb(150, 170, 200));
        topicInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        topicInput.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
        LinearLayout.LayoutParams tiParams = new LinearLayout.LayoutParams(-1, -2);
        tiParams.setMargins(0, dp(8), 0, 0);
        aiCard.addView(topicInput, tiParams);

        Button suggestBtn = new Button(this);
        suggestBtn.setText("💡 কনটেন্ট আইডিয়া পান");
        suggestBtn.setTextColor(Color.WHITE);
        suggestBtn.setAllCaps(false);
        suggestBtn.setBackground(panel(Color.rgb(0, 105, 175), Color.rgb(70, 200, 255), 20));
        LinearLayout.LayoutParams sbParams = new LinearLayout.LayoutParams(-1, dp(44));
        sbParams.setMargins(0, dp(8), 0, 0);
        aiCard.addView(suggestBtn, sbParams);

        TextView suggestionResult = new TextView(this);
        suggestionResult.setText("");
        suggestionResult.setTextSize(13);
        suggestionResult.setTextColor(Color.rgb(200, 220, 255));
        suggestionResult.setPadding(dp(8), dp(8), dp(8), dp(8));
        aiCard.addView(suggestionResult);

        suggestBtn.setOnClickListener(v -> {
            String topic = topicInput.getText().toString().trim();
            if (topic.isEmpty()) {
                Toast.makeText(this, "টপিক লিখুন", Toast.LENGTH_SHORT).show();
                return;
            }
            getSuggestions(topic, suggestionResult);
        });

        container.addView(aiCard, aiParams);

        // Analytics details container
        analyticsContainer = new LinearLayout(this);
        analyticsContainer.setOrientation(LinearLayout.VERTICAL);
        ScrollView analyticsScroll = new ScrollView(this);
        analyticsScroll.addView(analyticsContainer);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        container.addView(analyticsScroll, scrollParams);

        scroll = new ScrollView(this);
        scroll.addView(container);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
    }

    private void loadAnalytics() {
        statusText.setText("Analytics লোড হচ্ছে...");
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/youtube/analytics");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                int code = conn.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder raw = new StringBuilder();
                if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) raw.append(line);
                }
                conn.disconnect();

                JSONObject data = new JSONObject(raw.toString());
                if (code < 200 || code >= 300) throw new Exception(data.optString("error", "Analytics পাওয়া যায়নি।"));

                JSONObject channel = data.optJSONObject("channel");
                JSONObject totals = data.optJSONObject("totals");
                JSONArray rows = data.optJSONArray("analytics");

                handler.post(() -> {
                    analyticsContainer.removeAllViews();

                    // Channel info card
                    LinearLayout channelCard = new LinearLayout(this);
                    channelCard.setOrientation(LinearLayout.VERTICAL);
                    channelCard.setPadding(dp(12), dp(10), dp(12), dp(10));
                    channelCard.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
                    LinearLayout.LayoutParams ccParams = new LinearLayout.LayoutParams(-1, -2);
                    ccParams.setMargins(0, 0, 0, dp(8));

                    TextView channelName = new TextView(this);
                    channelName.setText("📺 " + (channel == null ? "অজানা" : channel.optString("title", "YouTube")));
                    channelName.setTextSize(16);
                    channelName.setTextColor(Color.rgb(255, 230, 140));
                    channelName.setTypeface(null, android.graphics.Typeface.BOLD);
                    channelCard.addView(channelName);

                    TextView channelStats = new TextView(this);
                    channelStats.setText(String.format("Subscribers: %s  |  Views: %s  |  Videos: %s",
                            totals == null ? "—" : totals.optString("subscriberCount", "—"),
                            totals == null ? "—" : totals.optString("viewCount", "—"),
                            totals == null ? "—" : totals.optString("videoCount", "—")));
                    channelStats.setTextSize(13);
                    channelStats.setTextColor(Color.rgb(180, 200, 230));
                    channelCard.addView(channelStats);

                    analyticsContainer.addView(channelCard, ccParams);

                    // Analytics rows
                    if (rows != null && rows.length() > 0) {
                        TextView rowsTitle = new TextView(this);
                        rowsTitle.setText("📅 দৈনিক Analytics (সর্বশেষ " + rows.length() + " দিন)");
                        rowsTitle.setTextSize(14);
                        rowsTitle.setTextColor(Color.rgb(255, 220, 115));
                        rowsTitle.setTypeface(null, android.graphics.Typeface.BOLD);
                        LinearLayout.LayoutParams rtParams = new LinearLayout.LayoutParams(-1, -2);
                        rtParams.setMargins(0, dp(8), 0, dp(4));
                        analyticsContainer.addView(rowsTitle, rtParams);

                        for (int i = 0; i < Math.min(rows.length(), 10); i++) {
                            JSONObject row = rows.getJSONObject(i);
                            LinearLayout rowCard = new LinearLayout(this);
                            rowCard.setOrientation(LinearLayout.HORIZONTAL);
                            rowCard.setPadding(dp(10), dp(6), dp(10), dp(6));
                            rowCard.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
                            LinearLayout.LayoutParams rcParams = new LinearLayout.LayoutParams(-1, -2);
                            rcParams.setMargins(0, 0, 0, dp(4));

                            TextView dateTv = new TextView(this);
                            dateTv.setText(row.optString("day", "—"));
                            dateTv.setTextSize(12);
                            dateTv.setTextColor(Color.rgb(200, 220, 255));
                            rowCard.addView(dateTv, new LinearLayout.LayoutParams(0, -2, 1));

                            TextView viewsTv = new TextView(this);
                            viewsTv.setText("👁 " + row.optString("views", "0"));
                            viewsTv.setTextSize(12);
                            viewsTv.setTextColor(Color.rgb(150, 255, 180));
                            rowCard.addView(viewsTv, new LinearLayout.LayoutParams(0, -2, 1));

                            TextView subsTv = new TextView(this);
                            subsTv.setText("👥 " + row.optString("subscribersGained", "0"));
                            subsTv.setTextSize(12);
                            subsTv.setTextColor(Color.rgb(255, 200, 100));
                            rowCard.addView(subsTv, new LinearLayout.LayoutParams(0, -2, 1));

                            analyticsContainer.addView(rowCard, rcParams);
                        }
                    }

                    statusText.setText("Analytics লোড সম্পন্ন");
                });
            } catch (Exception e) {
                handler.post(() -> statusText.setText("লোড ত্রুটি: " + e.getMessage()));
            }
        }).start();
    }

    private void getSuggestions(String topic, TextView resultView) {
        resultView.setText("AI সাজেশন তৈরি হচ্ছে...");
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/chat");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(120000);

                String prompt = "আমি YouTube creator। টপিক: " + topic + "। আমাকে দাও:\n1. ৩টি ভিডিও টাইটেল আইডিয়া (আকর্ষণীয়, SEO-friendly)\n2. ৩টি থামনেল টেক্সট আইডিয়া (সংক্ষিপ্ত, আকর্ষণীয়)\n3. কনটেন্ট স্ট্রাকচার (ভিডিওর ধাপে ধাপে বিষয়বস্তু)\n4. ট্যাগ/কিওয়ার্ড সাজেশন\n5. কোন ধরনের কনটেন্ট বেশি ভিউজ পায় তার সাজেশন\n\nবাংলায় উত্তর দাও।";

                JSONObject body = new JSONObject();
                JSONArray msgs = new JSONArray();
                JSONObject m = new JSONObject(); m.put("role", "user"); m.put("content", prompt);
                msgs.put(m);
                body.put("messages", msgs);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.close();

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder full = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6).trim();
                        if (data.equals("[DONE]")) break;
                        try {
                            JSONObject ev = new JSONObject(data);
                            if (ev.has("text")) full.append(ev.optString("text"));
                            if (ev.has("delta")) full.append(ev.optString("delta"));
                            if (ev.has("content")) full.append(ev.optString("content"));
                        } catch (Exception ignored) {}
                    }
                }
                br.close();
                conn.disconnect();

                String result = full.toString().trim();
                if (result.isEmpty()) result = "সাজেশন পাওয়া যায়নি।";

                final String finalResult = result;
                handler.post(() -> resultView.setText(finalResult));
            } catch (Exception e) {
                handler.post(() -> resultView.setText("ত্রুটি: " + e.getMessage()));
            }
        }).start();
    }
}
