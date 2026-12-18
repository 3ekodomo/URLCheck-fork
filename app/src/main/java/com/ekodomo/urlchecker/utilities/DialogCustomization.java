package com.ekodomo.urlchecker.utilities;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.utilities.methods.Animations;

/**
 * Resolves and applies Liquid UI optical surfaces, fluid hierarchy (Sheet -> Well -> Pill),
 * liquid ripple/spring touch feedback, and custom visual configuration across all activities
 * and dialogs while faithfully honoring user sizing settings.
 */
public final class DialogCustomization {

    private static final float DEFAULT_ELEMENT_RADIUS_DP = 14f;
    private static final float LIQUID_ELEMENT_RADIUS_DP = 16f;
    private static final float DEFAULT_MODULE_CARD_RADIUS_DP = 18f;
    private static final float LIQUID_MODULE_CARD_RADIUS_DP = 20f;
    private static final float DEFAULT_OVERALL_RADIUS_DP = 20f;
    private static final float GLASS_OVERALL_RADIUS_DP = 22f;
    private static final float LIQUID_OVERALL_RADIUS_DP = 24f;
    private static final int MAX_OVERALL_RADIUS_DP = 64;

    private DialogCustomization() {
    }

    public static int getElementColor(Context context) {
        return parseColor(AndroidSettings.ELEMENT_COLOR_PREF(context).get(),
                AndroidSettings.getDefaultElementColor(context));
    }

    public static int getElementBorderColor(Context context) {
        return parseColor(AndroidSettings.BORDER_COLOR_PREF(context).get(),
                AndroidSettings.getDefaultBorderColor(context));
    }

    public static int getOverallBorderColor(Context context) {
        return parseColor(AndroidSettings.OVERALL_BORDER_COLOR_PREF(context).get(),
                AndroidSettings.getDefaultBorderColor(context));
    }

    public static int getOverallBgColor(Context context) {
        if (AndroidSettings.isThemeColorCustomized(context, "overall_bg_color")) {
            return parseColor(AndroidSettings.OVERALL_BG_COLOR_PREF(context).get(),
                    AndroidSettings.getDefaultOverallBgColor(context));
        }
        return resolveThemeBackground(context);
    }

    /** Returns true if element styling (edges, borders, custom element color, or Liquid mode) is active. */
    public static boolean hasCustomElementStyle(Context context) {
        return AndroidSettings.usesGlassSurface(context)
                || AndroidSettings.EDGES_PREF(context).get() != AndroidSettings.Edges.DEFAULT
                || AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get()
                || AndroidSettings.isThemeColorCustomized(context, "element_color");
    }

    /**
     * Applies the velvety drifting fluid mesh backdrop to full-screen activities when
     * the Liquid Ambient Glow theme is active.
     */
    public static void applyActivityBackground(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        Drawable prev = activity.getWindow().getDecorView().getBackground();
        if (prev instanceof AmbientGlowDrawable prevMesh) {
            prevMesh.stop();
        }
        if (AndroidSettings.isGlassGlowTheme(activity)) {
            boolean animate = Animations.ANIMATIONS(activity).get();
            AmbientGlowDrawable mesh = new AmbientGlowDrawable(
                    AndroidSettings.GLOW_PALETTE_PREF(activity).get(), false, animate);
            activity.getWindow().setBackgroundDrawable(mesh);
            if (animate) mesh.start();
        }
    }

    /**
     * Styles home dashboard bento cards with optical Liquid UI depth, subtle ripple,
     * and tactile spring press physics.
     */
    public static void applyAppCard(View view, Context context, boolean highlighted) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        float radius = dp(context, isLiquid ? 24f : 20f);

