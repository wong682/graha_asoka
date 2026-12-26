# CHANGELOG — Graha Admin

## v3.2.3 — Auth, Account Management & Password Recovery Refinement (2026-12-25)
- **Akun development terbaru (`src/debug/`)**: Mengganti akun simulasi development menjadi `handsomeguy082@gmail.com` / `admin123` (sebagai initial fixture; tidak lagi menggunakan `admin@grahaasoka.test`). Terisolasi penuh di `src/debug/` dan tidak masuk ke build `release`.
- **Verifier hash PBKDF2 (`DevCredentialStore`)**: Perubahan email dan password simulasi kini disimpan di DataStore debug terpisah menggunakan hash `PBKDF2WithHmacSHA256` bersalt (bukan password mentah) sehingga konsisten setelah restart di perangkat yang sama.
- **Kontrak `AuthService` lengkap**: Menambahkan `getSession`, `updateEmail`, `updatePassword`, `requestPasswordReset`, `verifyResetOtp`, dan `resetPassword` agar siap ditukar ke `SupabaseAuthService` tanpa redesign UI.
- **Lupa Sandi & Simulasi Email OTP (`123456`)**: Menambahkan tautan `Lupa Sandi?` di halaman login dan alur 4 langkah (`Request Email` → `Verifikasi OTP 6 digit` → `Buat Password Baru` → `Sukses`) dengan auto-focus, paste 6 digit, keyboard numerik, countdown 60 detik, kedaluwarsa 5 menit, batas 5 percobaan, single-use OTP & recovery token, serta banner eksplisit bahwa email belum dikirim sungguhan.
- **Pengaturan & Logout terstruktur**: Mengelompokkan ulang `SettingsScreen` menjadi **A. Profil**, **B. Akun & Keamanan** (email privat, Ganti Email Akun, Ganti Password), **C. Notifikasi**, dan **D. Sesi (Logout)** sambil mempertahankan seluruh fitur operasional dan audit. Menambahkan `ChangeEmailDialog`, `ChangePasswordDialog`, dan `PasswordPolicy` bersama.
- **Pengujian otomatis**: Memperluas `MockAuthServiceTest` dan `AuthSessionManagerTest` untuk login baru, ganti email, ganti password, kebijakan password kuat, OTP valid/salah/kedaluwarsa/lockout/cooldown/single-use, serta anti-enumerasi.

## v3.2.2 — Temporary Development Mock Authentication (2026-12-25)
- **Autentikasi modular (`AuthService`)**: Memisahkan logika autentikasi dari UI melalui interface `AuthService` dan `AuthServiceProvider` agar siap diganti dengan `SupabaseAuthService` tanpa membuat ulang `AdminSignInScreen`.
- **Mock Auth khusus development (`src/debug/`)**: Menambahkan `MockAuthService` khusus varian `debug`/preview (akun simulasi `admin@grahaasoka.test`), terisolasi dari build `release` (`DisabledReleaseAuthService` di `src/release/`). Tidak memberikan akses ke API atau database produksi (`accessToken = null`, `AppMode.LOCAL_PREVIEW`).
- **UX halaman login**: Menghapus tombol bypass tanpa kredensial dan form konfigurasi Supabase sementara, menambahkan loading state, banner error inline, toggle show/hide password, dukungan Android Autofill (`ContentType.Username + EmailAddress` & `ContentType.Password`), dan remembered email opsional tanpa menyimpan password mentah.
- **Pengujian otomatis**: Menambahkan `MockAuthServiceTest` dan `AuthSessionManagerTest` (Robolectric) untuk validasi login valid, email normalisasi, penolakan kredensial salah/case-sensitive/kosong, guard nonaktif produksi, logout, dan kebijakan remembered email.

## v3.2.1 — Audit & Refinement (2026-12-25)
- **Pencegahan bentrok booking (P0)**: `WalkInBookingDialog`, `BlockCourtDialog`, dan `RescheduleBookingDialog` menonaktifkan jam terisi/blok/lewat, membatasi durasi berurutan sesuai booking/block berikutnya atau jam tutup, menampilkan pesan bentrok spesifik (`HH.mm–HH.mm WIB`), tidak menutup dialog saat gagal, dan menambahkan guard double-submit. Horizon jadwal diperluas ke `0..20` hari + tab **Riwayat** terpaginasi.
- **Validasi WhatsApp Indonesia E.164 (P0)**: Menambahkan `IndonesianPhoneValidator` (menerima `08...`, `628...`, `+628...`; menolak angka dummy/pendek/huruf/luar negeri; normalisasi `+6285230012179`; link WA tanpa prefill). Diterapkan di Walk-in, Kelola Website, Edit Profil, dan Recovery Token.
- **Autentikasi & remembered email (P0)**: Sesi aktif dan token JWT kini hanya disimpan di memori sehingga cold launch selalu menampilkan halaman login (tidak langsung ke Dashboard). Menambahkan form Email + Password (toggle show/hide), Supabase Auth REST login (`/auth/v1/token?grant_type=password`), remembered email opsional + tombol `Lupakan akun`. Password tidak pernah disimpan plaintext.
- **Perbaikan scroll, safe area & dialog (P0)**: Mengganti `contentWindowInsets` di sub-screen/rail ke `WindowInsets.safeDrawing`, menambahkan `imePadding()`, serta menambahkan `verticalScroll()` pada seluruh dialog form.
- **Tanggal & lifecycle Event (P1)**: Mengganti input angka hari aktif menjadi dua `DatePickerDialog` WIB (`Tanggal Mulai Berlaku` & `Tanggal Berakhir`). Menambahkan `EventLifecycle` (`Aktif`, `Terjadwal`, `Draft`, `Kedaluwarsa`), memperbaiki filter publik (`start <= now < end`), dan arsip otomatis tanpa hard delete.
- **Audio ding notifikasi (P1)**: Menambahkan aset audio lokal `app/src/main/res/raw/order_ding.wav`, channel `graha_order_new_ding_v2`, pemutaran nyata via `MediaPlayer`, serta diagnostik izin/mode dering/DND/volume yang jujur tanpa fake success.
- **Profil Admin & WA resmi terpusat (P1)**: Menambahkan tabel Room `admin_profiles` (DB v2), kartu & dialog Edit Profil (Photo Picker + hapus foto + nama tampilan + WA resmi `085230012179` tersinkron ke `website_settings.whatsapp`), sapaan Dashboard dinamis, dan toggle tampilkan semua Log Audit.

## v3.2.0 (2026-12-25)
- Implementasi lengkap Graha Admin Android (Kotlin + Jetpack Compose + Material 3) sesuai baseline v3.2 On-Site Payment MVP.
- Menambahkan modul Dashboard, Booking & Matriks 6 Lapangan, Order Queue dengan channel bunyi ding, Katalog tanpa stok numerik, Nota (otomatis, manual, koreksi audit), Pengeluaran dengan Photo Picker, Analitik + ekspor/share/print PDF A4, Kelola Website CMS v3.2 (Hero, Event, Perbaikan Frame Raket), serta Pengaturan & Log Audit.
- Menambahkan unit test `BusinessRulesTest` untuk tarif minimum Rp20.000, batas interval half-open, batas cancel 2 jam eksklusif, expiry pending, batas 3 lapangan, guard order sesi aktif, state machine order, visibilitas event, dan format WA tanpa prefill.


## v3.2.1 — patch awal
Lihat PATCH_REPORT_v3.2.1.md untuk perubahan, tes dan blocker.
