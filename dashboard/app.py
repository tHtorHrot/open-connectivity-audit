from __future__ import annotations

import argparse
import csv
import io
import json
import re
import shutil
import sqlite3
import uuid
from datetime import datetime, timezone
from contextlib import closing, contextmanager
from pathlib import Path
from typing import Any, Iterable

from flask import Flask, Response, jsonify, render_template, request, send_file

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
BOUNDARY_DIR = DATA_DIR / "boundaries"
CONFIG_DIR = BASE_DIR / "config"
DB_PATH = DATA_DIR / "connectivity_audit.db"
SETTINGS_PATH = CONFIG_DIR / "settings.json"
APP_VERSION = "1.0.0"
API_VERSION = 3
PRODUCT_ID = "open-connectivity-audit"

DEFAULT_SETTINGS: dict[str, Any] = {
    "dashboard_title": "Open Connectivity Audit",
    "dashboard_subtitle": "Offline-first cellular signal survey dashboard",
    "organization": "",
    "default_project_code": "DEFAULT",
    "default_project_name": "Connectivity Survey",
    "default_area_name": "Survey Area",
    "default_country": "",
    "default_latitude": 0.0,
    "default_longitude": 0.0,
    "default_zoom": 2,
    "enable_online_basemap": True,
    "tile_url": "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
    "tile_attribution": "© OpenStreetMap contributors",
}

NETWORK_ALIASES = {
    "TIDAK ADA LAYANAN": "NO_SERVICE",
    "NO SERVICE": "NO_SERVICE",
    "NO_SERVICE": "NO_SERVICE",
    "EMERGENCY ONLY": "EMERGENCY_ONLY",
    "EMERGENCY_ONLY": "EMERGENCY_ONLY",
    "2G": "2G",
    "2G / GSM": "2G",
    "3G": "3G",
    "3G / UMTS": "3G",
    "4G": "4G_LTE",
    "4G LTE": "4G_LTE",
    "4G_LTE": "4G_LTE",
    "LTE": "4G_LTE",
    "4G+": "4G_LTE_A",
    "4G+ / LTE-A": "4G_LTE_A",
    "LTE-A": "4G_LTE_A",
    "4G_LTE_A": "4G_LTE_A",
    "5G NSA": "5G_NSA",
    "5G_NSA": "5G_NSA",
    "5G SA": "5G_SA",
    "5G_SA": "5G_SA",
    "UNKNOWN": "UNKNOWN",
    "TIDAK DIKETAHUI": "UNKNOWN",
}

RADIO_METRIC_NETWORKS = {"4G_LTE", "4G_LTE_A", "5G_NSA", "5G_SA"}
NO_SERVICE_NETWORKS = {"NO_SERVICE", "EMERGENCY_ONLY"}

app = Flask(
    __name__,
    template_folder=str(BASE_DIR / "templates"),
    static_folder=str(BASE_DIR / "static"),
)
app.config["JSON_SORT_KEYS"] = False
app.config["MAX_CONTENT_LENGTH"] = 15 * 1024 * 1024


def now_iso() -> str:
    return datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")


def clean(value: Any, limit: int = 250) -> str:
    return str(value or "").strip()[:limit]


def safe_code(value: Any, fallback: str = "DEFAULT") -> str:
    code = clean(value, 60).upper()
    code = re.sub(r"[^A-Z0-9_-]+", "-", code).strip("-_")
    return code or fallback


def load_settings() -> dict[str, Any]:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    settings = dict(DEFAULT_SETTINGS)
    if SETTINGS_PATH.exists():
        try:
            loaded = json.loads(SETTINGS_PATH.read_text(encoding="utf-8"))
            if isinstance(loaded, dict):
                settings.update({key: loaded[key] for key in DEFAULT_SETTINGS if key in loaded})
        except (OSError, json.JSONDecodeError):
            pass
    settings["default_project_code"] = safe_code(settings.get("default_project_code"))
    try:
        settings["default_latitude"] = float(settings.get("default_latitude", 0.0))
        settings["default_longitude"] = float(settings.get("default_longitude", 0.0))
        settings["default_zoom"] = max(2, min(20, int(settings.get("default_zoom", 2))))
    except (TypeError, ValueError):
        settings["default_latitude"] = 0.0
        settings["default_longitude"] = 0.0
        settings["default_zoom"] = 2
    SETTINGS_PATH.write_text(json.dumps(settings, indent=2, ensure_ascii=False), encoding="utf-8")
    return settings


