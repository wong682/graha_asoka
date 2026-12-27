GRAHA ASOKA — B8.11
Analytics Data Management & Testing Mode
Prasyarat: B8.9 dan B8.10 sudah dipasang dan berfungsi. Patch incremental, bukan source penuh.

A. INSTALASI
1. Simpan/ekstrak ZIP di drive D agar tidak memenuhi C. Buat checkpoint GitHub Desktop untuk perubahan sebelumnya. Cadangkan database jika fasilitas backup tersedia.
2. Di Supabase project Graha Asoka, SQL Editor > New query. Buka B8_11_REPORT_CLASSIFICATION.sql dari hasil ekstrak, salin seluruh isi dan Run. Hasil yang diharapkan: migration B8.11, result READY, classified_dummy_roots 0 pada instalasi pertama. Jika error, berhenti; jangan menjalankan potongan SQL secara terpisah.
3. Salin ISI folder hasil ekstraksi (termasuk folder .github, graha_admin, graha_shop dan SQL) ke C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka. Replace files; jangan hapus folder lama. Jangan ikut commit ZIP, .env.local, API key, cache, APK atau data cadangan.
4. GitHub Desktop: branch integration-v3.2.3. Summary: B8.11 - Analytics Data Management and Test Mode. Commit dan Push origin.
5. GitHub Actions > Build Graha Admin APK > Run workflow > integration-v3.2.3. Pastikan commit B8.11. Artifact Graha-Admin-v3.2.3-B8.11-APK, versionName 3.2.3-b8.11, versionCode 11. Install APK hasil terbaru. Tidak perlu Gradle lokal.
6. Graha Shop: bila ingin menguji web, jalankan PowerShell (tanpa membuka VS Code jika RAM/disk terbatas):
   cd "C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka\graha_shop"
   npx tsc --noEmit
   npm run dev
   Tidak ada dependency baru, gunakan .env.local yang sudah ada. Bila tsc gagal, kirim pesan error, jangan deploy. Untuk website Vercel yang sudah terpasang, perlu redeploy source patch agar mode test web tersedia.

B. BERSIHKAN LAPORAN DARI DATA UJI LAMA
1. Login APK > Lainnya > Analitik & PDF A4 > Kelola Data Analitik.
2. Gunakan Semua tanggal, Semua, dan filter jenis/pencarian (nama, ID, tanggal YYYY-MM-DD, status).
3. Centang hanya booking yang diketahui merupakan pengujian, atau nota manual, pengeluaran, maintenance uji. Pilih Tandai dummy, isi alasan, konfirmasi. Maksimal 100 kelompok per batch. Memilih order/nota otomatis/koreksi berarti memilih booking asal beserta semua turunannya; bukan menghapus uang dari satu sel. Jangan tandai pelanggan asli.
4. Kembali ke analitik; Operasional adalah default. Statistik dan PDF hanya data operasional. Filter Dummy/Semua untuk pemeriksaan, bukan PDF resmi. Data sebelumnya tidak otomatis diklasifikasi oleh migrasi.
5. PDF lama yang sudah tersimpan tidak berubah; buat ekspor baru. Jika diperlukan, kembalikan klasifikasi melalui tombol Operasional dengan alasan.

C. UJI TRANSAKSI BARU
1. Lainnya > Pengaturan > Mode Pengujian. Aktifkan pada perangkat admin. Banner mode tampak selama aktif. Walk-in, nota manual, pengeluaran, maintenance baru ditandai dummy secara atomik; edit data lama tidak mengubah kelas. Pesanan, pembayaran, nota otomatis, koreksi mengikuti booking asal.
2. Tes Graha Shop: pada Mode Pengujian pilih Buat kode uji Graha Shop, salin kode. Buka http://localhost:3000/booking?test=1 (atau /booking?test=1 pada domain setelah redeploy). Pilih jadwal kosong, masukkan kode di form uji dan isi data. Kode sekali pakai, 15 menit, kode baru menggantikan kode lama yang belum dipakai. Kode salah/kedaluwarsa/terpakai ditolak; tidak jatuh ke booking biasa. URL /booking normal tidak meminta kode dan tetap operasional. Jangan membagikan kode kepada pelanggan.
3. Cek booking baru memiliki label Dummy di APK. Approve, mulai sesi saat waktunya, pesan produk, selesaikan dan konfirmasi pembayaran uji jika diperlukan. Di tabel laporan seluruh turunan harus Dummy. Cek bahwa statistik resmi dan PDF tidak bertambah karena transaksi uji. Di filter Dummy, data harus muncul.
4. Mode tidak membatalkan booking/block: slot sungguhan tetap diblokir sampai dibatalkan/diselesaikan atau expired sesuai aturan asli. Gunakan jalur cancel/maintenance asli untuk melepas slot yang masih aktif. Jangan menguji pembayaran menggunakan uang pelanggan. Mode per perangkat, kembali nonaktif saat logout/restart aplikasi. Kode web yang sudah dibuat tetap berlaku sampai digunakan/kedaluwarsa/digantikan, bahkan jika mode admin dimatikan.
5. Matikan mode pengujian. Uji booking pelanggan normal dan pastikan Operasional. Jangan konfirmasi transaksi fiktif sebagai penerimaan operasional. Semua perangkat admin harus menggunakan APK B8.11 untuk laporan resmi.

D. EDIT/TAMBAH/HAPUS
Tabel dapat digeser horizontal; baris yang dipilih menjadi kelompok klasifikasi yang sama. + Nota manual dan + Pengeluaran menggunakan formulir asli. Detail baris manual memungkinkan edit dan soft delete. Nota otomatis memakai koreksi audit. Booking/order/maintenance dikelola melalui layar asli, tidak ada edit nominal atau penghapusan transaksi otomatis secara langsung. Filter pencarian dan periode tersedia. Audit perubahan klasifikasi dapat dilihat pada Log Audit di Pengaturan. Audit 200 entri terbaru mengikuti batas snapshot B8.9.

E. VERIFIKASI DAN BATASAN
Lulus: kompilasi model/domain dengan stub anotasi Room; 31 check Kotlin pemisahan laporan; kompilasi tipe LiveGrahaRepository dan GrahaAdminViewModel dengan stub Android/JSON/auth/network/lifecycle; transpile syntax 3 file TypeScript. Tidak diuji: eksekusi SQL PostgreSQL aktual, RLS live, build Gradle/Compose penuh, tsc dengan dependencies lengkap, render/instalasi APK, transaksi end-to-end, PDF fisik. Jangan gunakan untuk laporan produksi sampai pengujian selesai.
Tidak menghapus data historis, tidak reset Supabase, tidak mengubah auth, tarif, slot, pembayaran, desain utama atau RPC lama. Menambah dua tabel klasifikasi/kode, RPC wrapper terotorisasi, financial_transactions view dengan kolom lama dan filter dummy. Data dummy tetap ada di antrean tugas/okupansi live; dashboard keuangan/unpaid hanya operasional. Tabel laporan tidak menggantikan pembukuan akuntansi. FCM, recovery pelanggan, SMTP, extension, masalah foto dan pekerjaan lain di luar revisi ini tidak dinyatakan selesai.
