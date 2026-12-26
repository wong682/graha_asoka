# v3.2.2 Tahap A
- Android: rentang tanggal WIB inklusif, jadwal overlap lintas hari, editor event fullscreen, splash native, gate jaringan awal dan dialog offline.
- Web: jadwal, quote dan booking membaca interval maintenance absolut.
- SDK 36 dipertahankan; versi APK 3.2.2.
- Belum build Android / Next.js di lingkungan ini. Uji GitHub Actions dan HP.
- OTP masih mock. Room dan web store belum sinkron. Gate jaringan bukan pemeriksaan Supabase dan bukan jaminan pembatalan request yang sudah berjalan. Dialog lain belum diaudit runtime.
- SQL existing mempunyai start_at/end_at tetapi belum proteksi atomik lintas booking/maintenance; jangan jalankan migration sebelum Tahap B. Belum ada migration baru.
- Signing debug lama dibuat ulang di runner; update APK mungkin perlu uninstall (hapus data lokal). Jangan uninstall jika data penting.
