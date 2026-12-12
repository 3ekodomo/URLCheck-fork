package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
import android.net.Uri;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.ModulesActivity;
import com.ekodomo.urlchecker.dialogs.MainDialog;
import com.ekodomo.urlchecker.modules.AModuleConfig;
import com.ekodomo.urlchecker.modules.AModuleData;
import com.ekodomo.urlchecker.modules.AModuleDialog;
import com.ekodomo.urlchecker.modules.AutomationRules;
import com.ekodomo.urlchecker.url.UrlData;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.UrlUtils;

import java.net.IDN;
import java.util.List;

/**
 * Offline security analyzer that warns on HTTP, userinfo '@' spoofing,
 * raw IP hosts, non-standard ports, punycode/IDN domains, and nested URLs.
 */
public class SecurityCheckModule extends AModuleData {

    public static BoolPref HTTP_PREF(Context cntx) {
        return new BoolPref("sec_http", true, cntx);
    }

    public static BoolPref SPOOF_PREF(Context cntx) {
        return new BoolPref("sec_spoof", true, cntx);
    }

    public static BoolPref IDN_PREF(Context cntx) {
        return new BoolPref("sec_idn", true, cntx);
    }

    public static BoolPref NESTED_PREF(Context cntx) {
        return new BoolPref("sec_nested", true, cntx);
    }

    @Override
    public String getId() {
        return "security";
    }

    @Override
    public int getName() {
        return R.string.mSec_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new SecurityCheckDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new SecurityCheckConfig(cntx);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) SecurityCheckDialog.AUTOMATIONS;
    }
}

class SecurityCheckConfig extends AModuleConfig {

    public SecurityCheckConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_security;
    }

    @Override
    public void onInitialize(View views) {
        SecurityCheckModule.HTTP_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.sec_http));
        SecurityCheckModule.SPOOF_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.sec_spoof));
        SecurityCheckModule.IDN_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.sec_idn));
        SecurityCheckModule.NESTED_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.sec_nested));
    }
}

class SecurityCheckDialog extends AModuleDialog {

    static final List<AutomationRules.Automation<SecurityCheckDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("upgradeHttps", R.string.auto_upgradeHttps,
                    SecurityCheckDialog::upgradeToHttps)
    );

    private LinearLayout warningsBox;
    private Button btnUpgradeHttps;
    private Button btnExtractNested;
    private String detectedNestedUrl;

    private final BoolPref httpPref;
    private final BoolPref spoofPref;
    private final BoolPref idnPref;
    private final BoolPref nestedPref;

    public SecurityCheckDialog(MainDialog dialog) {
        super(dialog);
        httpPref = SecurityCheckModule.HTTP_PREF(dialog);
        spoofPref = SecurityCheckModule.SPOOF_PREF(dialog);
        idnPref = SecurityCheckModule.IDN_PREF(dialog);
        nestedPref = SecurityCheckModule.NESTED_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_security;
    }

    @Override
    public void onInitialize(View views) {
        warningsBox = views.findViewById(R.id.warnings_box);
        btnUpgradeHttps = views.findViewById(R.id.btn_upgrade_https);
        btnExtractNested = views.findViewById(R.id.btn_extract_nested);

        btnUpgradeHttps.setOnClickListener(v -> upgradeToHttps());
        btnExtractNested.setOnClickListener(v -> {
            if (detectedNestedUrl != null) setUrl(detectedNestedUrl);
        });
    }

    public void upgradeToHttps() {
        String current = getUrl();
        if (current != null && current.regionMatches(true, 0, "http://", 0, 7)) {
            setUrl("https://" + current.substring(7));
        }
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        warningsBox.removeAllViews();
        btnUpgradeHttps.setVisibility(View.GONE);
        btnExtractNested.setVisibility(View.GONE);
        detectedNestedUrl = null;

        String rawUrl = urlData.url;
        if (rawUrl == null || rawUrl.isEmpty()) {
            setVisibility(false);
            return;
        }

        Uri uri = Uri.parse(rawUrl);
        String scheme = uri.getScheme();
        String host = uri.getHost();

        // 1. Unencrypted HTTP check
        if (httpPref.get() && "http".equalsIgnoreCase(scheme)) {
            addBadge(getActivity().getString(R.string.mSec_httpWarning), R.color.warning);
            btnUpgradeHttps.setVisibility(View.VISIBLE);
        }

        // 2. Spoofing checks: userinfo '@', raw IP host, unusual ports
        if (spoofPref.get()) {
            String userInfo = uri.getUserInfo();
            if (userInfo != null && !userInfo.isEmpty() && host != null) {
                addBadge(getActivity().getString(R.string.mSec_userinfoWarning, host), R.color.bad);
            }
            if (host != null && isIpAddressHost(host)) {
                addBadge(getActivity().getString(R.string.mSec_ipWarning, host), R.color.warning);
            }
            int port = uri.getPort();
            if (port != -1 && port != 80 && port != 443) {
                addBadge(getActivity().getString(R.string.mSec_portWarning, port), R.color.warning);
            }
        }

        // 3. Punycode / IDN check
        if (idnPref.get() && host != null && (host.toLowerCase().contains("xn--") || !isAscii(host))) {
            try {
                String unicode = IDN.toUnicode(host);
                addBadge(getActivity().getString(R.string.mSec_idnWarning, unicode), R.color.warning);
            } catch (Exception ignored) {
            }
        }

        // 4. Nested URL inside query parameters
        if (nestedPref.get()) {
            detectedNestedUrl = findNestedUrl(uri, rawUrl);
            if (detectedNestedUrl != null) {
                addBadge(getActivity().getString(R.string.mSec_nestedUrl), R.color.warning);
                btnExtractNested.setVisibility(View.VISIBLE);
            }
        }

        setVisibility(warningsBox.getChildCount() > 0);
    }

    private void addBadge(String message, int colorRes) {
        TextView tv = new TextView(getActivity());
        tv.setText(message);
        int pad = Math.round(4 * getActivity().getResources().getDisplayMetrics().density);
        tv.setPadding(pad * 2, pad, pad * 2, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = pad;
        tv.setLayoutParams(lp);
        AndroidUtils.setRoundedColor(colorRes, tv);
        warningsBox.addView(tv);
    }

    private static boolean isIpAddressHost(String host) {
        String clean = host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1)
                : host;
        return Patterns.IP_ADDRESS.matcher(clean).matches()
                || clean.matches("^0x[0-9a-fA-F]+$")
                || clean.matches("^\\d{6,}$");
    }

    private static boolean isAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) > 127) return false;
        }
        return true;
    }

    private static String findNestedUrl(Uri uri, String outerUrl) {
        try {
            if (uri.getEncodedQuery() == null) return null;
            for (String name : uri.getQueryParameterNames()) {
                for (String value : uri.getQueryParameters(name)) {
                    if (value == null) continue;
                    String candidate = UrlUtils.decode(value).trim();
                    if ((candidate.startsWith("http://") || candidate.startsWith("https://"))
                            && !candidate.equals(outerUrl)) {
                        return candidate;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
