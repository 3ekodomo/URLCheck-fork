package com.ekodomo.urlchecker.utilities;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.utilities.methods.JavaUtils.Consumer;
import com.ekodomo.urlchecker.utilities.wrappers.DefaultTextWatcher;

/**
 * Lightweight RGBA color picker dialog with preset swatches, live preview,
 * hex input, and a reset-to-default action.
 */
public final class ColorPickerDialog {

    private static final int[] PRESET_COLORS = {
            0xFFFFFFFF, 0xFFF4F5F7, 0xFFCCCCCC, 0xFF808080, 0xFF2B2C30, 0xFF1E1F24,
            0xFF000000, 0xFF004D57, 0xFF26A69A, 0xFF3F51B5, 0xFFE91E63, 0xCC1E1F24
    };

    private ColorPickerDialog() {
    }

    public static void show(Context context, String title, String initialHex, String defaultHex, Consumer<String> onSelected) {
        int initialColor = DialogCustomization.parseColor(initialHex, defaultHex);
        final int[] currentColor = {initialColor};
        final boolean[] updating = {false};

        int pad = dp(context, 16);
        int smallPad = dp(context, 8);

        ScrollView scroll = new ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, smallPad, pad, smallPad);
        scroll.addView(root);

        // Preview bar + hex input row
        LinearLayout previewRow = new LinearLayout(context);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(previewRow);

        View previewSwatch = new View(context);
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(context, 48), dp(context, 48));
        swatchParams.setMargins(0, 0, dp(context, 12), 0);
        previewSwatch.setLayoutParams(swatchParams);
        previewRow.addView(previewSwatch);

        EditText hexInput = new EditText(context);
        hexInput.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hexInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hexInput.setSingleLine(true);
        hexInput.setText(DialogCustomization.formatHexColor(initialColor));
        previewRow.addView(hexInput);

        // SeekBars for A, R, G, B
        String[] labels = {"A", "R", "G", "B"};
        SeekBar[] bars = new SeekBar[4];
        TextView[] valueTexts = new TextView[4];

        for (int i = 0; i < 4; i++) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(context, 6), 0, 0);

            TextView lbl = new TextView(context);
            lbl.setText(labels[i]);
            lbl.setMinWidth(dp(context, 22));
            row.addView(lbl);

            SeekBar bar = new SeekBar(context);
            bar.setMax(255);
            bar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(bar);

            TextView val = new TextView(context);
            val.setMinWidth(dp(context, 36));
            val.setGravity(Gravity.END);
            row.addView(val);

            bars[i] = bar;
            valueTexts[i] = val;
            root.addView(row);
        }

        Runnable syncUiFromColor = () -> {
            updating[0] = true;
            int c = currentColor[0];
            applySwatchBackground(previewSwatch, c, dp(context, 8));
            int[] comps = {Color.alpha(c), Color.red(c), Color.green(c), Color.blue(c)};
            for (int i = 0; i < 4; i++) {
                bars[i].setProgress(comps[i]);
                valueTexts[i].setText(String.valueOf(comps[i]));
            }
            String formatted = DialogCustomization.formatHexColor(c);
            if (!formatted.equalsIgnoreCase(hexInput.getText().toString().trim())) {
                hexInput.setText(formatted);
                hexInput.setSelection(formatted.length());
            }
            updating[0] = false;
        };

        SeekBar.OnSeekBarChangeListener barListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (updating[0] || !fromUser) return;
                currentColor[0] = Color.argb(
                        bars[0].getProgress(),
                        bars[1].getProgress(),
                        bars[2].getProgress(),
                        bars[3].getProgress()
                );
                syncUiFromColor.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
        for (SeekBar bar : bars) bar.setOnSeekBarChangeListener(barListener);

        hexInput.addTextChangedListener(new DefaultTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (updating[0]) return;
                String norm = DialogCustomization.normalizeHexColor(s.toString());
                if (norm != null) {
                    currentColor[0] = Color.parseColor(norm);
                    updating[0] = true;
                    applySwatchBackground(previewSwatch, currentColor[0], dp(context, 8));
                    int[] comps = {Color.alpha(currentColor[0]), Color.red(currentColor[0]),
                            Color.green(currentColor[0]), Color.blue(currentColor[0])};
                    for (int i = 0; i < 4; i++) {
                        bars[i].setProgress(comps[i]);
                        valueTexts[i].setText(String.valueOf(comps[i]));
                    }
                    updating[0] = false;
                }
            }
        });

        // Preset color swatches (2 rows of 6)
        int cols = 6;
        for (int r = 0; r < (PRESET_COLORS.length + cols - 1) / cols; r++) {
            LinearLayout chipRow = new LinearLayout(context);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER);
            chipRow.setPadding(0, dp(context, 10), 0, 0);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= PRESET_COLORS.length) break;
                int preset = PRESET_COLORS[idx];
                View chip = new View(context);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(context, 34), dp(context, 34));
                lp.setMargins(dp(context, 4), 0, dp(context, 4), 0);
                chip.setLayoutParams(lp);
                applySwatchBackground(chip, preset, dp(context, 6));
                chip.setOnClickListener(v -> {
                    currentColor[0] = preset;
                    syncUiFromColor.run();
                });
                chipRow.addView(chip);
            }
            root.addView(chipRow);
        }

        syncUiFromColor.run();

        new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String norm = DialogCustomization.normalizeHexColor(hexInput.getText().toString());
                    if (norm == null) norm = DialogCustomization.formatHexColor(currentColor[0]);
                    onSelected.accept(norm);
                })
                .setNeutralButton(R.string.btn_resetDefault, (d, w) -> onSelected.accept(defaultHex))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public static void applySwatchBackground(View view, int color, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        d.setStroke(Math.max(1, radiusPx / 4), 0x80808080);
        view.setBackground(d);
    }

    private static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }
}
