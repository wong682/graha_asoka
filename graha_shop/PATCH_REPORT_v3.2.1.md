# Graha Asoka v3.2.1 — patch awal (belum release)

Input: kedua ZIP terbaru dan prompt audit Graha Shop. Desain existing dipertahankan.

## Perubahan
Shop: validasi tanggal kalender, interval sweep batas tiga lapangan, filter event tanggal wajib dan inklusif WIB, policy SQL draft, validator kontak resmi bersama, recovery token wajib scope booking eksplisit (token lama ditolak), refresh beranda 30 detik dan jadwal 15 detik saat tab aktif.
Admin: interval sweep dan validitas event wajib pada domain rules. Tidak mengubah layar login, audio, signing, atau layout.

## Pengujian
5 assertion TypeScript via Node 22 --experimental-strip-types; 6 assertion Kotlin domain via kotlinc/JVM. Bukan build Next.js atau Android. npm offline gagal ENOTCACHED; percobaan online timeout. Android SDK tidak tersedia.

## Belum selesai / blocker
Supabase belum terhubung; JSON Store dan Room masih terpisah. Tidak ada jaminan concurrency lintas server. Migration SQL hanya draft, jangan dijalankan. Recovery issuance admin belum dihubungkan; token lama tanpa booking_ids ditolak. Quote version, idempotency, production security/rate limit, event soft-delete scheduler, refresh seluruh halaman, audio/FCM, auth production/OTP, pengujian UI dan APK masih perlu dikerjakan. Tidak ada live preview atau deployment. Jangan gunakan data pelanggan sungguhan.

## Tes ulang
Shop: node --experimental-strip-types tests/intervals.test.mjs
Admin (JVM): kotlinc app/src/main/java/com/example/core/domain/*.kt tests-domain/Regression.kt -include-runtime -d regression.jar && java -jar regression.jar