def save_settings(raw: dict[str, Any]) -> dict[str, Any]:
    current = load_settings()
    text_fields = [
        "dashboard_title", "dashboard_subtitle", "organization",
        "default_project_name", "default_area_name", "default_country",
        "tile_url", "tile_attribution",
    ]
    for field in text_fields:
        if field in raw:
            current[field] = clean(raw.get(field), 500)
    if "default_project_code" in raw:
        current["default_project_code"] = safe_code(raw.get("default_project_code"))
    if "enable_online_basemap" in raw:
        current["enable_online_basemap"] = bool(raw.get("enable_online_basemap"))
    try:
        if "default_latitude" in raw:
            latitude = float(raw["default_latitude"])
            if not -90 <= latitude <= 90:
                raise ValueError("Default latitude must be between -90 and 90")
            current["default_latitude"] = latitude
        if "default_longitude" in raw:
            longitude = float(raw["default_longitude"])
            if not -180 <= longitude <= 180:
                raise ValueError("Default longitude must be between -180 and 180")
            current["default_longitude"] = longitude
        if "default_zoom" in raw:
            current["default_zoom"] = max(2, min(20, int(raw["default_zoom"])))
    except (TypeError, ValueError) as exc:
        raise ValueError(str(exc)) from exc
    if not current["dashboard_title"]:
        current["dashboard_title"] = DEFAULT_SETTINGS["dashboard_title"]
    SETTINGS_PATH.write_text(json.dumps(current, indent=2, ensure_ascii=False), encoding="utf-8")
    return current


def get_db() -> sqlite3.Connection:
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    BOUNDARY_DIR.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(DB_PATH, timeout=30)
    db.row_factory = sqlite3.Row
    db.execute("PRAGMA journal_mode=WAL")
    db.execute("PRAGMA busy_timeout=30000")
    db.execute("PRAGMA foreign_keys=ON")
    return db


@contextmanager
def db_connection():
    db = get_db()
    try:
        yield db
    finally:
        db.close()


def table_columns(db: sqlite3.Connection, table: str) -> set[str]:
    return {row["name"] for row in db.execute(f"PRAGMA table_info({table})").fetchall()}


def ensure_column(db: sqlite3.Connection, table: str, definition: str) -> None:
    name = definition.split()[0]
    if name not in table_columns(db, table):
        db.execute(f"ALTER TABLE {table} ADD COLUMN {definition}")


def init_db() -> None:
    settings = load_settings()
    with db_connection() as db:
        db.executescript(
            """
            CREATE TABLE IF NOT EXISTS measurements (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                client_uuid TEXT NOT NULL UNIQUE,
                project_code TEXT NOT NULL DEFAULT 'DEFAULT',
                project_name TEXT NOT NULL DEFAULT '',
                area_name TEXT NOT NULL DEFAULT '',
                country TEXT NOT NULL DEFAULT '',
                measured_at TEXT NOT NULL,
                received_at TEXT NOT NULL,
                device_name TEXT NOT NULL DEFAULT '',
                surveyor TEXT NOT NULL,
                route_code TEXT NOT NULL,
                point_code TEXT NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                accuracy REAL NOT NULL,
                operator TEXT NOT NULL,
                network_type TEXT NOT NULL,
                band TEXT NOT NULL DEFAULT '',
                ci TEXT NOT NULL DEFAULT '',
                pci INTEGER,
                rsrp REAL,
                rsrq REAL,
                sinr REAL
            );
            """
        )
        # Automatic migration from the location-specific V3 schema.
        for definition in [
            "project_code TEXT NOT NULL DEFAULT 'DEFAULT'",
            "project_name TEXT NOT NULL DEFAULT ''",
            "area_name TEXT NOT NULL DEFAULT ''",
            "country TEXT NOT NULL DEFAULT ''",
        ]:
            ensure_column(db, "measurements", definition)
        db.execute(
            "UPDATE measurements SET project_code=? WHERE project_code IS NULL OR project_code=''",
            (settings["default_project_code"],),
        )
        db.execute(
            "UPDATE measurements SET project_name=? WHERE project_name IS NULL OR project_name=''",
            (settings["default_project_name"],),
        )
        db.execute(
            "UPDATE measurements SET area_name=? WHERE area_name IS NULL OR area_name=''",
            (settings["default_area_name"],),
        )
        db.execute(
            "UPDATE measurements SET country=? WHERE country IS NULL OR country=''",
            (settings["default_country"],),
        )
        db.executescript(
            """
            CREATE INDEX IF NOT EXISTS idx_measurements_project ON measurements(project_code);
            CREATE INDEX IF NOT EXISTS idx_measurements_route_point ON measurements(project_code, route_code, point_code);
            CREATE INDEX IF NOT EXISTS idx_measurements_operator ON measurements(operator);
            CREATE INDEX IF NOT EXISTS idx_measurements_time ON measurements(measured_at);
            CREATE INDEX IF NOT EXISTS idx_measurements_surveyor ON measurements(surveyor);
            """
        )
        db.commit()


