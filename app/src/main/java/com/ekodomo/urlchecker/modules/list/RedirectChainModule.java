package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
import android.util.Pair;
import android.util.TypedValue;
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
import com.ekodomo.urlchecker.utilities.generics.GenericPref.IntPref;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.HttpUtils;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Traces multi-hop HTTP redirects step-by-step (with loop protection) and lets you
 * inspect or jump to any hop or the final resolved URL.
 */
public class RedirectChainModule extends AModuleData {

    public static BoolPref AUTO_APPLY_PREF(Context cntx) {
        return new BoolPref("trace_auto_apply", false, cntx);
    }

    public static IntPref MAX_HOPS_PREF(Context cntx) {
        return new IntPref("trace_max_hops", 10, cntx);
    }

    @Override
    public String getId() {
        return "redirectChain";
    }

    @Override
    public int getName() {
        return R.string.mTrace_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new RedirectChainDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new RedirectChainConfig(cntx);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) RedirectChainDialog.AUTOMATIONS;
    }
}

class RedirectChainConfig extends AModuleConfig {

    public RedirectChainConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_redirect_chain;
    }

    @Override
    public void onInitialize(View views) {
        RedirectChainModule.AUTO_APPLY_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.trace_auto_apply));
        RedirectChainModule.MAX_HOPS_PREF(getActivity()).attachToSeekBar(
                views.findViewById(R.id.trace_max_hops_seek),
                views.findViewById(R.id.trace_max_hops_label),
                prefVal -> {
                    int clamped = Math.max(2, Math.min(20, prefVal));
                    return Pair.create(clamped - 2, String.valueOf(clamped));
                },
                seekVal -> seekVal + 2
        );
    }
}

class RedirectChainDialog extends AModuleDialog {

