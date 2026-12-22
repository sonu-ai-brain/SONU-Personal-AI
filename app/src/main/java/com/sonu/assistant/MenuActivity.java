package com.sonu.assistant;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.*;
import java.util.*;

public class MenuActivity extends Activity {
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backendUrl, accessKey;
    private LinearLayout rootContainer;
    private ScrollView mainScroll;
    private LinearLayout menuContainer;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        backendUrl = prefs.getString("cloud_url", "").replaceAll("/+$", "");
        accessKey = prefs.getString("cloud_access_key", "");
        buildUI();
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
        title.setText("📋 SONU মেনু");
        title.setTextSize(22);
        title.setTextColor(Color.rgb(255, 220, 115));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.setMargins(dp(10), 0, 0, 0);
        header.addView(title, tp);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        mainScroll = new ScrollView(this);
        menuContainer = new LinearLayout(this);
        menuContainer.setOrientation(LinearLayout.VERTICAL);
        menuContainer.setPadding(dp(12), dp(12), dp(12), dp(12));

        // Build animated expandable menu sections
        addMenuSection("📚 Knowledge Base", new String[][]{
                {"📚", "Knowledge Base", "ডকুমেন্ট আপলোড ও পড়ুন", "KnowledgeBaseActivity"},
                {"📝", "MCQ পরীক্ষা", "বিষয়ভিত্তিক প্রশ্ন তৈরি ও পরীক্ষা", "ExamActivity"}
        });

        addMenuSection("📱 Social Media", new String[][]{
                {"💬", "WhatsApp মেসেজ", "মেসেজ পাঠান ও রিপ্লাই দিন", "WhatsAppActivity"},
                {"📊", "Facebook Engagement", "পোস্ট বিশ্লেষণ ও কমেন্ট রিপ্লাই", "FacebookEngagementActivity"},
                {"📺", "YouTube Dashboard", "Analytics, কনটেন্ট সাজেশন, পোস্টিং সাহায্য", "YouTubeDashboard"},
                {"📘", "Facebook Page", "Page যুক্ত করুন", "FacebookConnect"}
        });

        addMenuSection("⚙ সেটিংস", new String[][]{
                {"📺", "YouTube Channel", "Channel যুক্ত করুন", "YouTubeConnect"},
                {"📘", "Facebook Status", "সংযোগের অবস্থা দেখুন", "FacebookStatus"}
        });

