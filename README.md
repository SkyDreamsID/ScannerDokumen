# Scan Dokumen — scanner laprak gratis

Aplikasi Android untuk memindai dokumen (khususnya laprak) seperti CamScanner, tapi **export PDF-nya gratis dan 100% on-device**. Tidak ada login, upload, watermark, atau paywall.

## Fitur

- Auto-deteksi 4 sudut kertas langsung di preview kamera (overlay kuning)
- Crop manual: 4 titik sudut bisa di-drag kalau deteksi otomatis kurang pas
- Perspective warp (kertas miring diluruskan jadi persegi)
- Filter: warna asli, abu-abu, kontras, biner, dan warna tajam
- Multi-halaman: tambah/hapus halaman, urut sesuai urutan scan
- OCR on-device (ML Kit) → teks disisipkan sebagai **layer tak terlihat di PDF**, jadi PDF bisa di-search/copy
- Export PDF A4 lewat **Sistem File** atau langsung **Bagikan** ke WhatsApp/Drive/dll
- Ekspor **DOCX (Word)** berisi gambar halaman + teks hasil OCR
- Import gambar dari galeri **atau file PDF** (halaman PDF jadi halaman scanner)
- Scan kode QR real-time lewat kamera atau import gambar dari galeri
- Kartu ID 2 sisi (depan + belakang) langsung jadi 2 halaman dokumen
- Tanda tangan: gambar bebas, bisa digeser dan di-resize sebelum dipakai
- Tab **Beranda / Alat / Saya** lengkap: pengaturan OCR, filter default, kualitas JPEG, about, hapus dokumen
- Hapus halaman/dokumen langsung dengan undo lewat snackbar; pencarian & "Lihat Semua" dokumen

## Arsitektur

```
app/  (Kotlin + Jetpack Compose)
  ├─ CameraX              → preview, deteksi tiap ~180ms, capture JPEG
  ├─ Compose UI           → home, crop drag, preview filter
  ├─ ML Kit               → OCR on-device
  └─ NativeScanner.java   → JNI bridge
                                 │
rust/ (cdylib → libscanner.so)  │
  ├─ imageproc.rs         → grayscale, blur, Sobel, Theil-Sen line fit, warp, filter
  ├─ geometry.rs          → homografi, irisan garis, validitas kuad
  └─ pdf.rs               → PDF 1.4 writer, embed JPEG sebagai /DCTDecode + text layer
```

Kenapa Rust? Bagian image processing dan PDF writer murni Rust, tanpa dependency berbayar. Kotlin tetap urus kamera/UI/storage karena itu memang API Android.

## Prasyarat

Toolchain sudah terinstall **portable** di mesin ini (tanpa admin; Android Studio tidak wajib ada):

| Komponen | Lokasi |
| --- | --- |
| JDK 17.0.21 | `E:\DevTools\jdk17\jdk-17.0.21.1+2` |
| Gradle 8.7 | `E:\DevTools\gradle\gradle-8.7` (wrapper sudah ada di proyek) |
| Rust 1.100 + 4 target Android | `E:\DevTools\cargo`, `E:\DevTools\rustup` |
| MinGW-w64 (linker host) | `E:\DevTools\mingw\mingw64` |
| Android SDK 35 + build-tools 35.0.0 + NDK 26.3.11579264 | `E:\AndroidSdk` |
| Flutter 3.50.1 (stable) + Dart 3.14 — opsional, app ini **tidak** pakai Flutter | `E:\DevTools\flutter` (`PUB_CACHE=E:\DevTools\pub-cache`) |

Kalau mau pasang ulang di mesin lain, yang dibutuhkan: JDK 17, Android SDK Platform 35, build-tools 35.0.0, NDK 26.3.11579264, Rust + keempat target Android (`rustup target add armv7-linux-androideabi aarch64-linux-android i686-linux-android x86_64-linux-android`), dan Python untuk linker wrapper.

> **Penting (Windows):** path proyek **tidak boleh ada spasinya**. `rust-android-gradle` memanggil linker lewat `cmd /c`, dan path berspasi bikin linking gagal (`'E:\...' is not recognized`). Makanya folder ini bernama `ScannerDokumen`, bukan `Scanner Dokumen`.

> Kalau versi NDK yang terinstall beda, ubah `ndkVersion` di `app/build.gradle.kts`.

## Build & Jalankan

Dari folder proyek, cukup jalankan:

```powershell
.\build.bat assembleDebug
```

`build.bat` otomatis men-set `JAVA_HOME`, `ANDROID_HOME`, `RUSTUP_HOME`, `CARGO_HOME`, `GRADLE_USER_HOME`, `TMP`, dan `PATH`. Argumen di belakangnya diteruskan ke `gradlew`, jadi ini juga jalan:

```powershell
.\build.bat installDebug          # install ke HP yang tersambung USB
.\build.bat assembleRelease       # APK release
.\build.bat clean assembleDebug   # build dari bersih
```

APK debug ada di `app\build\outputs\apk\debug\app-debug.apk`, APK release (signed) ada di `app\build\outputs\apk\release\app-release.apk`. Duanya sudah berisi `libscanner.so` untuk `arm64-v8a`, `armeabi-v7a`, `x86`, dan `x86_64`.

