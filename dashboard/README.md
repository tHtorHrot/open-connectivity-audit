# Open Connectivity Audit Dashboard

Classic local dashboard compatible with the Open Connectivity Audit Android application and API V3.

## Features

- configurable project, survey area, country, title, map centre, and tile source
- multiple projects in one SQLite database
- classic two-column map and data-entry layout
- per-project GeoJSON boundary
- filters for project, operator, route, surveyor, and technology
- duplicate-safe and update-aware Android synchronization
- CSV export, SQLite backup, and complete backup ZIP
- local deployment through Flask development mode or Waitress

## Start

Windows:

```text
start_dashboard.bat
```

Linux or macOS:

```bash
chmod +x start_dashboard.sh
./start_dashboard.sh
```

## Test

```bash
python -m venv .venv
source .venv/bin/activate  # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m unittest discover -s tests -v
```

## Runtime data

The dashboard automatically creates:

```text
config/settings.json
data/connectivity_audit.db
data/boundaries/
```

Do not commit these runtime files when they contain real survey data.
