# DEVELOPMENT_PROGRESS — Graha Admin v3.2

| Tahap | Status | Catatan |
|---|---|---|
| Identitas, Font, App Icon Adaptif & Aset Visual | Selesai | `Graha Admin`, `Inter` + `Plus Jakarta Sans`, ikon adaptif + 4 foto editorial |
| Design System & Domain Rules v3.2 | Selesai | Palette resmi, WIB formatters, `BusinessRules.kt` |
| Persistence Room (Local Preview) & Kontrak Retrofit `/v1` | Selesai | `GrahaDatabase`, `GrahaRepository`, `GrahaApiService`, `ApiClientFactory` |
| Sign-In & Adaptive Navigation Shell | Selesai | Mode Simulasi Lokal terlabel vs Konfigurasi Endpoint API; Bottom Nav / Rail |
| Dashboard, Booking, Jadwal 6 Lapangan & Sesi | Selesai | Walk-in, Block, Approve/Reject, Reschedule, Start/End/Extend/No-Show, Konfirmasi Bayar |
| Order Lapangan, Katalog, Nota & Pengeluaran | Selesai | Item cancel recalc, availability auto-cancel, Photo Picker, Nota audit correction |
| Analitik + PDF A4, Kelola Website CMS & Pengaturan | Selesai | Chart Canvas, `AnalyticsPdfGenerator`, Event/Frame Draft & WA tanpa prefill, Recovery token |
| Unit Test Aturan Bisnis v3.2 | Selesai | `BusinessRulesTest.kt` (lulus via `./gradlew :app:testDebugUnitTest`) |
| Audit & Refinement v3.2.1 (P0–P1) | Selesai | Bentrok booking & horizon 20 hari, validator WA E.164, login in-memory + remembered email, safe area/scroll/dialog, date picker & lifecycle event, audio ding WAV nyata + diagnostik, profil admin + WA resmi `085230012179` |
| Mock Authentication Development v3.2.2 | Selesai | `AuthService` modular, `MockAuthService` terisolasi di `src/debug/` (nonaktif di `src/release/`), autofill semantics, hapus bypass login, lulus unit test |
| Auth, Account Management & OTP Recovery v3.2.3 | Selesai | Fixture `handsomeguy082@gmail.com`, `DevCredentialStore` PBKDF2, Ganti Email/Password, Lupa Sandi 4 langkah + OTP simulasi `123456`, Settings 4 section (A–D), lulus `MockAuthServiceTest`, `AuthSessionManagerTest`, `BusinessRulesTest`, `compile_applet`, dan `compileReleaseKotlin` |
| Integrasi Backend Supabase Cloud Live & FCM Server | Belum (Blocker Eksternal) | Menunggu deployment Supabase URL, service/FCM server key & akun admin produksi |
