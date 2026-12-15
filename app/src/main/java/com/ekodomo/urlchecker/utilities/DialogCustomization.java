package com.ekodomo.urlchecker.utilities;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.SettingsActivity;
import com.ekodomo.urlchecker.utilities.methods.Animations;

/**
 * Resolves and applies all visual customization used by URLCheck dialogs, module cards,
 * Glassmorphism & Ambient Glow surfaces, and iPhone Liquid Glass styling.
 */
public final class DialogCustomization {

    private static final float DEFAULT_ELEMENT_RADIUS_DP = 12f;
    private static final float IPHONE_ELEMENT_RADIUS_DP = 18f;
    private static final float DEFAULT_MODULE_CARD_RADIUS_DP = 16f;
    private static final float IPHONE_MODULE_CARD_RADIUS_DP = 20f;
    private static final float DEFAULT_OVERALL_RADIUS_DP = 18f;
    private static final float GLASS_OVERALL_RADIUS_DP = 22f;
    private static final float IPHONE_OVERALL_RADIUS_DP = 28f;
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

    /** Returns true if element styling (edges, borders, custom element color, or Glass/iPhone mode) is active. */
    public static boolean hasCustomElementStyle(Context context) {
        return AndroidSettings.usesGlassSurface(context)
                || AndroidSettings.EDGES_PREF(context).get() != AndroidSettings.Edges.DEFAULT
                || AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get()
                || AndroidSettings.isThemeColorCustomized(context, "element_color");
    }

    /**
     * Applies atmospheric Ambient Glow background to full-screen app activities when
     * the Glassmorphism & Ambient Glow theme is selected.
     */
    public static void applyActivityBackground(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        if (AndroidSettings.isGlassGlowTheme(activity)) {
            activity.getWindow().setBackgroundDrawable(
                    new AmbientGlowDrawable(AndroidSettings.GLOW_PALETTE_PREF(activity).get(), false)
            );
        }
    }

    /**
     * Styles modern home/app cards with Glassmorphism, Ambient Glow, iPhone Liquid Glass,
     * or crisp tonal cards for Dark/Light/AMOLED/Black themes.
     */
    public static void applyAppCard(View view, Context context, boolean highlighted) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        float radius = dp(context, isIphone ? 22f : 18f);

