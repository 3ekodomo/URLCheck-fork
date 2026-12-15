package com.ekodomo.urlchecker.utilities;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.util.Log;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.fragments.ResultCodeInjector;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.EnumerationPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.IntPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.StringPref;

public interface AndroidSettings {

    /* ------------------- day/light theme ------------------- */

    /** The theme setting */
    enum Theme implements Enums.IdEnum, Enums.StringEnum {
        DEFAULT(0, R.string.deviceDefault),
        DARK(1, R.string.spin_darkTheme),
        LIGHT(2, R.string.spin_lightTheme),
        AMOLED(3, R.string.spin_amoledTheme),
        BLACK(4, R.string.spin_blackTheme),
        GLASS(5, R.string.spin_glassTheme),
        GLASS_GLOW(6, R.string.spin_glassGlowTheme),
        ;

        private final int id;
        private final int string;

        Theme(int id, int string) {
            this.id = id;
            this.string = string;
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        public int getStringResource() {
            return string;
        }
    }

    /** Ambient Glow color palettes for Glassmorphism & Ambient Glow theme */
    enum GlowPalette implements Enums.IdEnum, Enums.StringEnum {
        AURORA(0, R.string.glow_aurora),
        IOS_COBALT(1, R.string.glow_iosCobalt),
        SUNSET_VIOLET(2, R.string.glow_sunsetViolet),
        EMERALD_MINT(3, R.string.glow_emeraldMint),
        ROSE_GOLD(4, R.string.glow_roseGold),
        ;

        private final int id;
        private final int string;

        GlowPalette(int id, int string) {
            this.id = id;
            this.string = string;
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        public int getStringResource() {
            return string;
        }
    }

    /** The theme pref */
    static EnumerationPref<Theme> THEME_PREF(Context cntx) {
        return new EnumerationPref<>("dayNight", Theme.DEFAULT, Theme.class, cntx);
    }

