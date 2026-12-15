package com.ekodomo.urlchecker.utilities.wrappers;

import static com.ekodomo.urlchecker.utilities.methods.JavaUtils.sUTF_8;

import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.StreamUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.UnsupportedEncodingException;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Map;

import java.net.HttpURLConnection;
import java.net.URLConnection;

/** Wrapper of HttpURLConnection with some util methods */
public interface Connection {

    int CONNECT_TIMEOUT = 5000;
    int READ_TIMEOUT = 10000;

    /** Initializes a new connection to a specific url */
    static Request to(String url) {
        return new Request(url);
    }

    class Request {
        private HttpURLConnection connection = null;

        private Request(String url) {
            try {
                URLConnection rawConn = new URL(url).openConnection();
                if (!(rawConn instanceof HttpURLConnection httpConn)) {
                    AndroidUtils.assertError("Only HTTP(S) URLs are supported");
                    return;
                }
                connection = httpConn;
            } catch (IOException e) {
                AndroidUtils.assertError("Unable to create a connection", e);
                return;
            }
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
        }

        /** Adds a header to the connection */
        public Request addHeader(String header, String value) {
            if (connection == null) return this;
            connection.setRequestProperty(header, value);
            return this;
        }

        /** Marks this request as accepting json */
        public Request acceptJson() {
            if (connection != null) connection.setRequestProperty("accept", "application/json");
            return this;
        }

        /** Connects and posts a string as body */
        public Response postString(String body) {
            if (connection == null) return new Response(null);

            connection.setDoOutput(true);
            try (var writer = new OutputStreamWriter(connection.getOutputStream())) {
                writer.write(body);
                writer.flush();
            } catch (IOException e) {
                AndroidUtils.assertError("Unable to post string", e);
                connection = null;
            }
            return new Response(connection);
        }

        /** Connects and posts a json string as body */
        public Response postJSONString(String jsonString) {
            if (connection == null) return new Response(null);
            connection.setRequestProperty("Content-Type", "application/json");
            return postString(jsonString);
        }

        /** Connects and posts a key=value collection as body */
        public Response postFormUrlEncoded(Map<String, String> form) {
            if (connection == null) return new Response(null);

            addHeader("content-type", "application/x-www-form-urlencoded");

            try {
                var body = new StringBuilder();
                for (var param : form.entrySet()) {
                    if (body.length() != 0) body.append('&');
                    body.append(URLEncoder.encode(param.getKey(), sUTF_8));
                    body.append('=');
                    body.append(URLEncoder.encode(param.getValue(), sUTF_8));
                }
                return postString(body.toString());
            } catch (UnsupportedEncodingException e) {
                AndroidUtils.assertError("Unable to get a connection status code", e);
                return new Response(null);
            }
        }

        /** Performs the connection */
        public Response connect() {
            if (connection == null) return new Response(null);
            try {
                connection.connect();
                return new Response(connection);
            } catch (IOException e) {
                AndroidUtils.assertError("Unable to connect", e);
                return new Response(null);
            }
        }
    }

    class Response {
        private HttpURLConnection connection;
        private int cachedStatusCode = Integer.MIN_VALUE;

        private Response(HttpURLConnection connection) {
            this.connection = connection;
        }

        /** Returns the status code, or -1 if something failed */
        public int getStatusCode() {
            if (cachedStatusCode != Integer.MIN_VALUE) return cachedStatusCode;
            if (connection == null) return -1;

            try {
                cachedStatusCode = connection.getResponseCode();
                return cachedStatusCode;
            } catch (IOException e) {
                AndroidUtils.assertError("Unable to get a connection status code", e);
                connection.disconnect();
                connection = null;
                cachedStatusCode = -1;
                return -1;
            }
        }

        /** Returns the result as string, or null if something failed */
        public String getResultAsString() {
            if (connection == null) return null;

            try {
                InputStream stream = getStream();
                return stream != null ? StreamUtils.inputStream2String(stream) : "";
            } catch (IOException e) {
                AndroidUtils.assertError("Unable to get a connection result", e);
                return null;
            } finally {
                connection.disconnect();
                connection = null;
            }
        }

        /** Returns the result as json, or null if something failed */
        public JSONObject getResultAsJson() {
            var string = getResultAsString();
            if (string == null) return null;
            try {
                return new JSONObject(string);
            } catch (JSONException e) {
                AndroidUtils.assertError("Unable to parse a connection result as json", e);
                return null;
            }
        }

        private InputStream getStream() throws IOException {
            int code = getStatusCode();
            return code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
        }
    }
}
