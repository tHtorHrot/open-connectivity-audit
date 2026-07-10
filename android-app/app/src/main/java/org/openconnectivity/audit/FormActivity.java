package org.openconnectivity.audit;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class FormActivity extends Activity implements LocationListener {
    private static final int REQ_LOCATION = 701;
    private DbHelper db;
    private LocationManager locationManager;
    private Location bestLocation;
    private long editId = -1;
    private String measuredAt;
    private Measurement editing;

    private EditText etSurveyor, etRoute, etPoint, etLatitude, etLongitude, etAccuracy;
    private EditText etOperator, etBand, etCi, etPci, etRsrp, etRsrq, etSinr;
    private Spinner spNetwork;
    private TextView tvGpsStatus, tvMeasuredAt, tvTitle, tvNetworkHint, tvProjectInfo;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_form);
        db = new DbHelper(this);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        bindViews();
        AppUtils.setupSpinner(this, spNetwork, AppUtils.NETWORK_LABELS);
        measuredAt = AppUtils.nowIso();
        updateMeasuredAt();
        fillProjectInfo(null);
        etSurveyor.setText(AppUtils.pref(this, AppUtils.KEY_SURVEYOR, ""));
        editId = getIntent().getLongExtra("measurement_id", -1);
        if (editId > 0) load(editId);

        findViewById(R.id.btnGps).setOnClickListener(v -> requestGps());
        findViewById(R.id.btnUseNow).setOnClickListener(v -> {
            measuredAt = AppUtils.nowIso();
            updateMeasuredAt();
        });
        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        findViewById(R.id.btnCancel).setOnClickListener(v -> finish());

        spNetwork.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { updateNetworkFields(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void bindViews() {
        tvTitle = findViewById(R.id.tvFormTitle);
        tvProjectInfo = findViewById(R.id.tvProjectInfo);
        tvGpsStatus = findViewById(R.id.tvGpsStatus);
        tvMeasuredAt = findViewById(R.id.tvMeasuredAt);
        tvNetworkHint = findViewById(R.id.tvNetworkHint);
        etSurveyor = findViewById(R.id.etSurveyor);
        etRoute = findViewById(R.id.etRoute);
        etPoint = findViewById(R.id.etPoint);
        etLatitude = findViewById(R.id.etLatitude);
        etLongitude = findViewById(R.id.etLongitude);
        etAccuracy = findViewById(R.id.etAccuracy);
        etOperator = findViewById(R.id.etOperator);
        spNetwork = findViewById(R.id.spNetwork);
        etBand = findViewById(R.id.etBand);
        etCi = findViewById(R.id.etCi);
        etPci = findViewById(R.id.etPci);
        etRsrp = findViewById(R.id.etRsrp);
        etRsrq = findViewById(R.id.etRsrq);
        etSinr = findViewById(R.id.etSinr);
    }

    private void fillProjectInfo(Measurement measurement) {
        String code = measurement == null ? AppUtils.pref(this, AppUtils.KEY_PROJECT_CODE, "DEFAULT") : measurement.projectCode;
        String name = measurement == null ? AppUtils.pref(this, AppUtils.KEY_PROJECT_NAME, "Connectivity Survey") : measurement.projectName;
        String area = measurement == null ? AppUtils.pref(this, AppUtils.KEY_AREA_NAME, "Survey Area") : measurement.areaName;
        String country = measurement == null ? AppUtils.pref(this, AppUtils.KEY_COUNTRY, "") : measurement.country;
        tvProjectInfo.setText(code + " · " + name + "\n" + area + (country.isEmpty() ? "" : " · " + country));
    }

    private void updateMeasuredAt() {
        tvMeasuredAt.setText(AppUtils.displayDateTime(measuredAt));
    }

    private void updateNetworkFields() {
        String network = AppUtils.networkCode(spNetwork);
        boolean noService = AppUtils.noService(network);
        boolean required = AppUtils.requiresRadioMetrics(network);
        EditText[] fields = {etBand, etCi, etPci, etRsrp, etRsrq, etSinr};
        for (EditText field : fields) {
            field.setEnabled(!noService);
            field.setAlpha(noService ? 0.45f : 1f);
            if (noService) field.setText("");
        }
        if (noService) {
            tvNetworkHint.setText("Blindspot mode: radio metrics are cleared.");
        } else if (required) {
            tvNetworkHint.setText("Band, CI/NCI, PCI, RSRP, RSRQ, and SINR/SNR are required for 4G/5G.");
        } else {
            tvNetworkHint.setText("For 2G/3G, enter only the available radio metrics.");
        }
    }

    private void requestGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        startLocation();
    }

    private void startLocation() {
        boolean gps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean network = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        if (!gps && !network) {
            new AlertDialog.Builder(this)
                    .setTitle("Location is disabled")
                    .setMessage("Enable Location/GPS and try again.")
                    .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        tvGpsStatus.setText("Searching for GPS. Stand still in an open area...");
        bestLocation = null;
        try {
            if (gps) locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this);
            if (network) locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 0f, this);
            Location a = gps ? locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) : null;
            Location b = network ? locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) : null;
            consider(a);
            consider(b);
        } catch (SecurityException error) {
            tvGpsStatus.setText("Location permission is unavailable.");
        }
    }

    @Override public void onLocationChanged(Location location) { consider(location); }

    private void consider(Location location) {
        if (location == null) return;
        if (bestLocation == null || location.getAccuracy() < bestLocation.getAccuracy() || location.getTime() > bestLocation.getTime() + 10000) {
            bestLocation = location;
        }
        etLatitude.setText(String.format(Locale.US, "%.7f", bestLocation.getLatitude()));
        etLongitude.setText(String.format(Locale.US, "%.7f", bestLocation.getLongitude()));
        etAccuracy.setText(String.format(Locale.US, "%.1f", bestLocation.getAccuracy()));
        String quality = bestLocation.getAccuracy() <= 10 ? "good" : bestLocation.getAccuracy() <= 25 ? "fair" : "low accuracy";
        tvGpsStatus.setText("Location found. Accuracy ±" + String.format(Locale.US, "%.1f", bestLocation.getAccuracy()) + " m (" + quality + ").");
        if (bestLocation.getAccuracy() <= 10) stopLocation();
    }

    private void stopLocation() {
        try { locationManager.removeUpdates(this); } catch (SecurityException ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) {
            boolean granted = false;
            for (int result : grantResults) if (result == PackageManager.PERMISSION_GRANTED) granted = true;
            if (granted) startLocation();
            else new AlertDialog.Builder(this)
                    .setTitle("Location permission denied")
                    .setMessage("Open Settings > Apps > Open Connectivity Audit > Permissions > Location, then enable precise location.")
                    .setPositiveButton("OK", null).show();
        }
    }

    private void save() {
        try {
            String projectCode = editing == null
                    ? AppUtils.normalizeCode(AppUtils.pref(this, AppUtils.KEY_PROJECT_CODE, "DEFAULT"), "DEFAULT")
                    : editing.projectCode;
            String projectName = editing == null ? AppUtils.pref(this, AppUtils.KEY_PROJECT_NAME, "") : editing.projectName;
            String areaName = editing == null ? AppUtils.pref(this, AppUtils.KEY_AREA_NAME, "") : editing.areaName;
            String country = editing == null ? AppUtils.pref(this, AppUtils.KEY_COUNTRY, "") : editing.country;
            String surveyor = text(etSurveyor);
            String route = AppUtils.normalizeCode(text(etRoute), "");
            String point = AppUtils.normalizeCode(text(etPoint), "");
            String operator = text(etOperator);
            String network = AppUtils.networkCode(spNetwork);

            if (projectName.isEmpty()) throw new IllegalArgumentException("Configure the project name first.");
            if (areaName.isEmpty()) throw new IllegalArgumentException("Configure the survey area first.");
            if (surveyor.isEmpty()) throw new IllegalArgumentException("Surveyor name is required.");
            if (route.isEmpty()) throw new IllegalArgumentException("Route code is required.");
            if (point.isEmpty()) throw new IllegalArgumentException("Point code is required.");
            if (operator.isEmpty()) throw new IllegalArgumentException("Mobile operator is required.");
            if (network.isEmpty()) throw new IllegalArgumentException("Select network technology.");

            Double latitude = AppUtils.parseDoubleNullable(text(etLatitude));
            Double longitude = AppUtils.parseDoubleNullable(text(etLongitude));
            Double accuracy = AppUtils.parseDoubleNullable(text(etAccuracy));
            if (latitude == null || latitude < -90 || latitude > 90) throw new IllegalArgumentException("Capture a valid GPS position.");
            if (longitude == null || longitude < -180 || longitude > 180) throw new IllegalArgumentException("Longitude is invalid.");
            if (accuracy == null || accuracy <= 0 || accuracy > 10000) throw new IllegalArgumentException("GPS accuracy is invalid.");

            boolean noService = AppUtils.noService(network);
            boolean metricsRequired = AppUtils.requiresRadioMetrics(network);
            String band = noService ? "" : text(etBand);
            String ci = noService ? "" : text(etCi);
            Integer pci = noService ? null : AppUtils.parseIntNullable(text(etPci));
            Double rsrp = noService ? null : AppUtils.parseDoubleNullable(text(etRsrp));
            Double rsrq = noService ? null : AppUtils.parseDoubleNullable(text(etRsrq));
            Double sinr = noService ? null : AppUtils.parseDoubleNullable(text(etSinr));

            if (metricsRequired) {
                if (band.isEmpty()) throw new IllegalArgumentException("Band is required for 4G/5G.");
                if (ci.isEmpty()) throw new IllegalArgumentException("CI/NCI is required for 4G/5G.");
                if (pci == null) throw new IllegalArgumentException("PCI is required for 4G/5G.");
                if (rsrp == null || rsrq == null || sinr == null) throw new IllegalArgumentException("RSRP, RSRQ, and SINR/SNR are required for 4G/5G.");
            }
            if (pci != null && (pci < 0 || pci > 1007)) throw new IllegalArgumentException("PCI must be between 0 and 1007.");
            if (rsrp != null && (rsrp < -170 || rsrp > -20)) throw new IllegalArgumentException("RSRP must be between -170 and -20 dBm.");
            if (rsrq != null && (rsrq < -60 || rsrq > 20)) throw new IllegalArgumentException("RSRQ must be between -60 and 20 dB.");
            if (sinr != null && (sinr < -60 || sinr > 100)) throw new IllegalArgumentException("SINR/SNR must be between -60 and 100 dB.");

            Measurement m = editing == null ? new Measurement() : editing;
            if (editing == null) m.clientUuid = AppUtils.newUuid();
            m.projectCode = projectCode;
            m.projectName = projectName;
            m.areaName = areaName;
            m.country = country;
            m.measuredAt = measuredAt;
            m.surveyor = surveyor;
            m.routeCode = route;
            m.pointCode = point;
            m.latitude = latitude;
            m.longitude = longitude;
            m.accuracy = accuracy;
            m.operator = operator;
            m.networkType = network;
            m.band = band;
            m.ci = ci;
            m.pci = pci;
            m.rsrp = rsrp;
            m.rsrq = rsrq;
            m.sinr = sinr;
            m.syncStatus = "pending";
            m.syncedAt = "";
            db.save(m);
            AppUtils.prefs(this).edit()
                    .putString(AppUtils.KEY_SURVEYOR, surveyor)
                    .apply();
            Toast.makeText(this, editing == null ? "Record saved on the phone." : "Changes saved and must be synchronized again.", Toast.LENGTH_LONG).show();
            finish();
        } catch (NumberFormatException error) {
            Toast.makeText(this, "Check the numeric fields.", Toast.LENGTH_LONG).show();
        } catch (IllegalArgumentException error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void load(long id) {
        editing = db.get(id);
        if (editing == null) {
            Toast.makeText(this, "Record not found.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        tvTitle.setText("Edit Measurement");
        fillProjectInfo(editing);
        measuredAt = editing.measuredAt;
        updateMeasuredAt();
        etSurveyor.setText(editing.surveyor);
        etRoute.setText(editing.routeCode);
        etPoint.setText(editing.pointCode);
        etLatitude.setText(String.format(Locale.US, "%.7f", editing.latitude));
        etLongitude.setText(String.format(Locale.US, "%.7f", editing.longitude));
        etAccuracy.setText(String.format(Locale.US, "%.1f", editing.accuracy));
        etOperator.setText(editing.operator);
        AppUtils.selectNetwork(spNetwork, editing.networkType);
        etBand.setText(editing.band);
        etCi.setText(editing.ci);
        etPci.setText(editing.pci == null ? "" : String.valueOf(editing.pci));
        etRsrp.setText(editing.rsrp == null ? "" : String.valueOf(editing.rsrp));
        etRsrq.setText(editing.rsrq == null ? "" : String.valueOf(editing.rsrq));
        etSinr.setText(editing.sinr == null ? "" : String.valueOf(editing.sinr));
        tvGpsStatus.setText("Stored coordinates loaded. Capture GPS again to update the location.");
        updateNetworkFields();
    }

    private String text(EditText editText) { return editText.getText().toString().trim(); }

    @Override protected void onPause() { super.onPause(); stopLocation(); }
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
}
