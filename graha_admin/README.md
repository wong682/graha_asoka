# Graha Admin (v3.2 — On-Site Payment MVP)

Aplikasi operasional internal **GOR Badminton Graha Asoka Sokosari** (6 lapangan: 01–06) berbasis **Kotlin + Jetpack Compose + Material 3**.

## Fitur Utama
- **Dashboard**: Penerimaan bersih hari ini, Pending Booking, Order Aktif, Lapangan Aktif, Belum Dibayar (Unpaid), serta grid okupansi 6 lapangan secara langsung.
- **Booking & Jadwal 6 Lapangan**: Daftar & Matriks 6 Lapangan, booking Walk-in, Approve / Reject (alasan wajib), Reschedule (durasi & harga tetap), Block Maintenance, Mulai/Akhiri/Extend Sesi, No-Show setelah toleransi 20 menit, dan Konfirmasi Pembayaran di tempat.
- **Order Lapangan**: Antrean `Menunggu` / `Diproses` / `Selesai` / `Cancel`, batal item dengan hitung ulang total otomatis, konfirmasi bayar terpisah, dan channel notifikasi bunyi **ding** khusus order baru.
- **Katalog Produk**: CRUD makanan, minuman, perlengkapan (foto via Android Photo Picker), toggle `Tersedia` / `Stok Habis` (tanpa stok numerik). Mengubah ke Stok Habis / hapus otomatis membatalkan item pada order berstatus `Menunggu`.
- **Nota Penerimaan**: Otomatis (1× saat pembayaran dikonfirmasi), Manual (Penjualan Langsung / Jasa Perbaikan Frame Raket onsite), Edit/Soft Delete Nota Manual dengan audit, dan Koreksi Audit bertanda untuk Nota otomatis.
- **Pengeluaran GOR**: CRUD dengan kategori dan foto bukti opsional via Photo Picker.
- **Analitik & PDF A4**: Filter WIB (Hari Ini / 7 Hari / 30 Hari), Surplus tercatat (tanpa Unpaid), Utilisasi bermain aktual vs dipesan, grafik Jam Ramai, Produk Terlaris, serta ekspor/share/cetak PDF A4.
- **Kelola Website (CMS v3.2)**: Hero/greeting/info/kontak WA resmi (link WA tanpa prefill), CRUD Event (default Draft, auto-hide setelah selesai), CRUD Perbaikan Frame Raket (informatif saja, tanpa checkout).
- **Pengaturan & Log Audit**: Jam buka/tutup & tarif global (deteksi konflik booking lama, minimum tetap Rp20.000), preferensi channel notifikasi & tes ding, penerbitan token recovery WA sekali pakai, dan log audit.

## Catatan Mode Koneksi
- **Mode Simulasi Lokal (Dummy)**: Tersedia langsung agar seluruh alur operasional & aturan bisnis v3.2 dapat diuji di perangkat/emulator tanpa server produksi. Data dummy terpisah di database Room lokal (`graha_admin_local_preview.db`).
- **Koneksi Server API**: Antarmuka Retrofit `GrahaApiService` mengikuti kontrak `/v1` pada `07_shared_backend_api_contract_v3.2`. Token JWT hanya disimpan di memori sesi.

## Verifikasi Lokal (PowerShell)
```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```
