# Graha Shop — GOR Badminton Graha Asoka Sokosari (v3.2 On-Site Payment Edition)

Website khusus **pelanggan** untuk **GOR Badminton Graha Asoka Sokosari** (6 lapangan 01–06). Seluruh fitur administrasi berada secara terpisah di aplikasi Android **Graha Admin** (Kotlin + Jetpack Compose) dengan shared backend Supabase.

## Fitur Utama Customer v3.2
- **Beranda (`/`)**: Hero & greeting editable, 4 fakta ringkas GOR, fasilitas, serta satu bagian **Event & Layanan** (kartu Event + Perbaikan Frame Raket informatif dengan tautan WhatsApp resmi `085230012179` tanpa pesan prefill).
- **Booking (`/booking`)**: Pilih tanggal (hari ini + 20 hari inklusif WIB), matriks jadwal tersanitasi 6 lapangan, quote tarif dari server (`max(20000, hourly_rate * hours)`), validasi nomor WhatsApp seluler Indonesia berbasis `libphonenumber-js/max` dengan normalisasi E.164 (`+628...`), batas maksimal 3 lapangan bersamaan per nomor WA, tanpa hold/countdown, langsung `PENDING_APPROVAL`, bayar di GOR setelah bermain.
- **Produk (`/products`)**: Katalog Makanan, Minuman, dan Perlengkapan (status Tersedia / Stok Habis tanpa hitungan stok numerik). Order antar lapangan **hanya** untuk booking online dengan sesi bermain aktual aktif; bayar kepada petugas saat diterima.
- **Riwayat (`/history`)**: Status reservasi, sesi, dan pembayaran terpisah; aturan batal mandiri (pending `< created_at + 2 jam` eksklusif; approved sebelum mulai & sesi belum berjalan); notifikasi dalam website; pemulihan sesi dengan token sekali pakai dari admin.
- **Customer-Only Security**: Tidak ada rute `/admin`, tidak ada dashboard/login admin, tidak ada `/api/admin/*`. Akses langsung ke `/admin` mengembalikan halaman **404 Not Found**.

## Kontak WhatsApp Resmi
- Lokal: `085230012179`
- Internasional: `+6285230012179`
- URL: `https://wa.me/6285230012179` (tanpa pesan otomatis/prefill)

## Menjalankan Secara Lokal (PowerShell)
```powershell
npm install
npm run dev
```
Buka `http://localhost:3000`.
