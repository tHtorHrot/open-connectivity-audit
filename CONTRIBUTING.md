# Contributing

Contributions are welcome through issues and pull requests.

## Development setup

### Dashboard

```bash
cd dashboard
python -m venv .venv
# Windows: .venv\Scripts\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
python -m unittest discover -s tests -v
python app.py
```

### Android

Requirements:

- Android Studio compatible with Android Gradle Plugin 8.2.2
- JDK 17
- Android SDK Platform 34
- Android SDK Build-Tools 34.0.0

```bash
cd android-app
./gradlew assembleDebug
```

On Windows:

```powershell
cd android-app
.\gradlew.bat assembleDebug
```

## Pull request checklist

- Keep the software location-independent.
- Do not commit real survey databases, personal data, passwords, signing keys, or `local.properties`.
- Preserve API V3 backward compatibility unless the change is documented as a major version.
- Add or update tests for dashboard API changes.
- Validate Android XML, Java compilation, and the debug build.
- Update `CHANGELOG.md` for user-visible changes.

## Coding conventions

- Python: clear functions, type hints where practical, no hidden network dependencies.
- Java: Android SDK APIs only unless a dependency adds clear value.
- JavaScript: no build step is required for the dashboard.
- User-facing data fields must remain explicit and auditable.
