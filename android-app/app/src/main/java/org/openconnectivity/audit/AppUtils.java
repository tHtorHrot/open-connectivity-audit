package org.openconnectivity.audit;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

public final class AppUtils {
    public static final String PREFS = "open_connectivity_audit_prefs";
    public static final String KEY_PROJECT_CODE = "project_code";
    public static final String KEY_PROJECT_NAME = "project_name";
    public static final String KEY_AREA_NAME = "area_name";
    public static final String KEY_COUNTRY = "country";
    public static final String KEY_SURVEYOR = "surveyor";
    public static final String KEY_SERVER = "server_url";

    public static final String[] NETWORK_CODES = {
            "", "NO_SERVICE", "EMERGENCY_ONLY", "2G", "3G",
            "4G_LTE", "4G_LTE_A", "5G_NSA", "5G_SA", "UNKNOWN"
    };
    public static final String[] NETWORK_LABELS = {
            "Select network technology", "No service", "Emergency only",
            "2G / GSM", "3G / UMTS", "4G / LTE", "4G+ / LTE-A",
            "5G NSA", "5G SA", "Unknown"
    };

    private AppUtils() {}

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String pref(Context context, String key, String fallback) {
        return prefs(context).getString(key, fallback);
    }

    public static String nowIso() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return format.format(new Date());
    }

    public static String displayDateTime(String iso) {
        if (iso == null || iso.isEmpty()) return "Time unavailable";
        return "Measurement time: " + iso.replace('T', ' ');
    }

    public static String newUuid() {
        return UUID.randomUUID().toString();
    }

    public static Double parseDoubleNullable(String raw) {
        String value = raw == null ? "" : raw.trim().replace(',', '.');
        return value.isEmpty() ? null : Double.parseDouble(value);
    }

    public static Integer parseIntNullable(String raw) {
        String value = raw == null ? "" : raw.trim();
        return value.isEmpty() ? null : Integer.parseInt(value);
    }

    public static void setupSpinner(Context context, Spinner spinner, String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    public static String networkCode(Spinner spinner) {
        int index = spinner.getSelectedItemPosition();
        return index >= 0 && index < NETWORK_CODES.length ? NETWORK_CODES[index] : "";
    }

    public static void selectNetwork(Spinner spinner, String code) {
        for (int index = 0; index < NETWORK_CODES.length; index++) {
            if (NETWORK_CODES[index].equals(code)) {
                spinner.setSelection(index);
                return;
            }
        }
        spinner.setSelection(NETWORK_CODES.length - 1);
    }

    public static String networkLabel(String code) {
        for (int index = 0; index < NETWORK_CODES.length; index++) {
            if (NETWORK_CODES[index].equals(code)) return NETWORK_LABELS[index];
        }
        return code == null || code.isEmpty() ? "-" : code;
    }

    public static boolean noService(String networkCode) {
        return "NO_SERVICE".equals(networkCode) || "EMERGENCY_ONLY".equals(networkCode);
    }

    public static boolean requiresRadioMetrics(String networkCode) {
        return "4G_LTE".equals(networkCode) || "4G_LTE_A".equals(networkCode)
                || "5G_NSA".equals(networkCode) || "5G_SA".equals(networkCode);
    }

    public static String normalizeCode(String raw, String fallback) {
        String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9_-]+", "-")
                .replaceAll("^[-_]+|[-_]+$", "");
        return value.isEmpty() ? fallback : value;
    }

    public static String normalizeServerUrl(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        if (!value.isEmpty() && !value.startsWith("http://") && !value.startsWith("https://")) {
            value = "http://" + value;
        }
        return value;
    }
}
