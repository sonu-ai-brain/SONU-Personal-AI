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

/** SONU home presentation layer. Does not change assistant services or data. */
final class SonuHomeUi {
    private static final int BG = Color.rgb(8, 13, 38);
    private static final int VIOLET = Color.rgb(118, 74, 230);
    private static final int CYAN = Color.rgb(26, 177, 225);
    private static final String PREFS = "sonu_home_ui";
    private SonuHomeUi() {}

    static void attach(Activity activity, FrameLayout root, FrameLayout stage,
                       View menu, View ask, Runnable openMenu, Runnable openAsk) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        styleFloating(activity, menu, true);
        styleFloating(activity, ask, false);
        installDrag(activity, stage, menu, "menu", true, prefs);
        installDrag(activity, stage, ask, "ask", false, prefs);
        addQuickNavigation(activity, root, openMenu, openAsk);
    }

    private static int dp(Activity a, float value) {
        return (int)(value * a.getResources().getDisplayMetrics().density + .5f);
    }

    private static GradientDrawable shape(Activity a, int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{fill, Color.rgb(24, 39, 91), BG});
        d.setCornerRadius(dp(a, radius));
        d.setStroke(dp(a, 1), stroke);
        return d;
    }

    private static void styleFloating(Activity a, View view, boolean left) {
        if (!(view instanceof TextView)) return;
        TextView button = (TextView)view;
        String controlText = left ? "☰\nMENU" : "✧\nASK SONU";
        SpannableString styledText = new SpannableString(controlText);
        styledText.setSpan(new RelativeSizeSpan(1.75f), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(styledText, TextView.BufferType.SPANNABLE);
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
                down[0] = event.getRawX();
                down[1] = event.getRawY();
                down[2] = v.getX();
                down[3] = v.getY();
                moved[0] = false;
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = event.getRawX() - down[0];
                float dy = event.getRawY() - down[1];
                if (Math.abs(dx) + Math.abs(dy) > dp(a, 7)) moved[0] = true;
                if (moved[0]) {
                    float x = down[2] + dx;
                    float y = down[3] + dy;
                    x = Math.max(-dp(a, 32), Math.min(root.getWidth() - dp(a, 32), x));
                    y = Math.max(dp(a, 48), Math.min(root.getHeight() - dp(a, 120), y));
                    v.setX(x);
                    v.setY(y);
                }
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (moved[0]) {
                    boolean snapLeft = v.getX() + v.getWidth() / 2f < root.getWidth() / 2f;
                    float x = snapLeft ? -dp(a, 32) : root.getWidth() - dp(a, 32);
                    float y = Math.max(dp(a, 48), Math.min(root.getHeight() - dp(a, 120), v.getY()));
                    v.animate().x(x).y(y).setDuration(180).start();
                    prefs.edit().putBoolean(key + "_custom", true)
                            .putFloat(key + "_x", x).putFloat(key + "_y", y).apply();
                } else {
                    v.performClick();
                }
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
                                           Runnable openMenu, Runnable openAsk) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(a, 5), dp(a, 5), dp(a, 5), dp(a, 5));
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.argb(238, 12, 25, 66), Color.argb(242, 36, 22, 88)});
        background.setCornerRadius(dp(a, 24));
        background.setStroke(dp(a, 1), Color.argb(150, 118, 150, 255));
        bar.setBackground(background);
        bar.setElevation(dp(a, 12));

        String[] labels = {"⌂\nHome", "✓\nTasks", "◉\nMemory", "⌕\nSearch", "•••\nMore"};
        Runnable[] actions = {
                () -> { }, openMenu, openMenu, openAsk, openMenu
        };
        final int[] selectedIndex = {0};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView item = new TextView(a);
            item.setText(labels[i]);
            item.setTextColor(i == 0 ? Color.WHITE : Color.rgb(210, 220, 255));
            item.setTextSize(10);
            item.setTypeface(Typeface.DEFAULT_BOLD);
            item.setGravity(Gravity.CENTER);
            item.setLineSpacing(0f, 0.9f);
            item.setPadding(dp(a, 2), dp(a, 3), dp(a, 2), dp(a, 3));
            if (i == 0) item.setBackground(shape(a, Color.argb(170, 72, 72, 190),
                    Color.argb(150, 160, 180, 255), 16));
            item.setContentDescription(labels[i].replace("\n", " "));
            item.setFocusable(true);
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
            item.setOnClickListener(v -> {
                selectedIndex[0] = index;
                for (int j = 0; j < bar.getChildCount(); j++) {
                    TextView navItem = (TextView) bar.getChildAt(j);
                    boolean selected = j == selectedIndex[0];
                    navItem.setTextColor(selected ? Color.WHITE : Color.rgb(210, 220, 255));
                    navItem.setBackground(selected
                            ? shape(a, Color.argb(170, 72, 72, 190),
                                    Color.argb(150, 160, 180, 255), 16)
                            : null);
                }
                actions[index].run();
            });
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                -1, dp(a, 62), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.leftMargin = dp(a, 16);
        params.rightMargin = dp(a, 16);
        params.bottomMargin = dp(a, 10);
        root.addView(bar, params);
    }
}
