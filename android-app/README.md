# Open Connectivity Audit Android

Native Android field application for offline cellular connectivity surveys.

## Technical configuration

- application ID: `org.openconnectivity.audit`
- Android Gradle Plugin: 8.2.2
- Gradle: 8.2
- JDK: 17
- compile SDK: 34
- target SDK: 34
- minimum SDK: 26
- no external Android libraries

## Field workflow

1. Configure project, area, country, surveyor, and dashboard address.
2. Add a measurement.
3. Capture native GPS.
4. Enter serving-cell information manually.
5. Save offline.
6. Synchronize later over a local hotspot or LAN.

## Build

Windows:

```powershell
.\01_SETUP_SDK.bat
.\02_BUILD_DEBUG_APK.bat
```

Manual:

```powershell
.\gradlew.bat assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Release signing

Do not commit a keystore or password. Generate a signed release APK through Android Studio and store signing material securely outside the repository.
