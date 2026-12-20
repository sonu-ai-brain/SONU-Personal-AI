package com.sonu.assistant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** SONU's own animated display: glowing orb with orbiting rings. No image files used. */
public class SonuOrbView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long start = System.currentTimeMillis();

    public SonuOrbView(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float t = (System.currentTimeMillis() - start) / 1000f;
        float cx = w / 2f, cy = h * 0.42f;
        float r = Math.min(w, h) * 0.24f;
        float pulse = 1f + 0.05f * (float) Math.sin(t * 1.6f);

        paint.setShader(new LinearGradient(0, 0, w, h, Color.rgb(7, 14, 38), Color.rgb(20, 8, 52), Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, w, h, paint);

        paint.setShader(new RadialGradient(cx, cy, r * 3.2f * pulse, Color.argb(120, 80, 220, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 3.2f * pulse, paint);

        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            float rr = r * (1.45f + i * 0.4f) * pulse;
            paint.setStrokeWidth(2.5f + i);
            paint.setColor(Color.argb(150 - i * 40, 112, 231, 211));
            canvas.drawCircle(cx, cy, rr, paint);
            double a = t * (0.9 - i * 0.25) + i * 2.1;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(230, 255, 255, 255));
            canvas.drawCircle(cx + (float) Math.cos(a) * rr, cy + (float) Math.sin(a) * rr, 7f - i, paint);
            paint.setStyle(Paint.Style.STROKE);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.3f * pulse,
                new int[]{Color.rgb(200, 255, 245), Color.rgb(60, 190, 235), Color.rgb(70, 60, 200)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * pulse, paint);

        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(r * 0.95f);
        canvas.drawText("S", cx, cy + r * 0.33f, paint);
        paint.setTextSize(r * 0.3f);
        paint.setLetterSpacing(0.4f);
        canvas.drawText("SONU", cx, cy + r * 2.9f, paint);
        paint.setLetterSpacing(0f);
        paint.setFakeBoldText(false);

        postInvalidateOnAnimation();
    }
}
