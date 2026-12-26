# PROJECT_CONTEXT — Graha Shop v3.2

- **Produk**: Website **khusus pelanggan** `Graha Shop` untuk GOR Badminton Graha Asoka Sokosari (lapangan `01`–`06`).
- **Pemisahan Produk**: Operasional dan administrasi (approval booking, start/end sesi, CRUD produk/konten, Nota, analitik) dijalankan **sepenuhnya terpisah** melalui aplikasi Android **Graha Admin** (Kotlin + Jetpack Compose). Tidak ada halaman atau API admin di Graha Shop.
- **Model Pembayaran**: 100% bayar di GOR (booking setelah bermain, produk saat diterima petugas). Tidak ada payment gateway, refund otomatis, cashback, hold checkout, OTP, POS, membership, atau promo.
- **Stack Web**: Next.js 15 App Router, React 19, TypeScript, Tailwind CSS v4, Motion, Lucide React, Zod, `libphonenumber-js`.
- **Single Source of Truth**:
  - Kontak resmi WhatsApp: `/lib/config/contact.ts` (`6285230012179` / `085230012179`, tanpa prefill).
  - Validasi nomor seluler Indonesia (E.164 `+628...`): `/lib/validation/phone.ts`.
  - Aturan bisnis booking/tarif/WIB/cancel: `/lib/domain/rules.ts`.
  - Skema Zod API: `/lib/validation/schemas.ts`.
- **Persistence Pratinjau vs Produksi**: Pratinjau lokal menggunakan server store atomik `.data/graha-db.json` (untuk demonstrasi lokal tanpa kredensial cloud). Skema shared database produksi tetap tersedia dan tidak dihapus di `/supabase/migrations/20261225000001_graha_asoka_v3_2.sql`.
