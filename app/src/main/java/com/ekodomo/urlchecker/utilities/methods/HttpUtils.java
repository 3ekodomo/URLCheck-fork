package com.ekodomo.urlchecker.utilities.methods;

import static java.util.Collections.emptyMap;

import android.util.Pair;

import com.ekodomo.urlchecker.utilities.methods.JavaUtils.Consumer;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.Map;


/** HttpUtils class contains the method related to url. */
public class HttpUtils {
    public static final int CONNECT_TIMEOUT = 5000;
    public static final int READ_TIMEOUT = 10000;

    /** GETs an URL and returns the content as a string. */
    public static String readFromUrl(String url) throws IOException {
        return readFromUrl(url, emptyMap()).second;
    }

    /** GETs an URL and returns the content as a string. */
    public static Pair<Integer, String> readFromUrl(String url, Map<String, String> headers) throws IOException {
        URLConnection rawConn = new URL(url).openConnection();
        if (!(rawConn instanceof HttpURLConnection conn)) {
            throw new IOException("Only HTTP(S) URLs are supported");
        }
        try {
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            for (var header : headers.entrySet()) {
                conn.setRequestProperty(header.getKey(), header.getValue());
            }

            int code = conn.getResponseCode();
            InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String body = stream != null ? StreamUtils.inputStream2String(stream) : "";
            return Pair.create(code, body);
        } finally {
            conn.disconnect();
        }
    }

    /** GETs an URL and streams its lines. */
    public static void streamFromUrl(String url, Consumer<String> consumer) throws IOException {
        URLConnection rawConn = new URL(url).openConnection();
        if (!(rawConn instanceof HttpURLConnection conn)) {
            throw new IOException("Only HTTP(S) URLs are supported");
        }
        try {
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            StreamUtils.consumeLines(conn.getInputStream(), consumer);
        } finally {
            conn.disconnect();
        }
    }

}
