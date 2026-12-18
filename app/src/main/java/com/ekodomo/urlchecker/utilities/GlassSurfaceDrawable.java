package com.ekodomo.urlchecker.utilities;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * Optical Liquid UI surface drawable inspired by iOS Liquid Glass.
 *
 * <p>Avoids boxy wireframe borders by combining:
 * <ul>
 *     <li>a deep, refractive translucent body gradient,</li>
 *     <li>a subtle internal caustic light pool,</li>
 *     <li>a delicate curved top specular meniscus highlight that fades naturally around the sides,</li>
 *     <li>optional chromatic micro-refraction on outer sheets and highlighted liquid pills.</li>
 * </ul>
 */
public final class GlassSurfaceDrawable extends Drawable {

    public enum Tier {
        /** Floating outer dialog/sheet container with full meniscus specular rim & depth. */
        SHEET,
        /** Prominent bento card or interactive lens with soft luminous refraction. */
        CARD,
        /** Subtle borderless nested cell inside a sheet (zero harsh wireframe cage). */
        WELL,
        /** Compact pill/capsule button with glossy curved meniscus highlight. */
        PILL
    }

    private final int fillColor;
    private final int borderColor;
    private final int glowPrimary;
    private final int glowSecondary;
    private final float cornerRadiusPx;
    private final float strokeWidthPx;
    private final boolean liquidLens;
    private final boolean chromaticGlow;
    private final boolean borderOnly;
    private final Tier tier;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint causticAPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint causticBPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint meniscusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottomBouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF rectF = new RectF();
    private final RectF insetRectF = new RectF();

    private int lastW = -1;
    private int lastH = -1;

    public GlassSurfaceDrawable(
            int fillColor,
            int borderColor,
            int glowPrimary,
            int glowSecondary,
            float cornerRadiusPx,
            float strokeWidthPx,
            boolean liquidLens,
            boolean chromaticGlow,
            boolean borderOnly
    ) {
        this(fillColor, borderColor, glowPrimary, glowSecondary, cornerRadiusPx, strokeWidthPx,
                liquidLens, chromaticGlow, borderOnly, borderOnly ? Tier.SHEET : Tier.CARD);
    }

    public GlassSurfaceDrawable(
            int fillColor,
            int borderColor,
            int glowPrimary,
            int glowSecondary,
            float cornerRadiusPx,
            float strokeWidthPx,
            boolean liquidLens,
            boolean chromaticGlow,
            boolean borderOnly,
            Tier tier
    ) {
        this.fillColor = fillColor;
        this.borderColor = borderColor;
        this.glowPrimary = glowPrimary;
        this.glowSecondary = glowSecondary;
        this.cornerRadiusPx = Math.max(0f, cornerRadiusPx);
        this.strokeWidthPx = Math.max(0f, strokeWidthPx);
        this.liquidLens = liquidLens;
        this.chromaticGlow = chromaticGlow;
        this.borderOnly = borderOnly;
        this.tier = tier != null ? tier : Tier.CARD;

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(this.strokeWidthPx);
        innerShadowPaint.setStyle(Paint.Style.STROKE);
        innerShadowPaint.setStrokeWidth(Math.max(1f, this.strokeWidthPx * 1.4f));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width();
        int h = b.height();
        if (w <= 0 || h <= 0) return;

        if (w != lastW || h != lastH) {
            rebuildShaders(w, h);
            lastW = w;
            lastH = h;
        }

        canvas.save();
        canvas.translate(b.left, b.top);
        float r = Math.min(cornerRadiusPx, Math.min(w, h) * 0.5f);
        rectF.set(0f, 0f, w, h);

        if (!borderOnly) {
            // 1. Refractive translucent body
            canvas.drawRoundRect(rectF, r, r, fillPaint);

            // 2. Soft internal liquid caustic glow (very subtle on WELL so content breathes cleanly)
            if (chromaticGlow && tier != Tier.WELL) {
                canvas.drawRoundRect(rectF, r, r, causticAPaint);
                canvas.drawRoundRect(rectF, r, r, causticBPaint);
            }

            // 3. Curved optical top meniscus highlight (the signature Liquid UI liquid shine)
            float sheenH = Math.min(h * (tier == Tier.PILL ? 0.52f : 0.36f), Math.max(18f, h * 0.45f));
            insetRectF.set(0f, 0f, w, sheenH);
            canvas.save();
            canvas.clipRect(0f, 0f, w, sheenH);
            canvas.drawRoundRect(rectF, r, r, meniscusPaint);
            canvas.restore();

            // 4. Subtle lower optical bounce reflection inside SHEET / CARD / PILL
            if (tier != Tier.WELL) {
                canvas.drawRoundRect(rectF, r, r, bottomBouncePaint);
            }
        }

        // 5. Hairline optical edge highlight (fades cleanly on sides — never a harsh white box!)
        if (strokeWidthPx > 0f && w > strokeWidthPx && h > strokeWidthPx) {
            float half = strokeWidthPx * 0.5f;
            insetRectF.set(half, half, w - half, h - half);
            float rimR = Math.max(0f, r - half);
            canvas.drawRoundRect(insetRectF, rimR, rimR, rimPaint);

            // Crisp micro inner depth shadow on outer sheets
            if (tier == Tier.SHEET && borderOnly) {
                float sOff = strokeWidthPx * 1.15f;
                if (w > sOff * 2f && h > sOff * 2f) {
                    insetRectF.set(sOff, sOff, w - sOff, h - sOff);
                    float shR = Math.max(0f, r - sOff);
                    canvas.drawRoundRect(insetRectF, shR, shR, innerShadowPaint);
                }
            }
        }

        canvas.restore();
    }

