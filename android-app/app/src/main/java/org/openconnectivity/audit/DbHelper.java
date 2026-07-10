package org.openconnectivity.audit;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "open_connectivity_audit.db";
    private static final int DB_VERSION = 1;

    public DbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE measurements (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "client_uuid TEXT NOT NULL UNIQUE," +
                "project_code TEXT NOT NULL," +
                "project_name TEXT NOT NULL," +
                "area_name TEXT NOT NULL," +
                "country TEXT NOT NULL DEFAULT ''," +
                "measured_at TEXT NOT NULL," +
                "surveyor TEXT NOT NULL," +
                "route_code TEXT NOT NULL," +
                "point_code TEXT NOT NULL," +
                "latitude REAL NOT NULL," +
                "longitude REAL NOT NULL," +
                "accuracy REAL NOT NULL," +
                "operator TEXT NOT NULL," +
                "network_type TEXT NOT NULL," +
                "band TEXT NOT NULL DEFAULT ''," +
                "ci TEXT NOT NULL DEFAULT ''," +
                "pci INTEGER," +
                "rsrp REAL," +
                "rsrq REAL," +
                "sinr REAL," +
                "sync_status TEXT NOT NULL DEFAULT 'pending'," +
                "synced_at TEXT NOT NULL DEFAULT ''" +
                ")");
        db.execSQL("CREATE INDEX idx_measurements_project ON measurements(project_code)");
        db.execSQL("CREATE INDEX idx_measurements_route_point ON measurements(project_code, route_code, point_code)");
        db.execSQL("CREATE INDEX idx_measurements_sync ON measurements(sync_status)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {}

    public long save(Measurement measurement) {
        ContentValues values = values(measurement);
        SQLiteDatabase db = getWritableDatabase();
        if (measurement.id > 0) {
            db.update("measurements", values, "id=?", new String[]{String.valueOf(measurement.id)});
            return measurement.id;
        }
        return db.insertOrThrow("measurements", null, values);
    }

    private ContentValues values(Measurement m) {
        ContentValues v = new ContentValues();
        v.put("client_uuid", m.clientUuid);
        v.put("project_code", m.projectCode);
        v.put("project_name", m.projectName);
        v.put("area_name", m.areaName);
        v.put("country", m.country);
        v.put("measured_at", m.measuredAt);
        v.put("surveyor", m.surveyor);
        v.put("route_code", m.routeCode);
        v.put("point_code", m.pointCode);
        v.put("latitude", m.latitude);
        v.put("longitude", m.longitude);
        v.put("accuracy", m.accuracy);
        v.put("operator", m.operator);
        v.put("network_type", m.networkType);
        v.put("band", m.band);
        v.put("ci", m.ci);
        if (m.pci == null) v.putNull("pci"); else v.put("pci", m.pci);
        if (m.rsrp == null) v.putNull("rsrp"); else v.put("rsrp", m.rsrp);
        if (m.rsrq == null) v.putNull("rsrq"); else v.put("rsrq", m.rsrq);
        if (m.sinr == null) v.putNull("sinr"); else v.put("sinr", m.sinr);
        v.put("sync_status", m.syncStatus);
        v.put("synced_at", m.syncedAt);
        return v;
    }

    public Measurement get(long id) {
        try (Cursor c = getReadableDatabase().query("measurements", null, "id=?", new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    public List<Measurement> all() {
        List<Measurement> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("measurements", null, null, null, null, null, "measured_at DESC, id DESC")) {
            while (c.moveToNext()) list.add(fromCursor(c));
        }
        return list;
    }

    public List<Measurement> pending(int limit) {
        List<Measurement> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("measurements", null, "sync_status!='synced'", null, null, null, "measured_at ASC", String.valueOf(limit))) {
            while (c.moveToNext()) list.add(fromCursor(c));
        }
        return list;
    }

    public int countAll() { return count(null); }
    public int countPending() { return count("sync_status!='synced'"); }
    public int countSynced() { return count("sync_status='synced'"); }

    private int count(String where) {
        String sql = "SELECT COUNT(*) FROM measurements" + (where == null ? "" : " WHERE " + where);
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public void markSynced(String uuid, String time) {
        ContentValues v = new ContentValues();
        v.put("sync_status", "synced");
        v.put("synced_at", time);
        getWritableDatabase().update("measurements", v, "client_uuid=?", new String[]{uuid});
    }

    public void markFailed(String uuid) {
        ContentValues v = new ContentValues();
        v.put("sync_status", "failed");
        getWritableDatabase().update("measurements", v, "client_uuid=?", new String[]{uuid});
    }

    public void delete(long id) {
        getWritableDatabase().delete("measurements", "id=?", new String[]{String.valueOf(id)});
    }

    private Measurement fromCursor(Cursor c) {
        Measurement m = new Measurement();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.clientUuid = c.getString(c.getColumnIndexOrThrow("client_uuid"));
        m.projectCode = c.getString(c.getColumnIndexOrThrow("project_code"));
        m.projectName = c.getString(c.getColumnIndexOrThrow("project_name"));
        m.areaName = c.getString(c.getColumnIndexOrThrow("area_name"));
        m.country = c.getString(c.getColumnIndexOrThrow("country"));
        m.measuredAt = c.getString(c.getColumnIndexOrThrow("measured_at"));
        m.surveyor = c.getString(c.getColumnIndexOrThrow("surveyor"));
        m.routeCode = c.getString(c.getColumnIndexOrThrow("route_code"));
        m.pointCode = c.getString(c.getColumnIndexOrThrow("point_code"));
        m.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
        m.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
        m.accuracy = c.getDouble(c.getColumnIndexOrThrow("accuracy"));
        m.operator = c.getString(c.getColumnIndexOrThrow("operator"));
        m.networkType = c.getString(c.getColumnIndexOrThrow("network_type"));
        m.band = c.getString(c.getColumnIndexOrThrow("band"));
        m.ci = c.getString(c.getColumnIndexOrThrow("ci"));
        m.pci = getIntNullable(c, "pci");
        m.rsrp = getDoubleNullable(c, "rsrp");
        m.rsrq = getDoubleNullable(c, "rsrq");
        m.sinr = getDoubleNullable(c, "sinr");
        m.syncStatus = c.getString(c.getColumnIndexOrThrow("sync_status"));
        m.syncedAt = c.getString(c.getColumnIndexOrThrow("synced_at"));
        return m;
    }

    private static Double getDoubleNullable(Cursor c, String column) {
        int index = c.getColumnIndexOrThrow(column);
        return c.isNull(index) ? null : c.getDouble(index);
    }

    private static Integer getIntNullable(Cursor c, String column) {
        int index = c.getColumnIndexOrThrow(column);
        return c.isNull(index) ? null : c.getInt(index);
    }
}
