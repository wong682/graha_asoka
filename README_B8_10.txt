GRAHA ADMIN B8.10 — targeted UI fixes + walk-in hour validation
BASE: source v3.2.3 + B8 + B8.9. Apply ONLY after B8.9 is installed.

Pemasangan (tidak perlu Gradle lokal atau VS Code):
1. Cadangkan/commit B8.9 terlebih dahulu. Simpan ZIP pada drive D jika C penuh.
2. Supabase SQL Editor: jalankan B8_10_WALK_IN_CURRENT_HOUR.sql sekali.
   Hasil: migration B8.10, WALK_IN current WIB hour enabled; ONLINE future only.
   Jika error, jangan paksa atau ubah RPC secara manual. Kirim error.
   Migrasi mengubah hanya satu kondisi waktu RPC create_graha_booking,
   menjaga fungsi lainnya dan hak akses. Jika kondisi lama tidak cocok, rollback.
3. Ekstrak ZIP di drive D. Salin ISI folder ekstrak ke root repo graha_asoka
   (folder yang berisi graha_admin dan graha_shop), Replace files bila diminta.
   Jangan menghapus folder lama. Jangan commit ZIP cadangan, .env atau secrets.
4. GitHub Desktop branch integration-v3.2.3: commit B8.10 - Admin UI bug fixes, Push origin.
5. GitHub Actions Build Graha Admin APK: Run workflow branch integration-v3.2.3.
   Unduh artifact Graha-Admin-v3.2.3-B8.10-APK. APK versi 3.2.3-b8.10, versionCode 10.
6. Install/update HP. Jika konflik signature, jangan uninstall sebelum mempertimbangkan data lokal.

Perbaikan:
- Kartu booking: harga satu baris di atas kode booking, kode tidak merebut ruang harga.
- Chip pilihan: hijau gelap, label putih, centang; ringkasan kategori/lapangan/jam/durasi.
- Pratinjau foto produk/banner event/foto layanan frame sebelum simpan, pesan jika gambar gagal dimuat.
- Event: satu area scroll, tombol Batal/Simpan setelah field, tanpa IME padding ganda.
- Walk-in: validasi jam berjalan atau sesudahnya, WIB, 20 hari, jam bulat; UI diperbarui 5 detik,
  validasi lagi saat submit dan repository. Server tetap memeriksa konflik/jam operasional dan akses admin.
  Contoh 14:30 WIB: 14:00 boleh jika slot kosong, 13:00 ditolak. Booking ONLINE tidak berubah.

Verifikasi yang dilakukan di sandbox:
- Kotlin domain compile; 10 assertion baru + 6 assertion regresi sebelumnya PASS.
- Perbandingan definisi SQL dari CSV B7.3: tepat 1 kondisi waktu diganti; ACL tercatat sesuai.
- YAML parse; ZIP integrity; file list tanpa Graha Shop, kredensial, perubahan Auth/nav.
- Tidak dilakukan: build Android penuh, Compose rendering, eksekusi Supabase live, upload media aktual.

UAT: cek harga pada layar kecil, kategori terpilih, foto hasil picker, lapangan blok,
keyboard di deskripsi event, foto layanan, pemilihan walk-in; uji jam sebelumnya ditolak,
jam berjalan/berikutnya hanya jika bebas, serta pelanggan online tetap tidak dapat memesan jam lalu.
Periksa bahwa upload benar-benar berhasil setelah simpan; preview lokal bukan bukti upload.
B8.10 bukan penyelesaian fitur B8.9 yang masih tertunda. Tidak ada perubahan desain utama atau Graha Shop.
