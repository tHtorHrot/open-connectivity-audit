# Release checklist

1. Update `VERSION`, Android `versionCode` and `versionName`, `CHANGELOG.md`, and `CITATION.cff`.
2. Run dashboard tests.
3. Run JavaScript syntax validation.
4. Build the Android debug APK in CI.
5. Build and sign a release APK using the maintainer keystore.
6. Verify installation and synchronization on at least two Android devices.
7. Run `python tools/package_release.py --version X.Y.Z`.
8. Review ZIP contents for databases, credentials, `local.properties`, APK signing keys, and personal data.
9. Create a GitHub tag `vX.Y.Z`.
10. Upload the signed APK, dashboard ZIP, source ZIP, and `SHA256SUMS.txt` to GitHub Releases.
