# Installation guide

## Dashboard requirements

- Windows 10/11, Linux, or macOS
- Python 3.10 or newer
- a modern browser
- local network access for Android synchronization

### Windows installation

1. Extract the repository or release ZIP.
2. Open the `dashboard` directory.
3. Run `start_dashboard.bat`.
4. The script creates `.venv`, installs requirements, and starts Waitress.
5. Open `http://127.0.0.1:5000`.

If Windows Firewall asks for permission, allow Python on private networks.

### Linux or macOS installation

```bash
cd dashboard
chmod +x start_dashboard.sh
./start_dashboard.sh
```

### Manual installation

```bash
cd dashboard
python -m venv .venv
source .venv/bin/activate  # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python app.py
```

The dashboard creates these runtime files automatically:

```text
dashboard/config/settings.json
dashboard/data/connectivity_audit.db
dashboard/data/boundaries/
```

They are excluded from Git because they may contain local configuration and survey data.

## Android build requirements

- Android Studio supporting AGP 8.2.2
- JDK 17
- Android SDK Platform 34
- Android SDK Build-Tools 34.0.0

### Android Studio

1. Open the `android-app` directory.
2. Select JDK 17 as the Gradle JDK.
3. Install Android SDK Platform 34 if prompted.
4. Sync Gradle.
5. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

### Command line on Windows

```powershell
cd android-app
.\01_SETUP_SDK.bat
.\02_BUILD_DEBUG_APK.bat
```

### Command line on Linux or macOS

Create `local.properties` containing the Android SDK path:

```properties
sdk.dir=/home/your-user/Android/Sdk
```

Then run:

```bash
cd android-app
chmod +x gradlew
./gradlew assembleDebug
```

The APK is written to:

```text
android-app/app/build/outputs/apk/debug/app-debug.apk
```

## Local synchronization network

The laptop and phone must be on the same local network.

Common options:

- Windows Mobile Hotspot from the laptop
- a portable Wi-Fi router
- an existing trusted LAN

Find the laptop IPv4 address with:

```powershell
ipconfig
```

Use the Wi-Fi or hotspot adapter address, not `127.0.0.1`. Example:

```text
http://192.168.137.1:5000
```

## Production exposure warning

The default dashboard is intended for a trusted local network. It does not provide authentication or public-internet hardening. Add a reverse proxy, HTTPS, authentication, and access controls before any public deployment.