def number(value: Any, name: str, required: bool = False) -> float | None:
    if value in (None, ""):
        if required:
            raise ValueError(f"{name} is required")
        return None
    try:
        return float(str(value).replace(",", "."))
    except (TypeError, ValueError) as exc:
        raise ValueError(f"{name} must be numeric") from exc


def integer(value: Any, name: str, required: bool = False) -> int | None:
    if value in (None, ""):
        if required:
            raise ValueError(f"{name} is required")
        return None
    try:
        return int(value)
    except (TypeError, ValueError) as exc:
        raise ValueError(f"{name} must be an integer") from exc


def normalize_iso(value: Any) -> str:
    text = clean(value, 80)
    if not text:
        raise ValueError("Measurement time is required")
    try:
        parsed = datetime.fromisoformat(text.replace("Z", "+00:00"))
        if parsed.tzinfo is None:
            parsed = parsed.astimezone()
        return parsed.astimezone().isoformat(timespec="seconds")
    except ValueError as exc:
        raise ValueError("Measurement time is invalid") from exc


def canonical_network(value: Any) -> str:
    raw = clean(value, 80)
    if not raw:
        return ""
    return NETWORK_ALIASES.get(raw.upper(), raw.upper().replace(" ", "_"))


def normalize(raw: dict[str, Any], *, allow_generated_uuid: bool = False) -> dict[str, Any]:
    settings = load_settings()
    client_uuid = clean(raw.get("client_uuid"), 120)
    if not client_uuid and allow_generated_uuid:
        client_uuid = str(uuid.uuid4())
    try:
        uuid.UUID(client_uuid)
    except Exception as exc:
        raise ValueError("Device data ID is invalid") from exc

    project_code = safe_code(raw.get("project_code") or settings["default_project_code"])
    project_name = clean(raw.get("project_name") or settings["default_project_name"], 160)
    area_name = clean(raw.get("area_name") or settings["default_area_name"], 160)
    country = clean(raw.get("country") or settings["default_country"], 120)
    surveyor = clean(raw.get("surveyor"), 120)
    route = safe_code(raw.get("route_code"), "")
    point = safe_code(raw.get("point_code"), "")
    operator = clean(raw.get("operator"), 120)
    network = canonical_network(raw.get("network_type"))

    if not surveyor:
        raise ValueError("Surveyor name is required")
    if not route:
        raise ValueError("Route code is required")
    if not point:
        raise ValueError("Point code is required")
    if not operator:
        raise ValueError("Mobile operator is required")
    if not network:
        raise ValueError("Network technology is required")

    lat = number(raw.get("latitude"), "Latitude", True)
    lon = number(raw.get("longitude"), "Longitude", True)
    accuracy = number(raw.get("accuracy"), "GPS accuracy", True)
    if lat is None or not -90 <= lat <= 90:
        raise ValueError("Latitude must be between -90 and 90")
    if lon is None or not -180 <= lon <= 180:
        raise ValueError("Longitude must be between -180 and 180")
    if accuracy is None or accuracy <= 0 or accuracy > 10000:
        raise ValueError("GPS accuracy is invalid")

    no_service = network in NO_SERVICE_NETWORKS
    metrics_required = network in RADIO_METRIC_NETWORKS
    band = clean(raw.get("band"), 100)
    ci = clean(raw.get("ci"), 100)
    pci = integer(raw.get("pci"), "PCI", required=metrics_required)
    rsrp = number(raw.get("rsrp"), "RSRP", required=metrics_required)
    rsrq = number(raw.get("rsrq"), "RSRQ", required=metrics_required)
    sinr = number(raw.get("sinr"), "SINR/SNR", required=metrics_required)

    if no_service:
        band = ""
        ci = ""
        pci = None
        rsrp = None
        rsrq = None
        sinr = None
    else:
        if metrics_required and not band:
            raise ValueError("Band is required for 4G/5G measurements")
        if metrics_required and not ci:
            raise ValueError("CI is required for 4G/5G measurements")
        if pci is not None and not 0 <= pci <= 1007:
            raise ValueError("PCI must be between 0 and 1007")
        if rsrp is not None and not -170 <= rsrp <= -20:
            raise ValueError("RSRP must be between -170 and -20 dBm")
        if rsrq is not None and not -60 <= rsrq <= 20:
            raise ValueError("RSRQ must be between -60 and 20 dB")
        if sinr is not None and not -60 <= sinr <= 100:
            raise ValueError("SINR/SNR must be between -60 and 100 dB")

    measured_value = raw.get("measured_at") or now_iso()
    return {
        "client_uuid": client_uuid,
        "project_code": project_code,
        "project_name": project_name,
        "area_name": area_name,
        "country": country,
        "measured_at": normalize_iso(measured_value),
        "received_at": now_iso(),
        "device_name": clean(raw.get("device_name"), 160),
        "surveyor": surveyor,
        "route_code": route,
        "point_code": point,
        "latitude": lat,
        "longitude": lon,
        "accuracy": accuracy,
        "operator": operator,
        "network_type": network,
        "band": band,
        "ci": ci,
        "pci": pci,
        "rsrp": rsrp,
        "rsrq": rsrq,
        "sinr": sinr,
    }


