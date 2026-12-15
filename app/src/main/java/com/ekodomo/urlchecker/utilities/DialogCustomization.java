package com.ekodomo.urlchecker.utilities;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import com.ekodomo.urlchecker.R;

/**
 * Resolves and applies all visual customization used by URLCheck dialogs and module cards.
 *
 * Theme colors are intentionally resolved per effective theme. A color that has
 * not been customized for the current theme always falls back to that theme's
 * native default, so changing theme never carries the previous theme's color.
 */
public final class DialogCustomization {

    private static final float DEFAULT_ELEMENT_RADIUS_DP = 10f;
    private static final float DEFAULT_MODULE_CARD_RADIUS_DP = 14f;
    private static final float DEFAULT_OVERALL_RADIUS_DP = 16f;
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

    /** Returns true if element styling (edges, borders, custom element color, or Glass theme) is active. */
    public static boolean hasCustomElementStyle(Context context) {
        return AndroidSettings.isGlassTheme(context)
                || AndroidSettings.EDGES_PREF(context).get() != AndroidSettings.Edges.DEFAULT
                || AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get()
                || AndroidSettings.isThemeColorCustomized(context, "element_color");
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

        boolean isGlass = AndroidSettings.isGlassTheme(context);
        float cornerRadius = getElementCornerRadiusPx(context, DEFAULT_ELEMENT_RADIUS_DP);

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(getElementColor(context));
        drawable.setCornerRadius(cornerRadius);

        int strokeWidth = 0;
        boolean showBorder = AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get();
        if (showBorder || isGlass) {
            int widthDp = showBorder
                    ? clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get())
                    : 1;
            strokeWidth = dpInt(context, widthDp);
            drawable.setStroke(strokeWidth, getElementBorderColor(context));
        }

