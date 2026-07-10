package org.openconnectivity.audit;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

public class SettingsActivity extends Activity {
    private EditText projectCode, projectName, areaName, country, surveyor, server;
    private TextView result;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);
        projectCode = findViewById(R.id.etProjectCode);
        projectName = findViewById(R.id.etProjectName);
        areaName = findViewById(R.id.etAreaName);
        country = findViewById(R.id.etCountry);
        surveyor = findViewById(R.id.etDefaultSurveyor);
        server = findViewById(R.id.etServerUrl);
        result = findViewById(R.id.tvTestResult);

        projectCode.setText(AppUtils.pref(this, AppUtils.KEY_PROJECT_CODE, "DEFAULT"));
        projectName.setText(AppUtils.pref(this, AppUtils.KEY_PROJECT_NAME, "Connectivity Survey"));
        areaName.setText(AppUtils.pref(this, AppUtils.KEY_AREA_NAME, "Survey Area"));
        country.setText(AppUtils.pref(this, AppUtils.KEY_COUNTRY, ""));
        surveyor.setText(AppUtils.pref(this, AppUtils.KEY_SURVEYOR, ""));
        server.setText(AppUtils.pref(this, AppUtils.KEY_SERVER, "http://192.168.137.1:5000"));

        findViewById(R.id.btnSaveSettings).setOnClickListener(v -> save());
        findViewById(R.id.btnSettingsBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnTestServer).setOnClickListener(v -> test());
    }

    private void save() {
        String code = AppUtils.normalizeCode(projectCode.getText().toString(), "DEFAULT");
        String name = projectName.getText().toString().trim();
        String area = areaName.getText().toString().trim();
        String region = country.getText().toString().trim();
        String person = surveyor.getText().toString().trim();
        String url = AppUtils.normalizeServerUrl(server.getText().toString());
        if (name.isEmpty()) { Toast.makeText(this, "Project name is required.", Toast.LENGTH_LONG).show(); return; }
        if (area.isEmpty()) { Toast.makeText(this, "Survey area is required.", Toast.LENGTH_LONG).show(); return; }
        if (person.isEmpty()) { Toast.makeText(this, "Surveyor name is required.", Toast.LENGTH_LONG).show(); return; }
        AppUtils.prefs(this).edit()
                .putString(AppUtils.KEY_PROJECT_CODE, code)
                .putString(AppUtils.KEY_PROJECT_NAME, name)
                .putString(AppUtils.KEY_AREA_NAME, area)
                .putString(AppUtils.KEY_COUNTRY, region)
                .putString(AppUtils.KEY_SURVEYOR, person)
                .putString(AppUtils.KEY_SERVER, url)
                .apply();
        Toast.makeText(this, "Settings saved.", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void test() {
        String url = AppUtils.normalizeServerUrl(server.getText().toString());
        if (url.isEmpty()) { result.setText("Enter the server address."); return; }
        result.setText("Testing API V3...");
        new Thread(() -> {
            try {
                JSONObject response = NetworkClient.health(url);
                String serverName = response.optString("name", "Open Connectivity Audit");
                runOnUiThread(() -> result.setText("Connected to " + serverName + " · laptop records: " + response.optInt("total", 0)));
            } catch (Exception error) {
                runOnUiThread(() -> result.setText("Failed: " + error.getMessage()));
            }
        }).start();
    }
}