    private void rebuildShaders(int w, int h) {
        boolean isLightFill = isLightColor(fillColor);

        if (!borderOnly) {
            int baseAlpha = Color.alpha(fillColor);
            int topColor;
            int midColor;
            int bottomColor;

            if (tier == Tier.WELL) {
                // Soft tonal liquid well — crisp separation without muddy noise
                int topA = Math.min(255, baseAlpha + (isLightFill ? 10 : 8));
                int botA = Math.max(10, baseAlpha - 6);
                topColor = blendToward(fillColor, Color.WHITE, isLightFill ? 0.16f : 0.08f, topA);
                midColor = fillColor;
                bottomColor = blendToward(fillColor, Color.BLACK, isLightFill ? 0.02f : 0.10f, botA);
            } else if (tier == Tier.PILL) {
                topColor = blendToward(fillColor, Color.WHITE, 0.24f, Math.min(255, baseAlpha + 16));
                midColor = fillColor;
                bottomColor = blendToward(fillColor, glowSecondary, 0.18f, baseAlpha);
            } else {
                // Deep optical refractive body (SHEET / CARD)
                topColor = blendToward(fillColor, Color.WHITE, isLightFill ? 0.20f : (liquidLens ? 0.11f : 0.06f),
                        Math.min(255, baseAlpha + 12));
                midColor = fillColor;
                bottomColor = blendToward(fillColor, Color.BLACK, isLightFill ? 0.04f : 0.22f,
                        Math.min(255, baseAlpha + 4));
            }

            fillPaint.setShader(new LinearGradient(
                    0f, 0f, w * 0.25f, Math.max(1f, h),
                    new int[]{topColor, midColor, bottomColor},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));

            if (chromaticGlow && tier != Tier.WELL) {
                float r1 = Math.max(1f, Math.max(w, h) * 0.65f);
                int a1 = tier == Tier.SHEET ? 38 : (tier == Tier.PILL ? 56 : 44);
                causticAPaint.setShader(new RadialGradient(
                        w * 0.10f, h * 0.04f, r1,
                        new int[]{withAlpha(glowPrimary, a1), Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP));

                float r2 = Math.max(1f, Math.max(w, h) * 0.60f);
                int a2 = tier == Tier.SHEET ? 32 : (tier == Tier.PILL ? 42 : 34);
                causticBPaint.setShader(new RadialGradient(
                        w * 0.92f, h * 0.98f, r2,
                        new int[]{withAlpha(glowSecondary, a2), Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP));
            }

            int sheenA;
            if (tier == Tier.WELL) {
                sheenA = isLightFill ? 44 : 18;
            } else if (tier == Tier.PILL) {
                sheenA = 72;
            } else if (liquidLens) {
                sheenA = isLightFill ? 78 : 34;
            } else {
                sheenA = isLightFill ? 52 : 24;
            }
            float sheenEnd = Math.max(1f, Math.min(h, Math.max(28f, h * (tier == Tier.PILL ? 0.56f : 0.34f))));
            meniscusPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, sheenEnd,
                    new int[]{Color.argb(sheenA, 255, 255, 255), Color.argb(sheenA / 4, 255, 255, 255), Color.TRANSPARENT},
                    new float[]{0f, 0.42f, 1f},
                    Shader.TileMode.CLAMP));

            int bounceA = liquidLens ? 26 : 14;
            int bounceColor = chromaticGlow ? withAlpha(glowPrimary, bounceA) : Color.argb(bounceA, 255, 255, 255);
            float bounceStartY = Math.max(0f, Math.min(h - 1f, h - Math.max(26f, h * 0.35f)));
            bottomBouncePaint.setShader(new LinearGradient(
                    0f, bounceStartY, 0f, Math.max(1f, h),
                    new int[]{Color.TRANSPARENT, bounceColor},
                    new float[]{0f, 1f},
                    Shader.TileMode.CLAMP));
        }

        if (strokeWidthPx > 0f) {
            int topRim;
            int upperSide;
            int midSide;
            int lowerBounce;

            if (tier == Tier.WELL) {
                // Ultra-delicate meniscus only at the top edge — completely fades at mid/bottom so rows don't look boxy!
                topRim = isLightFill ? Color.argb(120, 255, 255, 255) : Color.argb(liquidLens ? 54 : 38, 255, 255, 255);
                upperSide = isLightFill ? Color.argb(40, 120, 138, 160) : Color.argb(14, 255, 255, 255);
                midSide = Color.TRANSPARENT;
                lowerBounce = isLightFill ? Color.argb(30, 120, 138, 160) : Color.argb(12, 255, 255, 255);
                rimPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, Math.max(1f, h),
                        new int[]{topRim, upperSide, midSide, lowerBounce},
                        new float[]{0f, 0.28f, 0.72f, 1f},
                        Shader.TileMode.CLAMP));
            } else if (tier == Tier.PILL) {
                // Glossy top-to-bottom capsule meniscus
                topRim = Color.argb(185, 255, 255, 255);
                upperSide = Color.argb(65, 255, 255, 255);
                midSide = Color.argb(24, 255, 255, 255);
                lowerBounce = chromaticGlow ? withAlpha(glowPrimary, 110) : Color.argb(72, 255, 255, 255);
                rimPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, Math.max(1f, h),
                        new int[]{topRim, upperSide, midSide, lowerBounce},
                        new float[]{0f, 0.26f, 0.68f, 1f},
                        Shader.TileMode.CLAMP));
            } else if (isLightFill && !chromaticGlow) {
                // Crisp daylight Liquid Glass edge
                topRim = Color.argb(230, 255, 255, 255);
                upperSide = Color.argb(95, 135, 152, 175);
                midSide = Color.argb(42, 120, 138, 160);
                lowerBounce = Color.argb(145, 255, 255, 255);
                rimPaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.65f, Math.max(1f, h),
                        new int[]{topRim, upperSide, midSide, lowerBounce},
                        new float[]{0f, 0.30f, 0.70f, 1f},
                        Shader.TileMode.CLAMP));
            } else {
                // Signature dark Liquid UI refraction: sharp cool-white top-left meniscus, whisper-thin mid, soft chromatic bounce
                topRim = chromaticGlow
                        ? blendToward(glowPrimary, Color.WHITE, 0.78f, liquidLens ? 168 : 138)
                        : Color.argb(liquidLens ? 150 : 112, 255, 255, 255);
                upperSide = Color.argb(liquidLens ? 42 : 28, 255, 255, 255);
                midSide = Color.argb(12, 255, 255, 255);
                lowerBounce = chromaticGlow
                        ? blendToward(glowSecondary, Color.WHITE, 0.50f, liquidLens ? 105 : 85)
                        : Color.argb(liquidLens ? 72 : 48, 255, 255, 255);
                rimPaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.55f, Math.max(1f, h),
                        new int[]{topRim, upperSide, midSide, lowerBounce},
                        new float[]{0f, 0.24f, 0.66f, 1f},
                        Shader.TileMode.CLAMP));
            }

            if (tier == Tier.SHEET && borderOnly) {
                innerShadowPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, Math.max(1f, h),
                        new int[]{Color.argb(isLightFill ? 24 : 52, 0, 0, 0), Color.TRANSPARENT, Color.argb(isLightFill ? 16 : 38, 0, 0, 0)},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
            }
        }
    }

    private static boolean isLightColor(int color) {
        if (Color.alpha(color) < 40) return false;
        double lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return lum > 0.62;
    }

    @Override
    public void getOutline(Outline outline) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                outline.setEmpty();
                return;
            }
            float r = Math.min(cornerRadiusPx, Math.min(b.width(), b.height()) * 0.5f);
            outline.setRoundRect(b, r);
        }
    }

    private static int blendToward(int color, int target, float ratio, int alpha) {
        int r = Math.min(255, Math.max(0, Math.round(Color.red(color) + (Color.red(target) - Color.red(color)) * ratio)));
        int g = Math.min(255, Math.max(0, Math.round(Color.green(color) + (Color.green(target) - Color.green(color)) * ratio)));
        int b = Math.min(255, Math.max(0, Math.round(Color.blue(color) + (Color.blue(target) - Color.blue(color)) * ratio)));
        return Color.argb(Math.max(0, Math.min(255, alpha)), r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        causticAPaint.setAlpha(alpha);
        causticBPaint.setAlpha(alpha);
        meniscusPaint.setAlpha(alpha);
        bottomBouncePaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        innerShadowPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        causticAPaint.setColorFilter(colorFilter);
        causticBPaint.setColorFilter(colorFilter);
        meniscusPaint.setColorFilter(colorFilter);
        bottomBouncePaint.setColorFilter(colorFilter);
        rimPaint.setColorFilter(colorFilter);
        innerShadowPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
