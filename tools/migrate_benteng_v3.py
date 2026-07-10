#!/usr/bin/env python3
"""Migrate a Benteng-specific V3 SQLite database into the generic dashboard database."""

from __future__ import annotations

import argparse
import shutil
import sqlite3
import sys
from datetime import datetime
from pathlib import Path

GENERIC_COLUMNS = [
    "client_uuid", "project_code", "project_name", "area_name", "country",
    "measured_at", "received_at", "device_name", "surveyor", "route_code",
    "point_code", "latitude", "longitude", "accuracy", "operator",
    "network_type", "band", "ci", "pci", "rsrp", "rsrq", "sinr",
]


def columns(db: sqlite3.Connection, table: str) -> set[str]:
    db.row_factory = sqlite3.Row
    return {row["name"] for row in db.execute(f"PRAGMA table_info({table})")}


def ensure_target(db: sqlite3.Connection) -> None:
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
        CREATE INDEX IF NOT EXISTS idx_measurements_project ON measurements(project_code);
        CREATE INDEX IF NOT EXISTS idx_measurements_route_point ON measurements(project_code, route_code, point_code);
        """
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--target", required=True, type=Path)
    parser.add_argument("--project-code", required=True)
    parser.add_argument("--project-name", required=True)
    parser.add_argument("--area-name", required=True)
    parser.add_argument("--country", default="")
    parser.add_argument("--no-backup", action="store_true")
    args = parser.parse_args()

    source = args.source.expanduser().resolve()
    target = args.target.expanduser().resolve()
    if not source.exists():
        parser.error(f"Source database not found: {source}")
    if source == target:
        parser.error("Source and target must be different files")

    target.parent.mkdir(parents=True, exist_ok=True)
    if target.exists() and not args.no_backup:
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        backup = target.with_name(f"{target.stem}_before_migration_{stamp}{target.suffix}")
        shutil.copy2(target, backup)
        print(f"Target backup: {backup}")

    source_db = sqlite3.connect(source)
    source_db.row_factory = sqlite3.Row
    target_db = sqlite3.connect(target)
    target_db.row_factory = sqlite3.Row
    try:
        source_tables = {row[0] for row in source_db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        if "measurements" not in source_tables:
            raise RuntimeError("Source database has no measurements table")
        source_columns = columns(source_db, "measurements")
        required = {"client_uuid", "measured_at", "surveyor", "route_code", "point_code", "latitude", "longitude", "accuracy", "operator", "network_type"}
        missing = sorted(required - source_columns)
        if missing:
            raise RuntimeError("Source database is missing columns: " + ", ".join(missing))

        ensure_target(target_db)
        inserted = duplicates = 0
        rows = source_db.execute("SELECT * FROM measurements ORDER BY id").fetchall()
        for row in rows:
            record = dict(row)
            values = {
                "client_uuid": record.get("client_uuid"),
                "project_code": args.project_code.strip().upper(),
                "project_name": args.project_name.strip(),
                "area_name": args.area_name.strip(),
                "country": args.country.strip(),
                "measured_at": record.get("measured_at"),
                "received_at": record.get("received_at") or record.get("measured_at"),
                "device_name": record.get("device_name") or "",
                "surveyor": record.get("surveyor"),
                "route_code": record.get("route_code"),
                "point_code": record.get("point_code"),
                "latitude": record.get("latitude"),
                "longitude": record.get("longitude"),
                "accuracy": record.get("accuracy"),
                "operator": record.get("operator"),
                "network_type": record.get("network_type"),
                "band": record.get("band") or "",
                "ci": record.get("ci") or "",
                "pci": record.get("pci"),
                "rsrp": record.get("rsrp"),
                "rsrq": record.get("rsrq"),
                "sinr": record.get("sinr"),
            }
            placeholders = ",".join("?" for _ in GENERIC_COLUMNS)
            cursor = target_db.execute(
                f"INSERT OR IGNORE INTO measurements ({','.join(GENERIC_COLUMNS)}) VALUES ({placeholders})",
                tuple(values[column] for column in GENERIC_COLUMNS),
            )
            if cursor.rowcount:
                inserted += 1
            else:
                duplicates += 1
        target_db.commit()
        print(f"Source rows: {len(rows)}")
        print(f"Inserted: {inserted}")
        print(f"Duplicate UUIDs skipped: {duplicates}")
        print(f"Target: {target}")
        return 0
    except Exception as exc:
        target_db.rollback()
        print(f"Migration failed: {exc}", file=sys.stderr)
        return 1
    finally:
        source_db.close()
        target_db.close()


if __name__ == "__main__":
    raise SystemExit(main())
