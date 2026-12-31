# Komik Box — Android

Versi Android dari [Komik Box](https://github.com/septianadi27/komikbox) (iOS): pembaca komik native dengan katalog publik Shinigami API, Jelajah, Cari, Rak (bookmark 4 status, riwayat baca, unduhan offline), Detail, Reader gulir (auto-scroll, tap ½ layar, always-wake timeout, progress selalu tampil) dan Pengaturan.

## Stack
Kotlin · Jetpack Compose (Material 3) · Room · DataStore · Coil · OkHttp · kotlinx.serialization. minSdk 26, target/compile 35, versi 1.0.1.

## Build
- Lokal: butuh JDK 17 + Android SDK (platform 35, build-tools 35.0.0). `./gradlew testDebugUnitTest assembleRelease`.
- CI: GitHub Actions (`.github/workflows/android.yml`) — push `main` → unit test + APK → pre-release `android-latest`; tag `v*` → GitHub Release. APK release ditandatangani debug keystore otomatis (siap sideload).

## Data
Semua data pengguna (bookmark, progres baca, riwayat, unduhan) tersimpan lokal di perangkat (Room + folder `files/downloads`). Tanpa login.
