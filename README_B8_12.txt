GRAHA ADMIN — B8.12: BOOKING SOUND & HISTORY RESET
Basis: B8.11; kompatibel dengan Graha Shop B9.1. Tidak mengganti source UI asli atau file Graha Shop.

PERSIAPAN
1. Pastikan B8.11 telah dipasang dan migrasinya berhasil. Cadangkan database sebelum memakai fitur hapus permanen. Jangan menggunakan data nyata untuk uji penghapusan.
2. Ekstrak patch di D:. Salin ISI folder ekstrak ke root repository graha_asoka (bukan ke graha_admin). Jangan hapus folder lama. Jangan commit arsip ZIP, .env atau secret.
3. Buka B8_12_BOOKING_HISTORY_RESET.sql di Notepad; salin semua ke Supabase SQL Editor > New query; Run. Hasil yang diharapkan: B8.12 | READY - no history deleted | true | true. Migrasi hanya memasang fungsi dan izin, tidak menghapus riwayat.
4. GitHub Desktop: branch integration-v3.2.3; commit B8.12 - Booking Notifications and History Reset; Push origin.
5. GitHub Actions > Build Graha Admin APK > Run workflow > integration-v3.2.3. Download artifact Graha-Admin-v3.2.3-B8.12-APK; install APK versi 3.2.3-b8.12 (versionCode 12). Tidak perlu Gradle lokal/npm install.

NOTIFIKASI
- Lainnya > Pengaturan > Notifikasi: aktifkan Notifikasi Booking & Walk-in; tekan Tes Notifikasi Booking dan izinkan notifikasi Android.
- Pastikan pengaturan Android untuk Aktivitas Booking (channel ID graha_booking_audible_v3) tidak senyap, volume notifikasi > 0 dan DND nonaktif untuk pengujian.
- Booking baru online: bunyi standar Android ketika snapshot baru diterima. Booking walk-in: bunyi setelah sukses server. Order produk tetap memakai ding khusus. Tidak ada bunyi untuk booking lama saat login, dan refresh berulang tidak membunyikan booking yang sama.
- App perlu terbuka, polling sekitar 15 detik + jaringan; FCM background belum dikonfigurasi. Suara bergantung pengaturan Android. Tes tombol tidak membuat booking/order.

RESET RIWAYAT
- Lainnya > Analitik & PDF A4; pilih periode Hari Ini/7 Hari/Bulan Ini/Kustom (dari dan sampai, maksimal 366 hari). Pilih Reset Riwayat Booking (Periode).
- Default Data dummy selesai: hanya booking yang sudah ditandai dummy, terminal, berakhir, tanpa slot/sesi/order aktif. Pesanan, pembayaran, nota otomatis dan koreksi UJI terkait ikut dihapus. Jika data dummy lama belum ditandai, gunakan Kelola Data Analitik dari B8.11 dahulu.
- Pilihan Booking asli batal/kedaluwarsa tanpa transaksi: hanya booking asli yang ditolak/dibatalkan/kedaluwarsa/no-show, sudah berakhir, tidak memiliki sesi, order, atau pembayaran diterima/nota. Statistik periode akan berubah. Booking asli yang dimainkan, selesai, dibayar atau memiliki kewajiban nyata tetap dilindungi. Jangan hapus riwayat asli tanpa kepastian data tidak diperlukan.
- Tekan Pratinjau dari Supabase. Periksa kode booking, tanggal, status, jumlah order, nota, pembayaran; pilih scope dengan benar. Batch maks 100. Masukkan alasan audit dan ketik HAPUS lalu Hapus permanen. Penghapusan hanya ID pada pratinjau; jika data berubah, server menolak dan perlu pratinjau baru. Tidak ada undo. PDF yang sudah diekspor tidak berubah; buat PDF baru bila perlu.
- Data pelanggan yang dipakai bersama, sesi guest, produk, nota manual, pengeluaran, dan audit log lama tidak dihapus. Penghapusan juga memengaruhi Riwayat pelanggan; slot aktif dilindungi. Penghapusan booking mengurangi jumlah baris, tidak menjamin ukuran fisik database turun segera (PostgreSQL dapat memakai ulang ruang setelah vacuum). Foto di Storage tidak dibersihkan.

UJI SEBELUM PRODUKSI
A. Tes suara booking, online dan walk-in, refresh berulang, order ding, mute/DND; buka kembali aplikasi dan pastikan booking lama tidak berbunyi.
B. Gunakan booking dummy yang sudah terminal dan berakhir. Pratinjau dulu tanpa hapus. Pastikan booking aktif, pembayaran asli dan periode lain tetap terlindungi. Buat cadangan lalu uji hapus satu batch dummy. Pastikan jumlah turun, riwayat dan PDF terbaru benar, tidak ada efek pada booking lain.
C. Uji akun tanpa hak admin: RPC harus ditolak. Uji pratinjau lama setelah perubahan data: harus ditolak, tanpa penghapusan sebagian. Jika SQL/Gradle error, kirim pesan error; jangan ulangi penghapusan jika hasil koneksi tidak pasti.

VALIDASI LOKAL: 9 tes NotificationCursor lulus; repository/ViewModel/domain lolos kotlinc dengan stub Android; pemeriksaan statis relasi FK B7.3, scope dan urutan penghapusan lulus. SQL belum dieksekusi pada PostgreSQL aktual, UI Compose dan NotificationHelper belum dikompilasi pada Android SDK, APK belum dibuild/diuji di HP. Ini patch source, bukan APK siap produksi.
