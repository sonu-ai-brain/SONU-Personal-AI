package com.sonu.assistant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;

/**
 * Small circular progress ring for SONU Live Activity.
 * It shows only REAL progress reported by the backend: the displayed number counts up smoothly
 * (1, 2, 3 ... %) toward the latest real value and never runs ahead of it. While no real value
 * is known yet it shows a rotating arc with "…" instead of inventing a percentage.
 */
public class ProgressRingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float shown = 0f;      // value currently drawn (0..100)
    private int target = -1;       // latest real value, -1 = unknown
    private boolean done, failed;
    private float spin = 0f;
    private long lastFrame = 0L;

    public ProgressRingView(Context c) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE); track.setStrokeWidth(5f * d); track.setColor(Color.argb(90, 150, 180, 255));
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeWidth(5f * d); arc.setStrokeCap(Paint.Cap.ROUND);
        fill.setStyle(Paint.Style.FILL); fill.setColor(Color.argb(235, 8, 18, 56));
        label.setColor(Color.WHITE); label.setTextAlign(Paint.Align.CENTER); label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextSize(13f * d);
        setElevation(8f * d);
    }

    /** progress: real value 0..100, or -1 when the backend has not reported one yet. */
    public void setState(int progress, boolean isDone, boolean isFailed) {
        done = isDone; failed = isFailed;
        target = isDone ? 100 : progress;
        if (isFailed) target = Math.max(0, progress);
        invalidate();
    }

    public int shownPercent() { return Math.round(shown); }

    @Override protected void onDraw(Canvas canvas) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 16f : Math.min(64f, (now - lastFrame) / 1_000_000f);
        lastFrame = now;
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
        float stroke = track.getStrokeWidth();
        canvas.drawCircle(w / 2f, h / 2f, r - 1f, fill);
        oval.set(stroke, stroke, w - stroke, h - stroke);
        canvas.drawArc(oval, 0, 360, false, track);
        boolean animating = false;
        String text;
        if (failed) {
            arc.setShader(null); arc.setColor(Color.rgb(255, 110, 110));
            canvas.drawArc(oval, -90, Math.max(8f, shown * 3.6f), false, arc);
            text = "!";
        } else if (target < 0) {
            spin = (spin + dt * 0.28f) % 360f;
            arc.setShader(null); arc.setColor(Color.rgb(95, 190, 255));
            canvas.drawArc(oval, spin, 100f, false, arc);
            text = "…"; animating = true;
        } else {
            if (shown < target) { shown = Math.min(target, shown + Math.max(0.4f, dt * 0.05f)); animating = shown < target; }
            else if (shown > target) shown = target;
            arc.setColor(done ? Color.rgb(120, 235, 170) : Color.rgb(95, 190, 255));
            canvas.drawArc(oval, -90, shown * 3.6f, false, arc);
            text = done && shown >= 100f ? "✓" : Math.round(shown) + "%";
        }
        float baseline = h / 2f - (label.descent() + label.ascent()) / 2f;
        canvas.drawText(text, w / 2f, baseline, label);
        if (animating) postInvalidateOnAnimation();
    }
}
