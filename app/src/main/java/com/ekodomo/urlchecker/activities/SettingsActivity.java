package com.ekodomo.urlchecker.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.util.Pair;
import android.util.TypedValue;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.fragments.BrowserButtonsFragment;
import com.ekodomo.urlchecker.fragments.ResultCodeInjector;
import com.ekodomo.urlchecker.utilities.AndroidSettings;
import com.ekodomo.urlchecker.utilities.ColorPickerDialog;
import com.ekodomo.urlchecker.utilities.DialogCustomization;
import com.ekodomo.urlchecker.utilities.generics.GenericPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.IntPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.StringPref;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.Animations;
import com.ekodomo.urlchecker.utilities.methods.LocaleUtils;
import com.ekodomo.urlchecker.utilities.methods.PackageUtils;
import com.ekodomo.urlchecker.utilities.wrappers.DefaultTextWatcher;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

/** An activity with general app-related settings */
public class SettingsActivity extends Activity {

    /** The width pref */
    public static IntPref WIDTH_PREF(Context cntx) {
        return new IntPref("width", WindowManager.LayoutParams.WRAP_CONTENT, cntx);
    }

    /** The sync process-text pref */
    public static BoolPref SYNC_PROCESSTEXT_PREF(Context cntx) {
        return new BoolPref("syncProcessText", true, cntx);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidSettings.setTheme(this, false);
        LocaleUtils.setLocale(this);
        setContentView(R.layout.activity_settings);
        DialogCustomization.applyActivityBackground(this);
        setTitle(R.string.a_settings);
        AndroidUtils.configureUp(this);

        configureCollapsibleSections();
        configureBrowserButtons();
        configureTheme();
        configureLocale();
        configureEdgesAndColors();
        configureBehavior();
        refreshLivePreview();

        // if this was reloaded, some settings may have change, so reload previous one too
        if (AndroidSettings.wasReloaded(this)) AndroidSettings.markForReloading(this);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /* ------------------- collapsible sections ------------------- */

    private void configureCollapsibleSections() {
        setupCollapsible(R.id.hdr_live_preview, R.id.preview_wrapper, true);
        setupCollapsible(R.id.hdr_setup_links, R.id.sec_setup_links, false);
        setupCollapsible(R.id.hdr_theme_window, R.id.sec_theme_window, true);
        setupCollapsible(R.id.hdr_element_appearance, R.id.sec_element_appearance, true);
        setupCollapsible(R.id.hdr_overall_interface, R.id.sec_overall_interface, true);
        setupCollapsible(R.id.hdr_behavior, R.id.sec_behavior, true);
        setupCollapsible(R.id.hdr_tools_backup, R.id.sec_tools_backup, true);
    }

    private void setupCollapsible(int headerId, int sectionId, boolean expandedByDefault) {
        TextView header = findViewById(headerId);
        View section = findViewById(sectionId);
        if (header == null || section == null) return;
        section.setVisibility(expandedByDefault ? View.VISIBLE : View.GONE);
        header.setCompoundDrawablesRelativeWithIntrinsicBounds(
                expandedByDefault ? R.drawable.arrow_down : R.drawable.arrow_right, 0, 0, 0);
        header.setOnClickListener(v -> {
            boolean show = section.getVisibility() != View.VISIBLE;
            section.setVisibility(show ? View.VISIBLE : View.GONE);
            header.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    show ? R.drawable.arrow_down : R.drawable.arrow_right, 0, 0, 0);
        });
    }

    /* ------------------- live mini-preview ------------------- */