        view.setBackground(drawable);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setClipToOutline(cornerRadius > 0f);
        }

        // Ensure comfortable inner padding so text/buttons don't clip into rounded corners or borders
        int padDp = clamp(2, 20, AndroidSettings.ELEMENT_PADDING_PREF(context).get());
        int minHPad = dpInt(context, padDp) + strokeWidth;
        int minVPad = dpInt(context, Math.max(2, padDp - 2)) + strokeWidth;
        view.setPadding(minHPad, minVPad, minHPad, minVPad);

        // Apply vertical spacing between styled element cards
        int spacingPx = dpInt(context, clamp(0, 12, AndroidSettings.ELEMENT_SPACING_PREF(context).get())) / 2;
        if (view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
            lp.topMargin = spacingPx;
            lp.bottomMargin = spacingPx;
            view.setLayoutParams(lp);
        }
    }

    /**
     * Applies card styling in ModulesActivity, keeping card borders visible by default
     * while respecting custom edge shapes, border widths, and optional element color.
     */
    public static void applyModuleCard(View view, Context context) {
        if (view == null) return;

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(AndroidSettings.isThemeColorCustomized(context, "element_color")
                || AndroidSettings.isGlassTheme(context)
                ? getElementColor(context)
                : Color.TRANSPARENT);
        drawable.setCornerRadius(getElementCornerRadiusPx(context, DEFAULT_MODULE_CARD_RADIUS_DP));

        int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());
        drawable.setStroke(dpInt(context, widthDp), getElementBorderColor(context));

        view.setBackground(drawable);
    }

    /**
     * Applies styling to the Drawer toggle bar, preserving a subtle accent tint when
     * no custom element color is set and keeping borders at full opacity.
     */
    public static void applyDrawerButton(View view, Context context) {
        if (view == null) return;

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        if (AndroidSettings.isThemeColorCustomized(context, "element_color")) {
            drawable.setColor(getElementColor(context));
        } else {
            int accent = resolveThemeAccent(context);
            drawable.setColor(Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent)));
        }
        drawable.setCornerRadius(getElementCornerRadiusPx(context, 6f));

        if (AndroidSettings.SHOW_ELEMENT_BORDER_PREF(context).get()) {
            int widthDp = clamp(1, 6, AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(context).get());
            drawable.setStroke(dpInt(context, widthDp), getElementBorderColor(context));
        }

        view.setBackground(drawable);
    }

    /** Returns badge corner radius adapted to the active element edge style. */
    public static float getBadgeCornerRadiusPx(Context context) {
        return switch (AndroidSettings.EDGES_PREF(context).get()) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, Math.min(8f, Math.max(0, AndroidSettings.ROUNDED_AMOUNT_PREF(context).get())));
            case DEFAULT -> dp(context, 3f);
        };
    }

    /**
     * Applies the overall dialog/window appearance (outer edge shape, custom background,
     * and continuous outer border overlay).
     */
    public static void applyOverall(Activity activity) {
        View surface = activity.findViewById(R.id.overall_interface_surface);
        View interfaceContent = activity.findViewById(R.id.overall_interface_content);
        View borderOverlay = activity.findViewById(R.id.overall_interface_border_overlay);
        if (surface == null || interfaceContent == null) return;

        boolean isGlass = AndroidSettings.isGlassTheme(activity);
        AndroidSettings.OverallEdges edge = AndroidSettings.OVERALL_EDGES_PREF(activity).get();
        boolean borderEnabled = AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(activity).get();
        boolean customBg = AndroidSettings.isThemeColorCustomized(activity, "overall_bg_color");
        boolean customSurface = isGlass || edge != AndroidSettings.OverallEdges.DEFAULT || borderEnabled || customBg;

        if (!customSurface) {
            surface.setBackground(null);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                surface.setClipToOutline(false);
            }
            int hPad = dpInt(activity, 5f);
            interfaceContent.setPadding(hPad, 0, hPad, 0);
            interfaceContent.setBackground(null);
            if (borderOverlay != null) {
                borderOverlay.setBackground(null);
                borderOverlay.setVisibility(View.GONE);
            }
            return;
        }

        // Replace system dialog frame with transparent window so custom corners and surface
        // render cleanly while wrap_content keeps the dialog compact.
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        applyOverallToViews(surface, interfaceContent, borderOverlay, activity);
    }

    /** Applies dialog window position, dim amount, glass blur (API 31+), and touch-outside dismissal. */
    public static void applyWindowOptions(Activity activity) {
        activity.setFinishOnTouchOutside(AndroidSettings.CLOSE_ON_OUTSIDE_TAP_PREF(activity).get());
        var window = activity.getWindow();
        if (window == null) return;
        WindowManager.LayoutParams params = window.getAttributes();
        params.gravity = switch (AndroidSettings.DIALOG_POSITION_PREF(activity).get()) {
            case BOTTOM -> Gravity.BOTTOM;
            case TOP -> Gravity.TOP;
            case CENTER -> Gravity.CENTER;
        };
        int dim = AndroidSettings.DIALOG_DIM_PREF(activity).get();
        if (dim >= 0) {
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            params.dimAmount = Math.max(0f, Math.min(1f, dim / 100f));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && AndroidSettings.isGlassTheme(activity)) {
            int blurDp = clamp(0, 60, AndroidSettings.GLASS_BLUR_PREF(activity).get());
            int blurPx = blurDp == 0 ? 0 : dpInt(activity, blurDp);
            if (blurPx > 0) {
                params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                params.setBlurBehindRadius(blurPx);
                window.setBackgroundBlurRadius(blurPx);
            }
        }
        window.setAttributes(params);
    }

    /** Renders the overall container styling onto arbitrary preview/dialog views. */
    public static void applyOverallToViews(View surface, View interfaceContent, View borderOverlay, Context context) {
        if (surface == null || interfaceContent == null) return;

        boolean isGlass = AndroidSettings.isGlassTheme(context);
        AndroidSettings.OverallEdges edge = AndroidSettings.OVERALL_EDGES_PREF(context).get();
        boolean borderEnabled = AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(context).get();
        boolean effectiveBorder = borderEnabled || isGlass;
        boolean customBg = AndroidSettings.isThemeColorCustomized(context, "overall_bg_color");
        boolean customSurface = isGlass || edge != AndroidSettings.OverallEdges.DEFAULT || borderEnabled || customBg;

        float radius = !customSurface ? dp(context, 12f) : switch (edge) {
            case SHARP -> 0f;
            case ROUNDED -> dp(context, clamp(0, MAX_OVERALL_RADIUS_DP,
                    AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(context).get()));
            case DEFAULT -> dp(context, isGlass ? 20f : DEFAULT_OVERALL_RADIUS_DP);
        };

        GradientDrawable surfaceDrawable = new GradientDrawable();
        surfaceDrawable.setShape(GradientDrawable.RECTANGLE);
        surfaceDrawable.setColor(getOverallBgColor(context));
        surfaceDrawable.setCornerRadius(radius);
        surface.setBackground(surfaceDrawable);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            surface.setClipToOutline(radius > 0f);
        }

        int strokeWidthPx = effectiveBorder
                ? dpInt(context, borderEnabled
                        ? clamp(1, 10, AndroidSettings.OVERALL_BORDER_WIDTH_PREF(context).get())
                        : 1)
                : 0;

        int hPad = Math.max(dpInt(context, 5f), strokeWidthPx + dpInt(context, 3f));
        int vPad = effectiveBorder
                ? strokeWidthPx + dpInt(context, 3f)
                : dpInt(context, 4f);
        interfaceContent.setBackground(null);
        interfaceContent.setPadding(hPad, vPad, hPad, vPad);

        if (borderOverlay != null) {
            if (effectiveBorder) {
                GradientDrawable borderDrawable = new GradientDrawable();
                borderDrawable.setShape(GradientDrawable.RECTANGLE);
                borderDrawable.setColor(Color.TRANSPARENT);
                borderDrawable.setCornerRadius(radius);
                borderDrawable.setStroke(strokeWidthPx, getOverallBorderColor(context));

                borderOverlay.setBackground(borderDrawable);
                borderOverlay.setVisibility(View.VISIBLE);
            } else {
                borderOverlay.setBackground(null);
                borderOverlay.setVisibility(View.GONE);
            }
        }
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
        if (theme == AndroidSettings.Theme.GLASS) {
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
