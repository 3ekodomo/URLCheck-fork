package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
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
import com.ekodomo.urlchecker.utilities.methods.HttpUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;

/**
 * Fetches page metadata (title, description, content type/size, canonical URL) and inspects
 * the HTTPS TLS certificate (issuer and expiry) without opening a browser.
 */
public class PreviewModule extends AModuleData {

    public static BoolPref AUTO_PREF(Context cntx) {
        return new BoolPref("preview_auto", false, cntx);
    }

    public static BoolPref SHOW_DESC_PREF(Context cntx) {
        return new BoolPref("preview_show_desc", true, cntx);
    }

    public static BoolPref SHOW_SSL_PREF(Context cntx) {
        return new BoolPref("preview_show_ssl", true, cntx);
    }

    @Override
    public String getId() {
        return "pagePreview";
    }

    @Override
    public int getName() {
        return R.string.mPreview_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new PreviewDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new PreviewConfig(cntx);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) PreviewDialog.AUTOMATIONS;
    }
}

class PreviewConfig extends AModuleConfig {

    public PreviewConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_page_preview;
    }

    @Override
    public void onInitialize(View views) {
        PreviewModule.AUTO_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.preview_auto));
        PreviewModule.SHOW_DESC_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.preview_show_desc));
        PreviewModule.SHOW_SSL_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.preview_show_ssl));
    }
}

class PreviewDialog extends AModuleDialog {

    private static final int MAX_HTML_BYTES = 64 * 1024;
    private static final long EXPIRY_SOON_MS = 14L * 24 * 60 * 60 * 1000;

    private static final Pattern TITLE_PATTERN = Pattern.compile(
            "<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern META_TAG_PATTERN = Pattern.compile(
            "<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern LINK_TAG_PATTERN = Pattern.compile(
            "<link\\b[^>]*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ATTR_PATTERN = Pattern.compile(
            "([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))");
    private static final Pattern NUM_ENTITY_PATTERN = Pattern.compile("&#(x?[0-9a-fA-F]+);");

