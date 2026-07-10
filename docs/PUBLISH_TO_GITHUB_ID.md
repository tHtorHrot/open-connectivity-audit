# Publikasi ke GitHub

## Sebelum mengunggah

1. Ekstrak paket `OpenConnectivityAudit-GitHub-Ready`.
2. Ganti placeholder `OWNER` pada:
   - `CITATION.cff`
   - `.github/ISSUE_TEMPLATE/config.yml`
3. Tambahkan identitas pengelola atau kontak keamanan pada `SECURITY.md` jika diperlukan.
4. Pastikan tidak ada database asli, APK signing key, password, token, atau `local.properties`.
5. Jalankan pengujian dashboard dan build Android.

## Membuat repository

Buat repository publik dengan nama, misalnya:

```text
open-connectivity-audit
```

Jangan menambahkan README dari halaman GitHub karena paket sudah memilikinya.

## Upload melalui terminal

Buka PowerShell pada folder hasil ekstrak:

```powershell
git init
git branch -M main
git add .
git status
git commit -m "Initial open-source release v1.0.0"
git remote add origin https://github.com/USERNAME/open-connectivity-audit.git
git push -u origin main
```

Ganti `USERNAME` dengan username atau organisasi GitHub.

## Setelah push

1. Buka tab **Actions** dan pastikan dashboard tests serta Android debug build berhasil.
2. Buka **Settings > General > Features** dan aktifkan Issues bila diperlukan.
3. Buka **About** dan tambahkan deskripsi serta topik:

```text
android, flask, cellular-network, connectivity, gis, offline-first, rsrp, rsrq, sinr
```

4. Buat release `v1.0.0`.
5. Unggah APK release yang sudah ditandatangani, ZIP dashboard, dan `SHA256SUMS.txt`.

## Catatan APK

Workflow CI menghasilkan APK debug sebagai artefak pengujian. Untuk distribusi jangka panjang, gunakan APK release yang ditandatangani dengan keystore tetap. Jangan unggah keystore ke GitHub.
