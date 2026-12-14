# Unduh Video (Android)

Aplikasi Android sederhana untuk mengunduh video dari YouTube, Facebook (Reels/video), TikTok, Instagram, dan ratusan situs lain. Mesinnya memakai **yt-dlp** lewat library `youtubedl-android` + ffmpeg untuk menggabungkan video & audio.

## Fitur
- Tempel link → Unduh (Video MP4 atau Audio MP3)
- Deteksi platform otomatis
- Bisa dari menu **Bagikan** aplikasi YouTube/TikTok/FB/IG → pilih "Unduh Video"
- Progres + tombol batal
- Hasil tersimpan di `Download/UnduhVideo` (tampil di galeri)
- Tombol **Update yt-dlp** — pakai ini kalau tiba-tiba gagal unduh (situs sering ganti sistem)

## Cara build

### Opsi A — Android Studio
1. Buka folder `UnduhVideo` di Android Studio (Ladybug atau lebih baru).
2. Tunggu Gradle sync selesai (unduh dependensi pertama kali cukup besar).
3. Run ke HP, atau **Build → Build APK(s)**.
4. APK ada di `app/build/outputs/apk/debug/` — pilih `app-arm64-v8a-debug.apk` untuk kebanyakan HP.

### Opsi B — Tanpa Android Studio (GitHub Actions)
1. Push folder ini ke repo GitHub.
2. Buka tab **Actions** → workflow "Build APK" berjalan otomatis.
3. Unduh APK dari bagian *Artifacts*.

## Catatan
- Pertama kali dibuka, aplikasi butuh beberapa detik menyiapkan mesin (extract python & ffmpeg).
- Ukuran APK ±60–80 MB karena membawa python + ffmpeg. Wajar.
- Video privat / yang butuh login (beberapa IG/FB) tidak bisa diunduh di versi ini.
- Aplikasi harus tetap terbuka selama mengunduh.
- Aplikasi jenis ini **tidak boleh dipasang di Google Play Store** (melanggar kebijakan YouTube/Play). Distribusikan sebagai APK langsung.
- Unduh hanya konten milik sendiri atau yang diizinkan pemiliknya.

## Struktur
```
app/src/main/java/id/unduhvideo/app/
├── App.kt                // inisialisasi yt-dlp & ffmpeg
├── MainActivity.kt       // UI (Jetpack Compose) + terima link dari "Bagikan"
└── DownloadViewModel.kt  // logika unduh, simpan ke Download, update yt-dlp
```
