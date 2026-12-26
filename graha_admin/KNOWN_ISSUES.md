# KNOWN_ISSUES & QUALITY GATES — Graha Admin v3.2

## Blocker / Gate Sebelum Produksi
1. **Backend Supabase `/v1` Live**: Edge Functions/API endpoint, skema PostgreSQL (`btree_gist` exclusion constraint), RLS policies, Storage buckets, dan cron expiry belum di-deploy di environment produksi.
2. **FCM Push Server & `google-services.json`**: Pengiriman push FCM lintas perangkat aktif memerlukan file `google-services.json` proyek produksi dan server outbox worker. Saat ini baru channel notifikasi lokal + deduplikasi `event_key` yang aktif.
3. **Kontak Resmi & Alamat GOR**: Nomor WhatsApp resmi telah diisi default awal `+6285230012179` (`085230012179`) di `website_settings` sesuai konfirmasi pemilik. Alamat lengkap resmi GOR masih perlu dilengkapi melalui menu Kelola Website sebelum rilis.
4. **Release Signing Keystore**: Build APK rilis produksi memerlukan keystore upload rahasia melalui CI/Secrets (jangan commit ke Git).
5. **Verifikasi Perangkat Fisik (UAT)**: Pengujian bunyi `order_ding.wav` pada mode DND/senyap, izin `POST_NOTIFICATIONS` Android 13+, dan cetak PDF A4 ke printer fisik perlu diverifikasi di HP Android fisik.
6. **Race Condition Multi-Device**: Pencegahan bentrok booking di Room hanya melindungi satu perangkat. Produksi wajib menggunakan PostgreSQL `btree_gist` exclusion constraint + server RPC atomik + RLS di Supabase.
7. **Remembered Password Native**: Password tidak disimpan di DataStore. `AdminSignInScreen` telah memasang semantik Android Autofill (`ContentType.Username + EmailAddress`, `ContentType.Password`, `autofillManager?.commit()`) agar password manager perangkat bekerja aman; verifikasi prompt simpan/isi otomatis tetap perlu diuji di HP Android fisik.
8. **Mock Authentication & Simulasi Email OTP (Development Only)**: Saat ini `src/debug/` menggunakan `MockAuthService` dengan akun awal `handsomeguy082@gmail.com` dan OTP simulasi `123456` (tidak mengirim email sungguhan, tidak tersinkron antarperangkat, hanya membuka data Room lokal). Pada build `release`, `DisabledReleaseAuthService` menonaktifkan seluruh alur mock. Sebelum rilis produksi, wajib dihubungkan ke `SupabaseAuthService` (secure email change, SMTP + template OTP recovery, rate limit backend, dan pencabutan sesi lintas perangkat).


