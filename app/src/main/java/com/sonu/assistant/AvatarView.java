package com.sonu.assistant;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/**
 * SONU avatar: the user's reference portrait rendered at full resolution and animated with a mesh warp
 * (breathing, head sway, half-blinks, brow raises, jaw/lip movement) plus a mouth-interior overlay.
 * Lip movement follows the spoken text (Bengali and Latin vowels/consonants), re-synchronised on every
 * word boundary reported by Android TextToSpeech. A single photo cannot be fully 3D-rigged, so eye
 * movement is a natural half-blink; a rigged 3D model can replace this view later behind the same API.
 */
public class AvatarView extends View {
    public enum Mood { IDLE, LISTENING, THINKING, SPEAKING }

    // Reference image is 1254 x 1254; all landmarks below are in that coordinate space.
    private static final float REF = 1254f;
    private static final int GRID = 56;
    private static final float CX = 584f, SEAM0 = 619f, SLOPE = 0.1f, JAW = 30f, CHIN = 760f;
    private static final float TILT = (float) Math.atan(0.1);
    private static final float[][] EYES = {{515f, 428f}, {705f, 450f}};
    private static final float BLINK_PEAK = 0.62f, BLINK_DEPTH = 30f;
    private static final float MOUTH_CY = 613.5f;

    private final Bitmap bitmap;
    private final float[] verts = new float[(GRID + 1) * (GRID + 1) * 2];
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path lens = new Path();
    private final Random rnd = new Random();
    private final float[] tmp = new float[2];

    private long last = 0;
    private Mood mood = Mood.IDLE;
    private float tilt, tiltTarget, brow, browTarget;
    private float open, wide, nod;
    private int nodSign = 1;
    private long nextBlinkAt = 0, blinkStart = -1;
    private float blinkDur = 170f;

    // Speech timeline
    private boolean speaking;
    private float[] vOpen = new float[0], vWide = new float[0], cum = new float[1];
    private long speechStart;
    private int vIdx;

    public AvatarView(Context c) {
        super(c);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        bitmap = BitmapFactory.decodeResource(c.getResources(), R.drawable.sonu_avatar, o);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    // ---------- public API (call on the UI thread) ----------
    public void setMood(Mood m) {
        if (m == null) return;
        if (speaking && m != Mood.SPEAKING) return; // speech owns the face until it ends
        mood = m;
    }

    public void startSpeaking(String text, float rate) {
        buildVisemes(text == null ? "" : text, rate <= 0 ? 1f : rate);
        speechStart = SystemClock.uptimeMillis();
        vIdx = 0;
        speaking = true;
        mood = Mood.SPEAKING;
    }

    /** Called at each spoken word: realigns the mouth timeline with the real audio and gives a small nod. */
    public void syncSpeech(int charIndex) {
        if (!speaking || cum.length < 2) return;
        int i = Math.max(0, Math.min(charIndex, cum.length - 2));
        speechStart = SystemClock.uptimeMillis() - (long) cum[i];
        vIdx = i;
        nod = 1f; nodSign = -nodSign;
    }

    public void stopSpeaking() {
        speaking = false;
        if (mood == Mood.SPEAKING) mood = Mood.IDLE;
    }

    // ---------- visemes ----------
    private void buildVisemes(String text, float rate) {
        int n = text.length();
        vOpen = new float[n]; vWide = new float[n]; cum = new float[n + 1];
        float t = 0;
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            float[] v = viseme(ch);
            float jitter = 0.88f + rnd.nextFloat() * 0.24f;
            vOpen[i] = v[0] * jitter; vWide[i] = v[1];
            cum[i] = t;
            t += v[2] / rate;
        }
        cum[n] = t;
    }

    private static boolean in(char c, String set) { return set.indexOf(c) >= 0; }

