package org.openconnectivity.audit;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MapActivity extends Activity {
    private List<Measurement> points;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_map);
        points = new DbHelper(this).all();
        PointMapView map = findViewById(R.id.pointMap);
        map.setPoints(points);
        TextView info = findViewById(R.id.tvMapInfo);
        info.setText(points.size() + " points. The internal map does not use internet or road basemap.");
        findViewById(R.id.btnMapBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnOpenLatestMap).setOnClickListener(v -> openLatest());
    }

    private void openLatest() {
        if (points.isEmpty()) { Toast.makeText(this, "No points.", Toast.LENGTH_SHORT).show(); return; }
        Measurement m = points.get(0);
        Uri uri = Uri.parse("geo:" + m.latitude + "," + m.longitude + "?q=" + m.latitude + "," + m.longitude + "(" + Uri.encode(m.displayCode()) + ")");
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (Exception error) { Toast.makeText(this, "No map application is available.", Toast.LENGTH_SHORT).show(); }
    }
}
