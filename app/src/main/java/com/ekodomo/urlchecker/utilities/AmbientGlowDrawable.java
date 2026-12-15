package com.ekodomo.urlchecker.utilities;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Renders a layered atmospheric dark canvas with soft luminous radial ambient glow orbs
 * tailored to the selected Glassmorphism & Ambient Glow palette.
 */
public final class AmbientGlowDrawable extends Drawable {

    private final AndroidSettings.GlowPalette palette;
    private final boolean previewMode;
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb1Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb2Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb3Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastWidth = -1;
    private int lastHeight = -1;

    public AmbientGlowDrawable(AndroidSettings.GlowPalette palette, boolean previewMode) {
        this.palette = palette != null ? palette : AndroidSettings.GlowPalette.AURORA;
        this.previewMode = previewMode;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0) return;

        if (w != lastWidth || h != lastHeight) {
            rebuildShaders(w, h);
            lastWidth = w;
            lastHeight = h;
        }

        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.drawRect(0, 0, w, h, basePaint);
        canvas.drawRect(0, 0, w, h, orb1Paint);
        canvas.drawRect(0, 0, w, h, orb2Paint);
        canvas.drawRect(0, 0, w, h, orb3Paint);
        canvas.restore();
    }

    private void rebuildShaders(int w, int h) {
        int baseTop;
        int baseBottom;
        int primaryGlow;
        int secondaryGlow;
        int tertiaryGlow;

        switch (palette) {
            case IOS_COBALT -> {
                baseTop = Color.parseColor("#060B18");
                baseBottom = Color.parseColor("#0B1021");
                primaryGlow = Color.parseColor("#0A84FF");
                secondaryGlow = Color.parseColor("#5E5CE6");
                tertiaryGlow = Color.parseColor("#64D2FF");
            }
            case SUNSET_VIOLET -> {
                baseTop = Color.parseColor("#0D0717");
                baseBottom = Color.parseColor("#160A1E");
                primaryGlow = Color.parseColor("#BF5AF2");
                secondaryGlow = Color.parseColor("#FF375F");
                tertiaryGlow = Color.parseColor("#FF9F0A");
            }
            case EMERALD_MINT -> {
                baseTop = Color.parseColor("#051212");
                baseBottom = Color.parseColor("#08191B");
                primaryGlow = Color.parseColor("#30D158");
                secondaryGlow = Color.parseColor("#00C7BE");
                tertiaryGlow = Color.parseColor("#66D4CF");
            }
            case ROSE_GOLD -> {
                baseTop = Color.parseColor("#140910");
                baseBottom = Color.parseColor("#1A0D16");
                primaryGlow = Color.parseColor("#FF6482");
                secondaryGlow = Color.parseColor("#FFB340");
                tertiaryGlow = Color.parseColor("#DA8FFF");
            }
            case AURORA -> {
                baseTop = Color.parseColor("#050A14");
                baseBottom = Color.parseColor("#090F1E");
                primaryGlow = Color.parseColor("#00E5FF");
                secondaryGlow = Color.parseColor("#7C4DFF");
                tertiaryGlow = Color.parseColor("#1DE9B6");
            }
            default -> {
                baseTop = Color.parseColor("#050A14");
                baseBottom = Color.parseColor("#090F1E");
                primaryGlow = Color.parseColor("#00E5FF");
                secondaryGlow = Color.parseColor("#7C4DFF");
                tertiaryGlow = Color.parseColor("#1DE9B6");
            }
        }

        basePaint.setShader(new LinearGradient(0, 0, w * 0.4f, h, baseTop, baseBottom, Shader.TileMode.CLAMP));

        float maxDim = Math.max(w, h);
        int alpha1 = previewMode ? 135 : 95;
        int alpha2 = previewMode ? 120 : 85;
        int alpha3 = previewMode ? 95 : 65;

        orb1Paint.setShader(new RadialGradient(
                w * 0.16f, h * 0.14f, maxDim * 0.62f,
                new int[]{withAlpha(primaryGlow, alpha1), withAlpha(primaryGlow, alpha1 / 3), Color.TRANSPARENT},
                new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));

        orb2Paint.setShader(new RadialGradient(
                w * 0.88f, h * 0.34f, maxDim * 0.58f,
                new int[]{withAlpha(secondaryGlow, alpha2), withAlpha(secondaryGlow, alpha2 / 3), Color.TRANSPARENT},
                new float[]{0f, 0.50f, 1f},
                Shader.TileMode.CLAMP));

        orb3Paint.setShader(new RadialGradient(
                w * 0.38f, h * 0.88f, maxDim * 0.60f,
                new int[]{withAlpha(tertiaryGlow, alpha3), withAlpha(tertiaryGlow, alpha3 / 3), Color.TRANSPARENT},
                new float[]{0f, 0.46f, 1f},
                Shader.TileMode.CLAMP));
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    @Override
    public void setAlpha(int alpha) {
        basePaint.setAlpha(alpha);
        orb1Paint.setAlpha(alpha);
        orb2Paint.setAlpha(alpha);
        orb3Paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        basePaint.setColorFilter(colorFilter);
        orb1Paint.setColorFilter(colorFilter);
        orb2Paint.setColorFilter(colorFilter);
        orb3Paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
