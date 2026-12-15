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
 * Custom glassmorphism & iPhone Liquid Glass surface drawable.
 * Renders a frosted translucent gradient fill, optional ambient corner glow bloom,
 * subtle inner top sheen, and a directional specular gradient rim.
 */
public final class GlassSurfaceDrawable extends Drawable {

    private final int fillColor;
    private final int borderColor;
    private final int glowPrimary;
    private final int glowSecondary;
    private final float cornerRadiusPx;
    private final float strokeWidthPx;
    private final boolean iphoneStyle;
    private final boolean ambientGlow;
    private final boolean borderOnly;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaintA = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaintB = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rectF = new RectF();
    private final RectF rimRectF = new RectF();

    private int lastW = -1;
    private int lastH = -1;

    public GlassSurfaceDrawable(
            int fillColor,
            int borderColor,
            int glowPrimary,
            int glowSecondary,
            float cornerRadiusPx,
            float strokeWidthPx,
            boolean iphoneStyle,
            boolean ambientGlow,
            boolean borderOnly
    ) {
        this.fillColor = fillColor;
        this.borderColor = borderColor;
        this.glowPrimary = glowPrimary;
        this.glowSecondary = glowSecondary;
        this.cornerRadiusPx = Math.max(0f, cornerRadiusPx);
        this.strokeWidthPx = Math.max(0f, strokeWidthPx);
        this.iphoneStyle = iphoneStyle;
        this.ambientGlow = ambientGlow;
        this.borderOnly = borderOnly;

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(this.strokeWidthPx);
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
        rectF.set(0f, 0f, w, h);

        if (!borderOnly) {
            // 1. Frosted vertical gradient body
            canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, fillPaint);

            // 2. Ambient luminous corner glow bloom
            if (ambientGlow) {
                canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, glowPaintA);
                canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, glowPaintB);
            }

            // 3. Top inner optical sheen (stronger in iPhone Liquid Glass style)
            canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, sheenPaint);
        }

        // 4. Specular directional glass rim border
        if (strokeWidthPx > 0f) {
            float half = strokeWidthPx / 2f;
            rimRectF.set(half, half, w - half, h - half);
            float rimRadius = Math.max(0f, cornerRadiusPx - half);
            canvas.drawRoundRect(rimRectF, rimRadius, rimRadius, rimPaint);
        }

        canvas.restore();
    }

    private void rebuildShaders(int w, int h) {
        if (!borderOnly) {
            int baseAlpha = Color.alpha(fillColor);
            int topAlpha = Math.min(255, baseAlpha + (iphoneStyle ? 18 : 10));
            int topColor = blendTowardWhite(fillColor, iphoneStyle ? 0.14f : 0.06f, topAlpha);
            int bottomColor = Color.argb(Math.max(20, baseAlpha - 8),
                    Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor));

            fillPaint.setShader(new LinearGradient(0f, 0f, 0f, Math.max(1f, h), topColor, bottomColor, Shader.TileMode.CLAMP));

            if (ambientGlow) {
                float r1 = Math.max(1f, Math.max(w, h) * 0.72f);
                glowPaintA.setShader(new RadialGradient(
                        w * 0.12f, h * 0.06f, r1,
                        new int[]{withAlpha(glowPrimary, iphoneStyle ? 56 : 74), Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP));

                float r2 = Math.max(1f, Math.max(w, h) * 0.68f);
                glowPaintB.setShader(new RadialGradient(
                        w * 0.92f, h * 0.94f, r2,
                        new int[]{withAlpha(glowSecondary, iphoneStyle ? 46 : 64), Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP));
            }

            int sheenTopAlpha = iphoneStyle ? 52 : 26;
            sheenPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, Math.max(1f, Math.min(h, Math.max(48f, h * 0.42f))),
                    Color.argb(sheenTopAlpha, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP));
        }

        if (strokeWidthPx > 0f) {
            boolean lightRim = isLightColor(borderColor) && !ambientGlow && isLightColor(fillColor);
            int rimTopLeft;
            int rimMid;
            int rimBottomRight;
            if (iphoneStyle && lightRim) {
                // Light-theme iOS Liquid Glass rim: crisp white highlight with subtle cool slate contour
                rimTopLeft = Color.argb(210, 255, 255, 255);
                rimMid = Color.argb(85, 110, 125, 145);
                rimBottomRight = Color.argb(120, 90, 105, 125);
            } else if (iphoneStyle) {
                // Iconic dark iOS Liquid Glass specular edge: bright top-left, delicate mid, soft bottom-right
                rimTopLeft = Color.argb(175, 255, 255, 255);
                rimMid = ambientGlow ? withAlpha(glowPrimary, 95) : Color.argb(58, 255, 255, 255);
                rimBottomRight = Color.argb(110, 255, 255, 255);
            } else if (ambientGlow) {
                rimTopLeft = withAlpha(blendTowardWhite(glowPrimary, 0.45f, 190), 190);
                rimMid = withAlpha(borderColor, Math.max(60, Color.alpha(borderColor)));
                rimBottomRight = withAlpha(glowSecondary, 145);
            } else {
                rimTopLeft = blendTowardWhite(borderColor, 0.35f, Math.min(255, Color.alpha(borderColor) + 40));
                rimMid = borderColor;
                rimBottomRight = withAlpha(borderColor, Math.max(35, Color.alpha(borderColor) / 2));
            }
            rimPaint.setShader(new LinearGradient(
                    0f, 0f, Math.max(1f, w), Math.max(1f, h),
                    new int[]{rimTopLeft, rimMid, rimBottomRight},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP));
        }
    }

    private static boolean isLightColor(int color) {
        if (Color.alpha(color) < 40) return false;
        double lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return lum > 0.68;
    }

    @Override
    public void getOutline(Outline outline) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            outline.setRoundRect(getBounds(), cornerRadiusPx);
        }
    }

    private static int blendTowardWhite(int color, float ratio, int alpha) {
        int r = Math.min(255, Math.round(Color.red(color) + (255 - Color.red(color)) * ratio));
        int g = Math.min(255, Math.round(Color.green(color) + (255 - Color.green(color)) * ratio));
        int b = Math.min(255, Math.round(Color.blue(color) + (255 - Color.blue(color)) * ratio));
        return Color.argb(Math.max(0, Math.min(255, alpha)), r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        glowPaintA.setAlpha(alpha);
        glowPaintB.setAlpha(alpha);
        sheenPaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        glowPaintA.setColorFilter(colorFilter);
        glowPaintB.setColorFilter(colorFilter);
        sheenPaint.setColorFilter(colorFilter);
        rimPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
