import json
import sys
import tempfile
import unittest
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
import app as dashboard  # noqa: E402


class DashboardApiTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        base = Path(self.temp.name)
        dashboard.DATA_DIR = base / "data"
        dashboard.BOUNDARY_DIR = dashboard.DATA_DIR / "boundaries"
        dashboard.CONFIG_DIR = base / "config"
        dashboard.DB_PATH = dashboard.DATA_DIR / "connectivity_audit.db"
        dashboard.SETTINGS_PATH = dashboard.CONFIG_DIR / "settings.json"
        dashboard.init_db()
        dashboard.app.config.update(TESTING=True)
        self.client = dashboard.app.test_client()

    def tearDown(self):
        self.temp.cleanup()

    def measurement(self):
        return {
            "client_uuid": str(uuid.uuid4()),
            "project_code": "DEMO",
            "project_name": "Demo Survey",
            "area_name": "Demo Area",
            "country": "ID",
            "measured_at": "2026-07-10T10:00:00+07:00",
            "device_name": "Test Device",
            "surveyor": "Tester",
            "route_code": "R01",
            "point_code": "P01",
            "latitude": -6.1,
            "longitude": 120.4,
            "accuracy": 5.0,
            "operator": "ExampleTel",
            "network_type": "4G_LTE",
            "band": "B3",
            "ci": "123456",
            "pci": 100,
            "rsrp": -95,
            "rsrq": -12,
            "sinr": 8,
        }

    def test_health(self):
        response = self.client.get("/api/v3/health")
        self.assertEqual(response.status_code, 200)
        data = response.get_json()
        self.assertTrue(data["ok"])
        self.assertEqual(data["product"], "open-connectivity-audit")

    def test_sync_duplicate_and_update(self):
        item = self.measurement()
        payload = {"api_version": 3, "measurements": [item]}
        first = self.client.post("/api/v3/sync", json=payload).get_json()
        self.assertEqual(first["accepted"], 1)
        second = self.client.post("/api/v3/sync", json=payload).get_json()
        self.assertEqual(second["duplicates"], 1)
        item["rsrp"] = -102
        third = self.client.post("/api/v3/sync", json=payload).get_json()
        self.assertEqual(third["updated"], 1)
        points = self.client.get("/api/v3/points?project=DEMO").get_json()["measurements"]
        self.assertEqual(len(points), 1)
        self.assertEqual(points[0]["rsrp"], -102)

    def test_no_service(self):
        item = self.measurement()
        item.update({"network_type": "NO_SERVICE", "band": "", "ci": "", "pci": None, "rsrp": None, "rsrq": None, "sinr": None})
        result = self.client.post("/api/v3/sync", json={"api_version": 3, "measurements": [item]}).get_json()
        self.assertEqual(result["accepted"], 1)

    def test_config_and_boundary(self):
        response = self.client.put("/api/v3/config", json={
            "dashboard_title": "Community Signal Audit",
            "default_project_code": "CITY-01",
            "default_project_name": "City Survey",
            "default_area_name": "Central District",
            "default_latitude": 1.2,
            "default_longitude": 103.8,
            "default_zoom": 13,
        })
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.get_json()["config"]["default_project_code"], "CITY-01")

        geojson = {
            "type": "FeatureCollection",
            "features": [{
                "type": "Feature",
                "properties": {"name": "Demo"},
                "geometry": {"type": "Polygon", "coordinates": [[[103.8, 1.2], [103.81, 1.2], [103.81, 1.21], [103.8, 1.2]]]},
            }],
        }
        data = {"project": "CITY-01", "file": (self._bytes(json.dumps(geojson)), "boundary.geojson")}
        uploaded = self.client.post("/api/v3/boundary", data=data, content_type="multipart/form-data")
        self.assertEqual(uploaded.status_code, 200)
        fetched = self.client.get("/api/v3/boundary?project=CITY-01").get_json()
        self.assertEqual(fetched["type"], "FeatureCollection")


    def test_summary_export_and_backups(self):
        item = self.measurement()
        self.client.post("/api/v3/sync", json={"api_version": 3, "measurements": [item]})
        summary = self.client.get("/api/v3/summary?project=DEMO")
        self.assertEqual(summary.status_code, 200)
        self.assertEqual(summary.get_json()["total"], 1)

        exported = self.client.get("/export.csv?project=DEMO")
        self.assertEqual(exported.status_code, 200)
        self.assertIn(b"client_uuid", exported.data)
        self.assertIn(item["client_uuid"].encode(), exported.data)

        db_backup = self.client.get("/backup.db")
        self.assertEqual(db_backup.status_code, 200)
        self.assertGreater(len(db_backup.data), 100)
        db_backup.close()

        complete = self.client.get("/backup-all.zip")
        self.assertEqual(complete.status_code, 200)
        self.assertTrue(complete.data.startswith(b"PK"))
        complete.close()

    @staticmethod
    def _bytes(text):
        import io
        return io.BytesIO(text.encode("utf-8"))


if __name__ == "__main__":
    unittest.main()
