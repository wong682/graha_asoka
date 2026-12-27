GRAHA ADMIN — B8.13 | Notification Permission & Graha Sounds
Basis: source v3.2.3 + B8.9–B8.12. Patch Android only; keep B8.12 SQL and B9.1 Shop as-is.

INSTALL
1. Ekstrak ZIP ke D: dan salin ISINYA ke root repository C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka. Replace files; jangan hapus folder lama. Pastikan B8.12 sudah terpasang. Tidak perlu SQL, npm install atau build Gradle lokal.
2. GitHub Desktop: integration-v3.2.3; commit B8.13 - Notification Permission and Custom Sounds; Push origin.
3. GitHub Actions > Build Graha Admin APK > Run workflow > integration-v3.2.3. Artifact Graha-Admin-v3.2.3-B8.13-APK; APK Graha-Admin-v3.2.3-B8.13-debug.apk; versionName 3.2.3-b8.13, versionCode 13.
4. Install APK terbaru, login. Jika signing debug berbeda dan update ditolak, jangan hapus aplikasi sebelum memastikan tidak ada data lokal penting. Data Supabase tidak dihapus oleh uninstall, tetapi preferensi lokal dan sesi login dapat hilang.

BEHAVIOR
- Setelah login sukses, apabila izin notifikasi belum aktif, dialog penjelasan muncul. Izinkan notifikasi meminta POST_NOTIFICATIONS pada Android 13+; Android lama atau penolakan permanen membuka Settings. Nanti menutup dialog dan admin tetap bisa bekerja. Pada login berikutnya, izin belum aktif dapat ditanyakan kembali. Tidak memaksa izin atau mengubah DND.
- Lainnya > Pengaturan > Notifikasi: kelola izin, status tiap channel, volume/ringer/DND, buka pengaturan channel Android, tes booking dan tes order. Status disegarkan saat kembali dari Settings.
- Booking online dan walk-in sukses: booking_chime.wav, nada dua ketukan baru (0.85 s). Order baru: order_ding.wav asli dari v3.2.3 (0.85 s, byte identik). Approval biasa senyap. Preferensi notifikasi admin tetap berlaku.
- Channel baru graha_booking_custom_v4 dan graha_order_custom_v4 digunakan karena Android tidak mengizinkan aplikasi mengganti suara channel yang sudah dibuat. Channel lama tidak dihapus. Pilihan user pada channel baru tetap dihormati. Android 26+ memakai suara channel; API 24–25 memakai suara pada notification builder. URI raw menggunakan nama resource, bukan ID integer. Android/OEM bisa menentukan suara channel; uji nyata diperlukan. Tidak ada MediaPlayer kedua atau suara default yang ditetapkan oleh kode patch.
- Tombol tes memakai channel notifikasi nyata, bukan volume media atau transaksi dummy. Status 'dikirim' tidak membuktikan speaker berbunyi. Tes booking/order terpisah dengan jeda beberapa detik (Android dapat membatasi notifikasi berturut-turut).
- Booking online dan order masih polling saat APK terbuka sekitar 15 detik + jaringan. Push FCM ketika APK tertutup belum terintegrasi. Reset history B8.12 tidak diubah.

TEST ON PHONE
A. Jika izin sudah diberikan, popup tidak perlu tampil. Untuk menguji skenario izin belum aktif, nonaktifkan izin app lewat pengaturan Android, logout-login lagi, lalu pilih Izinkan/Buka pengaturan dan aktifkan. Uji Nanti dan penolakan: tidak menghalangi dashboard.
B. Pastikan volume notifikasi aktif, mode Normal, DND off. Di Pengaturan Graha Admin pastikan kedua preferensi aktif; tes booking lalu tes order. Pastikan nada berbeda dan tidak ganda. Jika masih nada HP/senyap, periksa dua kategori baru (Graha — Nada Booking & Walk-in; Graha — Ding Order Baru) di pengaturan Android. Pengaturan HP dapat mengesampingkan default aplikasi.
C. Buat booking Shop dengan kode dummy B8.11, APK terbuka; tes walk-in dummy dan order produk dummy dari sesi online aktif. Verifikasi nada sesuai jenis, refresh tidak memutar ulang. Coba DND dan izin dicabut: notifikasi harus mengikuti pengaturan OS. Jangan hapus data asli untuk tes.

VALIDATION HERE
6 file Kotlin/KTS lolos parser Kotlin PSI. NotificationHelper dikompilasi dan dites dengan stub Android: izin, app notification off, custom URI, dedup, approval silent, switch order off, tes order route, pilihan channel tidak ditimpa, API24 custom URI. Ini simulasi, bukan Android SDK. Dua WAV PCM 16-bit mono 44.1 kHz dapat dibaca, order WAV identik dengan sumber. Manifest baseline sudah punya POST_NOTIFICATIONS. Build APK penuh, popup dan suara pada HP belum diuji. Tidak ada akses DB atau SQL dalam patch ini.