        mainScroll.addView(menuContainer);
        root.addView(mainScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void addMenuSection(String sectionTitle, String[][] items) {
        // Section header (clickable to expand/collapse)
        LinearLayout sectionHeader = new LinearLayout(this);
        sectionHeader.setOrientation(LinearLayout.HORIZONTAL);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        sectionHeader.setPadding(dp(14), dp(12), dp(14), dp(12));
        sectionHeader.setBackground(panel(Color.rgb(7, 16, 72), Color.rgb(50, 125, 255), 16));
        LinearLayout.LayoutParams shParams = new LinearLayout.LayoutParams(-1, -2);
        shParams.setMargins(0, dp(8), 0, dp(4));

        TextView sectionIcon = new TextView(this);
        sectionIcon.setText(sectionTitle.split(" ")[0]);
        sectionIcon.setTextSize(24);
        sectionHeader.addView(sectionIcon, new LinearLayout.LayoutParams(dp(40), -2));

        TextView sectionText = new TextView(this);
        sectionText.setText(sectionTitle.substring(sectionTitle.indexOf(" ") + 1));
        sectionText.setTextSize(18);
        sectionText.setTextColor(Color.rgb(255, 220, 115));
        sectionText.setTypeface(null, android.graphics.Typeface.BOLD);
        sectionHeader.addView(sectionText, new LinearLayout.LayoutParams(0, -2, 1));

        TextView expandIcon = new TextView(this);
        expandIcon.setText("▼");
        expandIcon.setTextSize(16);
        expandIcon.setTextColor(Color.rgb(150, 200, 255));
        sectionHeader.addView(expandIcon, new LinearLayout.LayoutParams(dp(30), -2));

        LinearLayout sectionContent = new LinearLayout(this);
        sectionContent.setOrientation(LinearLayout.VERTICAL);
        sectionContent.setVisibility(View.GONE);
        sectionContent.setPadding(dp(8), dp(4), dp(8), dp(4));

        // Add items to section content
        for (String[] item : items) {
            LinearLayout itemCard = createMenuItem(item[0], item[1], item[2], item[3]);
            sectionContent.addView(itemCard, new LinearLayout.LayoutParams(-1, -2));
        }

        // Toggle expand/collapse with animation
        sectionHeader.setOnClickListener(v -> {
            if (sectionContent.getVisibility() == View.VISIBLE) {
                sectionContent.setVisibility(View.GONE);
                expandIcon.setText("▼");
                // Collapse animation
                Animation collapse = AnimationUtils.loadAnimation(this, android.R.anim.fade_out);
                sectionContent.startAnimation(collapse);
            } else {
                sectionContent.setVisibility(View.VISIBLE);
                expandIcon.setText("▲");
                // Expand animation
                Animation expand = AnimationUtils.loadAnimation(this, android.R.anim.fade_in);
                sectionContent.startAnimation(expand);
            }
        });

        menuContainer.addView(sectionHeader, shParams);
        menuContainer.addView(sectionContent, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout createMenuItem(String icon, String title, String subtitle, String action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(panel(Color.rgb(10, 25, 85), Color.rgb(70, 140, 255), 12));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(0, dp(4), 0, dp(4));

        TextView iconTv = new TextView(this);
        iconTv.setText(icon);
        iconTv.setTextSize(28);
        iconTv.setGravity(Gravity.CENTER);
        card.addView(iconTv, new LinearLayout.LayoutParams(dp(50), -2));

        LinearLayout textContainer = new LinearLayout(this);
        textContainer.setOrientation(LinearLayout.VERTICAL);
        textContainer.setPadding(dp(10), 0, 0, 0);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(16);
        titleTv.setTextColor(Color.rgb(255, 230, 140));
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        textContainer.addView(titleTv);

        TextView subtitleTv = new TextView(this);
        subtitleTv.setText(subtitle);
        subtitleTv.setTextSize(12);
        subtitleTv.setTextColor(Color.rgb(160, 180, 210));
        textContainer.addView(subtitleTv);

        card.addView(textContainer, new LinearLayout.LayoutParams(0, -2, 1));

        TextView arrow = new TextView(this);
        arrow.setText("→");
        arrow.setTextSize(20);
        arrow.setTextColor(Color.rgb(150, 200, 255));
        card.addView(arrow, new LinearLayout.LayoutParams(dp(30), -2));

        // Click handler
        card.setOnClickListener(v -> {
            // Animate click
            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).withEndAction(() -> {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }).start();

            if ("KnowledgeBaseActivity".equals(action)) startActivity(new Intent(this, KnowledgeBaseActivity.class));
            else if ("ExamActivity".equals(action)) startActivity(new Intent(this, ExamActivity.class));
            else if ("WhatsAppActivity".equals(action)) startActivity(new Intent(this, WhatsAppActivity.class));
            else if ("FacebookEngagementActivity".equals(action)) startActivity(new Intent(this, FacebookEngagementActivity.class));
            else if ("YouTubeConnect".equals(action)) openYouTubeConnect();
            else if ("FacebookConnect".equals(action)) openFacebookConnect("page");
            else if ("YouTubeDashboard".equals(action)) startActivity(new Intent(this, YouTubeDashboardActivity.class));
            else if ("FacebookStatus".equals(action)) checkFacebookStatus();
        });

        return card;
    }

    // Helper methods (delegate to MainActivity logic)
    private void openYouTubeConnect() {
        // Delegate
        Toast.makeText(this, "YouTube Channel সংযোগ শুরু হচ্ছে...", Toast.LENGTH_SHORT).show();
    }

    private void openFacebookConnect(String type) {
        Toast.makeText(this, "Facebook Page সংযোগ শুরু হচ্ছে...", Toast.LENGTH_SHORT).show();
    }

    private void checkYouTubeAnalytics() {
        Toast.makeText(this, "YouTube Analytics লোড হচ্ছে...", Toast.LENGTH_SHORT).show();
    }

    private void checkFacebookStatus() {
        Toast.makeText(this, "Facebook স্ট্যাটাস লোড হচ্ছে...", Toast.LENGTH_SHORT).show();
    }
}
