package org.openconnectivity.audit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class DataActivity extends Activity {
    private static final int CREATE_JSON = 3101;
    private static final int CREATE_CSV = 3102;
    private DbHelper db;
    private ListView list;
    private TextView summary;
    private List<Measurement> items;
    private String pendingExport = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_data);
        db = new DbHelper(this);
        list = findViewById(R.id.listData);
        summary = findViewById(R.id.tvDataSummary);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnExportJson).setOnClickListener(v -> prepareJson());
        findViewById(R.id.btnExportCsv).setOnClickListener(v -> prepareCsv());
        list.setOnItemClickListener((parent, view, position, id) -> openActions(items.get(position)));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        items = db.all();
        list.setAdapter(new MeasurementAdapter(this, items));
        summary.setText(items.size() + " records · " + db.countPending() + " pending · tap a record for options");
    }

    private void openActions(Measurement m) {
        String[] options = {"Edit record", "Open location in map app", "Delete record"};
        new AlertDialog.Builder(this).setTitle(m.displayCode() + " · " + m.operator).setItems(options, (dialog, which) -> {
            if (which == 0) {
                Intent intent = new Intent(this, FormActivity.class);
                intent.putExtra("measurement_id", m.id);
                startActivity(intent);
            } else if (which == 1) {
                Uri uri = Uri.parse("geo:" + m.latitude + "," + m.longitude + "?q=" + m.latitude + "," + m.longitude + "(" + Uri.encode(m.displayCode()) + ")");
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (Exception error) { Toast.makeText(this, "No map application is available.", Toast.LENGTH_SHORT).show(); }
            } else {
                new AlertDialog.Builder(this).setTitle("Delete record?")
                        .setMessage("The record will be deleted from the phone. Records already synchronized to the laptop will not be deleted.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (d, w) -> { db.delete(m.id); refresh(); }).show();
            }
        }).show();
    }

    private void prepareJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("format", "open-connectivity-audit-v1");
            root.put("api_version", 3);
            root.put("exported_at", AppUtils.nowIso());
            JSONArray array = new JSONArray();
            for (Measurement m : items) array.put(m.toBackupJson());
            root.put("measurements", array);
            pendingExport = root.toString(2);
            createDocument("application/json", "connectivity_audit_backup_" + System.currentTimeMillis() + ".json", CREATE_JSON);
        } catch (Exception error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void prepareCsv() {
        StringBuilder b = new StringBuilder();
        b.append("client_uuid,project_code,project_name,area_name,country,measured_at,surveyor,route_code,point_code,latitude,longitude,accuracy,operator,network_type,band,ci,pci,rsrp,rsrq,sinr,sync_status\n");
        for (Measurement m : items) {
            String[] row = {
                    m.clientUuid, m.projectCode, m.projectName, m.areaName, m.country,
                    m.measuredAt, m.surveyor, m.routeCode, m.pointCode,
                    String.valueOf(m.latitude), String.valueOf(m.longitude), String.valueOf(m.accuracy),
                    m.operator, m.networkType, m.band, m.ci,
                    m.pci == null ? "" : String.valueOf(m.pci),
                    value(m.rsrp), value(m.rsrq), value(m.sinr), m.syncStatus
            };
            for (int i = 0; i < row.length; i++) {
                if (i > 0) b.append(',');
                b.append(csv(row[i]));
            }
            b.append('\n');
        }
        pendingExport = b.toString();
        createDocument("text/csv", "connectivity_audit_" + System.currentTimeMillis() + ".csv", CREATE_CSV);
    }

    private String value(Double value) { return value == null ? "" : String.valueOf(value); }
    private String csv(String value) { return "\"" + (value == null ? "" : value).replace("\"", "\"\"") + "\""; }

    private void createDocument(String type, String name, int requestCode) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(type);
        intent.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(intent, requestCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            try (OutputStream output = getContentResolver().openOutputStream(data.getData())) {
                if (output == null) throw new IllegalStateException("Output stream is unavailable");
                output.write(pendingExport.getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "File saved.", Toast.LENGTH_SHORT).show();
            } catch (Exception error) {
                Toast.makeText(this, "Unable to save: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }
}
