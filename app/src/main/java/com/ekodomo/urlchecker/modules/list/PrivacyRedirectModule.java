package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.ModulesActivity;
import com.ekodomo.urlchecker.dialogs.MainDialog;
import com.ekodomo.urlchecker.modules.AModuleConfig;
import com.ekodomo.urlchecker.modules.AModuleData;
import com.ekodomo.urlchecker.modules.AModuleDialog;
import com.ekodomo.urlchecker.modules.AutomationRules;
import com.ekodomo.urlchecker.url.UrlData;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.StringPref;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.JavaUtils.Function;
import com.ekodomo.urlchecker.utilities.wrappers.DefaultTextWatcher;

import java.util.List;
import java.util.Locale;

/**
 * Rewrites links from popular platforms (YouTube, Reddit, X/Twitter, Medium, TikTok,
 * Wikipedia, Fandom, IMDb, Instagram) to privacy-respecting open-source frontends.
 */
public class PrivacyRedirectModule extends AModuleData {

    record ServiceSpec(String key, String label, String defaultInstance, String[] domains) {
        BoolPref enabledPref(Context cntx) {
            return new BoolPref("priv_en_" + key, true, cntx);
        }

        StringPref instancePref(Context cntx) {
            return new StringPref("priv_inst_" + key, defaultInstance, cntx);
        }
    }

    static final List<ServiceSpec> SERVICES = List.of(
            new ServiceSpec("youtube", "YouTube (Invidious)", "yewtu.be",
                    new String[]{"youtube.com", "youtu.be"}),
            new ServiceSpec("reddit", "Reddit (Redlib)", "redlib.catsarch.com",
                    new String[]{"reddit.com", "redd.it"}),
            new ServiceSpec("twitter", "X / Twitter (Nitter)", "xcancel.com",
                    new String[]{"twitter.com", "x.com"}),
            new ServiceSpec("medium", "Medium (Scribe)", "scribe.rip",
                    new String[]{"medium.com"}),
            new ServiceSpec("tiktok", "TikTok (OffTikTok)", "offtiktok.com",
                    new String[]{"tiktok.com"}),
            new ServiceSpec("wikipedia", "Wikipedia (Wikiless)", "wikiless.tiekoetter.com",
                    new String[]{"wikipedia.org"}),
            new ServiceSpec("fandom", "Fandom (BreezeWiki)", "breezewiki.com",
                    new String[]{"fandom.com"}),
            new ServiceSpec("imdb", "IMDb (LibreMDB)", "libremdb.iket.me",
                    new String[]{"imdb.com"}),
            new ServiceSpec("instagram", "Instagram (Imginn)", "imginn.com",
                    new String[]{"instagram.com"})
    );

    public static BoolPref AUTO_PREF(Context cntx) {
        return new BoolPref("priv_auto", false, cntx);
    }

    @Override
    public String getId() {
        return "privacyRedirect";
    }

