# DECISIONS

1. **Strict Customer-Only Boundary**: Seluruh rute `/admin`, `/api/admin/*`, dan komponen administrasi dihapus dari repository web Graha Shop. Pengelolaan GOR dilakukan melalui aplikasi Android Graha Admin terpisah menggunakan Supabase Auth & RLS.
2. **Single Source of Truth Kontak WhatsApp**: Nomor resmi `085230012179` (`6285230012179`) dipusatkan di `/lib/config/contact.ts` dengan fallback otomatis apabila `website_settings.whatsapp_number` kosong atau masih berupa placeholder. Semua link `wa.me` wajib tanpa `?text=`.
3. **Validasi Nomor Seluler Indonesia dengan `libphonenumber-js/max`**: Menggunakan metadata penuh untuk memastikan nomor benar-benar bertipe seluler Indonesia (`MOBILE` / `FIXED_LINE_OR_MOBILE`) dan menormalisasi seluruh format valid ke E.164 `+628...` secara konsisten di client dan server.
4. **Konservatif terhadap Pola Angka**: Pemeriksaan angka berulang (`7+ digit sama berturut-turut` atau seluruh angka identik/sekuens palsu umum) menjaga agar nomor asli pelanggan tidak tertolak.
5. **Satu Pemilik Skema Database**: File `/supabase/migrations/20261225000001_graha_asoka_v3_2.sql` tetap dipertahankan karena digunakan bersama oleh Graha Admin dan backend Supabase.