        if (usesGlass) {
            boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
            int baseFill;
            if (AndroidSettings.isThemeColorCustomized(context, "element_color")) {
                baseFill = getElementColor(context);
            } else if (isLight) {
                baseFill = highlighted ? Color.parseColor("#E6EAF3FF") : Color.parseColor("#CCFFFFFF");
            } else if (highlighted) {
                baseFill = isGlow ? Color.parseColor("#54132036") : Color.parseColor("#2EFFFFFF");
            } else {
                baseFill = isGlow ? Color.parseColor("#3B0F1727") : Color.parseColor("#1DFFFFFF");
            }

            int border = highlighted && isGlow
                    ? withAlpha(AndroidSettings.getGlowPrimaryColor(context), 150)
                    : getElementBorderColor(context);

            GlassSurfaceDrawable surface = new GlassSurfaceDrawable(
                    baseFill,
                    border,
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dp(context, highlighted ? 1.0f : 0.75f),
                    isLiquid,
                    isGlow && highlighted,
                    false,
                    highlighted ? GlassSurfaceDrawable.Tier.CARD : GlassSurfaceDrawable.Tier.WELL
            );
            view.setBackground(wrapWithLiquidRipple(surface, radius, isLight, context));
            attachLiquidPressFeedback(view);
        } else {
            AndroidSettings.Theme theme = AndroidSettings.getResolvedTheme(context);
            int fill;
            int stroke;
            if (theme == AndroidSettings.Theme.LIGHT) {
                fill = highlighted ? Color.parseColor("#E6F4F6") : Color.parseColor("#F3F5F8");
                stroke = highlighted ? Color.parseColor("#55004D57") : Color.parseColor("#1F000000");
            } else if (theme == AndroidSettings.Theme.BLACK || theme == AndroidSettings.Theme.AMOLED) {
                fill = highlighted ? Color.parseColor("#11161C") : Color.parseColor("#0B0C0F");
                stroke = highlighted ? Color.parseColor("#44FFFFFF") : Color.parseColor("#22FFFFFF");
            } else {
                fill = highlighted ? Color.parseColor("#26303D") : Color.parseColor("#1F232B");
                stroke = highlighted ? Color.parseColor("#44FFFFFF") : Color.parseColor("#1DFFFFFF");
            }
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setColor(fill);
            gd.setCornerRadius(radius);
            gd.setStroke(dpInt(context, 1f), stroke);
            view.setBackground(wrapWithLiquidRipple(gd, radius, theme == AndroidSettings.Theme.LIGHT, context));
            attachLiquidPressFeedback(view);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setClipToOutline(true);
        }
    }

    /**
     * Applies soft circular/squircle liquid icon chip backing for dashboard icons.
     */
    public static void applyIconWell(View view, Context context, int tintColor) {
        if (view == null) return;
        float r = dp(context, 14f);
        if (AndroidSettings.usesGlassSurface(context)) {
            GlassSurfaceDrawable pill = new GlassSurfaceDrawable(
                    withAlpha(tintColor, 54),
                    withAlpha(tintColor, 110),
                    tintColor,
                    AndroidSettings.getGlowSecondaryColor(context),
                    r,
                    dp(context, 0.75f),
                    true,
                    true,
                    false,
                    GlassSurfaceDrawable.Tier.PILL
            );
            view.setBackground(pill);
        } else {
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setColor(withAlpha(tintColor, 34));
            gd.setCornerRadius(r);
            view.setBackground(gd);
        }
    }

    /**
     * Applies element styling inside MainDialog.
     * In Liquid/Glass modes, elements render as sleek borderless tonal WELLs inside the outer SHEET
     * so there are never ugly nested wireframe cages.
     */
    public static void applyElement(View view, Context context) {
        if (view == null) return;

        if (!hasCustomElementStyle(context)) {
            view.setBackground(null);
            return;
        }

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        float defaultRadius = isLiquid ? LIQUID_ELEMENT_RADIUS_DP : DEFAULT_ELEMENT_RADIUS_DP;
        float cornerRadius = getElementCornerRadiusPx(context, defaultRadius);

        boolean showBorder = AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get();
        int strokeWidth = 0;
        if (showBorder) {
            int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());
            strokeWidth = dpInt(context, widthDp);
        }

        if (usesGlass) {
            // Subtle hairline top meniscus on Liquid wells — only use user-selected thicker border when explicitly desired
            float effectiveStroke = showBorder
                    ? Math.min(dp(context, 1.0f), strokeWidth)
                    : dp(context, 0.7f);
            GlassSurfaceDrawable well = new GlassSurfaceDrawable(
                    getElementColor(context),
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    cornerRadius,
                    effectiveStroke,
                    isLiquid,
                    isGlow,
                    false,
                    GlassSurfaceDrawable.Tier.WELL
            );
            view.setBackground(well);
        } else {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.RECTANGLE);
            drawable.setColor(getElementColor(context));
            drawable.setCornerRadius(cornerRadius);
            if (strokeWidth > 0) {
                drawable.setStroke(strokeWidth, getElementBorderColor(context));
            }
            view.setBackground(drawable);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setClipToOutline(cornerRadius > 0f);
        }

        int padDp = clamp(2, 20, AndroidSettings.ELEMENT_PADDING_PREF(context).get());
        int minHPad = dpInt(context, padDp) + (usesGlass ? 0 : strokeWidth);
        int minVPad = dpInt(context, Math.max(3, padDp - 2)) + (usesGlass ? 0 : strokeWidth);
        view.setPadding(minHPad, minVPad, minHPad, minVPad);

        int spacingDp = clamp(0, 12, AndroidSettings.ELEMENT_SPACING_PREF(context).get());
        int spacingPx = dpInt(context, spacingDp) / 2;
        if (view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
            lp.topMargin = spacingPx;
            lp.bottomMargin = spacingPx;
            view.setLayoutParams(lp);
        }
    }

    /**
     * Applies sleek frosted pill styling to status/warning badges (instead of boxy rectangles).
     */
    public static void applyBadgeStyle(View view, int rawColor, Context context) {
        if (view == null) return;
        boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
        int alpha = Color.alpha(rawColor);
        int tintAlpha = isLight ? Math.max(75, Math.min(180, alpha)) : Math.max(92, Math.min(185, alpha));
        int fill = withAlpha(rawColor, tintAlpha);
        int rim = withAlpha(blendWhite(rawColor, 0.55f), isLight ? 150 : 120);
        float pillRadius = dp(context, 999f);

        GlassSurfaceDrawable badge = new GlassSurfaceDrawable(
                fill,
                rim,
                rawColor,
                rawColor,
                pillRadius,
                dp(context, 0.7f),
                true,
                false,
                false,
                GlassSurfaceDrawable.Tier.PILL
        );
        view.setBackground(badge);
        int hPad = dpInt(context, 9f);
        int vPad = dpInt(context, 3f);
        view.setPadding(hPad, vPad, hPad, vPad);
    }

    /**
     * Applies card styling in ModulesActivity and RecentLinksActivity.
     */
    public static void applyModuleCard(View view, Context context) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        float radius = getElementCornerRadiusPx(context,
                isLiquid ? LIQUID_MODULE_CARD_RADIUS_DP : DEFAULT_MODULE_CARD_RADIUS_DP);
        int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());

        if (usesGlass) {
            boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
            int fill = AndroidSettings.isThemeColorCustomized(context, "element_color")
                    ? getElementColor(context)
                    : (isLight ? Color.parseColor("#C9FFFFFF") : Color.parseColor("#24192233"));
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    fill,
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dp(context, 0.75f),
                    isLiquid,
                    isGlow,
                    false,
                    GlassSurfaceDrawable.Tier.CARD
            );
            view.setBackground(glass);
        } else {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.RECTANGLE);
            drawable.setColor(AndroidSettings.isThemeColorCustomized(context, "element_color")
                    ? getElementColor(context)
                    : Color.TRANSPARENT);
            drawable.setCornerRadius(radius);
            drawable.setStroke(dpInt(context, widthDp), getElementBorderColor(context));
            view.setBackground(drawable);
        }
    }

    /**
     * Styles the OpenModule bar as a cohesive floating Liquid Dock:
     * glossy translucent capsule primary CTA + soft circular droplet action buttons.
     */
    public static void applyOpenCapsuleStyle(View openParent, TextView btnOpen, View btnOpenWith, Context context) {
        if (openParent == null || btnOpen == null) return;
        if (!AndroidSettings.usesGlassSurface(context)) return;

        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
        float capsuleRadius = dp(context, 999f);

        int primaryAccent = isGlow
                ? AndroidSettings.getGlowPrimaryColor(context)
                : (isLiquid ? Color.parseColor("#0A84FF") : resolveThemeAccent(context));
        int secondaryAccent = isGlow
                ? AndroidSettings.getGlowSecondaryColor(context)
                : (isLiquid ? Color.parseColor("#5E5CE6") : primaryAccent);

        GlassSurfaceDrawable capsuleBg = new GlassSurfaceDrawable(
                withAlpha(primaryAccent, 224),
                Color.argb(175, 255, 255, 255),
                primaryAccent,
                secondaryAccent,
                capsuleRadius,
                dp(context, 0.9f),
                true,
                true,
                false,
                GlassSurfaceDrawable.Tier.PILL
        );

        openParent.setBackground(wrapWithLiquidRipple(capsuleBg, capsuleRadius, false, context));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            openParent.setClipToOutline(true);
        }
        btnOpen.setBackgroundColor(Color.TRANSPARENT);
        btnOpen.setTextColor(Color.WHITE);
        btnOpen.setMinHeight(dpInt(context, 48f));
        attachLiquidPressFeedback(openParent);

        if (btnOpenWith != null) {
            btnOpenWith.setBackgroundColor(Color.argb(40, 255, 255, 255));
            if (btnOpenWith instanceof ImageButton imgBtn) {
                imgBtn.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
            }
        }

        // Style sibling icon buttons (ctabs, incognito, copy, share) as delicate circular liquid droplets
        if (openParent.getParent() instanceof ViewGroup dockRow) {
            int dropletFill = isLight ? Color.argb(26, 15, 23, 42) : Color.argb(28, 255, 255, 255);
            int dropletRim = isLight ? Color.argb(60, 255, 255, 255) : Color.argb(56, 255, 255, 255);
            int gap = dpInt(context, 4f);
            for (int i = 0; i < dockRow.getChildCount(); i++) {
                View child = dockRow.getChildAt(i);
                if (child == openParent) {
                    if (child.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
                        lp.leftMargin = gap;
                        lp.rightMargin = gap;
                        child.setLayoutParams(lp);
                    }
                    continue;
                }
                if (child instanceof ImageButton) {
                    GlassSurfaceDrawable droplet = new GlassSurfaceDrawable(
                            dropletFill,
                            dropletRim,
                            primaryAccent,
                            secondaryAccent,
                            dp(context, 999f),
                            dp(context, 0.7f),
                            true,
                            false,
                            false,
                            GlassSurfaceDrawable.Tier.WELL
                    );
                    child.setBackground(wrapWithLiquidRipple(droplet, dp(context, 999f), isLight, context));
                    if (child.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
                        int sizePx = dpInt(context, 44f);
                        lp.width = sizePx;
                        lp.height = sizePx;
                        lp.leftMargin = gap / 2;
                        lp.rightMargin = gap / 2;
                        child.setLayoutParams(lp);
                    }
                    child.setPadding(0, 0, 0, 0);
                    attachLiquidPressFeedback(child);
                }
            }
        }
    }

    /**
     * Applies styling to the Drawer toggle bar.
     */
    public static void applyDrawerButton(View view, Context context) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        float radius = getElementCornerRadiusPx(context, isLiquid ? 999f : 12f);

        if (usesGlass) {
            int accent = AndroidSettings.isGlassGlowTheme(context)
                    ? AndroidSettings.getGlowPrimaryColor(context)
                    : resolveThemeAccent(context);
            int fill = AndroidSettings.isThemeColorCustomized(context, "element_color")
                    ? getElementColor(context)
                    : withAlpha(accent, 42);
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    fill,
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dp(context, 0.75f),
                    isLiquid,
                    AndroidSettings.isGlassGlowTheme(context),
                    false,
                    GlassSurfaceDrawable.Tier.WELL
            );
            view.setBackground(glass);
            attachLiquidPressFeedback(view);
            return;
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        if (AndroidSettings.isThemeColorCustomized(context, "element_color")) {
            drawable.setColor(getElementColor(context));
        } else {
            int accent = resolveThemeAccent(context);
            drawable.setColor(Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent)));
        }
        drawable.setCornerRadius(radius);

        if (AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get()) {
            int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());
            drawable.setStroke(dpInt(context, widthDp), getElementBorderColor(context));
        }

        view.setBackground(drawable);
    }

    /** Returns badge corner radius adapted to the active element edge style. */
    public static float getBadgeCornerRadiusPx(Context context) {
        if (AndroidSettings.usesGlassSurface(context)) return dp(context, 999f);
        return switch (AndroidSettings.EDGES_PREF(context).get()) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, Math.min(12f, Math.max(0, AndroidSettings.ROUNDED_AMOUNT_PREF(context).get())));
            case DEFAULT -> dp(context, 6f);
        };
    }

    public static boolean hasCustomOverallSurface(Context context) {
        return AndroidSettings.usesGlassSurface(context)
                || AndroidSettings.OVERALL_EDGES_PREF(context).get() != AndroidSettings.OverallEdges.DEFAULT
                || AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(context).get()
                || AndroidSettings.isThemeColorCustomized(context, "overall_bg_color");
    }

    private static float getOverallCornerRadiusPx(Context context, boolean customSurface) {
        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        AndroidSettings.OverallEdges edge = AndroidSettings.OVERALL_EDGES_PREF(context).get();
        float defaultRadiusDp = isLiquid ? LIQUID_OVERALL_RADIUS_DP
                : (usesGlass ? GLASS_OVERALL_RADIUS_DP : DEFAULT_OVERALL_RADIUS_DP);
        if (!customSurface) return dp(context, 14f);
        return switch (edge) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, clamp(0, MAX_OVERALL_RADIUS_DP,
                    AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(context).get()));
            case DEFAULT -> dp(context, defaultRadiusDp);
        };
    }

    /**
     * Applies the overall dialog/window appearance (outer edge shape, optical liquid sheet,
     * grabber pill, and meniscus rim foreground).
     */
    public static void applyOverall(Activity activity) {
        View surface = activity.findViewById(R.id.overall_interface_surface);
        View interfaceContent = activity.findViewById(R.id.overall_interface_content);
        View grabberContainer = activity.findViewById(R.id.dialog_grabber_container);
        View grabberPill = activity.findViewById(R.id.dialog_grabber_pill);
        if (surface == null || interfaceContent == null) return;

        boolean isLiquid = AndroidSettings.isIphoneGlassMode(activity);
        boolean customSurface = hasCustomOverallSurface(activity);

        updateGrabberPill(grabberContainer, grabberPill, isLiquid, activity);

        if (!customSurface) {
            surface.setBackground(null);
            if (surface instanceof FrameLayout frame) {
                frame.setForeground(null);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                surface.setClipToOutline(false);
            }
            int hPad = dpInt(activity, 5f);
            interfaceContent.setPadding(hPad, 0, hPad, 0);
            interfaceContent.setBackground(null);
            return;
        }

        if (!AndroidSettings.isGlassTheme(activity)) {
            var window = activity.getWindow();
            if (window != null && !(window.getDecorView().getBackground() instanceof ColorDrawable cd
                    && cd.getColor() == Color.TRANSPARENT)) {
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
        }

        applyOverallToViews(surface, interfaceContent, null, activity);
    }

    /** Runs a fluid spring entrance animation on the dialog surface. */
    public static void animateDialogEntrance(Activity activity) {
        if (!Animations.ANIMATIONS(activity).get()) return;
        if (!AndroidSettings.usesGlassSurface(activity)) return;
        View surface = activity.findViewById(R.id.overall_interface_surface);
        if (surface == null) return;
        surface.setAlpha(0f);
        surface.setScaleX(0.93f);
        surface.setScaleY(0.93f);
        surface.setTranslationY(dp(activity, 14f));
        surface.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(280L)
                .setInterpolator(new OvershootInterpolator(0.85f))
                .start();
    }

    /** Runs a subtle staggered wave reveal across dashboard cards. */
    public static void animateDashboardEntrance(Activity activity, View... cards) {
        if (activity == null || cards == null) return;
        if (!Animations.ANIMATIONS(activity).get()) return;
        if (!AndroidSettings.usesGlassSurface(activity)) return;
        float offset = dp(activity, 14f);
        for (int i = 0; i < cards.length; i++) {
            View c = cards[i];
            if (c == null) continue;
            c.setAlpha(0f);
            c.setTranslationY(offset);
            c.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * 32L)
                    .setDuration(300L)
                    .setInterpolator(new DecelerateInterpolator(2.2f))
                    .start();
        }
    }

    /** Applies dialog window height, position, dim amount, and hardware glass blur (API 31+). */
    public static void applyWindowOptions(Activity activity) {
        activity.setFinishOnTouchOutside(AndroidSettings.CLOSE_ON_OUTSIDE_TAP_PREF(activity).get());
        var window = activity.getWindow();
        if (window == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(activity);
        AndroidSettings.DialogPosition pos = AndroidSettings.DIALOG_POSITION_PREF(activity).get();

        WindowManager.LayoutParams params = window.getAttributes();
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;

        params.gravity = switch (pos) {
            case BOTTOM -> Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            case TOP -> Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            case CENTER -> Gravity.CENTER;
        };
        params.y = 0;

        int dim = AndroidSettings.DIALOG_DIM_PREF(activity).get();
        if (dim >= 0) {
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            params.dimAmount = Math.max(0f, Math.min(1f, dim / 100f));
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            int blurPx = 0;
            if (usesGlass) {
                int blurDp = clamp(0, 60, AndroidSettings.GLASS_BLUR_PREF(activity).get());
                blurPx = blurDp == 0 ? 0 : dpInt(activity, blurDp);
            }
            if (blurPx > 0) {
                params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                params.setBlurBehindRadius(blurPx);
            } else {
                params.flags &= ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                params.setBlurBehindRadius(0);
            }
        }
        window.setAttributes(params);
        window.setLayout(params.width, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    /** Renders the overall container styling onto arbitrary preview/dialog views. */
    public static void applyOverallToViews(View surface, View interfaceContent, View borderOverlay, Context context) {
        if (surface == null || interfaceContent == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isLiquid = AndroidSettings.isIphoneGlassMode(context);
        boolean borderEnabled = AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(context).get();
        boolean effectiveBorder = borderEnabled || usesGlass;
        boolean customSurface = hasCustomOverallSurface(context);

        float radius = getOverallCornerRadiusPx(context, customSurface);

        int strokeWidthPx = effectiveBorder
                ? (usesGlass && !borderEnabled
                        ? dpInt(context, 1f)
                        : dpInt(context, clamp(1, 10, AndroidSettings.OVERALL_BORDER_WIDTH_PREF(context).get())))
                : 0;

        if (usesGlass) {
            GlassSurfaceDrawable bg = new GlassSurfaceDrawable(
                    getOverallBgColor(context),
                    getOverallBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    0f,
                    isLiquid,
                    isGlow,
                    false,
                    GlassSurfaceDrawable.Tier.SHEET
            );
            surface.setBackground(bg);
        } else {
            GradientDrawable surfaceDrawable = new GradientDrawable();
            surfaceDrawable.setShape(GradientDrawable.RECTANGLE);
            surfaceDrawable.setColor(getOverallBgColor(context));
            surfaceDrawable.setCornerRadius(radius);
            surface.setBackground(surfaceDrawable);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            surface.setClipToOutline(radius > 0f);
        }

        int extraPad = dpInt(context, 4f);
        int hPad = Math.max(dpInt(context, 5f), strokeWidthPx + extraPad);
        int vPad = effectiveBorder
                ? strokeWidthPx + extraPad
                : dpInt(context, 4f);
        interfaceContent.setBackground(null);
        interfaceContent.setPadding(hPad, vPad, hPad, vPad);

        // Draw the outer specular meniscus rim via FrameLayout foreground so it frames scrolling content cleanly.
        if (surface instanceof FrameLayout frame) {
            if (effectiveBorder) {
                if (usesGlass) {
                    GlassSurfaceDrawable rim = new GlassSurfaceDrawable(
                            getOverallBgColor(context),
                            getOverallBorderColor(context),
                            AndroidSettings.getGlowPrimaryColor(context),
                            AndroidSettings.getGlowSecondaryColor(context),
                            radius,
                            strokeWidthPx,
                            isLiquid,
                            isGlow,
                            true,
                            GlassSurfaceDrawable.Tier.SHEET
                    );
                    frame.setForeground(rim);
                } else {
                    GradientDrawable borderDrawable = new GradientDrawable();
                    borderDrawable.setShape(GradientDrawable.RECTANGLE);
                    borderDrawable.setColor(Color.TRANSPARENT);
                    borderDrawable.setCornerRadius(radius);
                    borderDrawable.setStroke(strokeWidthPx, getOverallBorderColor(context));
                    frame.setForeground(borderDrawable);
                }
            } else {
                frame.setForeground(null);
            }
        }
        if (borderOverlay != null) {
            borderOverlay.setBackground(null);
            borderOverlay.setVisibility(View.GONE);
        }
    }

    public static void updateGrabberPill(View container, View pill, boolean visible, Context context) {
        View targetVisibility = container != null ? container : pill;
        if (targetVisibility == null) return;
        if (!visible) {
            targetVisibility.setVisibility(View.GONE);
            return;
        }
        View styledPill = pill != null ? pill : container;
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dp(context, 999f));
        boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
        pillBg.setColor(isLight ? Color.argb(72, 15, 23, 42) : Color.argb(115, 255, 255, 255));
        styledPill.setBackground(pillBg);
        targetVisibility.setVisibility(View.VISIBLE);
    }

    /** Re-applies customization to an existing element view. */
    public static void refreshElement(View view, Context context) {
        if (view != null) applyElement(view, context);
    }

    /** Attaches a smooth spring-like press scale micro-interaction without intercepting clicks. */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachLiquidPressFeedback(View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            if (!Animations.ANIMATIONS(v.getContext()).get()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate()
                        .scaleX(0.968f)
                        .scaleY(0.968f)
                        .setDuration(95L)
                        .setInterpolator(new DecelerateInterpolator(2f))
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(240L)
                        .setInterpolator(new OvershootInterpolator(1.35f))
                        .start();
            }
            return false;
        });
    }

    private static Drawable wrapWithLiquidRipple(Drawable content, float radiusPx, boolean isLight, Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return content;
        int rippleColor = isLight ? Color.argb(34, 15, 23, 42) : Color.argb(48, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private static float getElementCornerRadiusPx(Context context, float defaultDp) {
        return switch (AndroidSettings.EDGES_PREF(context).get()) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, Math.max(0, AndroidSettings.ROUNDED_AMOUNT_PREF(context).get()));
            case DEFAULT -> dp(context, defaultDp);
        };
    }

    private static int resolveThemeBackground(Context context) {
        AndroidSettings.Theme theme = AndroidSettings.getResolvedTheme(context);
        if (theme == AndroidSettings.Theme.AMOLED || theme == AndroidSettings.Theme.BLACK) {
            return Color.BLACK;
        }
        if (theme == AndroidSettings.Theme.GLASS || theme == AndroidSettings.Theme.GLASS_GLOW
                || AndroidSettings.isIphoneGlassMode(context)) {
            return Color.parseColor(AndroidSettings.getDefaultOverallBgColor(context));
        }
        TypedValue value = new TypedValue();
        int attr = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? android.R.attr.colorBackgroundFloating
                : android.R.attr.colorBackground;
        if (!context.getTheme().resolveAttribute(attr, value, true)) {
            context.getTheme().resolveAttribute(android.R.attr.colorBackground, value, true);
        }
        if (value.resourceId != 0) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    return context.getResources().getColor(value.resourceId, context.getTheme());
                }
                return context.getResources().getColor(value.resourceId);
            } catch (Exception ignored) {
            }
        }
        if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
            return value.data;
        }
        return Color.parseColor(AndroidSettings.getDefaultOverallBgColor(context));
    }

    public static int resolveThemeAccent(Context context) {
        TypedValue value = new TypedValue();
        int attr = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? android.R.attr.colorAccent
                : R.attr.colorAccent;
        if (context.getTheme().resolveAttribute(attr, value, true)) {
            if (value.resourceId != 0) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        return context.getResources().getColor(value.resourceId, context.getTheme());
                    }
                    return context.getResources().getColor(value.resourceId);
                } catch (Exception ignored) {
                }
            }
            if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
                return value.data;
            }
        }
        return Color.parseColor("#0A84FF");
    }

    private static int blendWhite(int color, float ratio) {
        int r = Math.min(255, Math.round(Color.red(color) + (255 - Color.red(color)) * ratio));
        int g = Math.min(255, Math.round(Color.green(color) + (255 - Color.green(color)) * ratio));
        int b = Math.min(255, Math.round(Color.blue(color) + (255 - Color.blue(color)) * ratio));
        return Color.rgb(r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int parseColor(String value, String fallback) {
        try {
            return Color.parseColor(normalizeHexColor(value));
        } catch (Exception ignored) {
            return Color.parseColor(fallback);
        }
    }

    /** Normalizes #RGB to #RRGGBB and validates #RRGGBB / #AARRGGBB. Returns null if invalid. */
    public static String normalizeHexColor(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.matches("^#[0-9a-fA-F]{3}$")) {
            char r = trimmed.charAt(1);
            char g = trimmed.charAt(2);
            char b = trimmed.charAt(3);
            return ("#" + r + r + g + g + b + b).toUpperCase();
        }
        if (trimmed.matches("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")) {
            return trimmed.toUpperCase();
        }
        return null;
    }

    public static String formatHexColor(int color) {
        if (Color.alpha(color) == 255) {
            return String.format("#%06X", (0xFFFFFF & color));
        }
        return String.format("#%08X", color);
    }

    private static int clamp(int min, int max, int value) {
        return Math.max(min, Math.min(max, value));
    }

    private static float dp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }

    private static int dpInt(Context context, float value) {
        return Math.max(1, Math.round(dp(context, value)));
    }
}