    /** Sets the theme (light/dark mode) to an activity */
    static void setTheme(Context activity, boolean dialog) {
        activity.setTheme(switch (THEME_PREF(activity).get()) {
            case DEFAULT -> {
                if (!dialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    // is dayNight different to manually choosing dark or light? no idea, but it exists so...
                    yield R.style.ActivityThemeDayNight;
                }

                // explicit light mode (uiMode=NIGHT_NO)
                // dark mode or device default
                if ((activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO)
                    yield dialog ? R.style.DialogThemeLight : R.style.ActivityThemeLight;
                else
                    yield dialog ? R.style.DialogThemeDark : R.style.ActivityThemeDark;
            }
            case DARK -> dialog ? R.style.DialogThemeDark : R.style.ActivityThemeDark;
            case LIGHT -> dialog ? R.style.DialogThemeLight : R.style.ActivityThemeLight;
            case AMOLED -> dialog ? R.style.DialogThemeAmoled : R.style.ActivityThemeAmoled;
            case BLACK -> dialog ? R.style.DialogThemeBlack : R.style.ActivityThemeBlack;
            case GLASS -> dialog ? R.style.DialogThemeGlass : R.style.ActivityThemeGlass;
            case GLASS_GLOW -> dialog ? R.style.DialogThemeGlassGlow : R.style.ActivityThemeGlassGlow;
        });
    }

    /* ------------------- ui edges ------------------- */

    enum Edges implements Enums.IdEnum, Enums.StringEnum {
        ROUNDED(0, R.string.spin_edges_rounded),
        SHARP(1, R.string.spin_edges_sharp),
        DEFAULT(2, R.string.spin_edges_default),
        ;

        private final int id;
        private final int string;

        Edges(int id, int string) {
            this.id = id;
            this.string = string;
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        public int getStringResource() {
            return string;
        }
    }

    static EnumerationPref<Edges> EDGES_PREF(Context cntx) {
        return new EnumerationPref<>("edges", Edges.DEFAULT, Edges.class, cntx);
    }

    static IntPref ROUNDED_AMOUNT_PREF(Context cntx) {
        return new IntPref("roundedAmount", 12, cntx);
    }

    static IntPref ELEMENT_BORDER_WIDTH_PREF(Context cntx) {
        return new IntPref("element_border_width", 1, cntx);
    }

    static IntPref ELEMENT_SPACING_PREF(Context cntx) {
        return new IntPref("element_spacing", 4, cntx);
    }

    static IntPref ELEMENT_PADDING_PREF(Context cntx) {
        return new IntPref("element_padding", 8, cntx);
    }

    enum DialogPosition implements Enums.IdEnum, Enums.StringEnum {
        CENTER(0, R.string.spin_pos_center),
        BOTTOM(1, R.string.spin_pos_bottom),
        TOP(2, R.string.spin_pos_top),
        ;

        private final int id;
        private final int string;

        DialogPosition(int id, int string) {
            this.id = id;
            this.string = string;
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        public int getStringResource() {
            return string;
        }
    }

    static EnumerationPref<DialogPosition> DIALOG_POSITION_PREF(Context cntx) {
        return new EnumerationPref<>("dialog_position", DialogPosition.CENTER, DialogPosition.class, cntx);
    }

    /** Background dim behind dialog (-1 = system default, 0..100 = percentage). */
    static IntPref DIALOG_DIM_PREF(Context cntx) {
        return new IntPref("dialog_dim", -1, cntx);
    }

    /** Background blur radius (in dp) for Glass themes on Android 12+ (0..60). */
    static IntPref GLASS_BLUR_PREF(Context cntx) {
        return new IntPref("glass_blur_radius", 32, cntx);
    }

    /** Enables iPhone Liquid Glass styling (28dp squircle corners, specular rims, grabber pill, capsule bar). */
    static BoolPref IPHONE_GLASS_PREF(Context cntx) {
        return new BoolPref("iphone_glass_mode", false, cntx);
    }

    /** Selects the luminous ambient glow color palette. */
    static EnumerationPref<GlowPalette> GLOW_PALETTE_PREF(Context cntx) {
        return new EnumerationPref<>("ambient_glow_palette", GlowPalette.AURORA, GlowPalette.class, cntx);
    }

    static BoolPref CLOSE_ON_OUTSIDE_TAP_PREF(Context cntx) {
        return new BoolPref("close_on_outside_tap", true, cntx);
    }

    /** Overall dialog/window edge style. Kept separate from element edges. */
    enum OverallEdges implements Enums.IdEnum, Enums.StringEnum {
        DEFAULT(0, R.string.spin_overall_edges_default),
        SHARP(1, R.string.spin_overall_edges_sharp),
        ROUNDED(2, R.string.spin_overall_edges_rounded),
        ;

        private final int id;
        private final int string;

        OverallEdges(int id, int string) {
            this.id = id;
            this.string = string;
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        public int getStringResource() {
            return string;
        }
    }

    static EnumerationPref<OverallEdges> OVERALL_EDGES_PREF(Context cntx) {
        return new EnumerationPref<>("overallEdges", OverallEdges.DEFAULT, OverallEdges.class, cntx);
    }

    static BoolPref SHOW_ELEMENT_BORDER_PREF(Context cntx) {
        return new BoolPref("showElementBorder", false, cntx);
    }

    static BoolPref SHOW_OVERALL_INTERFACE_BORDER_PREF(Context cntx) {
        return new BoolPref("showOverallInterfaceBorder", false, cntx);
    }

    static String getDefaultOverallBorderColor(Context cntx) {
        return getDefaultBorderColor(cntx);
    }

    /**
     * Returns the storage key for a colour override belonging to the currently
     * effective theme. DEFAULT is resolved to LIGHT/DARK first, so each actual
     * appearance keeps its own colour instead of sharing one value.
     */
    static String themeColorKey(Context cntx, String baseName) {
        return baseName + "_" + getResolvedTheme(cntx).name().toLowerCase();
    }

    static boolean isThemeColorCustomized(Context cntx, String baseName) {
        return com.ekodomo.urlchecker.utilities.generics.GenericPref.getPrefs(cntx)
                .contains(themeColorKey(cntx, baseName));
    }

    static StringPref OVERALL_BORDER_COLOR_PREF(Context cntx) {
        return new StringPref(
                themeColorKey(cntx, "overall_border_color"),
                getDefaultOverallBorderColor(cntx),
                cntx
        );
    }

    static StringPref OVERALL_BG_COLOR_PREF(Context cntx) {
        return new StringPref(
                themeColorKey(cntx, "overall_bg_color"),
                getDefaultOverallBgColor(cntx),
                cntx
        );
    }

    static IntPref OVERALL_BORDER_WIDTH_PREF(Context cntx) {
        return new IntPref("overall_border_width", 2, cntx);
    }

    /** Corner radius used only when the overall interface edge is ROUNDED. */
    static IntPref OVERALL_ROUNDED_AMOUNT_PREF(Context cntx) {
        return new IntPref("overall_rounded_amount", 20, cntx);
    }

    static Theme getResolvedTheme(Context cntx) {
        Theme theme = THEME_PREF(cntx).get();
        if (theme == Theme.DEFAULT) {
            boolean isDark = (cntx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return isDark ? Theme.DARK : Theme.LIGHT;
        }
        return theme;
    }

    static boolean isGlassTheme(Context cntx) {
        Theme t = getResolvedTheme(cntx);
        return t == Theme.GLASS || t == Theme.GLASS_GLOW;
    }

    static boolean isGlassGlowTheme(Context cntx) {
        return getResolvedTheme(cntx) == Theme.GLASS_GLOW;
    }

    static boolean isIphoneGlassMode(Context cntx) {
        return IPHONE_GLASS_PREF(cntx).get();
    }

    static boolean usesGlassSurface(Context cntx) {
        return isGlassTheme(cntx) || isIphoneGlassMode(cntx);
    }

    static int getGlowPrimaryColor(Context cntx) {
        return switch (GLOW_PALETTE_PREF(cntx).get()) {
            case IOS_COBALT -> android.graphics.Color.parseColor("#0A84FF");
            case SUNSET_VIOLET -> android.graphics.Color.parseColor("#BF5AF2");
            case EMERALD_MINT -> android.graphics.Color.parseColor("#30D158");
            case ROSE_GOLD -> android.graphics.Color.parseColor("#FF6482");
            case AURORA -> android.graphics.Color.parseColor("#00E5FF");
        };
    }

    static int getGlowSecondaryColor(Context cntx) {
        return switch (GLOW_PALETTE_PREF(cntx).get()) {
            case IOS_COBALT -> android.graphics.Color.parseColor("#5E5CE6");
            case SUNSET_VIOLET -> android.graphics.Color.parseColor("#FF375F");
            case EMERALD_MINT -> android.graphics.Color.parseColor("#00C7BE");
            case ROSE_GOLD -> android.graphics.Color.parseColor("#FFB340");
            case AURORA -> android.graphics.Color.parseColor("#7C4DFF");
        };
    }

    static String getDefaultOverallBgColor(Context cntx) {
        Theme theme = getResolvedTheme(cntx);
        if (theme == Theme.AMOLED || theme == Theme.BLACK) return "#000000";
        if (theme == Theme.GLASS_GLOW) return isIphoneGlassMode(cntx) ? "#A8101624" : "#B80B1020";
        if (theme == Theme.GLASS) return isIphoneGlassMode(cntx) ? "#A6161B26" : "#B80D1117";
        if (theme == Theme.DARK) return isIphoneGlassMode(cntx) ? "#CC1C1C1E" : "#2B2C30";
        return isIphoneGlassMode(cntx) ? "#CCF2F2F7" : "#FFFFFF";
    }

    static String getDefaultElementColor(Context cntx) {
        Theme theme = getResolvedTheme(cntx);
        if (theme == Theme.BLACK) return "#0A0A0A";
        if (theme == Theme.AMOLED) return "#0D0D0F";
        if (theme == Theme.GLASS_GLOW) return isIphoneGlassMode(cntx) ? "#4DFFFFFF" : "#591A2538";
        if (theme == Theme.GLASS) return isIphoneGlassMode(cntx) ? "#40FFFFFF" : "#731F2633";
        if (theme == Theme.DARK) return isIphoneGlassMode(cntx) ? "#592C2C2E" : "#1E1F24";
        return isIphoneGlassMode(cntx) ? "#B8FFFFFF" : "#F4F5F7";
    }

    static String getDefaultBorderColor(Context cntx) {
        Theme theme = getResolvedTheme(cntx);
        if (theme == Theme.BLACK) return "#262626";
        if (theme == Theme.AMOLED) return "#333333";
        if (theme == Theme.GLASS_GLOW) return "#73FFFFFF";
        if (theme == Theme.GLASS) return "#59FFFFFF";
        if (theme == Theme.DARK) return isIphoneGlassMode(cntx) ? "#4DFFFFFF" : "#555555";
        return isIphoneGlassMode(cntx) ? "#80FFFFFF" : "#CCCCCC";
    }

    /**
     * Element color is an override for the current effective theme. If there is
     * no override, get() returns the current theme's native default.
     */
    static StringPref ELEMENT_COLOR_PREF(Context cntx) {
        return new StringPref(
                themeColorKey(cntx, "element_color"),
                getDefaultElementColor(cntx),
                cntx
        );
    }

    /** Border color is also an override scoped to the current effective theme. */
    static StringPref BORDER_COLOR_PREF(Context cntx) {
        return new StringPref(
                themeColorKey(cntx, "border_color"),
                getDefaultBorderColor(cntx),
                cntx
        );
    }

    /** Resets all UI customization preferences to defaults (optionally across all themes). */
    static void resetUiCustomization(Context cntx, boolean allThemes) {
        EDGES_PREF(cntx).clear();
        ROUNDED_AMOUNT_PREF(cntx).clear();
        SHOW_ELEMENT_BORDER_PREF(cntx).clear();
        ELEMENT_BORDER_WIDTH_PREF(cntx).clear();
        ELEMENT_SPACING_PREF(cntx).clear();
        ELEMENT_PADDING_PREF(cntx).clear();
        OVERALL_EDGES_PREF(cntx).clear();
        OVERALL_ROUNDED_AMOUNT_PREF(cntx).clear();
        SHOW_OVERALL_INTERFACE_BORDER_PREF(cntx).clear();
        OVERALL_BORDER_WIDTH_PREF(cntx).clear();
        DIALOG_POSITION_PREF(cntx).clear();
        DIALOG_DIM_PREF(cntx).clear();
        GLASS_BLUR_PREF(cntx).clear();
        IPHONE_GLASS_PREF(cntx).clear();
        GLOW_PALETTE_PREF(cntx).clear();

        if (!allThemes) {
            ELEMENT_COLOR_PREF(cntx).clear();
            BORDER_COLOR_PREF(cntx).clear();
            OVERALL_BORDER_COLOR_PREF(cntx).clear();
            OVERALL_BG_COLOR_PREF(cntx).clear();
            return;
        }

        var editor = com.ekodomo.urlchecker.utilities.generics.GenericPref.getPrefs(cntx).edit();
        for (Theme t : Theme.values()) {
            if (t == Theme.DEFAULT) continue;
            String suffix = "_" + t.name().toLowerCase();
            editor.remove("element_color" + suffix);
            editor.remove("border_color" + suffix);
            editor.remove("overall_border_color" + suffix);
            editor.remove("overall_bg_color" + suffix);
        }
        editor.apply();
    }

    /* ------------------- reloading ------------------- */

    String RELOAD_EXTRA = "reloaded";
    int RELOAD_RESULT_CODE = Activity.RESULT_FIRST_USER;

    /** destroys and recreates the activity (to apply changes) and marks it */
    static void reload(Activity cntx) {
        Log.d("SETTINGS", "reloading");
        cntx.getIntent().putExtra(RELOAD_EXTRA, true); // keep data
        cntx.recreate();
    }

    /** Returns true if the activity was reloaded (with {@link AndroidSettings#reload}) and clears the flag */
    static boolean wasReloaded(Activity cntx) {
        var intent = cntx.getIntent();
        var reloaded = intent.getBooleanExtra(RELOAD_EXTRA, false);
        intent.removeExtra(RELOAD_EXTRA);
        return reloaded;
    }

    /** Registers an activity result to reload if the launched activity is marked as reloading using{@link AndroidSettings#markForReloading(Activity)} */
    static int registerForReloading(ResultCodeInjector resultCodeInjector, Activity cntx) {
        return resultCodeInjector.registerActivityResult((resultCode, data) -> {
            if (resultCode == RELOAD_RESULT_CODE) {
                AndroidSettings.reload(cntx);
            }
        });
    }

    /** Makes the activity that launched this one to reload, if registered with {@link AndroidSettings#registerForReloading(ResultCodeInjector, Activity)} */
    static void markForReloading(Activity cntx) {
        cntx.setResult(RELOAD_RESULT_CODE);
    }

}