    static final List<AutomationRules.Automation<RedirectChainDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("traceRedirects", R.string.auto_traceRedirects,
                    RedirectChainDialog::startTrace)
    );

    private final BoolPref autoApplyPref;
    private final IntPref maxHopsPref;

    private Button btnStart;
    private TextView txtSummary;
    private LinearLayout hopsBox;
    private Button btnApply;

    private Thread worker;
    private String finalResolvedUrl;

    public RedirectChainDialog(MainDialog dialog) {
        super(dialog);
        autoApplyPref = RedirectChainModule.AUTO_APPLY_PREF(dialog);
        maxHopsPref = RedirectChainModule.MAX_HOPS_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_redirect_chain;
    }

    @Override
    public void onInitialize(View views) {
        btnStart = views.findViewById(R.id.btn_trace_start);
        txtSummary = views.findViewById(R.id.txt_trace_summary);
        hopsBox = views.findViewById(R.id.trace_hops_box);
        btnApply = views.findViewById(R.id.btn_trace_apply);

        btnStart.setOnClickListener(v -> startTrace());
        btnApply.setOnClickListener(v -> {
            if (finalResolvedUrl != null) setUrl(finalResolvedUrl);
        });
    }

    @Override
    public void onPrepareUrl(UrlData urlData) {
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        finalResolvedUrl = null;
        btnStart.setEnabled(true);
        btnStart.setText(R.string.mTrace_start);
        AndroidUtils.setHideableText(txtSummary, null);
        AndroidUtils.clearRoundedColor(txtSummary);
        hopsBox.removeAllViews();
        hopsBox.setVisibility(View.GONE);
        btnApply.setVisibility(View.GONE);

        boolean http = urlData.url != null && (urlData.url.regionMatches(true, 0, "http://", 0, 7)
                || urlData.url.regionMatches(true, 0, "https://", 0, 8));
        setVisibility(http);
    }

    public void startTrace() {
        String startUrl = getUrl();
        if (startUrl == null || startUrl.isEmpty()) return;

        if (worker != null) worker.interrupt();
        btnStart.setEnabled(false);
        btnStart.setText(R.string.mTrace_retrace);
        AndroidUtils.setHideableText(txtSummary, getActivity().getString(R.string.mTrace_tracing));
        AndroidUtils.clearRoundedColor(txtSummary);
        hopsBox.removeAllViews();
        hopsBox.setVisibility(View.GONE);
        btnApply.setVisibility(View.GONE);
        finalResolvedUrl = null;

        int maxHops = Math.max(2, Math.min(20, maxHopsPref.get()));
        worker = new Thread(() -> runTrace(startUrl, maxHops));
        worker.start();
    }

    private void runTrace(String startUrl, int maxHops) {
        List<Hop> hops = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        String current = startUrl;
        boolean loopDetected = false;
        String error = null;

        for (int step = 0; step < maxHops; step++) {
            if (Thread.currentThread().isInterrupted()) return;
            if (!visited.add(current)) {
                loopDetected = true;
                break;
            }

            HopResult hr = probeOnce(current);
            if (hr.error != null) {
                error = hr.error;
                break;
            }
            hops.add(new Hop(hr.statusCode, current));

            if (hr.nextUrl != null && isHttp(hr.nextUrl)) {
                current = hr.nextUrl;
            } else {
                break;
            }
        }

        if (Thread.currentThread().isInterrupted()) return;

        final boolean finalLoop = loopDetected;
        final String finalError = error;
        final String resolved = hops.isEmpty() ? null : hops.get(hops.size() - 1).url;

        getActivity().runOnUiThread(() -> {
            if (getActivity().isFinishing() || getActivity().isDestroyed()) return;
            btnStart.setEnabled(true);

            if (finalError != null && hops.isEmpty()) {
                AndroidUtils.setHideableText(txtSummary, getActivity().getString(R.string.mTrace_error, finalError));
                AndroidUtils.setRoundedColor(R.color.bad, txtSummary);
                return;
            }

            int redirectCount = Math.max(0, hops.size() - 1);
            if (finalLoop) {
                AndroidUtils.setHideableText(txtSummary, getActivity().getString(R.string.mTrace_loop, redirectCount));
                AndroidUtils.setRoundedColor(R.color.bad, txtSummary);
            } else if (redirectCount == 0) {
                int code = hops.isEmpty() ? 0 : hops.get(0).code;
                AndroidUtils.setHideableText(txtSummary, getActivity().getString(R.string.mTrace_noRedirects, code));
                AndroidUtils.setRoundedColor(R.color.good, txtSummary);
            } else {
                AndroidUtils.setHideableText(txtSummary, getActivity().getString(R.string.mTrace_found, redirectCount));
                AndroidUtils.setRoundedColor(R.color.warning, txtSummary);
            }

            if (hops.size() > 1) {
                renderHops(hops);
                hopsBox.setVisibility(View.VISIBLE);
            }

            if (resolved != null && !resolved.equals(startUrl)) {
                finalResolvedUrl = resolved;
                if (autoApplyPref.get() && !getUrlData().disableUpdates) {
                    setUrl(resolved);
                } else {
                    btnApply.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void renderHops(List<Hop> hops) {
        hopsBox.removeAllViews();
        int pad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 4, getActivity().getResources().getDisplayMetrics()));
        for (int i = 0; i < hops.size(); i++) {
            Hop hop = hops.get(i);
            TextView tv = new TextView(getActivity());
            String prefix = (i + 1) + ". [" + hop.code + "] ";
            tv.setText(prefix + hop.url);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tv.setPadding(pad, pad / 2, pad, pad / 2);
            if (i > 0) {
                tv.setOnClickListener(v -> setUrl(hop.url));
            }
            hopsBox.addView(tv);
        }
    }

    private static HopResult probeOnce(String target) {
        HopResult head = request(target, "HEAD");
        if (head.error == null && head.statusCode != 405 && head.statusCode != 501 && head.statusCode != 403) {
            return head;
        }
        return request(target, "GET");
    }

    private static HopResult request(String target, String method) {
        HttpURLConnection conn = null;
        try {
            URL base = new URL(target);
            URLConnection raw = base.openConnection();
            if (!(raw instanceof HttpURLConnection httpConn)) {
                return new HopResult(0, null, "Only HTTP(S) URLs are supported");
            }
            conn = httpConn;
            conn.setRequestMethod(method);
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(HttpUtils.CONNECT_TIMEOUT);
            conn.setReadTimeout(HttpUtils.READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) URLchecker");

            int code = conn.getResponseCode();
            String location = conn.getHeaderField("Location");
            String nextUrl = null;
            if (location != null && !location.isEmpty() && code >= 300 && code < 400) {
                nextUrl = new URL(base, location).toExternalForm();
            }
            return new HopResult(code, nextUrl, null);
        } catch (IOException e) {
            return new HopResult(0, null, e.getMessage() != null ? e.getMessage() : "I/O error");
        } catch (Exception e) {
            return new HopResult(0, null, e.getMessage() != null ? e.getMessage() : "Error");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean isHttp(String url) {
        return url.regionMatches(true, 0, "http://", 0, 7)
                || url.regionMatches(true, 0, "https://", 0, 8);
    }

    private record Hop(int code, String url) {
    }

    private record HopResult(int statusCode, String nextUrl, String error) {
    }
}
