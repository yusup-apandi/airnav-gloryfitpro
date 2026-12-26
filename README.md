# AirNav — Google Maps → Citijungle GPS Air (GloryFitPro)

> **Download APK (v1.2.0, ~15 MB):** [Unduh app-debug.apk](https://raw.githubusercontent.com/yusup-apandi/airnav-gloryfitpro/refs/heads/apk/app-debug.apk) (atau lihat branch [`apk`](https://github.com/yusup-apandi/airnav-gloryfitpro/tree/apk))

Aplikasi Android ringan (Kotlin + Jetpack Compose) untuk meneruskan petunjuk belokan (*turn-by-turn*) dari **Google Maps** ke smartwatch **Citijungle GPS Air** lewat **Mode Layar Musik (Standby terus)** dan/atau **Notifikasi GloryFitPro**.

## Kenapa perlu aplikasi jembatan?
Notifikasi navigasi Google Maps bersifat *ongoing* (berjalan terus) dan diperbarui setiap detik, sehingga aplikasi pendamping seperti GloryFitPro sering mengabaikan pembaruannya atau tidak menampilkan jarak ke belokan.

**AirNav** bekerja dengan cara:
1. Membaca notifikasi navigasi Google Maps lewat `NotificationListenerService`.
2. Mengekstrak arah manuver (Bahasa Indonesia & Inggris), nama jalan, jarak belokan (mendukung format klasik maupun Android 16 `ProgressStyle`), dan ETA.
3. Memfilter pembaruan berulang (anti-spam / anti-jitter / proteksi sinyal "tiba" palsu).
4. Mengirim ulang sebagai **notifikasi biasa berprioritas tinggi** dengan tag baru setiap kali ada manuver baru atau peringatan pra-belok (default `≤ 150 m`).

## Cara Pasang & Setup di HP Android
1. Install file APK (`app-debug.apk`) ke HP Android kamu (izinkan *Install from unknown sources* jika diminta).
2. Buka **AirNav** dan ikuti 4 langkah di layar utama:
   - **Izin Kirim Notifikasi** (Android 13+) → *Izinkan*
   - **Akses Notifikasi** → aktifkan **AirNav Google Maps Bridge**
   - **Bebas Optimasi Baterai** → *Izinkan* (lakukan hal yang sama untuk **GloryFitPro**)
   - **Buka GloryFitPro** → *Perangkat → Notifikasi Aplikasi*:
     - Aktifkan **AirNav** (atau **Lainnya/Other** jika AirNav tidak muncul di daftar aplikasi populer).
     - Matikan **Google Maps** di GloryFitPro agar tidak muncul notifikasi dobel.
3. Kembali ke **AirNav**, tekan **Kirim Tes** untuk memastikan notifikasi muncul di layar Citijungle GPS Air.
4. Tekan **Tes Panah** untuk mengecek apakah font jam kamu mendukung simbol panah:
   - Jika muncul kotak (`□`), ubah **Gaya Panah** di Pengaturan ke **Teks Pendek** (`[KANAN] 200 m`).

## Catatan Penggunaan
- Jika saat navigasi nyata di Google Maps notifikasi tidak terkirim, buka bagian **Log Diagnostik** di dalam AirNav untuk melihat payload mentah (`RAW` / `FILTER` / `KIRIM`) dari Google Maps di versi Android kamu.
- Di HP merek Xiaomi/Redmi/OPPO/vivo/Realme/Infinix, disarankan juga mengunci (*lock*) **AirNav** dan **GloryFitPro** di layar *Recent Apps* serta mengaktifkan *Autostart* agar tidak dimatikan sistem saat layar HP mati.

## Struktur Proyek
```text
app/src/main/java/id/airnav/watch/
├── model/NavModels.kt                 # Model data manuver, pengaturan, dan event
├── core/
│   ├── ManeuverClassifier.kt          # Klasifikasi instruksi ID & EN
│   ├── MapsNotificationParser.kt      # Parser klasik + Android 16 ProgressStyle
│   ├── NotificationFormatter.kt       # Format ringkas untuk layar bulat 1.32"
│   └── NavigationRelayEngine.kt       # Filter anti-spam, pra-belok, anti-jitter
├── data/
│   ├── SettingsStore.kt               # Penyimpanan preferensi (SharedPreferences)
│   └── RelayState.kt                  # State live & log diagnostik
├── service/
│   ├── NotificationRepublisher.kt     # Kirim notifikasi non-ongoing tag baru
│   └── MapsNotificationListener.kt    # NotificationListenerService Google Maps
└── ui/
    ├── theme/AirNavTheme.kt           # Tema gelap AMOLED
    └── MainActivity.kt                # UI Jetpack Compose + pratinjau layar jam
```

## Build Ulang dari Source (Opsional)
Buka folder `AirNav` di **Android Studio**, atau jalankan lewat terminal:
```bash
gradle testDebugUnitTest assembleDebug
```
Hasil APK debug berada di:
`app/build/outputs/apk/debug/app-debug.apk`
