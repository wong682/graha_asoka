B8.14 - Receipt Amount Layout Hotfix

Basis: ReceiptsScreen.kt B8.11 (tidak ditimpa B8.12/B8.13), Gradle dan workflow B8.13.
Perubahan: ID nota pindah ke baris sendiri; nominal tetap satu baris, sejajar kanan dengan badge jenis nota. Nominal panjang dapat digeser horizontal jika ruang sangat sempit. Format, warna koreksi negatif, data, filter, aksi edit/hapus manual dan koreksi audit tetap sama. Versi APK 3.2.3-b8.14 (14), artifact Graha-Admin-v3.2.3-B8.14-APK.

Pemasangan:
1. Ekstrak ZIP di D:, salin isi ke folder utama repository graha_asoka, pilih Replace.
2. Commit B8.14 - Receipt Amount Layout Fix pada integration-v3.2.3, lalu Push origin.
3. GitHub Actions > Build Graha Admin APK > Run workflow > integration-v3.2.3.
4. Download artifact B8.14 setelah build hijau, install APK. Jika konflik tanda tangan, jangan uninstall sebelum memastikan cadangan dan akses akun admin.
5. Uji halaman Nota: otomatis, manual dan koreksi (negatif), ID panjang, layar sempit, ukuran font besar. Pastikan nilai dan total sama dengan sebelum patch. Gunakan data dummy untuk pengujian transaksi baru. Jangan hapus nota asli untuk menguji tampilan.

Tidak ada SQL, perubahan backend, dependensi baru, atau perubahan source Graha Shop. Push ke branch produksi dapat memicu deployment otomatis Vercel; tidak perlu redeploy manual.
Validasi: diff sumber diperiksa, perubahan dibatasi pada header kartu nota, import Box dan metadata versi; ZIP diuji integritas. Belum dikompilasi dengan Gradle atau diuji di perangkat fisik.