COLUMNS = [
    "client_uuid", "project_code", "project_name", "area_name", "country",
    "measured_at", "received_at", "device_name", "surveyor", "route_code",
    "point_code", "latitude", "longitude", "accuracy", "operator",
    "network_type", "band", "ci", "pci", "rsrp", "rsrq", "sinr",
]


def insert(db: sqlite3.Connection, item: dict[str, Any]) -> tuple[str, int]:
    existing = db.execute(
        "SELECT * FROM measurements WHERE client_uuid=?", (item["client_uuid"],)
    ).fetchone()
    if existing is None:
        placeholders = ",".join("?" for _ in COLUMNS)
        cursor = db.execute(
            f"INSERT INTO measurements ({','.join(COLUMNS)}) VALUES ({placeholders})",
            tuple(item[column] for column in COLUMNS),
        )
        return "accepted", int(cursor.lastrowid)

    comparable = [column for column in COLUMNS if column not in {"received_at"}]
    unchanged = all(existing[column] == item[column] for column in comparable)
    if unchanged:
        return "duplicate", int(existing["id"])

    update_columns = [column for column in COLUMNS if column != "client_uuid"]
    assignments = ",".join(f"{column}=?" for column in update_columns)
    db.execute(
        f"UPDATE measurements SET {assignments} WHERE client_uuid=?",
        tuple(item[column] for column in update_columns) + (item["client_uuid"],),
    )
    return "updated", int(existing["id"])


def filter_clauses() -> tuple[list[str], list[Any]]:
    clauses: list[str] = []
    params: list[Any] = []
    filters = {
        "project": "project_code",
        "operator": "operator",
        "route": "route_code",
        "surveyor": "surveyor",
        "network": "network_type",
    }
    for query_name, column_name in filters.items():
        value = clean(request.args.get(query_name), 120)
        if value:
            clauses.append(f"{column_name} = ?")
            params.append(canonical_network(value) if column_name == "network_type" else value)
    search = clean(request.args.get("q"), 120)
    if search:
        clauses.append(
            "(project_code LIKE ? OR project_name LIKE ? OR area_name LIKE ? OR route_code LIKE ? "
            "OR point_code LIKE ? OR surveyor LIKE ? OR operator LIKE ? OR ci LIKE ?)"
        )
        token = f"%{search}%"
        params.extend([token] * 8)
    return clauses, params


