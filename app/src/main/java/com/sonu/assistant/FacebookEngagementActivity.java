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

public class FacebookEngagementActivity extends Activity {
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backendUrl, accessKey;
    private LinearLayout container;
    private ScrollView scroll;
    private TextView statusText;
    private LinearLayout postsList;
    private EditText topicInput;
    private TextView suggestionResult;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        backendUrl = prefs.getString("cloud_url", "").replaceAll("/+$", "");
        accessKey = prefs.getString("cloud_access_key", "");
        buildUI();
        loadPosts();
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
        title.setText("📊 Facebook Engagement");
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

        // Analytics summary card
        LinearLayout analyticsCard = new LinearLayout(this);
        analyticsCard.setOrientation(LinearLayout.VERTICAL);
        analyticsCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        analyticsCard.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams acParams = new LinearLayout.LayoutParams(-1, -2);
        acParams.setMargins(0, 0, 0, dp(10));

        TextView analyticsTitle = new TextView(this);
        analyticsTitle.setText("📈 Engagement বিশ্লেষণ");
        analyticsTitle.setTextSize(16);
        analyticsTitle.setTextColor(Color.rgb(255, 220, 115));
        analyticsTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        analyticsCard.addView(analyticsTitle);

        statusText = new TextView(this);
        statusText.setText("পোস্ট লোড হচ্ছে...");
        statusText.setTextSize(13);
        statusText.setTextColor(Color.rgb(150, 170, 200));
        LinearLayout.LayoutParams stParams = new LinearLayout.LayoutParams(-1, -2);
        stParams.setMargins(0, dp(6), 0, dp(6));
        analyticsCard.addView(statusText, stParams);

        Button loadAnalyticsBtn = new Button(this);
        loadAnalyticsBtn.setText("📊 Analytics লোড করুন");
        loadAnalyticsBtn.setTextColor(Color.WHITE);
        loadAnalyticsBtn.setAllCaps(false);
        loadAnalyticsBtn.setBackground(panel(Color.rgb(0, 150, 100), Color.rgb(0, 255, 180), 20));
        LinearLayout.LayoutParams labParams = new LinearLayout.LayoutParams(-1, dp(44));
        analyticsCard.addView(loadAnalyticsBtn, labParams);
        loadAnalyticsBtn.setOnClickListener(v -> loadPosts());

        container.addView(analyticsCard, acParams);

        // AI Content Suggestion section
        LinearLayout aiCard = new LinearLayout(this);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        aiCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        aiCard.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams aiParams = new LinearLayout.LayoutParams(-1, -2);
        aiParams.setMargins(0, 0, dp(10), dp(10));

        TextView aiTitle = new TextView(this);
        aiTitle.setText("🤖 AI কনটেন্ট সাজেশন");
        aiTitle.setTextSize(16);
        aiTitle.setTextColor(Color.rgb(255, 220, 115));
        aiTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        aiCard.addView(aiTitle);