## Pasang di HP Android

Cara paling gampang: colok HP lewat USB (aktifkan *USB debugging*), lalu:

```powershell
.\install-phone.bat
```

Alternatif tanpa kabel: copy `ScannerDokumen-1.4-release.apk` (di root proyek) ke HP, buka file-nya dari File Manager, lalu izinkan *Install from unknown sources* saat diminta.

Versi 1.4 (versionCode 5, `versionName 1.4`) menambahkan: UI ala CamScanner dengan tab Beranda/Alat/Saya yang semuanya berfungsi, kartu ID 2 sisi, scan QR (kamera + galeri), import PDF, tanda tangan geser/resize, ekspor Word (DOCX), pengaturan lengkap, pencarian + "Lihat Semua", dan hapus + undo snackbar. Versi 1.2/1.3 sudah tersupersesi.

> Keystore release **tidak disertakan** di repo (sengaja diabaikan via `.gitignore`). Untuk build release, siapkan file `keystore.properties` di root proyek berisi `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`. Jangan pakai kunci testing untuk Play Store — bikin keystore baru kalau mau rilis publik. APK resmi bisa diunduh dari **GitHub Release** repo ini.

> Build pertama akan download crate Rust (`jni`, `image`) dan memakan waktu beberapa menit.

Test logika geometri & PDF writer di host (tanpa Android SDK):

```powershell
$env:RUSTUP_HOME = "E:\DevTools\rustup"
$env:CARGO_HOME  = "E:\DevTools\cargo"
$env:PATH = "$env:CARGO_HOME\bin;E:\DevTools\mingw\mingw64\bin;$env:PATH"
cd rust
cargo test --release   # pakai --release supaya path build yang sama dengan APK
```

## Emulator (opsional)

AVD `ScannerTest` (API 35, x86_64) sudah dibuat di `E:\DevTools\avd`. Jalankan:

```powershell
.\emulator.bat
```

Lalu cek dengan `adb devices` dan install APK-nya:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

> Emulator sudah kepakai WHPX (Windows Hypervisor Platform) jadi tetep ada akselerasi hardware. `-gpu swiftshader` dipakai buat rendering grafis. Kalau mau lebih cepat, colok HP lewat USB lalu `.\build.bat installDebug`.

## Kalau plugin Rust bermasalah

Alternatif manual pakai `cargo-ndk`:

```powershell
cargo install cargo-ndk
cd rust
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86 -t x86_64 -o ..\app\src\main\jniLibs build --release
```

Lalu hapus baris plugin `org.mozilla.rust-android-gradle.rust-android` dari `build.gradle.kts` (root), hapus plugin + blok `cargo { ... }` dari `app/build.gradle.kts`, dan tambahkan ini di dalam blok `android { ... }`:

```kotlin
sourceSets.getByName("main") {
    jniLibs.srcDir("src/main/jniLibs")
}
```

## Catatan

- Deteksi tepi paling akurat kalau ada kontras antara kertas dan meja. Hindari bayangan keras.
- Teks OCR hanya untuk huruf Latin (ML Kit Latin script).
- Semua proses berjalan di HP. Tidak ada data yang keluar dari perangkat.
- Filter "Biner" paling cocok untuk teks hitam di atas kertas putih; untuk laprak berwarna, pakai "Kontras" atau "Tajam".

## Struktur penting

| File | Fungsi |
| --- | --- |
| `rust/src/imageproc.rs` | deteksi sudut + warp + filter |
| `rust/src/pdf.rs` | penyusun PDF & text layer |
| `rust/src/lib.rs` | exported JNI functions |
| `app/src/main/java/com/rifki/scannerdokumen/NativeScanner.java` | deklarasi `native` (JNI) |
| `app/src/main/java/com/rifki/scannerdokumen/ui/CameraScreen.kt` | CameraX + overlay deteksi |
| `app/src/main/java/com/rifki/scannerdokumen/ui/CropScreen.kt` | crop 4 sudut |
| `app/src/main/java/com/rifki/scannerdokumen/ui/PreviewScreen.kt` | filter + OCR + tanda tangan + aksi ekspor |
| `app/src/main/java/com/rifki/scannerdokumen/ui/QrScreen.kt` | scan QR CameraX + import galeri (ML Kit barcode) |
| `app/src/main/java/com/rifki/scannerdokumen/ui/IdCardScreen.kt` | kartu ID depan/belakang |
| `app/src/main/java/com/rifki/scannerdokumen/ui/SignatureEditor.kt` | gambar + geser/resize tanda tangan |
| `app/src/main/java/com/rifki/scannerdokumen/ui/HomeScreen.kt` | Beranda/Alat/Saya + pencarian |
| `app/src/main/java/com/rifki/scannerdokumen/util/DocxExporter.kt` | penulis file DOCX (gambar + teks OCR) |
| `app/src/main/java/com/rifki/scannerdokumen/util/PdfImporter.kt` | import halaman dari PDF |
| `app/src/main/java/com/rifki/scannerdokumen/util/SettingsStore.kt` | simpan pengaturan lokal |