    @Override
    public int getName() {
        return R.string.mPrivacy_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new PrivacyRedirectDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new PrivacyRedirectConfig(cntx);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) PrivacyRedirectDialog.AUTOMATIONS;
    }

    static String sanitizeInstance(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim();
        if (cleaned.startsWith("https://")) cleaned = cleaned.substring(8);
        else if (cleaned.startsWith("http://")) cleaned = cleaned.substring(7);
        while (cleaned.endsWith("/")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        return cleaned;
    }

    static MatchResult match(String rawUrl, Context cntx) {
        if (rawUrl == null || rawUrl.isEmpty()) return null;
        Uri uri = Uri.parse(rawUrl);
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return null;
        String host = uri.getHost();
        if (host == null || host.isEmpty()) return null;
        String lowerHost = host.toLowerCase(Locale.ROOT);

        for (ServiceSpec spec : SERVICES) {
            if (!spec.enabledPref(cntx).get()) continue;
            String instance = sanitizeInstance(spec.instancePref(cntx).get());
            if (instance.isEmpty()) continue;

            for (String domain : spec.domains()) {
                if (lowerHost.equals(domain) || lowerHost.endsWith("." + domain)) {
                    String rewritten = rewrite(spec.key(), uri, lowerHost, instance);
                    if (rewritten != null && !rewritten.equals(rawUrl)) {
                        return new MatchResult(spec.label(), instance, rewritten);
                    }
                }
            }
        }
        return null;
    }

    private static String rewrite(String key, Uri uri, String lowerHost, String instance) {
        String path = uri.getEncodedPath() != null ? uri.getEncodedPath() : "";
        String query = uri.getEncodedQuery();
        String fragment = uri.getEncodedFragment();

        if ("youtube".equals(key) && lowerHost.equals("youtu.be")) {
            String videoId = path.startsWith("/") ? path.substring(1) : path;
            if (videoId.isEmpty()) return null;
            StringBuilder sb = new StringBuilder("https://").append(instance).append("/watch?v=").append(videoId);
            if (query != null && !query.isEmpty()) sb.append("&").append(query);
            if (fragment != null && !fragment.isEmpty()) sb.append("#").append(fragment);
            return sb.toString();
        }

        if ("wikipedia".equals(key)) {
            String lang = null;
            String prefix = lowerHost.replace(".wikipedia.org", "");
            if (!prefix.equals("wikipedia.org") && !prefix.equals("www") && !prefix.equals("m")) {
                lang = prefix.endsWith(".m") ? prefix.substring(0, prefix.length() - 2) : prefix;
            }
            StringBuilder sb = new StringBuilder("https://").append(instance).append(path);
            if (query != null && !query.isEmpty()) {
                sb.append("?").append(query);
                if (lang != null && !lang.isEmpty()) sb.append("&lang=").append(lang);
            } else if (lang != null && !lang.isEmpty()) {
                sb.append("?lang=").append(lang);
            }
            if (fragment != null && !fragment.isEmpty()) sb.append("#").append(fragment);
            return sb.toString();
        }

        if ("fandom".equals(key)) {
            String suffix = ".fandom.com";
            if (!lowerHost.endsWith(suffix)) return null;
            String wiki = lowerHost.substring(0, lowerHost.length() - suffix.length());
            if (wiki.isEmpty() || wiki.equals("www")) return null;
            StringBuilder sb = new StringBuilder("https://").append(instance).append("/").append(wiki).append(path);
            if (query != null && !query.isEmpty()) sb.append("?").append(query);
            if (fragment != null && !fragment.isEmpty()) sb.append("#").append(fragment);
            return sb.toString();
        }

        StringBuilder sb = new StringBuilder("https://").append(instance).append(path);
        if (query != null && !query.isEmpty()) sb.append("?").append(query);
        if (fragment != null && !fragment.isEmpty()) sb.append("#").append(fragment);
        return sb.toString();
    }

    record MatchResult(String serviceLabel, String instance, String targetUrl) {
    }
}

class PrivacyRedirectConfig extends AModuleConfig {

