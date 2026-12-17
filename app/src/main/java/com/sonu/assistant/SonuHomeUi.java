package com.sonu.assistant;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Avatar-free SONU Neon Dark home presentation. */
final class SonuHomeUi {
    private static final int BG = Color.rgb(5, 11, 29);
    private static final int PANEL = Color.rgb(12, 25, 52);
    private static final int VIOLET = Color.rgb(103, 76, 220);
    private static final int CYAN = Color.rgb(24, 190, 224);
    private static final int TEXT = Color.rgb(235, 245, 255);
    private static final int MUTED = Color.rgb(153, 179, 207);
    private static final String PREFS = "sonu_home_ui";
    private SonuHomeUi() {}

    static void attach(Activity activity, FrameLayout root, FrameLayout stage,
                       View menu, View ask, Runnable openMenu, Runnable openAsk,
                       Runnable openTasks, Runnable openMemory, Runnable openSearch,
                       Runnable openKnowledge, Runnable openLive, Runnable openAiSettings) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        stage.setBackgroundColor(BG);
        addDashboard(activity, stage, openAsk, openTasks, openMemory,
                openKnowledge, openLive, openAiSettings);
        styleFloating(activity, menu, true);
        styleFloating(activity, ask, false);
        installDrag(activity, stage, menu, "menu", true, prefs);
        installDrag(activity, stage, ask, "ask", false, prefs);
        addQuickNavigation(activity, root, openMenu, openTasks, openMemory, openSearch, openMenu);
    }

    private static int dp(Activity a, float value) {
        return (int)(value * a.getResources().getDisplayMetrics().density + .5f);
    }

    private static GradientDrawable shape(Activity a, int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{fill, Color.rgb(17, 38, 77), BG});
        d.setCornerRadius(dp(a, radius));
        d.setStroke(dp(a, 1), stroke);
        return d;
    }

    private static TextView label(Activity a, String value, int size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private static void addDashboard(Activity a, FrameLayout stage,
                                     Runnable ask, Runnable tasks, Runnable memory,
                                     Runnable knowledge, Runnable live, Runnable settings) {
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(a, 24), dp(a, 12), dp(a, 24), dp(a, 12));

        TextView emblem = label(a, "S", 34, Color.WHITE, true);
        GradientDrawable orb = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{CYAN, VIOLET, Color.rgb(27, 45, 108)});
        orb.setShape(GradientDrawable.OVAL);
        orb.setStroke(dp(a, 2), Color.rgb(132, 226, 255));
        emblem.setBackground(orb);
        emblem.setElevation(dp(a, 12));
        LinearLayout.LayoutParams orbParams = new LinearLayout.LayoutParams(dp(a, 76), dp(a, 76));
        orbParams.bottomMargin = dp(a, 12);
        content.addView(emblem, orbParams);

        TextView title = label(a, "SONU", 27, TEXT, true);
        title.setLetterSpacing(.18f);
        content.addView(title);
        TextView subtitle = label(a, "আপনার ব্যক্তিগত বাংলা AI সহকারী", 13, MUTED, false);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, dp(a, 30));
        subParams.bottomMargin = dp(a, 18);
        content.addView(subtitle, subParams);

        TextView hint = label(a, "আপনি কী করতে চান?", 15, TEXT, true);
        hint.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, dp(a, 32));
        hintParams.bottomMargin = dp(a, 8);
        content.addView(hint, hintParams);

        String[] names = {"✧  SONU-কে জিজ্ঞাসা", "✓  Tasks", "◉  Memory",
                "▤  Knowledge Base", "◷  Live Activity", "⚙  Cloud / Local AI"};
        String[] details = {"লিখে বা কণ্ঠে কথা বলুন", "কাজ ও রিমাইন্ডার পরিচালনা",
                "সংরক্ষিত তথ্য দেখুন", "আপনার ফাইল থেকে উত্তর", "কাজের অগ্রগতি দেখুন",
                "AI সংযোগ ও সেটিংস"};
        Runnable[] actions = {ask, tasks, memory, knowledge, live, settings};
        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER);
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col;
                LinearLayout tile = new LinearLayout(a);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(dp(a, 11), dp(a, 8), dp(a, 8), dp(a, 8));
                tile.setBackground(shape(a, PANEL, index == 0 ? CYAN : Color.rgb(49, 85, 145), 17));
                TextView name = label(a, names[index], 13, TEXT, true);
                name.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                TextView detail = label(a, details[index], 10, MUTED, false);
                detail.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                tile.addView(name);
                tile.addView(detail);
                tile.setClickable(true);
                tile.setFocusable(true);
                tile.setOnClickListener(v -> actions[index].run());
                LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, dp(a, 66), 1);
                if (col == 0) tileParams.rightMargin = dp(a, 6);
                else tileParams.leftMargin = dp(a, 6);
                line.addView(tile, tileParams);
            }
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(-1, dp(a, 66));
            lineParams.bottomMargin = dp(a, 9);
            content.addView(line, lineParams);
        }

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = dp(a, 52);
        params.bottomMargin = dp(a, 158);
        stage.addView(content, params);
    }

    private static void styleFloating(Activity a, View view, boolean left) {
        if (!(view instanceof TextView)) return;
        TextView button = (TextView)view;
        String controlText = left ? "☰\nMENU" : "✧\nASK";
        SpannableString styled = new SpannableString(controlText);
        styled.setSpan(new RelativeSizeSpan(1.65f), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(styled, TextView.BufferType.SPANNABLE);
        button.setTextSize(10);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setBackground(shape(a, left ? VIOLET : CYAN,
                left ? Color.rgb(193, 160, 255) : Color.rgb(130, 235, 255), 40));
        button.setElevation(dp(a, 16));
        button.setContentDescription(left ? "SONU Menu" : "Ask SONU");
        button.setClickable(true);
    }

    private static void installDrag(Activity a, FrameLayout root, View view,
                                    String key, boolean left, SharedPreferences prefs) {
        final float[] down = new float[4];
        final boolean[] moved = {false};
        view.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX(); down[1] = event.getRawY();
                down[2] = v.getX(); down[3] = v.getY(); moved[0] = false;
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = event.getRawX() - down[0], dy = event.getRawY() - down[1];
                if (Math.abs(dx) + Math.abs(dy) > dp(a, 7)) moved[0] = true;
                if (moved[0]) {
                    float x = Math.max(-dp(a, 32), Math.min(root.getWidth() - dp(a, 32), down[2] + dx));
                    float y = Math.max(dp(a, 48), Math.min(root.getHeight() - dp(a, 120), down[3] + dy));
                    v.setX(x); v.setY(y);
                }
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (moved[0]) {
                    boolean snapLeft = v.getX() + v.getWidth() / 2f < root.getWidth() / 2f;
                    float x = snapLeft ? -dp(a, 32) : root.getWidth() - dp(a, 32);
                    float y = Math.max(dp(a, 48), Math.min(root.getHeight() - dp(a, 120), v.getY()));
                    v.animate().x(x).y(y).setDuration(180).start();
                    prefs.edit().putBoolean(key + "_custom", true).putFloat(key + "_x", x)
                            .putFloat(key + "_y", y).apply();
                } else v.performClick();
                return true;
            }
            return true;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (prefs.getBoolean(key + "_custom", false)) {
                float x = prefs.getFloat(key + "_x", left ? -dp(a, 32) : root.getWidth() - dp(a, 32));
                float y = prefs.getFloat(key + "_y", (root.getHeight() - dp(a, 64)) / 2f);
                view.setX(Math.max(-dp(a, 32), Math.min(root.getWidth() - dp(a, 32), x)));
                view.setY(Math.max(dp(a, 48), Math.min(root.getHeight() - dp(a, 120), y)));
            }
        });
    }

    private static void addQuickNavigation(Activity a, FrameLayout root,
                                           Runnable home, Runnable tasks, Runnable memory,
                                           Runnable search, Runnable more) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(a, 5), dp(a, 5), dp(a, 5), dp(a, 5));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(10, 25, 57), Color.rgb(24, 25, 75)});
        bg.setCornerRadius(dp(a, 24));
        bg.setStroke(dp(a, 1), Color.argb(170, 35, 153, 210));
        bar.setBackground(bg);
        bar.setElevation(dp(a, 12));
        String[] labels = {"⌂\nHome", "✓\nTasks", "◉\nMemory", "⌕\nSearch", "•••\nMore"};
        Runnable[] actions = {home, tasks, memory, search, more};
        final int[] selected = {0};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView item = label(a, labels[i], 10, i == 0 ? TEXT : MUTED, true);
            item.setLineSpacing(0f, .9f);
            item.setPadding(dp(a, 2), dp(a, 3), dp(a, 2), dp(a, 3));
            if (i == 0) item.setBackground(shape(a, Color.rgb(34, 77, 130), CYAN, 16));
            item.setContentDescription(labels[i].replace("\n", " "));
            item.setFocusable(true);
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
            item.setOnClickListener(v -> {
                selected[0] = index;
                for (int j = 0; j < bar.getChildCount(); j++) {
                    TextView child = (TextView)bar.getChildAt(j);
                    boolean active = j == selected[0];
                    child.setTextColor(active ? TEXT : MUTED);
                    child.setBackground(active ? shape(a, Color.rgb(34, 77, 130), CYAN, 16) : null);
                }
                actions[index].run();
            });
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, dp(a, 62),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.leftMargin = dp(a, 16); params.rightMargin = dp(a, 16);
        params.bottomMargin = dp(a, 10);
        root.addView(bar, params);
    }
}