def query_points(limit: int = 10000) -> list[dict[str, Any]]:
    clauses, params = filter_clauses()
    sql = "SELECT * FROM measurements"
    if clauses:
        sql += " WHERE " + " AND ".join(clauses)
    sql += " ORDER BY measured_at DESC, id DESC LIMIT ?"
    params.append(max(1, min(limit, 50000)))
    with db_connection() as db:
        return [dict(row) for row in db.execute(sql, params).fetchall()]


def boundary_path(project_code: str) -> Path:
    BOUNDARY_DIR.mkdir(parents=True, exist_ok=True)
    return BOUNDARY_DIR / f"{safe_code(project_code).lower()}.geojson"


def validate_geojson(data: Any) -> dict[str, Any]:
    if not isinstance(data, dict):
        raise ValueError("GeoJSON root must be an object")
    geo_type = data.get("type")
    if geo_type not in {"FeatureCollection", "Feature", "Polygon", "MultiPolygon"}:
        raise ValueError("GeoJSON must contain a Polygon or MultiPolygon")
    return data


def rows_to_csv(rows: Iterable[dict[str, Any]]) -> io.BytesIO:
    output = io.StringIO()
    writer = csv.DictWriter(output, fieldnames=["id", *COLUMNS])
    writer.writeheader()
    for row in rows:
        writer.writerow({key: row.get(key, "") for key in ["id", *COLUMNS]})
    buffer = io.BytesIO(output.getvalue().encode("utf-8-sig"))
    buffer.seek(0)
    return buffer


@app.after_request
def response_headers(response: Response) -> Response:
    if request.path.startswith("/api/v3/"):
        response.headers["Access-Control-Allow-Origin"] = "*"
        response.headers["Access-Control-Allow-Methods"] = "GET, POST, PUT, DELETE, OPTIONS"
        response.headers["Access-Control-Allow-Headers"] = (
            "Content-Type, X-Open-Connectivity-Audit-Client"
        )
        response.headers["Cache-Control"] = "no-store"
    return response


@app.errorhandler(404)
def not_found(error: Exception):
    if request.path.startswith("/api/"):
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "API endpoint not found"}), 404
    return "Page not found", 404


@app.errorhandler(500)
def server_error(error: Exception):
    if request.path.startswith("/api/"):
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "Internal server error"}), 500
    return "Internal server error", 500


@app.get("/")
def index() -> str:
    return render_template("index.html", app_version=APP_VERSION)


@app.route("/api/v3/health", methods=["GET", "OPTIONS"])
def health() -> Response:
    if request.method == "OPTIONS":
        return Response(status=204)
    settings = load_settings()
    with db_connection() as db:
        total = db.execute("SELECT COUNT(*) FROM measurements").fetchone()[0]
    return jsonify({
        "ok": True,
        "product": PRODUCT_ID,
        "api_version": API_VERSION,
        "name": settings["dashboard_title"],
        "version": APP_VERSION,
        "total": total,
        "default_project_code": settings["default_project_code"],
        "server_time": now_iso(),
    })


@app.route("/api/v3/config", methods=["GET", "PUT", "OPTIONS"])
def config_endpoint() -> Response:
    if request.method == "OPTIONS":
        return Response(status=204)
    if request.method == "GET":
        return jsonify({"ok": True, "api_version": API_VERSION, "config": load_settings()})
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return jsonify({"ok": False, "error": "Invalid JSON body"}), 400
    try:
        return jsonify({"ok": True, "config": save_settings(payload)})
    except ValueError as exc:
        return jsonify({"ok": False, "error": str(exc)}), 400


