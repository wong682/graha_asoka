# CHANGELOG

## v3.2.1 — 2026-12-25 (Comprehensive Audit & Customer-Only Refinement)
- **P0 Admin Removal**: Menghapus seluruh antarmuka, halaman `/admin`, API `/app/api/admin/**`, `components/admin/admin-console.tsx`, `lib/server/admin-auth.ts`, schema admin, helper cookie/password admin, serta tautan `Panel Admin` di footer. Menambahkan halaman `/app/not-found.tsx` (404). Shared migration Supabase tetap dipertahankan untuk aplikasi Graha Admin.
- **P0 Centralized Official WhatsApp**: Membuat Single Source of Truth `/lib/config/contact.ts` menggunakan nomor resmi `085230012179` (`https://wa.me/6285230012179`, tanpa prefill) dan mengganti placeholder `6280000000000` di seed maupun persisted store.
- **P0 Strict Phone Validation**: Menambahkan `/lib/validation/phone.ts` berbasis `libphonenumber-js/max` untuk validasi nomor seluler Indonesia, pencegahan pola angka acak/berulang/placeholder secara konservatif, normalisasi E.164 (`+628...`) di frontend dan server API, serta UX error inline aksesibel (`inputMode="tel"`, `autoComplete="tel"`, `onBlur`, auto-clear, auto-focus).
- **Regression & UX Fixes**: Memperkuat guard anti-double-submit booking (`submitLockRef`), sinkronisasi clamp durasi dan status loading quote, serta menambahkan tautan bantuan WhatsApp resmi pada state error dan pemulihan riwayat.

## v3.2.0 — 2026-12-25 (On-Site Payment MVP)
- Membangun fondasi `Graha Shop` (Next.js 15 App Router, TypeScript, Tailwind v4, Motion, Zod) dan migrasi SQL Supabase PostgreSQL v3.2.


## v3.2.1 — patch awal
Lihat PATCH_REPORT_v3.2.1.md untuk perubahan, tes dan blocker.
