package com.ekodomo.urlchecker.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.fragments.ResultCodeInjector;
import com.ekodomo.urlchecker.modules.companions.VersionManager;
import com.ekodomo.urlchecker.utilities.AndroidSettings;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.LocaleUtils;
import com.ekodomo.urlchecker.utilities.methods.PackageUtils;

/** The activity to show when clicking the desktop shortcut (when 'opening' the app) */
public class MainActivity extends Activity {

    private final ResultCodeInjector resultCodeInjector = new ResultCodeInjector();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidSettings.setTheme(this, false);
        LocaleUtils.setLocale(this);
        setContentView(R.layout.activity_main);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyActivityBackground(this);
        applyDashboardStyle();
        com.ekodomo.urlchecker.utilities.DialogCustomization.animateDashboardEntrance(
                this,
                findViewById(R.id.card_hero),
                findViewById(R.id.card_check_url),
                findViewById(R.id.card_check_clipboard),
                findViewById(R.id.card_modules),
                findViewById(R.id.card_recent),
                findViewById(R.id.card_automations),
                findViewById(R.id.card_settings),
                findViewById(R.id.card_about)
        );

        // mark as seen if required
        VersionManager.check(this);

        // open tutorial if not done yet
        if (!TutorialActivity.DONE(this).get()) {
            PackageUtils.startActivity(new Intent(this, TutorialActivity.class), R.string.toast_noApp, this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyActivityBackground(this);
        applyDashboardStyle();
    }

    private void applyDashboardStyle() {
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_hero), this, true);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_sample_pill), this, false);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_check_url), this, true);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_check_clipboard), this, true);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_modules), this, false);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_recent), this, false);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_automations), this, false);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_settings), this, false);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyAppCard(findViewById(R.id.card_about), this, false);

        int primary = AndroidSettings.getGlowPrimaryColor(this);
        int secondary = AndroidSettings.getGlowSecondaryColor(this);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_check_url), this, primary);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_check_clipboard), this, secondary);
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_modules), this, android.graphics.Color.parseColor("#32ADE6"));
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_recent), this, android.graphics.Color.parseColor("#BF5AF2"));
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_automations), this, android.graphics.Color.parseColor("#FF9F0A"));
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_settings), this, android.graphics.Color.parseColor("#30D158"));
        com.ekodomo.urlchecker.utilities.DialogCustomization.applyIconWell(findViewById(R.id.icon_bg_about), this, android.graphics.Color.parseColor("#8E8E93"));
        refreshDashboardMeta();
    }

    private void refreshDashboardMeta() {
        android.widget.TextView themeBadge = findViewById(R.id.txt_active_theme_badge);
        if (themeBadge != null) {
            String themeLabel = getString(AndroidSettings.THEME_PREF(this).get().getStringResource());
            if (AndroidSettings.isIphoneGlassMode(this)) {
                themeLabel = getString(R.string.home_badge_iphoneGlass, themeLabel);
            }
            themeBadge.setText(themeLabel);
            int badgeColor = AndroidSettings.isGlassGlowTheme(this) || AndroidSettings.isIphoneGlassMode(this)
                    ? AndroidSettings.getGlowPrimaryColor(this)
                    : com.ekodomo.urlchecker.utilities.DialogCustomization.resolveThemeAccent(this);
            AndroidUtils.setRawRoundedColor(android.graphics.Color.argb(175,
                    android.graphics.Color.red(badgeColor),
                    android.graphics.Color.green(badgeColor),
                    android.graphics.Color.blue(badgeColor)), themeBadge);
        }

        android.widget.TextView modCount = findViewById(R.id.txt_modules_count);
        if (modCount != null) {
            int enabled = com.ekodomo.urlchecker.modules.ModuleManager.getModules(false, this).size();
            modCount.setText(getString(R.string.home_sub_modulesCount, enabled));
        }

        android.widget.TextView recentCount = findViewById(R.id.txt_recent_count);
        if (recentCount != null) {
            int total = com.ekodomo.urlchecker.utilities.RecentLinksStore.getAll(this).size();
            recentCount.setText(getString(R.string.home_sub_recentCount, total));
        }

        android.widget.TextView verBadge = findViewById(R.id.txt_version_badge);
        if (verBadge != null) {
            verBadge.setText("v" + com.ekodomo.urlchecker.BuildConfig.VERSION_NAME);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.activity_main, menu);
        AndroidUtils.fixMenuIconColor(menu.findItem(R.id.menu_checkClipboard), this);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_checkClipboard) {
            // the open in clipboard shortcut
            PackageUtils.startActivity(new Intent(this, ShortcutsActivity.class), R.string.toast_noApp, this);
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (!resultCodeInjector.onActivityResult(requestCode, resultCode, data))
            super.onActivityResult(requestCode, resultCode, data);
    }

    /* ------------------- button clicks ------------------- */

    public void openModulesActivity(View view) {
        PackageUtils.startActivity(new Intent(this, ModulesActivity.class), R.string.toast_noApp, this);
    }

    public void openAutomations(View view) {
        PackageUtils.startActivity(new Intent(this, AutomationActivity.class), R.string.toast_noApp, this);
    }

    public void openSettings(View view) {
        PackageUtils.startActivityForResult(
                new Intent(this, SettingsActivity.class),
                AndroidSettings.registerForReloading(resultCodeInjector, this),
                R.string.toast_noApp,
                this
        );
    }

    public void openAbout(View view) {
        PackageUtils.startActivity(new Intent(this, AboutActivity.class), R.string.toast_noApp, this);
    }

    public void openSample(View view) {
        PackageUtils.startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse(getString(R.string.sample_url))
        ).setPackage(getPackageName()), R.string.toast_noApp, this);
    }

    public void openCheckClipboard(View view) {
        PackageUtils.startActivity(new Intent(this, ShortcutsActivity.class), R.string.toast_noApp, this);
    }

    public void openRecentLinks(View view) {
        PackageUtils.startActivity(new Intent(this, RecentLinksActivity.class), R.string.toast_noApp, this);
    }

    public void openCheckUrl(View view) {
        int pad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics()));
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(this);
        input.setHint(R.string.hint_enterUrl);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(false);
        container.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_checkUrlTitle)
                .setView(container)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String raw = input.getText().toString().trim();
                    if (raw.isEmpty()) return;
                    if (!raw.contains("://")) raw = "https://" + raw;
                    PackageUtils.startActivity(
                            new Intent(Intent.ACTION_VIEW, Uri.parse(raw)).setPackage(getPackageName()),
                            R.string.toast_noApp,
                            this
                    );
                })
                .setNeutralButton(R.string.btn_paste, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence clip = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (clip != null && clip.length() > 0) {
                    input.setText(clip.toString().trim());
                    input.setSelection(input.length());
                    return;
                }
            }
            Toast.makeText(this, R.string.toast_clipboardEmpty, Toast.LENGTH_SHORT).show();
        });
    }

    public void aboutToast(View view) {
        Toast.makeText(this, getString(R.string.app_name) + " - " + getString(R.string.trianguloy), Toast.LENGTH_SHORT).show();
    }

}
