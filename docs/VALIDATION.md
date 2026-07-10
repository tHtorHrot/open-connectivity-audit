# Validation status

## Dashboard

Validated in the packaged source:

- Python syntax compilation
- JavaScript syntax check
- HTML and JavaScript ID consistency
- API V3 health endpoint
- accepted synchronization
- duplicate-safe synchronization
- update of an existing UUID
- no-service record handling
- configuration persistence
- GeoJSON boundary upload and retrieval
- legacy database migration utility

Run the test suite with:

```bash
cd dashboard
python -m unittest discover -s tests -v
```

## Android

Statically validated in the packaged source:

- Gradle wrapper and AGP version pairing
- Java source parsing
- Android resource XML parsing
- manifest activity declarations
- layout ID references used by Java
- API V3 paths and generic application ID

A full APK build requires Android SDK Platform 34, Build-Tools 34.0.0, and JDK 17. The repository GitHub Actions workflow performs a debug build after publication.

## Required real-device checks

Before operational deployment, test on every handset model used by the team:

1. location permission and precise GPS
2. offline persistence after app restart
3. negative RSRP/RSRQ/SINR entry
4. no-service records
5. editing and re-synchronization
6. local hotspot access and firewall behavior
7. JSON and CSV export
8. dashboard mapping and GeoJSON alignment

Handset modem reporting differs across Android devices. A successful software test does not guarantee that every radio metric is exposed by every phone.
