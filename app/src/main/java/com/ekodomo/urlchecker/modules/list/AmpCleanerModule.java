package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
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
import com.ekodomo.urlchecker.utilities.methods.JavaUtils.Function;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Cleans Google AMP wrapper links and mobile subdomains (m.*, mobile.*) back to clean desktop URLs.
 */
public class AmpCleanerModule extends AModuleData {

    public static BoolPref ENABLE_AMP_PREF(Context cntx) {
        return new BoolPref("amp_enable_amp", true, cntx);
    }

    public static BoolPref ENABLE_MOBILE_PREF(Context cntx) {
        return new BoolPref("amp_enable_mobile", true, cntx);
    }

    public static BoolPref AUTO_PREF(Context cntx) {
        return new BoolPref("amp_auto", false, cntx);
    }

    @Override
    public String getId() {
        return "ampCleaner";
    }

    @Override
    public int getName() {
        return R.string.mAmp_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new AmpCleanerDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new AmpCleanerConfig(cntx);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) AmpCleanerDialog.AUTOMATIONS;
    }
}

class AmpCleanerConfig extends AModuleConfig {

    public AmpCleanerConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_amp_cleaner;
    }

    @Override
    public void onInitialize(View views) {
        AmpCleanerModule.ENABLE_AMP_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.amp_enable_amp));
        AmpCleanerModule.ENABLE_MOBILE_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.amp_enable_mobile));
        AmpCleanerModule.AUTO_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.amp_auto));
    }
}

class AmpCleanerDialog extends AModuleDialog {

    private static final String CLEANED_KEY = "ampCleaner.cleaned";

    private static final Set<String> AMP_QUERY_KEYS = Set.of("amp", "outputtype", "usqp");