        topicInput = new EditText(this);
        topicInput.setHint("কনটেন্ট টপিক (যেমন: বাংলা সাহিত্য)");
        topicInput.setTextColor(Color.WHITE);
        topicInput.setHintTextColor(Color.rgb(150, 170, 200));
        topicInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        topicInput.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 10));
        LinearLayout.LayoutParams tiParams = new LinearLayout.LayoutParams(-1, -2);
        tiParams.setMargins(0, dp(8), 0, 0);
        aiCard.addView(topicInput, tiParams);

        Button suggestBtn = new Button(this);
        suggestBtn.setText("💡 পোস্ট আইডিয়া পান");
        suggestBtn.setTextColor(Color.WHITE);
        suggestBtn.setAllCaps(false);
        suggestBtn.setBackground(panel(Color.rgb(0, 105, 175), Color.rgb(70, 200, 255), 20));
        LinearLayout.LayoutParams sbParams = new LinearLayout.LayoutParams(-1, dp(44));
        sbParams.setMargins(0, dp(8), 0, 0);
        aiCard.addView(suggestBtn, sbParams);

        suggestionResult = new TextView(this);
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
            getFBSuggestions(topic, suggestionResult);
        });

        container.addView(aiCard, aiParams);

        // Posts list
        postsList = new LinearLayout(this);
        postsList.setOrientation(LinearLayout.VERTICAL);
        ScrollView postsScroll = new ScrollView(this);
        postsScroll.addView(postsList);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        container.addView(postsScroll, scrollParams);

        scroll = new ScrollView(this);
        scroll.addView(container);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
    }

    private void loadPosts() {
        statusText.setText("পোস্ট লোড হচ্ছে...");
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/facebook/engagement/posts");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                int code = conn.getResponseCode();
                BufferedReader reader = new BufferedReader(new InputStreamReader(
                        code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream()));
                StringBuilder resp = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) resp.append(line);
                reader.close();
                conn.disconnect();

                JSONArray arr = new JSONArray(resp.toString());

                handler.post(() -> {
                    postsList.removeAllViews();
                    if (arr.length() == 0) {
                        TextView empty = new TextView(this);
                        empty.setText("কোনো পোস্ট পাওয়া যায়নি।");
                        empty.setTextColor(Color.rgb(150, 170, 200));
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(20), dp(40), dp(20), dp(40));
                        postsList.addView(empty);
                        statusText.setText("০টি পোস্ট");
                        return;
                    }

                    long totalViews = 0, totalLikes = 0, totalComments = 0;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject p = arr.getJSONObject(i);
                        long views = p.optLong("views", 0);
                        long likes = p.optLong("likes", 0);
                        long comments = p.optLong("comments_count", 0);
                        totalViews += views; totalLikes += likes; totalComments += comments;

                        String message = p.optString("post_message", "No message");
                        String topic = p.optString("topic", "General");
                        String date = p.optString("post_created_at", "");
                        String permalink = p.optString("permalink_url", "");

                        LinearLayout card = new LinearLayout(this);
                        card.setOrientation(LinearLayout.VERTICAL);
                        card.setPadding(dp(12), dp(10), dp(12), dp(10));
                        card.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
                        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
                        cp.setMargins(0, 0, 0, dp(8));
                        postsList.addView(card, cp);

                        TextView msgTv = new TextView(this);
                        msgTv.setText(message.length() > 100 ? message.substring(0, 100) + "..." : message);
                        msgTv.setTextSize(14);
                        msgTv.setTextColor(Color.rgb(255, 230, 140));
                        msgTv.setTypeface(null, android.graphics.Typeface.BOLD);
                        card.addView(msgTv);

                        TextView statsTv = new TextView(this);
                        statsTv.setText(String.format("👁 %,d Views  ❤ %,d Likes  💬 %,d Comments  🔗 %,d Shares",
                                views, likes, comments, p.optLong("shares", 0)));
                        statsTv.setTextSize(12);
                        statsTv.setTextColor(Color.rgb(180, 200, 230));
                        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                        sp.setMargins(0, dp(4), 0, 0);
                        card.addView(statsTv, sp);

                        TextView topicTv = new TextView(this);
                        topicTv.setText("Topic: " + topic);
                        topicTv.setTextSize(12);
                        topicTv.setTextColor(Color.rgb(100, 200, 255));
                        card.addView(topicTv);

                        // Comment reply button
                        Button replyBtn = new Button(this);
                        replyBtn.setText("💬 কমেন্ট রিপ্লাই");
                        replyBtn.setTextColor(Color.WHITE);
                        replyBtn.setTextSize(12);
                        replyBtn.setAllCaps(false);
                        replyBtn.setBackground(panel(Color.rgb(0, 105, 175), Color.rgb(70, 200, 255), 15));
                        LinearLayout.LayoutParams rb = new LinearLayout.LayoutParams(-2, dp(36));
                        rb.setMargins(0, dp(6), 0, 0);
                        final String postId = p.optString("post_id", "");
                        replyBtn.setOnClickListener(v -> replyToComments(postId));
                        card.addView(replyBtn, rb);
                    }

                    statusText.setText(String.format("📊 %d পোস্ট  |  👁 %,d Views  |  ❤ %,d Likes  |  💬 %,d Comments",
                            arr.length(), totalViews, totalLikes, totalComments));
                });
            } catch (Exception e) {
                handler.post(() -> statusText.setText("লোড ত্রুটি: " + e.getMessage()));
            }
        }).start();
    }

    private void getFBSuggestions(String topic, TextView resultView) {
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

                String prompt = "আমি Facebook Page creator। টপিক: " + topic + "। আমাকে দাও:\n"
                        + "1. কোন ধরনের পোস্ট/ভিডিও Facebook-এ বেশি ভিউজ পায় তার বিশ্লেষণ\n"
                        + "2. ৩টি পোস্ট আইডিয়া (আকর্ষণীয়, engagement-friendly)\n"
                        + "3. প্রতিটি পোস্টের জন্য ক্যাপশন (বাংলায়, এনগেজিং)\n"
                        + "4. প্রতিটি পোস্টের জন্য ৫-১০টি হ্যাশট্যাগ\n"
                        + "5. কোন সময়ে পোস্ট করলে বেশি ভিউজ আসে\n"
                        + "6. ভিডিও পোস্ট করলে কোন ধরনের ভিডিও বেশি ভিউজ পায়\n\n"
                        + "বাংলায় উত্তর দাও।";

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

    private void replyToComments(String postId) {
        new AlertDialog.Builder(this)
                .setTitle("কমেন্ট রিপ্লাই")
                .setMessage("এই পোস্টের সমস্ত কমেন্টে AI-ভিত্তিক রিপ্লাই দেবেন?")
                .setPositiveButton("হ্যাঁ, রিপ্লাই দিন", (d, w) -> {
                    new Thread(() -> {
                        try {
                            URL url = new URL(backendUrl + "/api/facebook/engagement/reply-comments");
                            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                            conn.setRequestMethod("POST");
                            conn.setRequestProperty("x-access-key", accessKey);
                            conn.setRequestProperty("Content-Type", "application/json");
                            conn.setDoOutput(true);
                            conn.setConnectTimeout(15000);
                            conn.setReadTimeout(60000);

                            JSONObject body = new JSONObject();
                            body.put("post_id", postId);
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
                                    Toast.makeText(this, "কমেন্ট রিপ্লাই সম্পন্ন", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(this, "রিপ্লাই ব্যর্থ: " + resp.toString(), Toast.LENGTH_LONG).show();
                                }
                            });
                        } catch (Exception e) {
                            handler.post(() -> Toast.makeText(this, "ত্রুটি: " + e.getMessage(), Toast.LENGTH_LONG).show());
                        }
                    }).start();
                })
                .setNegativeButton("না", null)
                .show();
    }
}
