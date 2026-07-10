package org.openconnectivity.audit;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class NetworkClient {
    private NetworkClient() {}

    public static JSONObject health(String serverUrl) throws Exception {
        JSONObject result = request("GET", serverUrl + "/api/v3/health", null);
        if (result.optInt("api_version", 0) != 3) {
            throw new Exception("The server responded, but API V3 was not found.");
        }
        return result;
    }

    public static JSONObject sync(String serverUrl, List<Measurement> measurements) throws Exception {
        JSONArray array = new JSONArray();
        for (Measurement measurement : measurements) array.put(measurement.toServerJson());
        JSONObject body = new JSONObject();
        body.put("api_version", 3);
        body.put("client", "open-connectivity-audit-android");
        body.put("measurements", array);
        return request("POST", serverUrl + "/api/v3/sync", body.toString());
    }

    private static JSONObject request(String method, String urlText, String body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(30000);
        connection.setUseCaches(false);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("X-Open-Connectivity-Audit-Client", "android-1.0.0");
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }

        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 400 ? connection.getInputStream() : connection.getErrorStream();
        String text = read(stream).trim();
        connection.disconnect();

        if (text.isEmpty()) text = "{}";
        if (!text.startsWith("{")) {
            String preview = text.length() > 100 ? text.substring(0, 100) : text;
            if (preview.toLowerCase().contains("<!doctype") || preview.toLowerCase().contains("<html")) {
                throw new Exception("The server returned HTML instead of API JSON. Make sure the correct dashboard is running and the IP address is correct.");
            }
            throw new Exception("The server response is not JSON. HTTP " + code + ".");
        }

        JSONObject result;
        try {
            result = new JSONObject(text);
        } catch (JSONException error) {
            throw new Exception("The server returned invalid JSON: " + error.getMessage());
        }
        if (code < 200 || code >= 300) {
            throw new Exception(result.optString("error", "Server returned HTTP status " + code));
        }
        if (!result.optBoolean("ok", false)) {
            throw new Exception(result.optString("error", "The server rejected the request"));
        }
        return result;
    }

    private static String read(InputStream input) throws Exception {
        if (input == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
        }
        return builder.toString();
    }
}
