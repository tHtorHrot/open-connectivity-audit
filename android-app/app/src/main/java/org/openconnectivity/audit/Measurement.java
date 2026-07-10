package org.openconnectivity.audit;

import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;

public class Measurement {
    public long id;
    public String clientUuid = "";
    public String projectCode = "DEFAULT";
    public String projectName = "Connectivity Survey";
    public String areaName = "Survey Area";
    public String country = "";
    public String measuredAt = "";
    public String surveyor = "";
    public String routeCode = "";
    public String pointCode = "";
    public double latitude;
    public double longitude;
    public double accuracy;
    public String operator = "";
    public String networkType = "";
    public String band = "";
    public String ci = "";
    public Integer pci;
    public Double rsrp;
    public Double rsrq;
    public Double sinr;
    public String syncStatus = "pending";
    public String syncedAt = "";

    public String displayCode() {
        return routeCode + "-" + pointCode;
    }

    public String signalClass() {
        if (AppUtils.noService(networkType)) return "No service";
        if (rsrp == null) return "Not assessed";
        if (rsrp >= -90) return "Good";
        if (rsrp >= -100) return "Moderate";
        return "Poor";
    }

    public JSONObject toServerJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("client_uuid", clientUuid);
        object.put("project_code", projectCode);
        object.put("project_name", projectName);
        object.put("area_name", areaName);
        object.put("country", country);
        object.put("measured_at", measuredAt);
        object.put("device_name", Build.MANUFACTURER + " " + Build.MODEL);
        object.put("surveyor", surveyor);
        object.put("route_code", routeCode);
        object.put("point_code", pointCode);
        object.put("latitude", latitude);
        object.put("longitude", longitude);
        object.put("accuracy", accuracy);
        object.put("operator", operator);
        object.put("network_type", networkType);
        object.put("band", band);
        object.put("ci", ci);
        if (pci == null) object.put("pci", JSONObject.NULL); else object.put("pci", pci);
        putNullable(object, "rsrp", rsrp);
        putNullable(object, "rsrq", rsrq);
        putNullable(object, "sinr", sinr);
        return object;
    }

    public JSONObject toBackupJson() throws JSONException {
        JSONObject object = toServerJson();
        object.put("local_id", id);
        object.put("sync_status", syncStatus);
        object.put("synced_at", syncedAt);
        return object;
    }

    private static void putNullable(JSONObject object, String key, Double value) throws JSONException {
        if (value == null) object.put(key, JSONObject.NULL); else object.put(key, value);
    }
}
