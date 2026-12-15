# NiagaFlow — POS & Inventaris Tumuwuh Cafe & Bar

**NiagaFlow** adalah aplikasi Android native (Kotlin, Jetpack Compose, Material 3) untuk operasional **Tumuwuh Cafe & Bar** pada perangkat **HP (portrait)** dan **tablet (landscape)** dengan penyimpanan offline-first (Room SQLite) serta sinkronisasi cloud (Firebase Firestore).

---

## Fitur Utama & Sistem 3 Peran

- **Karyawan (POS Kasir)**: Buka/Tutup Shift (termasuk opsi wajib SO atau keluar tanpa blokir), input penjualan multi-unit (`Bar`, `Billiard`, `GOR`, `Tenant`), metode pembayaran (`Cash`, `QRIS`, `Debit`, `Bayar Nanti / Bon`), cetak & bagikan struk, kas masuk/keluar shift, serta Stock Opname (`SO`) harian.
- **Pergudangan**: Bahan & stok otomatis equity gudang, estimasi cup per takaran, deteksi otomatis barang *Di bawah standar* dari hasil SO ke *Draft Pengajuan Pembelian*, penerimaan barang masuk (*weighted average cost*), dan pelacakan pengiriman.
- **Manajemen**: Dashboard Laba Kotor & Rekapitulasi Keuangan otomatis (`Rekapitulasi Nov–Des` + per unit), persetujuan/penolakan/penyesuaian qty pengajuan gudang, riwayat login & manajemen akun (auto-logout 15 menit, hash PBKDF2/SHA-256), Audit Log, serta ekspor/impor **Excel `.xlsx`** (dengan rumus OpenXML) dan **Backup `.json`**.

---

## Unduh & Pemasangan APK (Pengguna HP / Tablet)

Setiap rilis resmi tersedia di halaman **Releases** repository ini (`https://github.com/<akun-anda>/<repo-anda>/releases/latest`).

1. Buka halaman **Releases** di peramban HP atau tablet Android (minimal Android 7.0 / disarankan Android 8.0+).
2. Unduh berkas **`NiagaFlow-vX.Y.Z.apk`** dari rilis terbaru.
3. Saat diminta oleh Android, pilih **Izinkan instalasi dari sumber ini / peramban** (*Install unknown apps*), lalu tekan **Pasang (Install)**.
4. Untuk pembaruan versi berikutnya, cukup unduh APK rilis terbaru dan pasang langsung **tanpa menghapus aplikasi lama**—seluruh data transaksi dan inventaris di perangkat tetap aman (selama memakai kunci tanda tangan / keystore rilis yang sama).

---

## Build & Pengujian Lokal

Pastikan JDK 17 dan Android SDK sudah terpasang:

```bash
# 1. Jalankan Android Lint
./gradlew :app:lintDebug --no-daemon

# 2. Jalankan Unit Test inti
./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --no-daemon

# 3. Build Debug APK
./gradlew :app:assembleDebug --no-daemon
```

APK debug hasil build berada di:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Setup Keystore & GitHub Secrets (Sekali Saja)

Aplikasi menggunakan **R8/ProGuard** dan **Resource Shrinking** pada varian `release`, dengan `keyAlias = "upload"` yang membaca lokasi serta sandi keystore dari variabel lingkungan CI. **Jangan pernah menyimpan file `.jks` atau kata sandi ke dalam repository.**

### 1. Buat Release Keystore di komputer lokal (di luar folder repo)

```bash
keytool -genkeypair -v \
  -keystore ~/niagaflow-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Simpan berkas `~/niagaflow-upload-key.jks` di tempat yang aman (misalnya pengelola sandi / penyimpanan terenkripsi pribadi). Kehilangan keystore akan mencegah pembaruan APK tanpa hapus data.

### 2. Ubah Keystore ke Base64 & simpan ke GitHub Secrets

```bash
# macOS / Linux
base64 -i ~/niagaflow-upload-key.jks | tr -d '\n'
```

Buka repository GitHub -> **Settings -> Secrets and variables -> Actions -> New repository secret**, lalu tambahkan 3 secret berikut:

| Nama Secret | Isi |
| --- | --- |
| `KEYSTORE_BASE64` | Hasil encode base64 dari `niagaflow-upload-key.jks` |
| `KEYSTORE_PASSWORD` | Kata sandi keystore (`-storepass`) |
| `KEY_PASSWORD` | Kata sandi alias `upload` (`-keypass`) |

*(Catatan: Untuk layanan Firebase, gunakan `google-services.json` lokal atau konfigurasi AI Studio Secrets; jangan menaruh kunci API rahasia di dalam kode sumber.)*

---

## Cara Merilis Versi Baru ke GitHub Releases

Workflow `.github/workflows/release.yml` berjalan otomatis setiap kali tag `v*` didorong ke GitHub:

```bash
git checkout main
git pull
git tag v1.0.0
git push origin main --tags
```

Dalam beberapa menit, GitHub Actions akan:
1. Menjalankan unit test inti.
2. Membangun `NiagaFlow-v1.0.0.apk` (instalasi langsung) dan `NiagaFlow-v1.0.0.aab` (Google Play) dengan R8 aktif.
3. Menghitung checksum SHA-256 (`NiagaFlow-v1.0.0-checksums.txt`).
4. Menerbitkan **GitHub Release** beserta catatan rilis otomatis.

---

## Kebijakan Keamanan Repository

- File keystore (`*.jks`, `*.keystore`), berkas APK/AAB hasil kompilasi, dan `.env` lokal diabaikan lewat `.gitignore`.
- Tidak ada kata sandi, PIN teks asli, atau keystore rilis yang disimpan di riwayat Git.

---

## Catatan Perubahan

### `v1.0.0`
- Rilis perdana siap produksi untuk HP (portrait) dan tablet (landscape) dengan `GridCells.Adaptive` & tata letak adaptif `WindowSizeClass`.
- Modul lengkap 3 peran (Karyawan, Pergudangan, Manajemen), Shift, POS Kasir, Bon/Piutang, Stock Opname ke Pengajuan Pembelian, Dashboard Keuangan & Rekapitulasi, Ekspor/Impor Excel & Backup JSON.
- Pipeline CI (`ci.yml`) dan Rilis APK/AAB bertanda tangan otomatis (`release.yml`).