    /** Returns {mouth opening 0..1, width -1 (pucker)..+1 (spread), duration ms}. */
    private static float[] viseme(char c) {
        char l = Character.toLowerCase(c);
        if (in(c, "আা") || c == 'অ' || l == 'a') return new float[]{0.95f, 0f, 112f};
        if (in(c, "এেঐৈ") || l == 'e') return new float[]{0.55f, 0.6f, 100f};
        if (in(c, "ইঈিী") || l == 'i' || l == 'y') return new float[]{0.28f, 1f, 90f};
        if (in(c, "উঊুূ") || l == 'u' || l == 'w') return new float[]{0.35f, -1f, 95f};
        if (in(c, "ওঔোৌ") || l == 'o') return new float[]{0.62f, -0.7f, 102f};
        if (in(c, "পফবভম") || l == 'p' || l == 'b' || l == 'm' || l == 'f' || l == 'v') return new float[]{0f, 0f, 62f};
        if (c == '্' || c == '়') return new float[]{0.1f, 0f, 14f};
        if (in(c, "ংঁঃ")) return new float[]{0.2f, 0f, 60f};
        if (c == ' ' || c == '\n') return new float[]{0.06f, 0f, 46f};
        if (in(c, ",.;:!?।\u2026-—")) return new float[]{0f, 0f, 190f};
        if (Character.isLetterOrDigit(c)) return new float[]{0.26f, 0f, 58f};
        return new float[]{0.05f, 0f, 30f};
    }

    // ---------- geometry ----------
    private static float sstep(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private float jawOpen, widthAmt, browAmt, blinkAmt;

    /** Displacement of a reference-space point under the current face pose. */
    private void disp(float x, float y, float[] out) {
        float dx = 0f, dy = 0f;
        float gxm = (x - CX) / 150f;
        float gx = (float) Math.exp(-gxm * gxm);
        float yrel = y - (SEAM0 + SLOPE * (x - CX));
        float v = sstep(-3f, 5f, yrel);
        float f = 1f - sstep(CHIN, CHIN + 150f, y);
        float jd = jawOpen * JAW * gx * v * f;
        dy += jd;
        dx -= (float) Math.sin(TILT) * jd;
        float gwx = (x - CX) / 120f, gwy = yrel / 70f;
        dx += (x - CX) * widthAmt * (float) Math.exp(-(gwx * gwx) - (gwy * gwy));
        float bx = (y - 385f) / 38f, by = (x - CX) / 200f;
        dy -= browAmt * 8f * (float) Math.exp(-(bx * bx) - (by * by));
        if (blinkAmt > 0.001f) {
            for (float[] e : EYES) {
                float yr = y - e[1];
                float prof = sstep(-36f, -14f, yr) * (1f - sstep(-1f, 13f, yr));
                float hx = 1f - sstep(40f, 62f, Math.abs(x - e[0]));
                dy += blinkAmt * BLINK_DEPTH * prof * hx;
            }
        }
        out[0] = dx; out[1] = dy;
    }

    private void buildMesh() {
        int idx = 0;
        for (int j = 0; j <= GRID; j++) {
            float y = REF * j / GRID;
            for (int i = 0; i <= GRID; i++) {
                float x = REF * i / GRID;
                disp(x, y, tmp);
                verts[idx++] = x + tmp[0];
                verts[idx++] = y + tmp[1];
            }
        }
    }

    // ---------- animation ----------
    private void update(long now, float dt) {
        // Mood targets
        switch (mood) {
            case LISTENING: tiltTarget = 2.6f; browTarget = 0.55f; break;
            case THINKING: tiltTarget = -3.2f; browTarget = 0.4f; break;
            case SPEAKING: tiltTarget = 0f; browTarget = 0.15f; break;
            default: tiltTarget = 0f; browTarget = 0f;
        }
        float k = Math.min(1f, dt * 4f);
        tilt += (tiltTarget - tilt) * k;
        brow += ((browTarget + nod * 0.5f) - brow) * Math.min(1f, dt * 7f);
        nod = Math.max(0f, nod - dt * 2.4f);

        // Blink
        if (nextBlinkAt == 0) nextBlinkAt = now + 1800;
        if (blinkStart < 0 && now >= nextBlinkAt) {
            blinkStart = now;
            blinkDur = 150f + rnd.nextFloat() * 60f;
            nextBlinkAt = now + (rnd.nextFloat() < 0.18f ? 330 : 2400 + (long) (rnd.nextFloat() * 3600));
        }
        float b = 0f;
        if (blinkStart >= 0) {
            float p = (now - blinkStart) / blinkDur;
            if (p >= 1f) blinkStart = -1; else b = BLINK_PEAK * (p < 0.4f ? p / 0.4f : (1f - p) / 0.6f);
        }
        blinkAmt = b;

        // Mouth
        float targetOpen = 0f, targetWide = 0f;
        if (speaking && cum.length > 1) {
            float el = now - speechStart;
            while (vIdx < vOpen.length - 1 && cum[vIdx + 1] <= el) vIdx++;
            if (el <= cum[cum.length - 1] + 400 && vIdx < vOpen.length) {
                targetOpen = vOpen[vIdx]; targetWide = vWide[vIdx];
            } else {
                targetOpen = 0.08f + 0.06f * (float) Math.sin(now / 90.0); // text ended before audio: small movement
            }
        } else if (mood == Mood.LISTENING || mood == Mood.IDLE) {
            targetOpen = 0f;
        }
        float km = Math.min(1f, dt * 18f);
        open += (targetOpen - open) * km;
        wide += (targetWide - wide) * km;
        jawOpen = Math.max(0f, open);
        widthAmt = wide > 0 ? wide * 0.08f : wide * 0.14f;
        browAmt = Math.max(0f, brow);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1000f);
        last = now;
        update(now, dt);
        buildMesh();

        float vw = getWidth(), vh = getHeight();
        float s = Math.max(vw / REF, vh / REF) * 1.05f; // slight overscan so head motion never shows edges
        float dx = (vw - REF * s) / 2f, dy = (vh - REF * s) * 0.2f;
        double t = now / 1000.0;
        float sway = (float) (0.6 * Math.sin(t * 0.9) + 0.3 * Math.sin(t * 1.7));
        float breath = 1f + 0.004f * (float) Math.sin(t * 1.5);
        float bob = nod * 3f * nodSign;

        canvas.save();
        canvas.translate(dx, dy);
        canvas.scale(s, s);
        canvas.translate(0f, bob);
        canvas.rotate(tilt + sway + nod * 0.5f * nodSign, REF * 0.5f, REF * 0.98f);
        canvas.scale(breath, breath, REF * 0.5f, REF);
        canvas.drawBitmapMesh(bitmap, GRID, GRID, verts, 0, null, 0, bitmapPaint);
        drawMouth(canvas);
        canvas.restore();

        if (speaking) postInvalidateOnAnimation(); else postInvalidateDelayed(33);
    }