@app.route("/api/v3/sync", methods=["POST", "OPTIONS"])
def sync() -> Response:
    if request.method == "OPTIONS":
        return Response(status=204)
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "Invalid JSON body"}), 400
    if payload.get("api_version") != API_VERSION:
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "API version mismatch"}), 409
    raw_items = payload.get("measurements")
    if not isinstance(raw_items, list) or not raw_items:
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "No measurements to synchronize"}), 400
    if len(raw_items) > 500:
        return jsonify({"ok": False, "api_version": API_VERSION, "error": "Maximum 500 measurements per request"}), 400

    results: list[dict[str, Any]] = []
    accepted = updated = duplicates = errors = 0
    with db_connection() as db:
        for index_value, raw in enumerate(raw_items):
            client_uuid = clean(raw.get("client_uuid") if isinstance(raw, dict) else "", 120)
            try:
                if not isinstance(raw, dict):
                    raise ValueError("Measurement item must be an object")
                item = normalize(raw)
                status, row_id = insert(db, item)
                accepted += int(status == "accepted")
                updated += int(status == "updated")
                duplicates += int(status == "duplicate")
                results.append({
                    "index": index_value,
                    "client_uuid": item["client_uuid"],
                    "status": status,
                    "id": row_id,
                })
            except Exception as exc:
                errors += 1
                results.append({
                    "index": index_value,
                    "client_uuid": client_uuid,
                    "status": "error",
                    "error": str(exc),
                })
        db.commit()
    return jsonify({
        "ok": True,
        "product": PRODUCT_ID,
        "api_version": API_VERSION,
        "accepted": accepted,
        "updated": updated,
        "duplicates": duplicates,
        "errors": errors,
        "results": results,
        "server_time": now_iso(),
    })


@app.post("/api/v3/manual")
def create_manual() -> Response:
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return jsonify({"ok": False, "error": "Invalid JSON body"}), 400
    try:
        item = normalize(payload, allow_generated_uuid=True)
        if not item["device_name"]:
            item["device_name"] = "Dashboard manual entry"
        with db_connection() as db:
            status, row_id = insert(db, item)
            db.commit()
        return jsonify({"ok": True, "status": status, "id": row_id, "client_uuid": item["client_uuid"]}), 201
    except ValueError as exc:
        return jsonify({"ok": False, "error": str(exc)}), 400


@app.get("/api/v3/points")
def points() -> Response:
    return jsonify({"ok": True, "api_version": API_VERSION, "measurements": query_points()})


@app.delete("/api/v3/points/<int:point_id>")
def delete_point(point_id: int) -> Response:
    with db_connection() as db:
        cursor = db.execute("DELETE FROM measurements WHERE id=?", (point_id,))
        db.commit()
    if cursor.rowcount == 0:
        return jsonify({"ok": False, "error": "Measurement not found"}), 404
    return jsonify({"ok": True})


@app.get("/api/v3/summary")
def summary() -> Response:
    clauses, params = filter_clauses()
    where = " WHERE " + " AND ".join(clauses) if clauses else ""
    with db_connection() as db:
        total = db.execute(f"SELECT COUNT(*) FROM measurements{where}", params).fetchone()[0]
        poor_clause = "rsrp IS NOT NULL AND rsrp < -100"
        no_service_clause = "network_type IN ('NO_SERVICE','EMERGENCY_ONLY')"
        poor_where = f" WHERE {poor_clause}" + (" AND " + " AND ".join(clauses) if clauses else "")
        no_service_where = f" WHERE {no_service_clause}" + (" AND " + " AND ".join(clauses) if clauses else "")
        poor = db.execute(f"SELECT COUNT(*) FROM measurements{poor_where}", params).fetchone()[0]
        no_service = db.execute(f"SELECT COUNT(*) FROM measurements{no_service_where}", params).fetchone()[0]
        operators = [dict(row) for row in db.execute(
            f"SELECT operator, COUNT(*) AS total FROM measurements{where} GROUP BY operator ORDER BY total DESC",
            params,
        ).fetchall()]
        latest = db.execute(
            f"SELECT measured_at FROM measurements{where} ORDER BY measured_at DESC, id DESC LIMIT 1",
            params,
        ).fetchone()
        routes = db.execute(f"SELECT COUNT(DISTINCT route_code) FROM measurements{where}", params).fetchone()[0]
        surveyors = db.execute(f"SELECT COUNT(DISTINCT surveyor) FROM measurements{where}", params).fetchone()[0]
    return jsonify({
        "ok": True,
        "total": total,
        "poor": poor,
        "no_service": no_service,
        "operators": operators,
        "operator_count": len(operators),
        "route_count": routes,
        "surveyor_count": surveyors,
        "latest": latest[0] if latest else None,
    })


