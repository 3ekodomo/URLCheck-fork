package com.ekodomo.urlchecker.utilities;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * Renders a deep, velvety fluid mesh backdrop with layered chromatic light caustics
 * and optional slow organic liquid drift when animations are enabled.
 */
public final class AmbientGlowDrawable extends Drawable implements Animatable {

    private final AndroidSettings.GlowPalette palette;
    private final boolean previewMode;
    private final boolean animate;

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int lastWidth = -1;
    private int lastHeight = -1;
    private boolean running = false;
    private long startTimeMs = 0L;

    private int baseTop;
    private int baseMid;
    private int baseBottom;
    private int c1;
    private int c2;
    private int c3;
    private int c4;

    private final Runnable frameTick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            invalidateSelf();
            scheduleSelf(this, SystemClock.uptimeMillis() + 50L); // smooth ~20fps slow drift (battery friendly)
        }
    };

    private final RectF clipRectF = new RectF();
    private final android.graphics.Path clipPath = new android.graphics.Path();
    private float cornerRadiusPx = 0f;

    public AmbientGlowDrawable(AndroidSettings.GlowPalette palette, boolean previewMode) {
        this(palette, previewMode, false, 0f);
    }

    public AmbientGlowDrawable(AndroidSettings.GlowPalette palette, boolean previewMode, boolean animate) {
        this(palette, previewMode, animate, 0f);
    }

    public AmbientGlowDrawable(AndroidSettings.GlowPalette palette, boolean previewMode, boolean animate, float cornerRadiusPx) {
        this.palette = palette != null ? palette : AndroidSettings.GlowPalette.AURORA;
        this.previewMode = previewMode;
        this.animate = animate;
        this.cornerRadiusPx = Math.max(0f, cornerRadiusPx);
        resolvePalette();
    }

    private void resolvePalette() {
        switch (palette) {
            case IOS_COBALT -> {
                baseTop = Color.parseColor("#04070F");
                baseMid = Color.parseColor("#071022");
                baseBottom = Color.parseColor("#050914");
                c1 = Color.parseColor("#147EFB");
                c2 = Color.parseColor("#5856D6");
                c3 = Color.parseColor("#32ADE6");
                c4 = Color.parseColor("#0040DD");
            }
            case SUNSET_VIOLET -> {
                baseTop = Color.parseColor("#09040E");
                baseMid = Color.parseColor("#16081F");
                baseBottom = Color.parseColor("#0B0510");
                c1 = Color.parseColor("#BF5AF2");
                c2 = Color.parseColor("#FF2D55");
                c3 = Color.parseColor("#FF9F0A");
                c4 = Color.parseColor("#5E5CE6");
            }
            case EMERALD_MINT -> {
                baseTop = Color.parseColor("#030C0C");
                baseMid = Color.parseColor("#061B1A");
                baseBottom = Color.parseColor("#040F10");
                c1 = Color.parseColor("#30D158");
                c2 = Color.parseColor("#00C7BE");
                c3 = Color.parseColor("#64D2FF");
                c4 = Color.parseColor("#0A8F6A");
            }
            case ROSE_GOLD -> {
                baseTop = Color.parseColor("#0E060A");
                baseMid = Color.parseColor("#1D0B14");
                baseBottom = Color.parseColor("#0E060C");
                c1 = Color.parseColor("#FF6482");
                c2 = Color.parseColor("#FFD60A");
                c3 = Color.parseColor("#DA8FFF");
                c4 = Color.parseColor("#FF375F");
            }
            case AURORA -> {
                baseTop = Color.parseColor("#030710");
                baseMid = Color.parseColor("#071324");
                baseBottom = Color.parseColor("#040812");
                c1 = Color.parseColor("#00E5FF");
                c2 = Color.parseColor("#7C4DFF");
                c3 = Color.parseColor("#1DE9B6");
                c4 = Color.parseColor("#2979FF");
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0) return;

        if (w != lastWidth || h != lastHeight) {
            basePaint.setShader(new LinearGradient(
                    0f, 0f, w * 0.6f, h,
                    new int[]{baseTop, baseMid, baseBottom},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP));
            sheenPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{Color.argb(previewMode ? 28 : 16, 255, 255, 255), Color.TRANSPARENT, Color.argb(24, 0, 0, 0)},
                    new float[]{0f, 0.35f, 1f},
                    Shader.TileMode.CLAMP));
            lastWidth = w;
            lastHeight = h;
        }

        double t = 0.0;
        if (animate && running) {
            t = (SystemClock.uptimeMillis() - startTimeMs) / 1000.0;
        }

        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        if (cornerRadiusPx > 0f) {
            float r = Math.min(cornerRadiusPx, Math.min(w, h) * 0.5f);
            clipRectF.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(clipRectF, r, r, android.graphics.Path.Direction.CW);
            canvas.clipPath(clipPath);
        }

        // Deep liquid obsidian base
        canvas.drawRect(0f, 0f, w, h, basePaint);

        float minDim = Math.min(w, h);
        float maxDim = Math.max(w, h);
        float intensity = previewMode ? 1.32f : 1.0f;

        // Four overlapping soft radial caustic lobes for organic fluid depth
        drawLobe(canvas,
                w * (0.14f + 0.08f * (float) Math.sin(t * 0.28)),
                h * (0.10f + 0.06f * (float) Math.cos(t * 0.23)),
                maxDim * 0.56f,
                c1,
                Math.min(200, Math.round(92 * intensity)));

        drawLobe(canvas,
                w * (0.90f - 0.09f * (float) Math.cos(t * 0.21)),
                h * (0.28f + 0.08f * (float) Math.sin(t * 0.31)),
                maxDim * 0.52f,
                c2,
                Math.min(185, Math.round(80 * intensity)));

        drawLobe(canvas,
                w * (0.24f + 0.10f * (float) Math.cos(t * 0.19)),
                h * (0.82f - 0.07f * (float) Math.sin(t * 0.26)),
                maxDim * 0.50f,
                c3,
                Math.min(175, Math.round(72 * intensity)));

        drawLobe(canvas,
                w * (0.78f - 0.07f * (float) Math.sin(t * 0.24)),
                h * (0.92f - 0.05f * (float) Math.cos(t * 0.18)),
                minDim * 0.85f,
                c4,
                Math.min(165, Math.round(68 * intensity)));

        // Subtle atmospheric depth vignette
        canvas.drawRect(0f, 0f, w, h, sheenPaint);
        canvas.restore();
    }

    private void drawLobe(Canvas canvas, float cx, float cy, float radius, int color, int alpha) {
        if (radius <= 1f || alpha <= 0) return;
        orbPaint.setShader(new RadialGradient(
                cx, cy, radius,
                new int[]{
                        withAlpha(color, alpha),
                        withAlpha(color, Math.round(alpha * 0.42f)),
                        withAlpha(color, Math.round(alpha * 0.10f)),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.36f, 0.72f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, orbPaint);
    }

    @Override
    public void start() {
        if (!animate || running) return;
        running = true;
        startTimeMs = SystemClock.uptimeMillis();
        unscheduleSelf(frameTick);
        scheduleSelf(frameTick, startTimeMs + 50L);
    }

    @Override
    public void stop() {
        running = false;
        unscheduleSelf(frameTick);
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (animate) {
            if (visible) start();
            else stop();
        }
        return changed;
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    @Override
    public void setAlpha(int alpha) {
        basePaint.setAlpha(alpha);
        orbPaint.setAlpha(alpha);
        sheenPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        basePaint.setColorFilter(colorFilter);
        orbPaint.setColorFilter(colorFilter);
        sheenPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