    public PrivacyRedirectConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_privacy_redirect;
    }

    @Override
    public void onInitialize(View views) {
        PrivacyRedirectModule.AUTO_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.privacy_auto));

        LinearLayout list = views.findViewById(R.id.privacy_services_list);
        populateServices(list);

        views.findViewById(R.id.privacy_reset).setOnClickListener(v -> {
            PrivacyRedirectModule.AUTO_PREF(getActivity()).clear();
            for (var spec : PrivacyRedirectModule.SERVICES) {
                spec.enabledPref(getActivity()).clear();
                spec.instancePref(getActivity()).clear();
            }
            list.removeAllViews();
            populateServices(list);
            Switch autoSw = views.findViewById(R.id.privacy_auto);
            autoSw.setChecked(false);
            Toast.makeText(getActivity(), R.string.mPrivacy_resetDone, Toast.LENGTH_SHORT).show();
        });
    }

    private void populateServices(LinearLayout list) {
        int pad = Math.round(4 * getActivity().getResources().getDisplayMetrics().density);
        for (var spec : PrivacyRedirectModule.SERVICES) {
            LinearLayout row = new LinearLayout(getActivity());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, pad, 0, pad);

            Switch sw = new Switch(getActivity());
            sw.setText(spec.label());
            spec.enabledPref(getActivity()).attachToSwitch(sw);
            row.addView(sw);

            EditText edit = new EditText(getActivity());
            edit.setSingleLine(true);
            edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            edit.setHint(spec.defaultInstance());
            edit.setText(spec.instancePref(getActivity()).get());
            edit.addTextChangedListener(new DefaultTextWatcher() {
                @Override
                public void afterTextChanged(Editable s) {
                    String sanitized = PrivacyRedirectModule.sanitizeInstance(s.toString());
                    if (sanitized.isEmpty()) {
                        spec.instancePref(getActivity()).clear();
                    } else {
                        spec.instancePref(getActivity()).set(sanitized);
                    }
                }
            });
            row.addView(edit);
            list.addView(row);
        }
    }
}

class PrivacyRedirectDialog extends AModuleDialog {

    private static final String APPLIED_ORIGINAL_KEY = "privacyRedirect.original";

    static final List<AutomationRules.Automation<PrivacyRedirectDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("applyPrivacyRedirect", R.string.auto_privacyRedirect,
                    PrivacyRedirectDialog::applyRedirect)
    );

    private final BoolPref autoPref;
    private Button btnApply;
    private TextView txtInfo;
    private PrivacyRedirectModule.MatchResult currentMatch;
    private String originalUrlToRestore;

    public PrivacyRedirectDialog(MainDialog dialog) {
        super(dialog);
        autoPref = PrivacyRedirectModule.AUTO_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_privacy_redirect;
    }

    @Override
    public void onInitialize(View views) {
        btnApply = views.findViewById(R.id.btn_privacy_apply);
        txtInfo = views.findViewById(R.id.txt_privacy_info);

        btnApply.setOnClickListener(v -> {
            if (originalUrlToRestore != null) {
                setUrl(new UrlData(originalUrlToRestore).disableUpdates());
            } else {
                applyRedirect();
            }
        });
    }

    @Override
    public void onModifyUrl(UrlData urlData, Function<UrlData, Boolean> setNewUrl) {
        if (!autoPref.get()) return;
        if (urlData.getData(APPLIED_ORIGINAL_KEY) != null) return;

        var match = PrivacyRedirectModule.match(urlData.url, getActivity());
        if (match != null) {
            setNewUrl.apply(new UrlData(match.targetUrl())
                    .putData(APPLIED_ORIGINAL_KEY, urlData.url));
        }
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        originalUrlToRestore = urlData.getData(APPLIED_ORIGINAL_KEY);
        if (originalUrlToRestore != null) {
            currentMatch = null;
            btnApply.setText(R.string.mPrivacy_restore);
            txtInfo.setText(getActivity().getString(R.string.mPrivacy_applied));
            AndroidUtils.setRoundedColor(R.color.good, txtInfo);
            setVisibility(true);
            return;
        }

        currentMatch = PrivacyRedirectModule.match(urlData.url, getActivity());
        if (currentMatch != null) {
            btnApply.setText(R.string.mPrivacy_apply);
            txtInfo.setText(getActivity().getString(
                    R.string.mPrivacy_available, currentMatch.serviceLabel(), currentMatch.instance()));
            AndroidUtils.setRoundedColor(R.color.good, txtInfo);
            setVisibility(true);
        } else {
            setVisibility(false);
        }
    }

    public void applyRedirect() {
        if (currentMatch != null) {
            setUrl(new UrlData(currentMatch.targetUrl())
                    .putData(APPLIED_ORIGINAL_KEY, getUrl()));
        }
    }
}