        if (usesGlass) {
            boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
            int baseFill = highlighted
                    ? (isGlow ? Color.parseColor("#6E17253B") : Color.parseColor("#7A1D2638"))
                    : getElementColor(context);
            if (isIphone && !AndroidSettings.isThemeColorCustomized(context, "element_color")) {
                if (isLight) {
                    baseFill = highlighted ? Color.parseColor("#E6EBF5FF") : Color.parseColor("#D8FFFFFF");
                } else {
                    baseFill = highlighted ? Color.parseColor("#54FFFFFF") : Color.parseColor("#36FFFFFF");
                }
            }
            int border;
            if (highlighted && isGlow) {
                border = withAlpha(AndroidSettings.getGlowPrimaryColor(context), 170);
            } else if (isLight && isIphone && !AndroidSettings.isThemeColorCustomized(context, "border_color")) {
                border = Color.parseColor("#5578909C");
            } else {
                border = getElementBorderColor(context);
            }
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    baseFill,
                    border,
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dp(context, isIphone ? 1.25f : 1f),
                    isIphone,
                    isGlow && highlighted,
                    false
            );
            view.setBackground(glass);
        } else {
            AndroidSettings.Theme theme = AndroidSettings.getResolvedTheme(context);
            int fill;
            int stroke;
            if (theme == AndroidSettings.Theme.LIGHT) {
                fill = highlighted ? Color.parseColor("#E6F4F6") : Color.parseColor("#F3F5F8");
                stroke = highlighted ? Color.parseColor("#66004D57") : Color.parseColor("#22000000");
            } else if (theme == AndroidSettings.Theme.BLACK || theme == AndroidSettings.Theme.AMOLED) {
                fill = highlighted ? Color.parseColor("#11161C") : Color.parseColor("#0B0C0F");
                stroke = highlighted ? Color.parseColor("#44FFFFFF") : Color.parseColor("#24FFFFFF");
            } else {
                fill = highlighted ? Color.parseColor("#26303D") : Color.parseColor("#1F232B");
                stroke = highlighted ? Color.parseColor("#44FFFFFF") : Color.parseColor("#1FFFFFFF");
            }
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setColor(fill);
            gd.setCornerRadius(radius);
            gd.setStroke(dpInt(context, 1f), stroke);
            view.setBackground(gd);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setClipToOutline(true);
        }
    }

    /**
     * Applies element styling in MainDialog. When all element customization settings
     * are at their defaults, keeps the view transparent so the native dialog style is preserved.
     */
    public static void applyElement(View view, Context context) {
        if (view == null) return;

        if (!hasCustomElementStyle(context)) {
            view.setBackground(null);
            return;
        }

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        float defaultRadius = isIphone ? IPHONE_ELEMENT_RADIUS_DP : DEFAULT_ELEMENT_RADIUS_DP;
        float cornerRadius = getElementCornerRadiusPx(context, defaultRadius);

        boolean showBorder = AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get();
        int strokeWidth = 0;
        if (showBorder || usesGlass) {
            int widthDp = showBorder
                    ? clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get())
                    : 1;
            strokeWidth = dpInt(context, widthDp);
        }

        if (usesGlass) {
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    getElementColor(context),
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    cornerRadius,
                    strokeWidth > 0 ? strokeWidth : dp(context, 1f),
                    isIphone,
                    isGlow,
                    false
            );
            view.setBackground(glass);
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
        if (isIphone && padDp < 10) padDp = 10;
        int minHPad = dpInt(context, padDp) + strokeWidth;
        int minVPad = dpInt(context, Math.max(3, padDp - 2)) + strokeWidth;
        view.setPadding(minHPad, minVPad, minHPad, minVPad);

        int spacingDp = clamp(0, 12, AndroidSettings.ELEMENT_SPACING_PREF(context).get());
        if (isIphone && spacingDp < 6) spacingDp = 6;
        int spacingPx = dpInt(context, spacingDp) / 2;
        if (view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
            lp.topMargin = spacingPx;
            lp.bottomMargin = spacingPx;
            view.setLayoutParams(lp);
        }
    }

    /**
     * Applies card styling in ModulesActivity and RecentLinksActivity.
     */
    public static void applyModuleCard(View view, Context context) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        float radius = getElementCornerRadiusPx(context,
                isIphone ? IPHONE_MODULE_CARD_RADIUS_DP : DEFAULT_MODULE_CARD_RADIUS_DP);
        int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());

        if (usesGlass) {
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    getElementColor(context),
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dpInt(context, widthDp),
                    isIphone,
                    isGlow,
                    false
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
     * Applies frosted capsule styling to the primary browser Open button in OpenModule
     * when Glassmorphism, Ambient Glow, or iPhone Glassmorphism is active.
     */
    public static void applyOpenCapsuleStyle(View openParent, TextView btnOpen, View btnOpenWith, Context context) {
        if (openParent == null || btnOpen == null) return;
        if (!AndroidSettings.usesGlassSurface(context)) return;

        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        float capsuleRadius = dp(context, isIphone ? 24f : 16f);

        int primaryAccent = isGlow
                ? AndroidSettings.getGlowPrimaryColor(context)
                : (isIphone ? Color.parseColor("#0A84FF") : resolveThemeAccent(context));
        int secondaryAccent = isGlow
                ? AndroidSettings.getGlowSecondaryColor(context)
                : (isIphone ? Color.parseColor("#5E5CE6") : primaryAccent);

        GradientDrawable capsuleBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{withAlpha(primaryAccent, 215), withAlpha(secondaryAccent, 200)}
        );
        capsuleBg.setShape(GradientDrawable.RECTANGLE);
        capsuleBg.setCornerRadius(capsuleRadius);
        capsuleBg.setStroke(dpInt(context, 1f), Color.argb(150, 255, 255, 255));

        openParent.setBackground(capsuleBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            openParent.setClipToOutline(true);
        }
        btnOpen.setBackgroundColor(Color.TRANSPARENT);
        btnOpen.setTextColor(Color.WHITE);
        if (btnOpenWith != null) {
            btnOpenWith.setBackgroundColor(Color.argb(36, 0, 0, 0));
            if (btnOpenWith instanceof ImageButton imgBtn) {
                imgBtn.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
            }
        }
    }

    /**
     * Applies styling to the Drawer toggle bar.
     */
    public static void applyDrawerButton(View view, Context context) {
        if (view == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        float radius = getElementCornerRadiusPx(context, isIphone ? 16f : 8f);

        if (usesGlass) {
            int accent = AndroidSettings.isGlassGlowTheme(context)
                    ? AndroidSettings.getGlowPrimaryColor(context)
                    : resolveThemeAccent(context);
            int fill = AndroidSettings.isThemeColorCustomized(context, "element_color")
                    ? getElementColor(context)
                    : withAlpha(accent, 52);
            GlassSurfaceDrawable glass = new GlassSurfaceDrawable(
                    fill,
                    getElementBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    dp(context, 1f),
                    isIphone,
                    AndroidSettings.isGlassGlowTheme(context),
                    false
            );
            view.setBackground(glass);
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
        if (AndroidSettings.isIphoneGlassMode(context)) return dp(context, 10f);
        return switch (AndroidSettings.EDGES_PREF(context).get()) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, Math.min(10f, Math.max(0, AndroidSettings.ROUNDED_AMOUNT_PREF(context).get())));
            case DEFAULT -> dp(context, 4f);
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
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        AndroidSettings.OverallEdges edge = AndroidSettings.OVERALL_EDGES_PREF(context).get();
        float defaultRadiusDp = isIphone ? IPHONE_OVERALL_RADIUS_DP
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
     * Applies the overall dialog/window appearance (outer edge shape, frosted glass surface,
     * ambient glow, iOS grabber pill, and continuous specular rim foreground).
     */
    public static void applyOverall(Activity activity) {
        View surface = activity.findViewById(R.id.overall_interface_surface);
        View interfaceContent = activity.findViewById(R.id.overall_interface_content);
        View grabberContainer = activity.findViewById(R.id.dialog_grabber_container);
        View grabberPill = activity.findViewById(R.id.dialog_grabber_pill);
        if (surface == null || interfaceContent == null) return;

        boolean isIphone = AndroidSettings.isIphoneGlassMode(activity);
        boolean customSurface = hasCustomOverallSurface(activity);

        updateGrabberPill(grabberContainer, grabberPill, isIphone, activity);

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

        // Use a transparent rounded outline drawable for the window background so custom corners
        // render cleanly and Android 12+ hardware background blur clips exactly to the rounded shape.
        float radius = getOverallCornerRadiusPx(activity, true);
        GradientDrawable transparentWindowBg = new GradientDrawable();
        transparentWindowBg.setShape(GradientDrawable.RECTANGLE);
        transparentWindowBg.setColor(Color.TRANSPARENT);
        transparentWindowBg.setCornerRadius(radius);
        activity.getWindow().setBackgroundDrawable(transparentWindowBg);

        applyOverallToViews(surface, interfaceContent, null, activity);
    }

    /** Runs a crisp iOS-like scale & fade entrance animation on the dialog surface. */
    public static void animateDialogEntrance(Activity activity) {
        if (!Animations.ANIMATIONS(activity).get()) return;
        if (!AndroidSettings.usesGlassSurface(activity)) return;
        View surface = activity.findViewById(R.id.overall_interface_surface);
        if (surface == null) return;
        surface.setAlpha(0f);
        surface.setScaleX(0.95f);
        surface.setScaleY(0.95f);
        surface.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(220L)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
    }

    /** Applies dialog window width/height, position, dim amount, and hardware glass blur (API 31+). */
    public static void applyWindowOptions(Activity activity) {
        activity.setFinishOnTouchOutside(AndroidSettings.CLOSE_ON_OUTSIDE_TAP_PREF(activity).get());
        var window = activity.getWindow();
        if (window == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(activity);
        boolean customSurface = hasCustomOverallSurface(activity);
        AndroidSettings.DialogPosition pos = AndroidSettings.DIALOG_POSITION_PREF(activity).get();

        if (usesGlass) {
            window.setFormat(PixelFormat.TRANSLUCENT);
        }

        WindowManager.LayoutParams params = window.getAttributes();
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;

        // When Dynamic (WRAP_CONTENT) width is active with custom glass/transparent window backgrounds
        // or TOP/BOTTOM gravity, explicitly size to a responsive floating width so OEMs (e.g. HyperOS)
        // never collapse the dialog into a narrow strip.
        int widthPref = SettingsActivity.WIDTH_PREF(activity).get();
        if (widthPref == WindowManager.LayoutParams.WRAP_CONTENT
                && (customSurface || pos != AndroidSettings.DialogPosition.CENTER)) {
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getWindowManager().getDefaultDisplay().getMetrics(metrics);
            boolean isPortrait = metrics.widthPixels < metrics.heightPixels;
            float ratio = isPortrait ? 0.92f : 0.72f;
            int maxWidthPx = dpInt(activity, isPortrait ? 520f : 560f);
            params.width = Math.min(Math.round(metrics.widthPixels * ratio), maxWidthPx);
        }

        params.gravity = switch (pos) {
            case BOTTOM -> Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            case TOP -> Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            case CENTER -> Gravity.CENTER;
        };
        params.y = (pos == AndroidSettings.DialogPosition.BOTTOM || pos == AndroidSettings.DialogPosition.TOP)
                ? dpInt(activity, 12f)
                : 0;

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
                window.setBackgroundBlurRadius(blurPx);
            } else {
                params.flags &= ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                params.setBlurBehindRadius(0);
                window.setBackgroundBlurRadius(0);
            }
        }
        window.setAttributes(params);
    }

    /** Renders the overall container styling onto arbitrary preview/dialog views. */
    public static void applyOverallToViews(View surface, View interfaceContent, View borderOverlay, Context context) {
        if (surface == null || interfaceContent == null) return;

        boolean usesGlass = AndroidSettings.usesGlassSurface(context);
        boolean isGlow = AndroidSettings.isGlassGlowTheme(context);
        boolean isIphone = AndroidSettings.isIphoneGlassMode(context);
        boolean borderEnabled = AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(context).get();
        boolean effectiveBorder = borderEnabled || usesGlass;
        boolean customSurface = hasCustomOverallSurface(context);

        float radius = getOverallCornerRadiusPx(context, customSurface);

        int strokeWidthPx = effectiveBorder
                ? dpInt(context, borderEnabled
                        ? clamp(1, 10, AndroidSettings.OVERALL_BORDER_WIDTH_PREF(context).get())
                        : (isIphone ? 1.5f : 1f))
                : 0;

        if (usesGlass) {
            GlassSurfaceDrawable bg = new GlassSurfaceDrawable(
                    getOverallBgColor(context),
                    getOverallBorderColor(context),
                    AndroidSettings.getGlowPrimaryColor(context),
                    AndroidSettings.getGlowSecondaryColor(context),
                    radius,
                    0f,
                    isIphone,
                    isGlow,
                    false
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

        int extraPad = isIphone ? dpInt(context, 7f) : dpInt(context, 4f);
        int hPad = Math.max(dpInt(context, 6f), strokeWidthPx + extraPad);
        int vPad = effectiveBorder
                ? strokeWidthPx + extraPad
                : dpInt(context, 5f);
        interfaceContent.setBackground(null);
        interfaceContent.setPadding(hPad, vPad, hPad, vPad);

        // Draw the outer specular/solid border via FrameLayout foreground so it overlays scrolling content
        // without adding a match_parent child that stretches wrap_content dialogs vertically.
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
                            isIphone,
                            isGlow,
                            true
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
        pillBg.setCornerRadius(dp(context, 4f));
        boolean isLight = AndroidSettings.getResolvedTheme(context) == AndroidSettings.Theme.LIGHT;
        pillBg.setColor(isLight ? Color.argb(95, 0, 0, 0) : Color.argb(130, 255, 255, 255));
        styledPill.setBackground(pillBg);
        targetVisibility.setVisibility(View.VISIBLE);
    }

    /** Re-applies customization to an existing element view. */
    public static void refreshElement(View view, Context context) {
        if (view != null) applyElement(view, context);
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                return context.getResources().getColor(value.resourceId, context.getTheme());
            }
            return context.getResources().getColor(value.resourceId);
        }
        if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
            return value.data;
        }
        return Color.parseColor(AndroidSettings.getDefaultOverallBgColor(context));
    }

    private static int resolveThemeAccent(Context context) {
        TypedValue value = new TypedValue();
        int attr = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? android.R.attr.colorAccent
                : R.attr.colorAccent;
        if (context.getTheme().resolveAttribute(attr, value, true)) {
            if (value.resourceId != 0) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    return context.getResources().getColor(value.resourceId, context.getTheme());
                }
                return context.getResources().getColor(value.resourceId);
            }
            if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
                return value.data;
            }
        }
        return Color.parseColor("#004D57");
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
