package org.openconnectivity.audit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

public class MainActivity extends Activity {
    private DbHelper db;
    private TextView tvTotal, tvPending, tvSynced, tvProject, tvArea, tvSurveyor, tvServer, tvStatus;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        db = new DbHelper(this);
        tvTotal = findViewById(R.id.tvTotal);
        tvPending = findViewById(R.id.tvPending);
        tvSynced = findViewById(R.id.tvSynced);
        tvProject = findViewById(R.id.tvProject);
        tvArea = findViewById(R.id.tvArea);
        tvSurveyor = findViewById(R.id.tvSurveyor);
        tvServer = findViewById(R.id.tvServer);
        tvStatus = findViewById(R.id.tvStatus);

        findViewById(R.id.btnAdd).setOnClickListener(v -> openForm());
        findViewById(R.id.btnData).setOnClickListener(v -> startActivity(new Intent(this, DataActivity.class)));
        findViewById(R.id.btnMap).setOnClickListener(v -> startActivity(new Intent(this, MapActivity.class)));
        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnSync).setOnClickListener(v -> prepareSync());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private boolean settingsReady() {
        return !AppUtils.pref(this, AppUtils.KEY_PROJECT_NAME, "").isEmpty()
                && !AppUtils.pref(this, AppUtils.KEY_AREA_NAME, "").isEmpty()
                && !AppUtils.pref(this, AppUtils.KEY_SURVEYOR, "").isEmpty();
    }

    private void openForm() {
        if (!settingsReady()) {
            Toast.makeText(this, "Configure the project and surveyor first.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        startActivity(new Intent(this, FormActivity.class));
    }

    private void refresh() {
        tvTotal.setText(String.valueOf(db.countAll()));
        tvPending.setText(String.valueOf(db.countPending()));
        tvSynced.setText(String.valueOf(db.countSynced()));
        String code = AppUtils.pref(this, AppUtils.KEY_PROJECT_CODE, "DEFAULT");
        String project = AppUtils.pref(this, AppUtils.KEY_PROJECT_NAME, "Not configured");
        String area = AppUtils.pref(this, AppUtils.KEY_AREA_NAME, "Survey area not configured");
        String country = AppUtils.pref(this, AppUtils.KEY_COUNTRY, "");
        String surveyor = AppUtils.pref(this, AppUtils.KEY_SURVEYOR, "");
        String server = AppUtils.pref(this, AppUtils.KEY_SERVER, "http://192.168.137.1:5000");
        tvProject.setText(code + " · " + project);
        tvArea.setText(area + (country.isEmpty() ? "" : " · " + country));
        tvSurveyor.setText(surveyor.isEmpty() ? "Surveyor: not configured" : "Surveyor: " + surveyor);
        tvServer.setText("API V3 server: " + server);
    }

    private void prepareSync() {
        String server = AppUtils.normalizeServerUrl(AppUtils.pref(this, AppUtils.KEY_SERVER, ""));
        if (server.isEmpty()) {
            Toast.makeText(this, "Configure the server address first.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        List<Measurement> pending = db.pending(500);
        if (pending.isEmpty()) {
            Toast.makeText(this, "There are no pending records to synchronize.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Sync data to laptop")
                .setMessage("The app will check API V3 and send " + pending.size() + " records to:\n" + server)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Sync", (d, w) -> executeSync(server, pending))
                .show();
    }

    private void executeSync(String server, List<Measurement> pending) {
        ProgressDialog progress = new ProgressDialog(this);
        progress.setTitle("Synchronizing data");
        progress.setMessage("Checking server...");
        progress.setCancelable(false);
        progress.show();
        tvStatus.setText("Connecting to dashboard...");

        new Thread(() -> {
            try {
                NetworkClient.health(server);
                runOnUiThread(() -> progress.setMessage("Sending " + pending.size() + " records..."));
                JSONObject response = NetworkClient.sync(server, pending);
                JSONArray results = response.optJSONArray("results");
                if (results == null) throw new Exception("The server did not return synchronization results.");
                int success = 0;
                int failed = 0;
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject(i);
                    String uuid = item.optString("client_uuid");
                    String status = item.optString("status");
                    if (status.equals("accepted") || status.equals("duplicate") || status.equals("updated")) {
                        db.markSynced(uuid, AppUtils.nowIso());
                        success++;
                    } else {
                        db.markFailed(uuid);
                        failed++;
                    }
                }
                int ok = success;
                int bad = failed;
                runOnUiThread(() -> {
                    progress.dismiss();
                    refresh();
                    tvStatus.setText("Synchronization complete. Successful: " + ok + ", failed: " + bad + ".");
                    new AlertDialog.Builder(this)
                            .setTitle("Synchronization complete")
                            .setMessage("Accepted, updated, or safe duplicate: " + ok + "\nFailed: " + bad + "\n\nRecords remain stored on the phone as a backup.")
                            .setPositiveButton("OK", null).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    tvStatus.setText("Synchronization failed: " + error.getMessage());
                    new AlertDialog.Builder(this)
                            .setTitle("Unable to synchronize")
                            .setMessage(error.getMessage() + "\n\nMake sure the phone is connected to the laptop hotspot or LAN, the dashboard is running, the IP address is correct, and the firewall allows Python.")
                            .setPositiveButton("OK", null).show();
                });
            }
        }).start();
    }
}