@app.get("/api/v3/options")
def options() -> Response:
    with db_connection() as db:
        result: dict[str, list[str]] = {}
        for key, column in {
            "projects": "project_code",
            "operators": "operator",
            "routes": "route_code",
            "surveyors": "surveyor",
            "networks": "network_type",
        }.items():
            rows = db.execute(
                f"SELECT DISTINCT {column} AS value FROM measurements WHERE {column} != '' ORDER BY {column}"
            ).fetchall()
            result[key] = [row["value"] for row in rows]
    settings = load_settings()
    if settings["default_project_code"] not in result["projects"]:
        result["projects"].insert(0, settings["default_project_code"])
    return jsonify({"ok": True, **result})


@app.get("/api/v3/boundary")
def get_boundary() -> Response:
    project = safe_code(request.args.get("project") or load_settings()["default_project_code"])
    path = boundary_path(project)
    if not path.exists():
        return jsonify({"type": "FeatureCollection", "features": []})
    try:
        return jsonify(json.loads(path.read_text(encoding="utf-8")))
    except (OSError, json.JSONDecodeError):
        return jsonify({"type": "FeatureCollection", "features": []})


@app.post("/api/v3/boundary")
def upload_boundary() -> Response:
    project = safe_code(request.form.get("project") or request.args.get("project") or load_settings()["default_project_code"])
    uploaded = request.files.get("file")
    if uploaded is None:
        return jsonify({"ok": False, "error": "Select a GeoJSON file"}), 400
    try:
        data = validate_geojson(json.load(uploaded.stream))
        path = boundary_path(project)
        path.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
        return jsonify({"ok": True, "project_code": project, "file": path.name})
    except (ValueError, json.JSONDecodeError, OSError) as exc:
        return jsonify({"ok": False, "error": str(exc)}), 400


@app.delete("/api/v3/boundary")
def delete_boundary() -> Response:
    project = safe_code(request.args.get("project") or load_settings()["default_project_code"])
    path = boundary_path(project)
    if path.exists():
        path.unlink()
    return jsonify({"ok": True})


@app.get("/export.csv")
def export_csv() -> Response:
    rows = query_points(limit=50000)
    project = safe_code(request.args.get("project") or "all", "all").lower()
    return send_file(
        rows_to_csv(rows),
        mimetype="text/csv; charset=utf-8",
        as_attachment=True,
        download_name=f"connectivity_audit_{project}_{datetime.now().strftime('%Y%m%d_%H%M%S')}.csv",
    )


@app.get("/backup.db")
def backup_db() -> Response:
    init_db()
    temp_path = DATA_DIR / "connectivity_audit_backup.db"
    with closing(sqlite3.connect(DB_PATH)) as source, closing(sqlite3.connect(temp_path)) as destination:
        source.backup(destination)
    return send_file(
        temp_path,
        mimetype="application/vnd.sqlite3",
        as_attachment=True,
        download_name=f"connectivity_audit_backup_{datetime.now().strftime('%Y%m%d_%H%M%S')}.db",
    )


@app.get("/backup-all.zip")
def backup_all() -> Response:
    init_db()
    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    staging = DATA_DIR / f"backup_{timestamp}"
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)
    with closing(sqlite3.connect(DB_PATH)) as source, closing(sqlite3.connect(staging / "connectivity_audit.db")) as destination:
        source.backup(destination)
    if SETTINGS_PATH.exists():
        shutil.copy2(SETTINGS_PATH, staging / "settings.json")
    if BOUNDARY_DIR.exists():
        shutil.copytree(BOUNDARY_DIR, staging / "boundaries", dirs_exist_ok=True)
    archive_base = DATA_DIR / f"connectivity_audit_complete_{timestamp}"
    archive_path = Path(shutil.make_archive(str(archive_base), "zip", root_dir=staging))
    shutil.rmtree(staging, ignore_errors=True)
    return send_file(archive_path, as_attachment=True, download_name=archive_path.name)


init_db()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Open Connectivity Audit dashboard")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=5000)
    parser.add_argument("--debug", action="store_true")
    args = parser.parse_args()
    if args.debug:
        app.run(host=args.host, port=args.port, debug=True)
    else:
        try:
            from waitress import serve
            serve(app, host=args.host, port=args.port, threads=8)
        except ImportError:
            app.run(host=args.host, port=args.port, debug=False)