    private void drawMouth(Canvas canvas) {
        float d = jawOpen * JAW;
        if (d < 1.4f) return;
        float hw = 84f * (1f + 0.6f * widthAmt);
        float deg = (float) Math.toDegrees(TILT);
        canvas.save();
        canvas.rotate(deg, CX, MOUTH_CY);
        canvas.translate(CX, MOUTH_CY);
        lens.reset();
        lens.moveTo(-hw, 0f);
        lens.quadTo(0f, 12f, hw, 0f);
        lens.quadTo(0f, 12f + 2f * d, -hw, 0f);
        lens.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.rgb(48, 10, 16));
        canvas.drawPath(lens, fill);
        canvas.save();
        canvas.clipPath(lens);
        if (d > 9f) { // tongue
            fill.setColor(Color.rgb(158, 70, 80));
            canvas.drawOval(-hw * 0.45f, 6f + d * 0.55f, hw * 0.45f, 6f + d * 1.25f, fill);
        }
        float th = Math.min(d * 0.45f + 2f, 11f); // upper teeth
        fill.setColor(Color.rgb(244, 238, 232));
        canvas.drawRoundRect(-hw * 0.78f, 0f, hw * 0.78f, th, 4f, 4f, fill);
        canvas.restore();
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(1.6f);
        fill.setColor(Color.argb(110, 64, 16, 24));
        canvas.drawPath(lens, fill);
        canvas.restore();
    }
}
