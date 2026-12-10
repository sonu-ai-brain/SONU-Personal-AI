package com.sonu.assistant;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Animated voice-wave bars shown on both sides of the microphone button. */
public class WaveformView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final boolean rightSide;
    private final ValueAnimator animator;
    private float phase = 0f;
    private float amplitude = 0.35f;

    public WaveformView(Context context, boolean rightSide) {
        super(context);
        this.rightSide = rightSide;
        paint.setStyle(Paint.Style.FILL);
        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(1400);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
    }

    public void setAmplitude(float value) {
        amplitude = value;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float barW = 3f * density;
        float gap = 4f * density;
        int count = (int) (w / (barW + gap));
        for (int i = 0; i < count; i++) {
            float pos = count <= 1 ? 0f : i / (float) (count - 1);
            float near = rightSide ? 1f - pos : pos;
            float wave = 0.55f + 0.45f * (float) Math.sin(phase + i * 0.9f);
            float bar = h * (0.12f + 0.88f * near * wave * amplitude);
            bar = Math.max(bar, 2f * density);
            float x = i * (barW + gap) + gap / 2f;
            float top = (h - bar) / 2f;
            paint.setColor(Color.rgb(60, 200, 255));
            paint.setAlpha((int) (90 + 165 * near));
            rect.set(x, top, x + barW, top + bar);
            canvas.drawRoundRect(rect, barW / 2f, barW / 2f, paint);
        }
    }
}
