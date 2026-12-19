package com.sonu.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Transparent layer above the SONU screen: two half-visible edge buttons (Menu left, Ask SONU right)
 * and draggable Mini / Expanded / Full panels with breadcrumb navigation.
 * Touches outside its children pass through to the screen below.
 */
public class FloatingOverlay extends FrameLayout {
    public interface Host {
        void openKnowledgeBase();
        void openSettings();
        void toggleHandsFree();
        void ask(String text);
        void mic();
    }

    private enum Size { MINI, EXPANDED, FULL }

    private interface Builder { View build(); }

    private static class Screen {
        final String[] path; final Size size; final Builder builder;
        Screen(String[] path, Size size, Builder builder) { this.path = path; this.size = size; this.builder = builder; }
    }

    private final Host host;
    private final SharedPreferences prefs;
    private final int btn;
    private final int touchSlop;
    private final Deque<Screen> stack = new ArrayDeque<>();
    private EdgeButton menuButton, askButton;
    private LinearLayout panel;
    private FrameLayout panelBody;
    private TextView crumb;
    private boolean sizeToggled;

    public FloatingOverlay(Activity activity, Host host) {
        super(activity);
        this.host = host;
        this.prefs = activity.getSharedPreferences("sonu_layout", Context.MODE_PRIVATE);
        this.btn = dp(58);
        this.touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        setClipChildren(false);
        menuButton = new EdgeButton("☰", true, Color.rgb(90, 60, 235), Color.rgb(0, 160, 255));
        askButton = new EdgeButton("💬", false, Color.rgb(0, 140, 235), Color.rgb(140, 70, 245));
        addView(menuButton, new LayoutParams(btn, btn));
        addView(askButton, new LayoutParams(btn, btn));
        menuButton.setOnToggle(open -> { if (open) { askButton.collapse(); openMenu(); } else closePanel(); });
        askButton.setOnToggle(open -> { if (open) { menuButton.collapse(); openAsk(); } else closePanel(); });
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed) { menuButton.place(); askButton.place(); }
    }

    // ---------------- Edge buttons ----------------
    private interface Toggle { void onToggle(boolean open); }

    private class EdgeButton extends TextView {
        private final boolean leftSide;
        private boolean onLeft, open, dragging;
        private float downX, downY, startX, startY;
        private Toggle toggle;
        private final String key;

        EdgeButton(String icon, boolean leftSide, int c1, int c2) {
            super(FloatingOverlay.this.getContext());
            this.leftSide = leftSide; this.onLeft = leftSide;
            this.key = leftSide ? "menu" : "ask";
            setText(icon); setTextSize(24); setTextColor(Color.WHITE); setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
            g.setShape(GradientDrawable.OVAL); g.setStroke(dp(2), Color.argb(200, 170, 220, 255));
            setBackground(g); setElevation(dp(8)); setAlpha(0.92f);
        }

        void setOnToggle(Toggle t) { toggle = t; }

        float hiddenX(boolean left) { return left ? -btn / 2f : getParentWidth() - btn / 2f; }
        float shownX(boolean left) { return left ? dp(10) : getParentWidth() - btn - dp(10); }
        private int getParentWidth() { return FloatingOverlay.this.getWidth(); }

        void place() {
            onLeft = prefs.getBoolean(key + "_left", leftSide);
            float h = FloatingOverlay.this.getHeight();
            float y = prefs.getFloat(key + "_y", h / 2f - btn / 2f);
            setY(clampY(y));
            setX(open ? shownX(onLeft) : hiddenX(onLeft));
        }

        float clampY(float y) {
            float h = FloatingOverlay.this.getHeight();
            return Math.max(dp(70), Math.min(y, h - btn - dp(110))); // keep clear of header and bottom controls
        }

        void collapse() {
            if (!open) return;
            open = false;
            animate().x(hiddenX(onLeft)).scaleX(1f).scaleY(1f).setDuration(220).start();
        }

        private void setOpen(boolean v, boolean notify) {
            open = v;
            animate().x(v ? shownX(onLeft) : hiddenX(onLeft)).scaleX(v ? 1.18f : 1f).scaleY(v ? 1.18f : 1f).setDuration(240).start();
            if (notify && toggle != null) toggle.onToggle(v);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY(); startX = getX(); startY = getY(); dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (!dragging && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) dragging = true;
                    if (dragging) { setX(startX + dx); setY(clampY(startY + dy)); }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        onLeft = getX() + btn / 2f < getParentWidth() / 2f;
                        prefs.edit().putBoolean(key + "_left", onLeft).putFloat(key + "_y", getY()).apply();
                        animate().x(open ? shownX(onLeft) : hiddenX(onLeft)).setDuration(200).start();
                    } else {
                        setOpen(!open, true);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    animate().x(open ? shownX(onLeft) : hiddenX(onLeft)).setDuration(200).start();
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }
    }

    // ---------------- Panels ----------------
    private void navigate(Screen s) { stack.push(s); render(); }

    private void back() {
        if (stack.size() > 1) { stack.pop(); render(); } else closePanel();
    }

    public void closePanel() {
        stack.clear();
        if (panel != null) { removeView(panel); panel = null; panelBody = null; }
        menuButton.collapse(); askButton.collapse();
    }

    private void render() {
        Screen s = stack.peek();
        if (s == null) return;
        boolean fresh = panel == null;
        if (fresh) { sizeToggled = false; buildPanelFrame(); }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.path.length; i++) { if (i > 0) sb.append("  ›  "); sb.append(s.path[i]); }
        crumb.setText(sb.toString());
        panelBody.removeAllViews();
        panelBody.addView(s.builder.build(), new FrameLayout.LayoutParams(-1, -1));
        applySize(s.size, fresh);
        panel.setAlpha(fresh ? 0f : 1f);
        if (fresh) { panel.setScaleX(0.85f); panel.setScaleY(0.85f); panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start(); }
    }

    private void buildPanelFrame() {
        panel = new LinearLayout(getContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(238, 12, 18, 66)); bg.setCornerRadius(dp(22)); bg.setStroke(dp(2), Color.rgb(90, 150, 255));
        panel.setBackground(bg); panel.setElevation(dp(14));
        LinearLayout bar = new LinearLayout(getContext());
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        TextView backBtn = iconText("‹"); backBtn.setOnClickListener(v -> back());
        crumb = new TextView(getContext());
        crumb.setTextColor(Color.WHITE); crumb.setTextSize(14); crumb.setSingleLine(true);
        TextView home = iconText("⌂"); home.setOnClickListener(v -> closePanel());
        TextView size = iconText("⤢"); size.setOnClickListener(v -> toggleSize());
        TextView close = iconText("✕"); close.setOnClickListener(v -> closePanel());
        bar.addView(backBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        bar.addView(crumb, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(home, new LinearLayout.LayoutParams(dp(38), dp(38)));
        bar.addView(size, new LinearLayout.LayoutParams(dp(38), dp(38)));
        bar.addView(close, new LinearLayout.LayoutParams(dp(38), dp(38)));
        panel.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        enableDrag(bar);
        panelBody = new FrameLayout(getContext());
        panelBody.setPadding(dp(10), 0, dp(10), dp(10));
        panel.addView(panelBody, new LinearLayout.LayoutParams(-1, 0, 1f));
        addView(panel, new LayoutParams(-2, -2));
    }

    private TextView iconText(String s) {
        TextView t = new TextView(getContext());
        t.setText(s); t.setTextColor(Color.WHITE); t.setTextSize(20); t.setGravity(Gravity.CENTER);
        return t;
    }

    private void toggleSize() {
        Screen s = stack.peek();
        if (s == null) return;
        sizeToggled = !sizeToggled;
        applySize(sizeToggled ? Size.FULL : s.size, false);
    }

    private void applySize(Size size, boolean fresh) {
        int w = getWidth(), h = getHeight();
        LayoutParams lp = (LayoutParams) panel.getLayoutParams();
        int top = dp(60), bottom = dp(96);
        if (size == Size.FULL) {
            lp.width = w; lp.height = h; lp.leftMargin = 0; lp.topMargin = 0;
        } else {
            lp.width = (int) (w * (size == Size.MINI ? 0.80f : 0.93f));
            lp.height = (int) ((h - top - bottom) * (size == Size.MINI ? 0.46f : 0.84f));
            String k = size.name();
            float defX = (w - lp.width) / 2f, defY = size == Size.MINI ? h - bottom - lp.height : top;
            lp.leftMargin = (int) clamp(prefs.getFloat("panel_x_" + k, defX), 0, w - lp.width);
            lp.topMargin = (int) clamp(prefs.getFloat("panel_y_" + k, defY), 0, h - lp.height);
        }
        panel.setLayoutParams(lp);
        panel.setTag(size);
    }

    private float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(v, Math.max(lo, hi))); }

    private void enableDrag(View handle) {
        handle.setOnTouchListener(new OnTouchListener() {
            float dx, dy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (panel == null || panel.getTag() == Size.FULL) return false;
                LayoutParams lp = (LayoutParams) panel.getLayoutParams();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: dx = e.getRawX() - lp.leftMargin; dy = e.getRawY() - lp.topMargin; return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.leftMargin = (int) clamp(e.getRawX() - dx, 0, getWidth() - lp.width);
                        lp.topMargin = (int) clamp(e.getRawY() - dy, dp(24), getHeight() - lp.height - dp(80));
                        panel.setLayoutParams(lp); return true;
                    case MotionEvent.ACTION_UP:
                        Size sz = (Size) panel.getTag();
                        prefs.edit().putFloat("panel_x_" + sz.name(), lp.leftMargin).putFloat("panel_y_" + sz.name(), lp.topMargin).apply();
                        return true;
                    default: return false;
                }
            }
        });
    }

    // ---------------- Screens ----------------
    private Button item(String label, Runnable r) {
        Button b = new Button(getContext());
        b.setText(label); b.setAllCaps(false); b.setTextColor(Color.WHITE); b.setTextSize(15); b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Color.rgb(36, 52, 150), Color.rgb(70, 50, 170)});
        g.setCornerRadius(dp(16)); b.setBackground(g);
        b.setPadding(dp(16), 0, dp(16), 0);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private View list(Button... items) {
        ScrollView sv = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        for (Button b : items) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
            lp.setMargins(0, dp(4), 0, dp(4));
            col.addView(b, lp);
        }
        sv.addView(col);
        return sv;
    }

    private void openMenu() {
        stack.clear();
        if (panel != null) { removeView(panel); panel = null; }
        navigate(new Screen(new String[]{"SONU Menu"}, Size.MINI, () -> list(
                item("🧠  AI Brain", this::openBrain),
                item("🎙  হ্যান্ডস-ফ্রি চালু/বন্ধ", () -> host.toggleHandsFree()),
                item("⚙  সেটিংস (Cloud/Local)", () -> host.openSettings()))));
    }

    private void openBrain() {
        navigate(new Screen(new String[]{"SONU Menu", "AI Brain"}, Size.EXPANDED, () -> list(
                item("📚  Knowledge Base (আপনার ফাইল)", this::openKnowledgeBaseScreen),
                item("☁  Cloud / Local AI সেটিংস", () -> host.openSettings()))));
    }

    private void openKnowledgeBaseScreen() {
        navigate(new Screen(new String[]{"SONU Menu", "AI Brain", "Knowledge Base"}, Size.FULL, () -> {
            LinearLayout col = new LinearLayout(getContext());
            col.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(getContext());
            t.setTextColor(Color.WHITE); t.setTextSize(15);
            t.setText("আপনার সংরক্ষিত ফাইল (PDF, DOCX, TXT, HTML, MD) এখানে পরিচালনা করুন। প্রশ্নে “নলেজ বেসে …” লিখলে শুধু এই ফাইল থেকেই উত্তর আসবে।");
            col.addView(t);
            col.addView(item("📂  ফাইল তালিকা খুলুন", () -> host.openKnowledgeBase()), new LinearLayout.LayoutParams(-1, dp(52)));
            return col;
        }));
    }

    private void openAsk() {
        stack.clear();
        if (panel != null) { removeView(panel); panel = null; }
        navigate(new Screen(new String[]{"Ask SONU"}, Size.MINI, () -> {
            LinearLayout col = new LinearLayout(getContext());
            col.setOrientation(LinearLayout.VERTICAL);
            EditText in = new EditText(getContext());
            in.setHint("সোনুকে জিজ্ঞেস করুন…"); in.setHintTextColor(Color.rgb(150, 165, 220)); in.setTextColor(Color.WHITE);
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            in.setImeOptions(EditorInfo.IME_ACTION_SEND);
            col.addView(in, new LinearLayout.LayoutParams(-1, -2));
            Runnable send = () -> {
                String q = in.getText().toString().trim();
                if (q.isEmpty()) return;
                in.setText(""); closePanel(); host.ask(q);
            };
            in.setOnEditorActionListener((v, id, ev) -> { if (id == EditorInfo.IME_ACTION_SEND) { send.run(); return true; } return false; });
            LinearLayout row = new LinearLayout(getContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMargins(dp(3), dp(6), dp(3), 0);
            row.addView(item("🎙 বলুন", () -> { closePanel(); host.mic(); }), lp);
            row.addView(item("➤ পাঠান", send), lp);
            col.addView(row);
            return col;
        }));
    }
}
