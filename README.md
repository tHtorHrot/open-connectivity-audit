# Open Connectivity Audit

Open Connectivity Audit is an open-source, offline-first toolkit for conducting basic cellular connectivity and digital blindspot surveys in any village, district, island, city, or country.

It consists of:

- an **Android field application** for native GPS capture, manual radio-metric entry, offline storage, and later synchronization
- a **classic local dashboard** for map visualization, filtering, GeoJSON boundaries, CSV export, and SQLite backups

The software is not tied to a particular operator, administrative area, island, or country.

## Core survey fields

- project code, project name, survey area, and country
- surveyor name
- route code and point code
- GPS latitude, longitude, and accuracy
- operator
- network technology
- band
- CI or NCI
- PCI
- RSRP
- RSRQ
- SINR or SNR
- measurement date and time

For complete blindspots, select **No service** or **Emergency only**. Radio metrics are then intentionally left empty.

## Architecture

```text
Android phone
  ├─ native GPS
  ├─ local SQLite database
  ├─ offline data entry
  └─ API V3 synchronization
          │ local hotspot / LAN
          ▼
Laptop dashboard
  ├─ Flask + Waitress
  ├─ SQLite database
  ├─ classic interactive map
  ├─ project and area configuration
  ├─ per-project GeoJSON boundaries
  └─ CSV and backup exports
```

Internet is not required during field measurement or local synchronization. The optional OpenStreetMap basemap requires internet unless replaced with another tile service or disabled.

## Repository structure

```text
android-app/    Android Studio project
 dashboard/     Local Flask dashboard
 docs/          Installation, field, API, privacy, and migration guides
 sample-data/   Example GeoJSON and API payloads
 tools/         Migration and release packaging utilities
```

## Quick start

### 1. Run the dashboard

Windows:

```text
dashboard\start_dashboard.bat
```

Linux or macOS:

```bash
cd dashboard
chmod +x start_dashboard.sh
./start_dashboard.sh
```

Open:

```text
http://127.0.0.1:5000
```

### 2. Build the Android application

Open `android-app` in Android Studio, or run:

```powershell
cd android-app
.\01_SETUP_SDK.bat
.\02_BUILD_DEBUG_APK.bat
```

The debug APK is generated at:

```text
android-app/app/build/outputs/apk/debug/app-debug.apk
```

### 3. Configure a survey

In the dashboard configuration panel, set:

- dashboard title
- default project code and name
- survey area
- country
- default map center and zoom

In the Android application, enter the same project information, surveyor name, and laptop server address.

### 4. Synchronize locally

1. Start the dashboard on the laptop.
2. Enable a laptop hotspot or connect both devices to the same trusted LAN.
3. Connect the Android phone.
4. Enter the laptop IPv4 address, for example `http://192.168.137.1:5000`.
5. Test API V3.
6. Tap **Sync data to laptop**.

## Documentation

- [Installation guide](docs/INSTALLATION.md)
- [Field survey guide](docs/FIELD_GUIDE.md)
- [Dashboard guide](docs/DASHBOARD.md)
- [API V3 reference](docs/API.md)
- [Data dictionary](docs/DATA_DICTIONARY.md)
- [GeoJSON boundary guide](docs/GEOJSON.md)
- [Privacy and responsible use](docs/PRIVACY.md)
- [Migration from Benteng V3](docs/MIGRATION_FROM_BENTENG_V3.md)
- [Indonesian quick start](docs/QUICK_START_ID.md)
- [Publish to GitHub, Indonesian](docs/PUBLISH_TO_GITHUB_ID.md)
- [Repository customization](docs/REPOSITORY_CUSTOMIZATION.md)
- [Validation status](docs/VALIDATION.md)
- [Localization guide](docs/LOCALIZATION.md)

## Scope and limitations

This toolkit supports basic field auditing. It is not a certified radio-frequency planning platform and does not replace operator-grade drive-test equipment. Measurements depend on handset hardware, Android modem reporting, network conditions, time of day, and field procedures.

The internal Android point map is an offline coordinate plot without road tiles. The dashboard can display an online OSM basemap or operate without it.

## Privacy

The application does not require a cloud account. Survey data remains on the Android device and the selected dashboard laptop unless the user exports or transfers it elsewhere. Avoid collecting unnecessary personal information.

## License

MIT License. See [LICENSE](LICENSE). Third-party notices are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## Ringkasan Bahasa Indonesia

Open Connectivity Audit dapat dipakai untuk audit sinyal di wilayah mana pun. Aplikasi Android bekerja offline, menyimpan data di HP, lalu menyetorkan data ke dashboard laptop melalui hotspot lokal. Nama proyek, wilayah, negara, operator, dan batas GeoJSON dapat diganti tanpa mengubah source code. Panduan singkat tersedia di [docs/QUICK_START_ID.md](docs/QUICK_START_ID.md).
