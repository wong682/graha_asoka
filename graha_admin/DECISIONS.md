# DECISIONS — Graha Admin v3.2

1. **Separasi Mode Simulasi Lokal vs Server API**: Karena kredensial/URL Supabase Cloud `/v1` belum disediakan saat build, aplikasi menyediakan `Mode Simulasi Lokal` berbasis Room yang diberi banner peringatan eksplisit, terpisah dari `GrahaApiService` (Retrofit `/v1`).
2. **Keamanan Token**: Raw JWT admin tidak disimpan di plaintext DataStore, hanya disimpan di memori sesi (`inMemoryAccessToken`).
3. **Zero-Permission Media Selection**: Menggunakan Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) untuk foto produk, hero, event, layanan frame, dan bukti pengeluaran tanpa izin storage luas.
4. **PDF A4 Native**: Menggunakan `android.graphics.pdf.PdfDocument` + `FileProvider` + `PrintManager` agar ekspor/share/print A4 bekerja di perangkat fisik tanpa ketergantungan library PDF berat.
5. **Dual Notification Channel**: `graha_order_new_ding_v2` (prioritas tinggi + `res/raw/order_ding.wav`) khusus order baru, `graha_booking_standard` (tanpa suara ding) untuk aktivitas booking.
6. **Autentikasi In-Memory + Remembered Email Only**: Token JWT dan status login disimpan hanya di memori agar aplikasi selalu meminta autentikasi saat dibuka ulang. Hanya email non-rahasia yang disimpan di DataStore dengan opsi `Lupakan akun`; password mentah tidak pernah disimpan.
7. **Room Schema v2 (Lokal Preview)**: Menambahkan tabel `admin_profiles` dan kolom `archivedAtMillis` pada `events` menggunakan `fallbackToDestructiveMigration()` khusus database simulasi lokal; migrasi produksi Supabase wajib non-destruktif.
8. **Validator Nomor WhatsApp Indonesia Khusus**: Menggunakan `IndonesianPhoneValidator` zero-dependency yang memvalidasi prefix seluler Indonesia (`08[1-357-9]...`), menolak pola dummy/huruf/landline/asing, dan menormalisasi ke E.164 (`+628...`) agar build tetap ringan dan tidak bergantung pada unduhan paket eksternal.
9. **Isolasi Compile-Time Mock Authentication (`src/debug/` vs `src/release/`)**: Logika login sementara ditempatkan pada `MockAuthService` di source set `src/debug/` dengan pengecekan tambahan `BuildConfig.DEBUG`, sementara source set `src/release/` menyediakan `DisabledReleaseAuthService`. Dengan pola ini, kredensial simulasi tidak pernah ikut ter-compile ke APK rilis produksi dan antarmuka `AuthService` siap ditukar ke `SupabaseAuthService` tanpa mengubah UI login.
10. **Salted PBKDF2 Verifier untuk Fixture Development**: `DataStoreDevCredentialStore` (khusus `src/debug/`) hanya menyimpan email simulasi serta salt/iterations/hash `PBKDF2WithHmacSHA256` sehingga perubahan email dan password simulasi bertahan setelah restart di perangkat yang sama tanpa menyimpan password mentah. `PasswordPolicy` dipakai bersama oleh `ChangePasswordDialog`, `PasswordRecoveryScreen`, dan `MockAuthService`.


