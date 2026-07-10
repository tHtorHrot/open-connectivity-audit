# Panduan cepat Bahasa Indonesia

## Fungsi sistem

Open Connectivity Audit terdiri dari dua komponen:

1. Aplikasi Android untuk mengambil GPS dan memasukkan data sinyal secara offline.
2. Dashboard laptop untuk menerima setoran, menampilkan peta, menyaring data, dan membuat cadangan.

Sistem dapat dipakai di wilayah mana pun. Nama proyek, wilayah, negara, operator, rute, dan titik tidak dikunci pada lokasi tertentu.

## Menjalankan dashboard

### Windows

Klik dua kali:

```text
dashboard\start_dashboard.bat
```

Dashboard terbuka di:

```text
http://127.0.0.1:5000
```

### Pengaturan pertama

Buka panel **Konfigurasi Dashboard**, lalu isi:

- Judul dashboard
- Kode proyek, misalnya `DESA-A`
- Nama proyek
- Nama wilayah
- Negara
- Latitude dan longitude pusat peta
- Zoom awal

Klik simpan.

## Mengatur aplikasi Android

Buka menu pengaturan, lalu isi:

- Kode proyek yang sama dengan dashboard
- Nama proyek
- Wilayah survei
- Negara
- Nama surveyor
- Alamat server laptop

Contoh alamat server:

```text
http://192.168.137.1:5000
```

Tekan **Tes Server API V3**.

## Pengukuran di lapangan

1. Buka **Tambah Pengukuran**.
2. Isi kode rute dan kode titik.
3. Tekan **Ambil GPS** dan tunggu akurasi membaik.
4. Buka aplikasi pemantau jaringan seperti NetMonster.
5. Salin data serving cell utama.
6. Simpan data di HP.

Untuk 4G dan 5G, isi Band, CI/NCI, PCI, RSRP, RSRQ, dan SINR/SNR. Untuk titik tanpa jaringan, pilih **Tidak ada layanan**.

## Menyetorkan data

1. Nyalakan dashboard laptop.
2. Aktifkan hotspot laptop atau gunakan Wi-Fi lokal yang sama.
3. Hubungkan HP ke jaringan tersebut.
4. Tekan **Setor Data ke Laptop**.
5. Periksa bahwa jumlah data belum disetor berkurang.
6. Buka dashboard dan pastikan titik muncul.

Data tidak langsung dihapus dari HP setelah disetor.

## Cadangan

Di aplikasi Android, buat cadangan JSON atau ekspor CSV. Di dashboard, unduh cadangan SQLite atau ZIP lengkap setelah setiap sesi survei.