    private void refreshLivePreview() {
        View surface = findViewById(R.id.preview_surface);
        View content = findViewById(R.id.preview_content);
        View elUrl = findViewById(R.id.preview_el_url);
        View elStatus = findViewById(R.id.preview_el_status);
        View sep = findViewById(R.id.preview_sep_1);
        View badge = findViewById(R.id.preview_badge);
        if (surface == null || content == null) return;

        View wrapper = findViewById(R.id.preview_wrapper);
        if (wrapper != null) {
            boolean usesGlass = AndroidSettings.usesGlassSurface(this)
                    || Color.alpha(DialogCustomization.getOverallBgColor(this)) < 255;
            if (usesGlass) {
                int pad = Math.round(TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, 12, getResources().getDisplayMetrics()));
                if (AndroidSettings.isGlassGlowTheme(this) || AndroidSettings.isIphoneGlassMode(this)) {
                    boolean animate = Animations.ANIMATIONS(this).get();
                    if (wrapper.getBackground() instanceof com.ekodomo.urlchecker.utilities.AmbientGlowDrawable prev) {
                        prev.stop();
                    }
                    float cornerPx = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP, 20f, getResources().getDisplayMetrics());
                    com.ekodomo.urlchecker.utilities.AmbientGlowDrawable mesh =
                            new com.ekodomo.urlchecker.utilities.AmbientGlowDrawable(
                                    AndroidSettings.GLOW_PALETTE_PREF(this).get(), true, animate, cornerPx);
                    wrapper.setBackground(mesh);
                    if (animate) mesh.start();
                } else {
                    if (wrapper.getBackground() instanceof com.ekodomo.urlchecker.utilities.AmbientGlowDrawable prev) {
                        prev.stop();
                    }
                    wrapper.setBackgroundResource(R.drawable.preview_glass_backdrop);
                }
                wrapper.setPadding(pad, pad, pad, pad);
            } else {
                if (wrapper.getBackground() instanceof com.ekodomo.urlchecker.utilities.AmbientGlowDrawable prev) {
                    prev.stop();
                }
                int bottomPad = getResources().getDimensionPixelSize(R.dimen.smallPadding);
                wrapper.setBackground(null);
                wrapper.setPadding(0, 0, 0, bottomPad);
            }
        }

        DialogCustomization.updateGrabberPill(
                findViewById(R.id.preview_grabber_container),
                findViewById(R.id.preview_grabber_pill),
                AndroidSettings.isIphoneGlassMode(this),
                this
        );
        DialogCustomization.applyOverallToViews(surface, content, null, this);
        boolean customEl = DialogCustomization.hasCustomElementStyle(this);
        if (sep != null) sep.setVisibility(customEl ? View.GONE : View.VISIBLE);

        // Reset padding/margins before applying element style so shrinking sliders update cleanly
        int defaultPad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 4, getResources().getDisplayMetrics()));
        for (View el : new View[]{elUrl, elStatus}) {
            if (el == null) continue;
            el.setPadding(defaultPad, defaultPad, defaultPad, defaultPad);
            if (el.getLayoutParams() instanceof android.widget.LinearLayout.LayoutParams lp) {
                lp.topMargin = 0;
                lp.bottomMargin = 0;
                el.setLayoutParams(lp);
            }
            DialogCustomization.applyElement(el, this);
        }
        if (badge != null) {
            AndroidUtils.setRoundedColor(R.color.good, badge);
        }
    }

    /* ------------------- configure browser ------------------- */

    private final ResultCodeInjector resultCodeInjector = new ResultCodeInjector();
    private final BrowserButtonsFragment browserButtons = new BrowserButtonsFragment(this, resultCodeInjector);

    private void configureBrowserButtons() {
        browserButtons.onInitialize(findViewById(browserButtons.getLayoutId()));
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (!resultCodeInjector.onActivityResult(requestCode, resultCode, data))
            super.onActivityResult(requestCode, resultCode, data);
    }

    /* ------------------- theme & window ------------------- */

    private void configureTheme() {
        AndroidSettings.THEME_PREF(this).attachToSpinner(
                this.findViewById(R.id.theme),
                value -> AndroidSettings.reload(SettingsActivity.this)
        );

        Switch iphoneGlassSwitch = findViewById(R.id.iphone_glass_mode);
        if (iphoneGlassSwitch != null) {
            iphoneGlassSwitch.setChecked(AndroidSettings.IPHONE_GLASS_PREF(this).get());
            iphoneGlassSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                AndroidSettings.IPHONE_GLASS_PREF(this).set(isChecked);
                AndroidSettings.markForReloading(this);
                updateGlassControlsVisibility();
                updateElementStylingVisibility();
                updateElementBorderVisibility();
                updateOverallBorderVisibility();
                refreshColorFields();
                refreshLivePreview();
            });
        }

        AndroidSettings.GLOW_PALETTE_PREF(this).attachToSpinner(
                findViewById(R.id.ambient_glow_palette),
                value -> {
                    AndroidSettings.markForReloading(this);
                    DialogCustomization.applyActivityBackground(this);
                    refreshLivePreview();
                }
        );

        AndroidSettings.DIALOG_POSITION_PREF(this).attachToSpinner(
                findViewById(R.id.dialog_position),
                null
        );

        // 0      <-> WRAP_CONTENT
        // [1,99] <-> [1,99]
        // 100    <-> MATCH_PARENT
        WIDTH_PREF(this).attachToSeekBar(findViewById(R.id.width_value), findViewById(R.id.width_label),
                prefValue ->
                        prefValue == WindowManager.LayoutParams.WRAP_CONTENT ? Pair.create(0, getString(R.string.spin_dynamicWidth))
                                : prefValue == WindowManager.LayoutParams.MATCH_PARENT ? Pair.create(100, getString(R.string.spin_fullWidth))
                                : Pair.create(prefValue, prefValue + "%"),
                seekBarValue ->
                        seekBarValue == 0 ? WindowManager.LayoutParams.WRAP_CONTENT
                                : seekBarValue == 100 ? WindowManager.LayoutParams.MATCH_PARENT
                                : seekBarValue
        );

        // 0      <-> -1 (system default)
        // 1..101 <-> 0..100 (%)
        AndroidSettings.DIALOG_DIM_PREF(this).attachToSeekBar(
                findViewById(R.id.dialog_dim_value),
                findViewById(R.id.dialog_dim_label),
                prefValue -> prefValue < 0
                        ? Pair.create(0, getString(R.string.txt_dimDefault))
                        : Pair.create(Math.min(100, prefValue) + 1, Math.min(100, prefValue) + "%"),
                seekBarValue -> seekBarValue == 0 ? -1 : seekBarValue - 1
        );

        AndroidSettings.GLASS_BLUR_PREF(this).attachToSeekBar(
                findViewById(R.id.glass_blur_value),
                findViewById(R.id.glass_blur_label),
                prefValue -> Pair.create(Math.max(0, Math.min(60, prefValue)),
                        prefValue <= 0 ? getString(R.string.txt_off) : prefValue + "dp"),
                seekBarValue -> seekBarValue
        );
        updateGlassControlsVisibility();
    }

    private void updateGlassControlsVisibility() {
        View glowContainer = findViewById(R.id.glow_palette_container);
        if (glowContainer != null) {
            boolean showGlow = AndroidSettings.isGlassGlowTheme(this) || AndroidSettings.isIphoneGlassMode(this);
            glowContainer.setVisibility(showGlow ? View.VISIBLE : View.GONE);
        }
        View glassBlurContainer = findViewById(R.id.glass_blur_container);
        View glassBlurSeek = findViewById(R.id.glass_blur_value);
        boolean showBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && AndroidSettings.usesGlassSurface(this);
        if (glassBlurContainer != null) glassBlurContainer.setVisibility(showBlur ? View.VISIBLE : View.GONE);
        if (glassBlurSeek != null) glassBlurSeek.setVisibility(showBlur ? View.VISIBLE : View.GONE);
    }

    /* ------------------- edges and colors ------------------- */

    private void configureEdgesAndColors() {
        AndroidSettings.EDGES_PREF(this).attachToSpinner(
                findViewById(R.id.edges),
                v -> {
                    updateRoundedAmountVisibility();
                    updateElementStylingVisibility();
                    refreshLivePreview();
                }
        );

        AndroidSettings.ROUNDED_AMOUNT_PREF(this).attachToSeekBar(
                findViewById(R.id.rounded_amount_value),
                findViewById(R.id.rounded_amount_label),
                prefValue -> Pair.create(Math.max(0, Math.min(50, prefValue)), prefValue + "dp"),
                seekBarValue -> seekBarValue,
                this::refreshLivePreview
        );

        AndroidSettings.ELEMENT_PADDING_PREF(this).attachToSeekBar(
                findViewById(R.id.element_padding_value),
                findViewById(R.id.element_padding_label),
                prefValue -> {
                    int clamped = Math.max(2, Math.min(20, prefValue));
                    return Pair.create(clamped - 2, clamped + "dp");
                },
                seekBarValue -> seekBarValue + 2,
                this::refreshLivePreview
        );

        AndroidSettings.ELEMENT_SPACING_PREF(this).attachToSeekBar(
                findViewById(R.id.element_spacing_value),
                findViewById(R.id.element_spacing_label),
                prefValue -> Pair.create(Math.max(0, Math.min(12, prefValue)), prefValue + "dp"),
                seekBarValue -> seekBarValue,
                this::refreshLivePreview
        );

        Switch elementBorderSwitch = findViewById(R.id.show_element_borders);
        elementBorderSwitch.setChecked(AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).get());
        elementBorderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(isChecked);
            updateElementBorderVisibility();
            updateElementStylingVisibility();
            refreshLivePreview();
        });

        AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).attachToSeekBar(
                findViewById(R.id.element_border_width_value),
                findViewById(R.id.element_border_width_label),
                prefValue -> {
                    int clamped = Math.max(1, Math.min(6, prefValue));
                    return Pair.create(clamped - 1, clamped + "dp");
                },
                seekBarValue -> seekBarValue + 1,
                this::refreshLivePreview
        );

        AndroidSettings.OVERALL_EDGES_PREF(this).attachToSpinner(
                findViewById(R.id.overall_edges),
                v -> {
                    updateOverallRoundedVisibility();
                    refreshLivePreview();
                }
        );

        AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).attachToSeekBar(
                findViewById(R.id.overall_rounded_amount_value),
                findViewById(R.id.overall_rounded_amount_label),
                prefValue -> Pair.create(Math.max(0, Math.min(64, prefValue)), prefValue + "dp"),
                seekBarValue -> seekBarValue,
                this::refreshLivePreview
        );

        Switch overallBorderSwitch = findViewById(R.id.show_overall_interface_border);
        overallBorderSwitch.setChecked(AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).get());
        overallBorderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(isChecked);
            updateOverallBorderVisibility();
            refreshLivePreview();
        });

        AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).attachToSeekBar(
                findViewById(R.id.overall_border_width_value),
                findViewById(R.id.overall_border_width_label),
                prefValue -> {
                    int clamped = Math.max(1, Math.min(10, prefValue));
                    return Pair.create(clamped - 1, clamped + "dp");
                },
                seekBarValue -> seekBarValue + 1,
                this::refreshLivePreview
        );

        setupColorField(
                findViewById(R.id.element_color),
                findViewById(R.id.element_color_swatch),
                "element_color",
                getString(R.string.txt_element_color),
                () -> AndroidSettings.getDefaultElementColor(this),
                () -> {
                    updateElementStylingVisibility();
                    refreshLivePreview();
                }
        );
        setupColorField(
                findViewById(R.id.border_color),
                findViewById(R.id.border_color_swatch),
                "border_color",
                getString(R.string.txt_border_color),
                () -> AndroidSettings.getDefaultBorderColor(this),
                this::refreshLivePreview
        );
        setupColorField(
                findViewById(R.id.overall_bg_color),
                findViewById(R.id.overall_bg_color_swatch),
                "overall_bg_color",
                getString(R.string.txt_overall_bg_color),
                () -> AndroidSettings.getDefaultOverallBgColor(this),
                this::refreshLivePreview
        );
        setupColorField(
                findViewById(R.id.overall_border_color),
                findViewById(R.id.overall_border_color_swatch),
                "overall_border_color",
                getString(R.string.txt_overall_border_color),
                () -> AndroidSettings.getDefaultOverallBorderColor(this),
                this::refreshLivePreview
        );

        updateRoundedAmountVisibility();
        updateElementBorderVisibility();
        updateElementStylingVisibility();
        updateOverallRoundedVisibility();
        updateOverallBorderVisibility();
    }

    private void configureBehavior() {
        AndroidSettings.CLOSE_ON_OUTSIDE_TAP_PREF(this).attachToSwitch(findViewById(R.id.close_on_outside_tap));
        com.ekodomo.urlchecker.utilities.RecentLinksStore.ENABLED_PREF(this).attachToSwitch(findViewById(R.id.recent_links_enabled));
        Animations.ANIMATIONS(this).attachToSwitch(findViewById(R.id.animations));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            SYNC_PROCESSTEXT_PREF(this).attachToSwitch(findViewById(R.id.processText));
        } else {
            findViewById(R.id.processText).setVisibility(View.GONE);
        }
    }

    private boolean suppressColorWatcher = false;

    private StringPref colorPrefFor(String baseName, String defaultHex) {
        return new StringPref(AndroidSettings.themeColorKey(this, baseName), defaultHex, this);
    }

    private void refreshColorFields() {
        refreshSingleColorField(findViewById(R.id.element_color), findViewById(R.id.element_color_swatch),
                "element_color", AndroidSettings.getDefaultElementColor(this));
        refreshSingleColorField(findViewById(R.id.border_color), findViewById(R.id.border_color_swatch),
                "border_color", AndroidSettings.getDefaultBorderColor(this));
        refreshSingleColorField(findViewById(R.id.overall_bg_color), findViewById(R.id.overall_bg_color_swatch),
                "overall_bg_color", AndroidSettings.getDefaultOverallBgColor(this));
        refreshSingleColorField(findViewById(R.id.overall_border_color), findViewById(R.id.overall_border_color_swatch),
                "overall_border_color", AndroidSettings.getDefaultOverallBorderColor(this));
    }

    private void refreshSingleColorField(EditText editText, View swatch, String baseName, String defaultHex) {
        if (editText == null || swatch == null) return;
        int swatchRadius = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 6, getResources().getDisplayMetrics()));
        String val = colorPrefFor(baseName, defaultHex).get();
        suppressColorWatcher = true;
        editText.setError(null);
        editText.setText(val);
        suppressColorWatcher = false;
        ColorPickerDialog.applySwatchBackground(swatch,
                DialogCustomization.parseColor(val, defaultHex), swatchRadius);
    }

    private void setupColorField(EditText editText, View swatch, String baseName,
                                 String title, com.ekodomo.urlchecker.utilities.methods.JavaUtils.Supplier<String> defaultHexSupplier,
                                 Runnable onAfterChange) {
        int swatchRadius = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 6, getResources().getDisplayMetrics()));
        String initialDefault = defaultHexSupplier.get();
        String initial = colorPrefFor(baseName, initialDefault).get();
        suppressColorWatcher = true;
        editText.setText(initial);
        suppressColorWatcher = false;
        ColorPickerDialog.applySwatchBackground(swatch,
                DialogCustomization.parseColor(initial, initialDefault), swatchRadius);

        editText.addTextChangedListener(new DefaultTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressColorWatcher) return;
                String defaultHex = defaultHexSupplier.get();
                StringPref pref = colorPrefFor(baseName, defaultHex);
                String raw = s.toString().trim();
                if (raw.isEmpty()) {
                    editText.setError(null);
                    pref.clear();
                    ColorPickerDialog.applySwatchBackground(swatch, Color.parseColor(defaultHex), swatchRadius);
                    if (onAfterChange != null) onAfterChange.run();
                    return;
                }
                String normalized = DialogCustomization.normalizeHexColor(raw);
                if (normalized != null) {
                    editText.setError(null);
                    if (normalized.equalsIgnoreCase(defaultHex) && !AndroidSettings.isThemeColorCustomized(SettingsActivity.this, baseName)) {
                        pref.clear();
                    } else {
                        pref.set(normalized);
                    }
                    ColorPickerDialog.applySwatchBackground(swatch, Color.parseColor(normalized), swatchRadius);
                    if (onAfterChange != null) onAfterChange.run();
                } else {
                    editText.setError(getString(R.string.err_invalidHex));
                }
            }
        });

        swatch.setOnClickListener(v -> {
            String defaultHex = defaultHexSupplier.get();
            StringPref pref = colorPrefFor(baseName, defaultHex);
            ColorPickerDialog.show(
                    this,
                    title,
                    pref.get(),
                    defaultHex,
                    chosenHex -> {
                        editText.setError(null);
                        editText.setText(chosenHex);
                        editText.setSelection(chosenHex.length());
                    }
            );
        });
    }

    private void updateElementBorderVisibility() {
        boolean enabled = AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).get()
                || AndroidSettings.usesGlassSurface(this);
        int vis = enabled ? View.VISIBLE : View.GONE;
        findViewById(R.id.border_color_container).setVisibility(vis);
        findViewById(R.id.element_border_width_container).setVisibility(vis);
        findViewById(R.id.element_border_width_value).setVisibility(vis);
    }

    private void updateElementStylingVisibility() {
        boolean visible = DialogCustomization.hasCustomElementStyle(this);
        int vis = visible ? View.VISIBLE : View.GONE;
        findViewById(R.id.element_padding_container).setVisibility(vis);
        findViewById(R.id.element_padding_value).setVisibility(vis);
        findViewById(R.id.element_spacing_container).setVisibility(vis);
        findViewById(R.id.element_spacing_value).setVisibility(vis);
    }

    private void updateRoundedAmountVisibility() {
        boolean isRounded = AndroidSettings.EDGES_PREF(this).get() == AndroidSettings.Edges.ROUNDED;
        int vis = isRounded ? View.VISIBLE : View.GONE;
        findViewById(R.id.rounded_amount_container).setVisibility(vis);
        findViewById(R.id.rounded_amount_value).setVisibility(vis);
    }

    private void updateOverallRoundedVisibility() {
        boolean rounded = AndroidSettings.OVERALL_EDGES_PREF(this).get() == AndroidSettings.OverallEdges.ROUNDED;
        int vis = rounded ? View.VISIBLE : View.GONE;
        findViewById(R.id.overall_rounded_amount_container).setVisibility(vis);
        findViewById(R.id.overall_rounded_amount_value).setVisibility(vis);
    }

    private void updateOverallBorderVisibility() {
        boolean enabled = AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).get()
                || AndroidSettings.usesGlassSurface(this);
        int vis = enabled ? View.VISIBLE : View.GONE;
        findViewById(R.id.overall_border_color_container).setVisibility(vis);
        findViewById(R.id.overall_border_width_container).setVisibility(vis);
        findViewById(R.id.overall_border_width_value).setVisibility(vis);
    }

    /* ------------------- locale ------------------- */

    private void configureLocale() {
        var pref = LocaleUtils.LOCALE_PREF(this);
        var spinner = this.<Spinner>findViewById(R.id.locale);

        var locales = LocaleUtils.getLocales(this);
        var adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                locales
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        for (int i = 0; i < locales.size(); i++) {
            if (Objects.equals(locales.get(i).tag, pref.get())) spinner.setSelection(i);
        }

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int i, long l) {
                if (!Objects.equals(pref.get(), locales.get(i).tag)) {
                    pref.set(locales.get(i).tag);
                    AndroidSettings.reload(SettingsActivity.this);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {
            }
        });
    }

    /* ------------------- customisation actions ------------------- */

    public void openPreviewDialog(View view) {
        PackageUtils.startActivity(
                new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.sample_url)))
                        .setPackage(getPackageName()),
                R.string.toast_noApp,
                this
        );
    }

    public void openUiPresets(View view) {
        String[] names = {
                getString(R.string.preset_native),
                getString(R.string.preset_modern),
                getString(R.string.preset_sharp),
                getString(R.string.preset_glass),
                getString(R.string.preset_contrast),
                getString(R.string.preset_pitchBlack),
                getString(R.string.preset_transparentGlass),
                getString(R.string.preset_glassGlow),
                getString(R.string.preset_iphoneGlass)
        };

        new AlertDialog.Builder(this)
                .setTitle(R.string.btn_uiPresets)
                .setItems(names, (dialog, which) -> {
                    applyUiPreset(which);
                    Toast.makeText(this, R.string.toast_customisationApplied, Toast.LENGTH_SHORT).show();
                    AndroidSettings.reload(this);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void applyUiPreset(int presetIndex) {
        AndroidSettings.Theme theme = AndroidSettings.getResolvedTheme(this);
        switch (presetIndex) {
            case 0 -> AndroidSettings.resetUiCustomization(this, false);
            case 1 -> { // Modern Rounded Cards
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(14);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(6);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(false);
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(22);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
            }
            case 2 -> { // Crisp Minimal (Sharp)
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.SHARP);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(4);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.SHARP);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(2);
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
            }
            case 3 -> { // Soft Translucent
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(16);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(10);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(6);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(24);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                if (theme == AndroidSettings.Theme.LIGHT) {
                    AndroidSettings.OVERALL_BG_COLOR_PREF(this).set("#EBF5F7FA");
                    AndroidSettings.ELEMENT_COLOR_PREF(this).set("#CCFFFFFF");
                    AndroidSettings.BORDER_COLOR_PREF(this).set("#40004D57");
                    AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).set("#66004D57");
                } else {
                    AndroidSettings.OVERALL_BG_COLOR_PREF(this).set("#E614161A");
                    AndroidSettings.ELEMENT_COLOR_PREF(this).set("#B322252C");
                    AndroidSettings.BORDER_COLOR_PREF(this).set("#4D80CBC4");
                    AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).set("#8080CBC4");
                }
            }
            case 4 -> { // High Contrast
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(8);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(10);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(6);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(2);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(14);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(3);
                String accent = theme == AndroidSettings.Theme.LIGHT ? "#004D57" : "#26A69A";
                AndroidSettings.BORDER_COLOR_PREF(this).set(accent);
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).set(accent);
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
            }
            case 5 -> { // Pitch Black
                AndroidSettings.THEME_PREF(this).set(AndroidSettings.Theme.BLACK);
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(12);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(6);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(18);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
            }
            case 6 -> { // Transparent Glass
                AndroidSettings.THEME_PREF(this).set(AndroidSettings.Theme.GLASS);
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(12);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(4);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(20);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.GLASS_BLUR_PREF(this).set(24);
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
            }
            case 7 -> { // Glassmorphism & Ambient Glow
                AndroidSettings.THEME_PREF(this).set(AndroidSettings.Theme.GLASS_GLOW);
                AndroidSettings.IPHONE_GLASS_PREF(this).set(false);
                AndroidSettings.GLOW_PALETTE_PREF(this).set(AndroidSettings.GlowPalette.AURORA);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(12);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(4);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(20);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.DIALOG_POSITION_PREF(this).set(AndroidSettings.DialogPosition.CENTER);
                AndroidSettings.GLASS_BLUR_PREF(this).set(24);
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
            }
            case 8 -> { // iPhone Glassmorphism (iOS Liquid Glass)
                AndroidSettings.THEME_PREF(this).set(AndroidSettings.Theme.GLASS_GLOW);
                AndroidSettings.IPHONE_GLASS_PREF(this).set(true);
                AndroidSettings.GLOW_PALETTE_PREF(this).set(AndroidSettings.GlowPalette.IOS_COBALT);
                AndroidSettings.EDGES_PREF(this).set(AndroidSettings.Edges.ROUNDED);
                AndroidSettings.ROUNDED_AMOUNT_PREF(this).set(12);
                AndroidSettings.ELEMENT_PADDING_PREF(this).set(8);
                AndroidSettings.ELEMENT_SPACING_PREF(this).set(4);
                AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).set(true);
                AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.OVERALL_EDGES_PREF(this).set(AndroidSettings.OverallEdges.ROUNDED);
                AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).set(20);
                AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).set(true);
                AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).set(1);
                AndroidSettings.DIALOG_POSITION_PREF(this).set(AndroidSettings.DialogPosition.CENTER);
                AndroidSettings.GLASS_BLUR_PREF(this).set(24);
                AndroidSettings.OVERALL_BG_COLOR_PREF(this).clear();
                AndroidSettings.ELEMENT_COLOR_PREF(this).clear();
                AndroidSettings.BORDER_COLOR_PREF(this).clear();
                AndroidSettings.OVERALL_BORDER_COLOR_PREF(this).clear();
            }
        }
    }

    public void resetUiCustomization(View view) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_resetUiTitle)
                .setMessage(R.string.dialog_resetUiMsg)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    AndroidSettings.resetUiCustomization(this, true);
                    Toast.makeText(this, R.string.toast_customisationReset, Toast.LENGTH_SHORT).show();
                    AndroidSettings.reload(this);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public void openImportExportCustomization(View view) {
        try {
            SharedPreferences prefs = GenericPref.getPrefs(this);
            JSONObject customisation = new JSONObject();
            customisation.put("version", 3);

            AndroidSettings.Theme currentTheme = AndroidSettings.THEME_PREF(this).get();
            String themeStr = currentTheme == AndroidSettings.Theme.DEFAULT ? "system" : currentTheme.name().toLowerCase();
            customisation.put("theme", themeStr);

            JSONObject uiPrefs = new JSONObject();
            uiPrefs.put("edges", AndroidSettings.EDGES_PREF(this).get().name().toLowerCase());
            uiPrefs.put("rounded_amount", AndroidSettings.ROUNDED_AMOUNT_PREF(this).get());
            uiPrefs.put("element_padding", AndroidSettings.ELEMENT_PADDING_PREF(this).get());
            uiPrefs.put("element_spacing", AndroidSettings.ELEMENT_SPACING_PREF(this).get());
            uiPrefs.put("borders", AndroidSettings.SHOW_ELEMENT_BORDER_PREF(this).get());
            uiPrefs.put("element_border_width", AndroidSettings.ELEMENT_BORDER_WIDTH_PREF(this).get());
            uiPrefs.put("overall_edges", AndroidSettings.OVERALL_EDGES_PREF(this).get().name().toLowerCase());
            uiPrefs.put("overall_border", AndroidSettings.SHOW_OVERALL_INTERFACE_BORDER_PREF(this).get());
            uiPrefs.put("overall_border_width", AndroidSettings.OVERALL_BORDER_WIDTH_PREF(this).get());
            uiPrefs.put("overall_rounded_amount", AndroidSettings.OVERALL_ROUNDED_AMOUNT_PREF(this).get());
            uiPrefs.put("dialog_position", AndroidSettings.DIALOG_POSITION_PREF(this).get().name().toLowerCase());
            uiPrefs.put("dialog_dim", AndroidSettings.DIALOG_DIM_PREF(this).get());
            uiPrefs.put("glass_blur_radius", AndroidSettings.GLASS_BLUR_PREF(this).get());
            uiPrefs.put("iphone_glass", AndroidSettings.IPHONE_GLASS_PREF(this).get());
            uiPrefs.put("ambient_glow_palette", AndroidSettings.GLOW_PALETTE_PREF(this).get().name().toLowerCase());
            uiPrefs.put("close_on_outside_tap", AndroidSettings.CLOSE_ON_OUTSIDE_TAP_PREF(this).get());
            customisation.put("ui_preferences", uiPrefs);

            JSONObject colors = new JSONObject();
            for (AndroidSettings.Theme t : AndroidSettings.Theme.values()) {
                if (t == AndroidSettings.Theme.DEFAULT) continue;
                String themeName = t.name().toLowerCase();
                JSONObject themeColors = new JSONObject();
                putIfSaved(prefs, "element_color_" + themeName, "element", themeColors);
                putIfSaved(prefs, "border_color_" + themeName, "border", themeColors);
                putIfSaved(prefs, "overall_border_color_" + themeName, "overall_border", themeColors);
                putIfSaved(prefs, "overall_bg_color_" + themeName, "dialog_bg", themeColors);

                if (themeColors.length() > 0) {
                    colors.put(themeName, themeColors);
                }
            }
            customisation.put("colors", colors);

            int pad = Math.round(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 12, getResources().getDisplayMetrics()));
            FrameLayout container = new FrameLayout(this);
            container.setPadding(pad, pad / 2, pad, pad / 2);

            EditText input = new EditText(this);
            input.setSingleLine(false);
            input.setTypeface(Typeface.MONOSPACE);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            input.setText(customisation.toString(2));
            container.addView(input);

            new AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_exportImportTitle)
                    .setView(container)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> applyImportedJson(prefs, input.getText().toString()))
                    .setNeutralButton(R.string.mOpen_copyUrl, (dialog, which) ->
                            AndroidUtils.copyToClipboard(this, R.string.toast_copied, input.getText().toString()))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        } catch (JSONException e) {
            AndroidUtils.assertError("Failed to build customisation JSON", e);
        }
    }

    private static void putIfSaved(SharedPreferences prefs, String prefKey, String jsonKey, JSONObject target) throws JSONException {
        String val = prefs.getString(prefKey, null);
        if (val != null) target.put(jsonKey, val);
    }

    private void applyImportedJson(SharedPreferences prefs, String rawJson) {
        try {
            JSONObject newCustomisation = new JSONObject(rawJson);
            SharedPreferences.Editor editor = prefs.edit();

            if (newCustomisation.has("theme")) {
                String tStr = newCustomisation.getString("theme");
                if ("system".equalsIgnoreCase(tStr)) {
                    editor.putInt("dayNight", AndroidSettings.Theme.DEFAULT.getId());
                } else {
                    try {
                        AndroidSettings.Theme theme = AndroidSettings.Theme.valueOf(tStr.toUpperCase());
                        editor.putInt("dayNight", theme.getId());
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, "Invalid theme: " + tStr, Toast.LENGTH_SHORT).show();
                    }
                }
            }

            if (newCustomisation.has("ui_preferences")) {
                JSONObject uiPrefsObj = newCustomisation.getJSONObject("ui_preferences");
                if (uiPrefsObj.has("edges")) {
                    String edgesStr = uiPrefsObj.getString("edges").toUpperCase();
                    try {
                        editor.putInt("edges", AndroidSettings.Edges.valueOf(edgesStr).getId());
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, "Invalid edge style: " + edgesStr, Toast.LENGTH_SHORT).show();
                    }
                }
                if (uiPrefsObj.has("rounded_amount")) {
                    int r = uiPrefsObj.getInt("rounded_amount");
                    if (r >= 0 && r <= 50) editor.putInt("roundedAmount", r);
                }
                if (uiPrefsObj.has("element_padding")) {
                    int p = uiPrefsObj.getInt("element_padding");
                    if (p >= 2 && p <= 20) editor.putInt("element_padding", p);
                }
                if (uiPrefsObj.has("element_spacing")) {
                    int s = uiPrefsObj.getInt("element_spacing");
                    if (s >= 0 && s <= 12) editor.putInt("element_spacing", s);
                }
                if (uiPrefsObj.has("borders")) {
                    editor.putBoolean("showElementBorder", uiPrefsObj.getBoolean("borders"));
                }
                if (uiPrefsObj.has("element_border_width")) {
                    int w = uiPrefsObj.getInt("element_border_width");
                    if (w >= 1 && w <= 6) editor.putInt("element_border_width", w);
                }
                if (uiPrefsObj.has("overall_edges")) {
                    String overallEdgesStr = uiPrefsObj.getString("overall_edges").toUpperCase();
                    try {
                        editor.putInt("overallEdges", AndroidSettings.OverallEdges.valueOf(overallEdgesStr).getId());
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, "Invalid overall edge style: " + overallEdgesStr, Toast.LENGTH_SHORT).show();
                    }
                }
                if (uiPrefsObj.has("overall_border")) {
                    editor.putBoolean("showOverallInterfaceBorder", uiPrefsObj.getBoolean("overall_border"));
                }
                if (uiPrefsObj.has("overall_border_width")) {
                    int width = uiPrefsObj.getInt("overall_border_width");
                    if (width >= 1 && width <= 10) {
                        editor.putInt("overall_border_width", width);
                    } else {
                        Toast.makeText(this, "Invalid overall border width: " + width, Toast.LENGTH_SHORT).show();
                    }
                }
                if (uiPrefsObj.has("overall_rounded_amount")) {
                    int radius = uiPrefsObj.getInt("overall_rounded_amount");
                    if (radius >= 0 && radius <= 64) {
                        editor.putInt("overall_rounded_amount", radius);
                    } else {
                        Toast.makeText(this, "Invalid overall rounded amount: " + radius, Toast.LENGTH_SHORT).show();
                    }
                }
                if (uiPrefsObj.has("dialog_position")) {
                    String posStr = uiPrefsObj.getString("dialog_position").toUpperCase();
                    try {
                        editor.putInt("dialog_position", AndroidSettings.DialogPosition.valueOf(posStr).getId());
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, "Invalid dialog position: " + posStr, Toast.LENGTH_SHORT).show();
                    }
                }
                if (uiPrefsObj.has("dialog_dim")) {
                    int dim = uiPrefsObj.getInt("dialog_dim");
                    if (dim >= -1 && dim <= 100) editor.putInt("dialog_dim", dim);
                }
                if (uiPrefsObj.has("glass_blur_radius")) {
                    int blur = uiPrefsObj.getInt("glass_blur_radius");
                    if (blur >= 0 && blur <= 60) editor.putInt("glass_blur_radius", blur);
                }
                if (uiPrefsObj.has("iphone_glass")) {
                    editor.putBoolean("iphone_glass_mode", uiPrefsObj.getBoolean("iphone_glass"));
                }
                if (uiPrefsObj.has("ambient_glow_palette")) {
                    String glowStr = uiPrefsObj.getString("ambient_glow_palette").toUpperCase();
                    try {
                        editor.putInt("ambient_glow_palette", AndroidSettings.GlowPalette.valueOf(glowStr).getId());
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (uiPrefsObj.has("close_on_outside_tap")) {
                    editor.putBoolean("close_on_outside_tap", uiPrefsObj.getBoolean("close_on_outside_tap"));
                }
            }

            if (newCustomisation.has("colors")) {
                JSONObject colorsObj = newCustomisation.getJSONObject("colors");
                for (AndroidSettings.Theme t : AndroidSettings.Theme.values()) {
                    if (t == AndroidSettings.Theme.DEFAULT) continue;
                    String themeName = t.name().toLowerCase();
                    if (colorsObj.has(themeName)) {
                        JSONObject themeColors = colorsObj.getJSONObject(themeName);
                        importColor(themeColors, "element", "element_color_" + themeName, editor);
                        importColor(themeColors, "border", "border_color_" + themeName, editor);
                        importColor(themeColors, "overall_border", "overall_border_color_" + themeName, editor);
                        importColor(themeColors, "dialog_bg", "overall_bg_color_" + themeName, editor);
                    }
                }
            }

            editor.apply();
            Toast.makeText(this, R.string.toast_customisationApplied, Toast.LENGTH_SHORT).show();
            AndroidSettings.reload(this);
        } catch (JSONException e) {
            Toast.makeText(this, R.string.toast_invalidJson, Toast.LENGTH_SHORT).show();
        }
    }

    private void importColor(JSONObject obj, String jsonKey, String prefKey, SharedPreferences.Editor editor) throws JSONException {
        if (!obj.has(jsonKey)) return;
        String val = obj.getString(jsonKey);
        String normalized = DialogCustomization.normalizeHexColor(val);
        if (normalized != null) {
            editor.putString(prefKey, normalized);
        } else {
            Toast.makeText(this, "Invalid color: " + val, Toast.LENGTH_SHORT).show();
        }
    }

    /* ------------------- tutorial ------------------- */

    public void openTutorial(View view) {
        PackageUtils.startActivity(new Intent(this, TutorialActivity.class), R.string.toast_noApp, this);
    }

    /* ------------------- backup ------------------- */

    public void openBackup(View view) {
        PackageUtils.startActivityForResult(new Intent(this, BackupActivity.class),
                AndroidSettings.registerForReloading(resultCodeInjector, this),
                R.string.toast_noApp,
                this
        );
    }
}