    static final List<AutomationRules.Automation<PreviewDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("fetchPreview", R.string.auto_fetchPreview, PreviewDialog::fetch)
    );

    private final BoolPref autoPref;
    private final BoolPref showDescPref;
    private final BoolPref showSslPref;

    private Button btnFetch;
    private TextView txtStatus;
    private TextView txtTitle;
    private TextView txtDesc;
    private TextView txtMeta;
    private TextView txtSsl;
    private Button btnCanonical;

    private Thread worker;
    private String canonicalUrl;

    public PreviewDialog(MainDialog dialog) {
        super(dialog);
        autoPref = PreviewModule.AUTO_PREF(dialog);
        showDescPref = PreviewModule.SHOW_DESC_PREF(dialog);
        showSslPref = PreviewModule.SHOW_SSL_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_page_preview;
    }

    @Override
    public void onInitialize(View views) {
        btnFetch = views.findViewById(R.id.btn_preview_fetch);
        txtStatus = views.findViewById(R.id.txt_preview_status);
        txtTitle = views.findViewById(R.id.txt_preview_title);
        txtDesc = views.findViewById(R.id.txt_preview_desc);
        txtMeta = views.findViewById(R.id.txt_preview_meta);
        txtSsl = views.findViewById(R.id.txt_preview_ssl);
        btnCanonical = views.findViewById(R.id.btn_preview_canonical);

        btnFetch.setOnClickListener(v -> fetch());
        btnCanonical.setOnClickListener(v -> {
            if (canonicalUrl != null) setUrl(canonicalUrl);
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
        canonicalUrl = null;
        btnFetch.setEnabled(true);
        btnFetch.setText(R.string.mPreview_fetch);
        AndroidUtils.setHideableText(txtStatus, null);
        AndroidUtils.setHideableText(txtTitle, null);
        AndroidUtils.setHideableText(txtDesc, null);
        AndroidUtils.setHideableText(txtMeta, null);
        AndroidUtils.setHideableText(txtSsl, null);
        AndroidUtils.clearRoundedColor(txtMeta);
        AndroidUtils.clearRoundedColor(txtSsl);
        btnCanonical.setVisibility(View.GONE);

        boolean http = urlData.url != null && (urlData.url.regionMatches(true, 0, "http://", 0, 7)
                || urlData.url.regionMatches(true, 0, "https://", 0, 8));
        setVisibility(http);

        if (http && autoPref.get()) {
            fetch();
        }
    }

    public void fetch() {
        String target = getUrl();
        if (target == null || target.isEmpty()) return;

        if (worker != null) worker.interrupt();
        btnFetch.setEnabled(false);
        btnFetch.setText(R.string.mPreview_refetch);
        AndroidUtils.setHideableText(txtStatus, getActivity().getString(R.string.mPreview_loading));

        worker = new Thread(() -> runFetch(target));
        worker.start();
    }

    private void runFetch(String target) {
        PreviewResult result = new PreviewResult();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(target);
            URLConnection raw = url.openConnection();
            if (!(raw instanceof HttpURLConnection httpConn)) {
                throw new IOException("Only HTTP(S) URLs are supported");
            }
            conn = httpConn;
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(HttpUtils.CONNECT_TIMEOUT);
            conn.setReadTimeout(HttpUtils.READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) URLchecker");
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8");

            result.statusCode = conn.getResponseCode();
            result.contentType = conn.getContentType();
            result.contentLength = parseContentLength(conn);

            if (showSslPref.get() && conn instanceof HttpsURLConnection httpsConn) {
                try {
                    Certificate[] certs = httpsConn.getServerCertificates();
                    if (certs != null && certs.length > 0 && certs[0] instanceof X509Certificate x509) {
                        String issuer = extractCn(x509.getIssuerX500Principal().getName());
                        Date notAfter = x509.getNotAfter();
                        long remaining = notAfter.getTime() - System.currentTimeMillis();
                        String dateStr = DateFormat.getDateInstance(DateFormat.MEDIUM).format(notAfter);
                        result.sslSummary = getActivity().getString(R.string.mPreview_sslInfo, issuer, dateStr);
                        result.sslWarning = remaining < EXPIRY_SOON_MS;
                    }
                } catch (Exception ignored) {
                }
            }

            String ctLower = result.contentType != null ? result.contentType.toLowerCase(Locale.ROOT) : "";
            boolean isHtml = ctLower.contains("text/html") || ctLower.contains("application/xhtml");
            result.isDownloadable = !isHtml && !ctLower.isEmpty() && !ctLower.startsWith("text/plain");
            result.isDangerousFile = ctLower.contains("android.package-archive")
                    || ctLower.contains("x-msdownload")
                    || ctLower.contains("x-executable");

            if (isHtml && result.statusCode >= 200 && result.statusCode < 400) {
                String html = readLimited(conn.getInputStream(), MAX_HTML_BYTES);
                parseHtml(html, target, result);
            }
        } catch (Exception e) {
            result.error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        } finally {
            if (conn != null) conn.disconnect();
        }

        if (Thread.currentThread().isInterrupted()) return;

        getActivity().runOnUiThread(() -> {
            if (getActivity().isFinishing() || getActivity().isDestroyed()) return;
            btnFetch.setEnabled(true);

            if (result.error != null) {
                AndroidUtils.setHideableText(txtStatus, getActivity().getString(R.string.mPreview_error, result.error));
                return;
            }

            AndroidUtils.setHideableText(txtStatus, "HTTP " + result.statusCode);
            AndroidUtils.setHideableText(txtTitle, result.title);
            AndroidUtils.setHideableText(txtDesc, showDescPref.get() ? result.description : null);

            String metaText = formatMeta(result);
            AndroidUtils.setHideableText(txtMeta, metaText);
            if (metaText != null) {
                if (result.isDangerousFile) {
                    AndroidUtils.setRoundedColor(R.color.bad, txtMeta);
                } else if (result.isDownloadable) {
                    AndroidUtils.setRoundedColor(R.color.warning, txtMeta);
                } else {
                    AndroidUtils.clearRoundedColor(txtMeta);
                }
            }

            if (result.sslSummary != null) {
                AndroidUtils.setHideableText(txtSsl, result.sslSummary);
                AndroidUtils.setRoundedColor(result.sslWarning ? R.color.warning : R.color.good, txtSsl);
            }

            if (result.canonicalUrl != null && !result.canonicalUrl.equals(target)
                    && (result.canonicalUrl.regionMatches(true, 0, "http://", 0, 7)
                    || result.canonicalUrl.regionMatches(true, 0, "https://", 0, 8))) {
                canonicalUrl = result.canonicalUrl;
                btnCanonical.setVisibility(View.VISIBLE);
            }
        });
    }

    private String formatMeta(PreviewResult result) {
        if (result.contentType == null && result.contentLength <= 0) return null;
        String mime = result.contentType != null ? result.contentType.split(";")[0].trim() : "";
        String size = result.contentLength > 0 ? formatBytes(result.contentLength) : null;
        if (!mime.isEmpty() && size != null) {
            return getActivity().getString(R.string.mPreview_metaTypeSize, mime, size);
        } else if (!mime.isEmpty()) {
            return mime;
        } else if (size != null) {
            return size;
        }
        return null;
    }

    private static long parseContentLength(HttpURLConnection conn) {
        String header = conn.getHeaderField("Content-Length");
        if (header != null) {
            try {
                return Long.parseLong(header.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return conn.getContentLength();
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    private static String readLimited(InputStream in, int limit) throws IOException {
        if (in == null) return "";
        try (in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while (total < limit && (n = in.read(buf, 0, Math.min(buf.length, limit - total))) != -1) {
                out.write(buf, 0, n);
                total += n;
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static void parseHtml(String html, String baseUrl, PreviewResult result) {
        String ogTitle = null;
        String ogDesc = null;
        String metaDesc = null;

        Matcher metaMatcher = META_TAG_PATTERN.matcher(html);
        while (metaMatcher.find()) {
            String tag = metaMatcher.group();
            String prop = getAttr(tag, "property");
            String name = getAttr(tag, "name");
            String content = getAttr(tag, "content");
            if (content == null || content.isEmpty()) continue;

            if ("og:title".equalsIgnoreCase(prop) && ogTitle == null) {
                ogTitle = decodeEntities(content).trim();
            } else if ("og:description".equalsIgnoreCase(prop) && ogDesc == null) {
                ogDesc = decodeEntities(content).trim();
            } else if ("description".equalsIgnoreCase(name) && metaDesc == null) {
                metaDesc = decodeEntities(content).trim();
            }
        }

        if (ogTitle != null && !ogTitle.isEmpty()) {
            result.title = ogTitle;
        } else {
            Matcher titleMatcher = TITLE_PATTERN.matcher(html);
            if (titleMatcher.find()) {
                String raw = titleMatcher.group(1);
                if (raw != null) {
                    result.title = decodeEntities(raw.replaceAll("\\s+", " ")).trim();
                }
            }
        }

        result.description = ogDesc != null && !ogDesc.isEmpty() ? ogDesc : metaDesc;

        Matcher linkMatcher = LINK_TAG_PATTERN.matcher(html);
        while (linkMatcher.find()) {
            String tag = linkMatcher.group();
            String rel = getAttr(tag, "rel");
            if ("canonical".equalsIgnoreCase(rel)) {
                String href = getAttr(tag, "href");
                if (href != null && !href.isEmpty()) {
                    try {
                        result.canonicalUrl = new URL(new URL(baseUrl), decodeEntities(href).trim()).toExternalForm();
                    } catch (Exception ignored) {
                    }
                    break;
                }
            }
        }
    }

    private static String getAttr(String tag, String attrName) {
        Matcher m = ATTR_PATTERN.matcher(tag);
        while (m.find()) {
            if (attrName.equalsIgnoreCase(m.group(1))) {
                if (m.group(2) != null) return m.group(2);
                if (m.group(3) != null) return m.group(3);
                if (m.group(4) != null) return m.group(4);
            }
        }
        return null;
    }

    private static String decodeEntities(String text) {
        if (text == null || text.indexOf('&') == -1) return text;
        String s = text.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ");
        Matcher m = NUM_ENTITY_PATTERN.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String code = m.group(1);
            try {
                int cp = code.startsWith("x") || code.startsWith("X")
                        ? Integer.parseInt(code.substring(1), 16)
                        : Integer.parseInt(code, 10);
                if (Character.isValidCodePoint(cp)) {
                    m.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(cp))));
                }
            } catch (Exception ignored) {
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String extractCn(String dn) {
        if (dn == null) return "Unknown";
        for (String part : dn.split(",")) {
            String trimmed = part.trim();
            if (trimmed.regionMatches(true, 0, "CN=", 0, 3)) {
                return trimmed.substring(3).trim();
            }
        }
        for (String part : dn.split(",")) {
            String trimmed = part.trim();
            if (trimmed.regionMatches(true, 0, "O=", 0, 2)) {
                return trimmed.substring(2).trim();
            }
        }
        return dn;
    }

    private static class PreviewResult {
        int statusCode;
        String contentType;
        long contentLength = -1;
        String title;
        String description;
        String canonicalUrl;
        String sslSummary;
        boolean sslWarning;
        boolean isDownloadable;
        boolean isDangerousFile;
        String error;
    }
}