    static final List<AutomationRules.Automation<AmpCleanerDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("cleanAmpMobile", R.string.auto_cleanAmpMobile,
                    AmpCleanerDialog::applyClean)
    );

    private final BoolPref ampPref;
    private final BoolPref mobilePref;
    private final BoolPref autoPref;

    private Button btnClean;
    private TextView txtInfo;
    private CleanResult currentResult;

    public AmpCleanerDialog(MainDialog dialog) {
        super(dialog);
        ampPref = AmpCleanerModule.ENABLE_AMP_PREF(dialog);
        mobilePref = AmpCleanerModule.ENABLE_MOBILE_PREF(dialog);
        autoPref = AmpCleanerModule.AUTO_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_amp_cleaner;
    }

    @Override
    public void onInitialize(View views) {
        btnClean = views.findViewById(R.id.btn_amp_clean);
        txtInfo = views.findViewById(R.id.txt_amp_info);
        btnClean.setOnClickListener(v -> applyClean());
    }

    @Override
    public void onModifyUrl(UrlData urlData, Function<UrlData, Boolean> setNewUrl) {
        if (!autoPref.get() || urlData.getData(CLEANED_KEY) != null) return;
        CleanResult result = analyze(urlData.url);
        if (result != null) {
            setNewUrl.apply(new UrlData(result.cleanedUrl()).putData(CLEANED_KEY, result.reason()));
        }
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        String appliedReason = urlData.getData(CLEANED_KEY);
        currentResult = analyze(urlData.url);
        if (currentResult != null) {
            btnClean.setVisibility(View.VISIBLE);
            txtInfo.setText(currentResult.reason());
            AndroidUtils.setRoundedColor(R.color.warning, txtInfo);
            setVisibility(true);
        } else if (appliedReason != null) {
            btnClean.setVisibility(View.GONE);
            txtInfo.setText(getActivity().getString(R.string.mAmp_cleaned, appliedReason));
            AndroidUtils.setRoundedColor(R.color.good, txtInfo);
            setVisibility(true);
        } else {
            setVisibility(false);
        }
    }

    public void applyClean() {
        if (currentResult != null) {
            setUrl(new UrlData(currentResult.cleanedUrl()).putData(CLEANED_KEY, currentResult.reason()));
        }
    }

    private CleanResult analyze(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) return null;
        Uri uri = Uri.parse(rawUrl);
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return null;
        String host = uri.getHost();
        if (host == null || host.isEmpty()) return null;

        String working = rawUrl;
        boolean foundAmp = false;
        boolean foundMobile = false;

        if (ampPref.get()) {
            String ampCleaned = cleanAmp(working);
            if (ampCleaned != null && !ampCleaned.equals(working)) {
                working = ampCleaned;
                foundAmp = true;
            }
        }

        if (mobilePref.get()) {
            String mobileCleaned = cleanMobile(working);
            if (mobileCleaned != null && !mobileCleaned.equals(working)) {
                working = mobileCleaned;
                foundMobile = true;
            }
        }

        if (!foundAmp && !foundMobile) return null;

        String reason;
        if (foundAmp && foundMobile) {
            reason = getActivity().getString(R.string.mAmp_reasonBoth);
        } else if (foundAmp) {
            reason = getActivity().getString(R.string.mAmp_reasonAmp);
        } else {
            reason = getActivity().getString(R.string.mAmp_reasonMobile);
        }
        return new CleanResult(working, reason);
    }

    private static String cleanAmp(String rawUrl) {
        Uri uri = Uri.parse(rawUrl);
        String host = uri.getHost();
        if (host == null) return null;
        String lowerHost = host.toLowerCase(Locale.ROOT);
        String path = uri.getEncodedPath() != null ? uri.getEncodedPath() : "";
        String query = uri.getEncodedQuery();
        String fragment = uri.getEncodedFragment();

        // 1. Google AMP viewer: https://www.google.com/amp/s/example.com/article
        if ((lowerHost.equals("google.com") || lowerHost.contains(".google."))
                && (path.startsWith("/amp/s/") || path.startsWith("/amp/"))) {
            boolean https = path.startsWith("/amp/s/");
            String rest = path.substring(https ? 7 : 5);
            if (!rest.isEmpty() && rest.contains(".")) {
                String target = (https ? "https://" : "http://") + rest;
                if (fragment != null && !fragment.isEmpty()) target += "#" + fragment;
                return target;
            }
        }

        // 2. AMP CDN: https://example-com.cdn.ampproject.org/c/s/example.com/article
        if (lowerHost.endsWith(".cdn.ampproject.org")) {
            if (path.startsWith("/c/s/") || path.startsWith("/v/s/")) {
                String rest = path.substring(5);
                if (!rest.isEmpty()) return "https://" + rest + (fragment != null ? "#" + fragment : "");
            } else if (path.startsWith("/c/") || path.startsWith("/v/")) {
                String rest = path.substring(3);
                if (!rest.isEmpty()) return "http://" + rest + (fragment != null ? "#" + fragment : "");
            }
        }

        boolean changed = false;
        String newHost = host;
        String newPath = path;

        // 3. amp.<domain> subdomain
        if (lowerHost.startsWith("amp.") && lowerHost.indexOf('.', 4) != -1) {
            newHost = host.substring(4);
            changed = true;
        }

        // 4. Trailing /amp or /amp/
        if (newPath.endsWith("/amp")) {
            newPath = newPath.substring(0, newPath.length() - 4);
            changed = true;
        } else if (newPath.endsWith("/amp/")) {
            newPath = newPath.substring(0, newPath.length() - 5) + "/";
            changed = true;
        }

        // 5. AMP query params (?amp=1, ?outputType=amp)
        String newQuery = query;
        if (query != null && !query.isEmpty()) {
            StringBuilder qBuilder = new StringBuilder();
            for (String pair : query.split("&")) {
                int eq = pair.indexOf('=');
                String k = (eq == -1 ? pair : pair.substring(0, eq)).toLowerCase(Locale.ROOT);
                String v = eq == -1 ? "" : pair.substring(eq + 1).toLowerCase(Locale.ROOT);
                if (AMP_QUERY_KEYS.contains(k) && (k.equals("amp") || v.equals("amp") || k.equals("usqp"))) {
                    changed = true;
                    continue;
                }
                if (qBuilder.length() > 0) qBuilder.append('&');
                qBuilder.append(pair);
            }
            newQuery = qBuilder.length() == 0 ? null : qBuilder.toString();
        }

        if (!changed) return null;
        return rebuildUrl(uri.getScheme(), uri.getUserInfo(), newHost, uri.getPort(), newPath, newQuery, fragment);
    }

    private static String cleanMobile(String rawUrl) {
        Uri uri = Uri.parse(rawUrl);
        String host = uri.getHost();
        if (host == null) return null;
        String lowerHost = host.toLowerCase(Locale.ROOT);

        String desktopHost = null;
        // e.g. en.m.wikipedia.org -> en.wikipedia.org
        if (lowerHost.contains(".m.wikipedia.org")) {
            desktopHost = host.replaceFirst("(?i)\\.m\\.wikipedia\\.org$", ".wikipedia.org");
        } else if (lowerHost.startsWith("mobile.") && lowerHost.indexOf('.', 7) != -1) {
            desktopHost = host.substring(7);
        } else if (lowerHost.startsWith("m.") && lowerHost.indexOf('.', 2) != -1) {
            String rest = host.substring(2);
            // Common sites that expect www. on desktop
            if (rest.equalsIgnoreCase("youtube.com")
                    || rest.equalsIgnoreCase("facebook.com")
                    || rest.equalsIgnoreCase("reddit.com")
                    || rest.equalsIgnoreCase("imdb.com")
                    || rest.equalsIgnoreCase("twitch.tv")
                    || rest.toLowerCase(Locale.ROOT).startsWith("ebay.")) {
                desktopHost = "www." + rest;
            } else {
                desktopHost = rest;
            }
        }

        if (desktopHost == null || desktopHost.equalsIgnoreCase(host)) return null;
        return rebuildUrl(uri.getScheme(), uri.getUserInfo(), desktopHost, uri.getPort(),
                uri.getEncodedPath(), uri.getEncodedQuery(), uri.getEncodedFragment());
    }

    private static String rebuildUrl(String scheme, String userInfo, String host, int port,
                                     String encodedPath, String encodedQuery, String encodedFragment) {
        StringBuilder sb = new StringBuilder();
        sb.append(scheme).append("://");
        if (userInfo != null && !userInfo.isEmpty()) sb.append(userInfo).append('@');
        sb.append(host);
        if (port != -1) sb.append(':').append(port);
        if (encodedPath != null) sb.append(encodedPath);
        if (encodedQuery != null && !encodedQuery.isEmpty()) sb.append('?').append(encodedQuery);
        if (encodedFragment != null && !encodedFragment.isEmpty()) sb.append('#').append(encodedFragment);
        return sb.toString();
    }

    private record CleanResult(String cleanedUrl, String reason) {
    }
}
