# B8.11 — Laporan perubahan dan validasi

Dasar: source v3.2.3 + patch B8.9/B8.10 Android, B7 Public/Booking/Cancellation/Product Order untuk website, CSV B7.3. Tidak menyertakan credentials.

- Klasifikasi server per root transaksi, bukan per pelanggan. Pengubahan massal memeriksa expected_dummy dan menyimpan audit.
- Snapshot lama dipanggil dari wrapper baru; snapshot data & klasifikasi konsisten.
- Dashboard finansial dan seluruh metrik laporan difilter; antrean dan okupansi real-time tidak disembunyikan.
- Form tambah/edit manual dan koreksi dari UI asli; tidak menghapus transaksi otomatis.
- Ekspor resmi hanya Operasional dan refresh Supabase sebelum pembuatan PDF. Bulan Ini = awal bulan WIB sampai hari ini; custom maksimal 366 hari.
- Mode perangkat untuk walk-in/manual/expense/block baru. Kode uji web sekali pakai via admin JWT, hash di server, redeem via service role, satu transaksi dengan booking.
- Tidak auto-tag data lama. Tidak mengubah harga dan ketersediaan jadwal; dummy aktif tetap mengunci slot.

## Validasi aktual

PASS — kompilasi dan jalankan tes domain Kotlin ReportClassificationRegression (31 check; anotasi Room menggunakan stub).
PASS — kompilasi tipe repository + ViewModel Kotlin dengan stub Android/auth/JSON/network/lifecycle.
PASS — transpile syntax TypeScript 3 file (bukan full tsc).
PASS — review struktur file, pemeriksaan arsip ZIP dan CRC.
BELUM — live SQL/RLS/kontrak RPC end-to-end, full Gradle/Compose APK, TypeScript type-check seluruh web, uji HP dan PDF cetak.

## File patch

- `README_B8_11.txt`
- `B8_11_REPORT_CLASSIFICATION.sql`
- `.github/workflows/build-graha-admin.yml`
- `graha_admin/app/build.gradle.kts`
- `graha_admin/tests-domain/ReportClassificationRegression.kt`
- `graha_admin/app/src/main/java/com/example/core/data/ReportDataset.kt`
- `graha_admin/app/src/main/java/com/example/core/data/LiveGrahaRepository.kt`
- `graha_admin/app/src/main/java/com/example/GrahaAdminViewModel.kt`
- `graha_admin/app/src/main/java/com/example/AppNavigation.kt`
- `graha_admin/app/src/main/java/com/example/feature/settings/SettingsScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/reports/ReportsScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/reports/AnalyticsDataScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/receipts/ReceiptsScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/expenses/ExpensesScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/booking/BookingScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/orders/OrdersScreen.kt`
- `graha_admin/app/src/main/java/com/example/feature/dashboard/DashboardScreen.kt`
- `graha_admin/app/src/main/java/com/example/core/pdf/AnalyticsPdfGenerator.kt`
- `graha_shop/lib/validation/schemas.ts`
- `graha_shop/app/api/guest/bookings/route.ts`
- `graha_shop/components/booking/booking-view.tsx`
