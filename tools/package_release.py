#!/usr/bin/env python3
"""Create clean source and dashboard release ZIP files."""

from __future__ import annotations

import argparse
import hashlib
import shutil
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
VERSION = "1.0.0"
EXCLUDED_PARTS = {
    ".git", ".idea", ".vscode", ".gradle", ".venv", "venv",
    "__pycache__", "build", "release", ".test-venv",
}
EXCLUDED_SUFFIXES = {".pyc", ".pyo", ".apk", ".aab", ".jks", ".keystore", ".db", ".sqlite", ".sqlite3"}


def include(path: Path) -> bool:
    rel = path.relative_to(ROOT)
    if any(part in EXCLUDED_PARTS for part in rel.parts):
        return False
    if path.suffix.lower() in EXCLUDED_SUFFIXES:
        return False
    if path.name in {"local.properties", "settings.json"}:
        return False
    if "dashboard/data/boundaries" in rel.as_posix() and path.suffix.lower() == ".geojson":
        return False
    return True


def zip_tree(source: Path, output: Path, prefix: str, extras: tuple[str, ...] = ()) -> None:
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in sorted(source.rglob("*")):
            if path.is_file() and include(path):
                archive.write(path, Path(prefix) / path.relative_to(source))
        for extra in extras:
            path = ROOT / extra
            if path.is_file():
                archive.write(path, Path(prefix) / path.name)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", default=VERSION)
    parser.add_argument("--output", type=Path, default=ROOT / "release")
    args = parser.parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)

    source_zip = output / f"OpenConnectivityAudit-GitHub-Ready-v{args.version}.zip"
    dashboard_zip = output / f"OpenConnectivityAudit-Dashboard-Classic-v{args.version}.zip"
    android_zip = output / f"OpenConnectivityAudit-Android-Source-v{args.version}.zip"
    zip_tree(ROOT, source_zip, f"open-connectivity-audit-v{args.version}")
    component_extras = ("LICENSE", "THIRD_PARTY_NOTICES.md", "VERSION")
    zip_tree(
        ROOT / "dashboard", dashboard_zip,
        f"OpenConnectivityAudit-Dashboard-Classic-v{args.version}",
        extras=component_extras,
    )
    zip_tree(
        ROOT / "android-app", android_zip,
        f"OpenConnectivityAudit-Android-v{args.version}",
        extras=component_extras,
    )

    checksum_file = output / "SHA256SUMS.txt"
    files = [source_zip, dashboard_zip, android_zip]
    checksum_file.write_text("".join(f"{sha256(path)}  {path.name}\n" for path in files), encoding="utf-8")
    for path in [*files, checksum_file]:
        print(path)


if __name__ == "__main__":
    main()
