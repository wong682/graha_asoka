package com.example.core.data

import com.example.core.domain.BookingSource
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.ExpenseCategory
import com.example.core.domain.GrahaConstants
import com.example.core.domain.OrderItemStatus
import com.example.core.domain.OrderStatus
import com.example.core.domain.PaymentStatus
import com.example.core.domain.ProductAvailability
import com.example.core.domain.ProductCategory
import com.example.core.domain.ReceiptKind
import com.example.core.domain.ReceiptSourceType
import com.example.core.domain.SessionStatus

/**
 * CLEARLY LABELED DUMMY SEED DATA for Local Preview / Simulation Mode only.
 * Not production data. No real PII or real WhatsApp numbers are embedded.
 */
object DemoSeedData {
    suspend fun seed(dao: GrahaDao, nowMillis: Long = System.currentTimeMillis()) {
        val today = BusinessRules.startOfWibDay(nowMillis)
        val curHour = BusinessRules.wibHourOfDay(nowMillis).coerceIn(9, 20)

        dao.upsertBusinessSettings(
            BusinessSettingsEntity(
                openingHour = GrahaConstants.DEFAULT_OPENING_HOUR,
                closingHour = GrahaConstants.DEFAULT_CLOSING_HOUR,
                hourlyRate = GrahaConstants.DEFAULT_HOURLY_RATE,
                minimumBookingCharge = GrahaConstants.MINIMUM_BOOKING_CHARGE,
                bookingHorizonDays = GrahaConstants.DEFAULT_BOOKING_HORIZON_DAYS,
                graceMinutes = GrahaConstants.DEFAULT_GRACE_MINUTES,
                version = 1,
                updatedAtMillis = nowMillis
            )
        )

        dao.upsertAdminProfile(
            AdminProfileEntity(
                displayName = "Admin Graha Asoka",
                avatarImageRef = null,
                updatedAtMillis = nowMillis
            )
        )

        dao.upsertWebsiteSettings(
            WebsiteSettingsEntity(
                heroImageRef = "drawable:img_gor_hero",
                greeting = "Main Nyaman di 6 Lapangan Graha Asoka",
                whatsapp = "+6285230012179", // Nomor resmi Graha Asoka yang dikonfirmasi user
                address = "Sokosari (Perlu diisi alamat lengkap resmi di Kelola Website)",
                description = "GOR Badminton Graha Asoka Sokosari menyediakan 6 lapangan (01–06). Booking online tanpa akun, bayar di tempat setelah bermain.",
                version = 1,
                updatedAtMillis = nowMillis
            )
        )

        // Events (informative only, no registration/checkout)
        // endAtMillis is stored as exclusive next-day WIB midnight.
        dao.upsertEvent(
            EventEntity(
                id = "evt-active",
                title = "Open Play Akhir Tahun Graha Asoka",
                description = "Sesi main bareng terbuka minggu ini di Lapangan 01–04. Koordinasi manual langsung melalui WhatsApp resmi admin.",
                imageRef = "drawable:img_event_banner",
                startAtMillis = today,
                endAtMillis = BusinessRules.wibEndDateToExclusiveUtc(today + 4 * GrahaConstants.ONE_DAY_MS),
                isPublished = true,
                sortOrder = 1
            )
        )
        dao.upsertEvent(
            EventEntity(
                id = "evt-1",
                title = "Sparring Komunitas Akhir Pekan",
                description = "Sesi sparring terbuka untuk anggota komunitas sekitar Sokosari. Info & koordinasi manual langsung melalui WhatsApp admin.",
                imageRef = "drawable:img_event_banner",
                startAtMillis = today + 6 * GrahaConstants.ONE_DAY_MS,
                endAtMillis = BusinessRules.wibEndDateToExclusiveUtc(today + 9 * GrahaConstants.ONE_DAY_MS),
                isPublished = true,
                sortOrder = 2
            )
        )
        dao.upsertEvent(
            EventEntity(
                id = "evt-2",
                title = "Turnamen Persahabatan (Draft)",
                description = "Draf jadwal turnamen persahabatan ganda putra & campuran. Tidak tampil di publik sebelum dipublikasikan.",
                imageRef = "drawable:img_event_banner",
                startAtMillis = today + 12 * GrahaConstants.ONE_DAY_MS,
                endAtMillis = BusinessRules.wibEndDateToExclusiveUtc(today + 14 * GrahaConstants.ONE_DAY_MS),
                isPublished = false,
                sortOrder = 3
            )
        )

        // Racket Frame Repair Services (informative only, no checkout)
        dao.upsertRacketService(
            RacketServiceEntity(
                id = "svc-1",
                title = "Perbaikan Frame Retak Ringan",
                description = "Penanganan retak karbon ringan dengan penguatan struktural. Konsultasi kondisi frame & kesepakatan harga dilakukan manual via WA atau di lokasi.",
                imageRef = "drawable:img_racket_repair",
                priceText = "Mulai Rp75.000 (estimasi)",
                isPublished = true,
                sortOrder = 1
            )
        )
        dao.upsertRacketService(
            RacketServiceEntity(
                id = "svc-2",
                title = "Ganti Grommet & Cek Tegangan",
                description = "Penggantian grommet aus agar senar tidak mudah putus saat ditarik ulang. Pembayaran dicatat manual pada Nota saat selesai.",
                imageRef = "drawable:img_racket_repair",
                priceText = "Mulai Rp15.000 (estimasi)",
                isPublished = true,
                sortOrder = 2
            )
        )

        // Catalog Products (NO numeric stock per v3.2!)
        val products = listOf(
            ProductEntity("prd-1", "Air Mineral 600ml", "Air mineral dingin siap antar ke lapangan.", ProductCategory.DRINK, 5_000L, ProductAvailability.AVAILABLE),
            ProductEntity("prd-2", "Minuman Isotonik", "Minuman elektrolit dingin penyegar stamina.", ProductCategory.DRINK, 8_000L, ProductAvailability.AVAILABLE),
            ProductEntity("prd-3", "Es Teh Manis", "Segar dibuat langsung dari kantin GOR.", ProductCategory.DRINK, 5_000L, ProductAvailability.AVAILABLE),
            ProductEntity("prd-4", "Mi Goreng Cup", "Camilan hangat praktis di sela set.", ProductCategory.FOOD, 10_000L, ProductAvailability.AVAILABLE),
            ProductEntity("prd-5", "Roti Bakar Cokelat", "Porsi kenyang untuk istirahat bermain.", ProductCategory.FOOD, 12_000L, ProductAvailability.OUT_OF_STOCK),
            ProductEntity("prd-6", "Shuttlecock Bulu (Tabung)", "1 tabung isi 12 kok standar latihan.", ProductCategory.EQUIPMENT, 95_000L, ProductAvailability.AVAILABLE, "drawable:img_product_shuttlecock"),
            ProductEntity("prd-7", "Overgrip Karet", "Grip anti-selip warna hitam/putih.", ProductCategory.EQUIPMENT, 15_000L, ProductAvailability.AVAILABLE, "drawable:img_product_shuttlecock")
        )
        products.forEach { dao.upsertProduct(it) }

        // Bookings (today's realistic dummy schedule across courts 01-06)
        val b1 = BookingEntity(
            id = "bkg-1",
            publicRef = "GA-0101",
            customerName = "Budi Santoso (Dummy)",
            normalizedPhone = "+6281234560101",
            courtCode = "01",
            source = BookingSource.ONLINE,
            startAtMillis = BusinessRules.wibMillisAt(today, (curHour - 1).coerceAtLeast(8)),
            endAtMillis = BusinessRules.wibMillisAt(today, (curHour + 1).coerceAtMost(22)),
            status = BookingStatus.APPROVED,
            sessionStatus = SessionStatus.PLAYING,
            actualStartMillis = BusinessRules.wibMillisAt(today, (curHour - 1).coerceAtLeast(8)) + 4 * GrahaConstants.ONE_MINUTE_MS,
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 20_000L,
            paymentId = "pay-b1",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 3 * GrahaConstants.ONE_HOUR_MS
        )
        val b2 = BookingEntity(
            id = "bkg-2",
            publicRef = "GA-0202",
            customerName = "Rina Lestari (Dummy)",
            normalizedPhone = "+6281234560202",
            courtCode = "02",
            source = BookingSource.WALK_IN,
            startAtMillis = BusinessRules.wibMillisAt(today, curHour),
            endAtMillis = BusinessRules.wibMillisAt(today, (curHour + 2).coerceAtMost(23)),
            status = BookingStatus.APPROVED,
            sessionStatus = SessionStatus.PLAYING,
            actualStartMillis = BusinessRules.wibMillisAt(today, curHour),
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 20_000L,
            paymentId = "pay-b2",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 30 * GrahaConstants.ONE_MINUTE_MS
        )
        val b3 = BookingEntity(
            id = "bkg-3",
            publicRef = "GA-0303",
            customerName = "Andi Pratama (Dummy)",
            normalizedPhone = "+6281234560303",
            courtCode = "03",
            source = BookingSource.ONLINE,
            startAtMillis = BusinessRules.wibMillisAt(today, (curHour + 2).coerceAtMost(21)),
            endAtMillis = BusinessRules.wibMillisAt(today, (curHour + 4).coerceAtMost(23)),
            status = BookingStatus.PENDING_APPROVAL,
            sessionStatus = SessionStatus.NOT_STARTED,
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 20_000L,
            paymentId = "pay-b3",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 20 * GrahaConstants.ONE_MINUTE_MS
        )
        val b4 = BookingEntity(
            id = "bkg-4",
            publicRef = "GA-0404",
            customerName = "Sari Wijaya (Dummy)",
            normalizedPhone = "+6281234560404",
            courtCode = "04",
            source = BookingSource.ONLINE,
            startAtMillis = BusinessRules.wibMillisAt(today, (curHour + 1).coerceAtMost(20)),
            endAtMillis = BusinessRules.wibMillisAt(today, (curHour + 4).coerceAtMost(23)),
            status = BookingStatus.PENDING_APPROVAL,
            sessionStatus = SessionStatus.NOT_STARTED,
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 30_000L,
            paymentId = "pay-b4",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 12 * GrahaConstants.ONE_MINUTE_MS
        )
        val completedStart = BusinessRules.wibMillisAt(today, 8)
        val completedEnd = BusinessRules.wibMillisAt(today, 11)
        val b5 = BookingEntity(
            id = "bkg-5",
            publicRef = "GA-0505",
            customerName = "Dimas Nugroho (Dummy)",
            normalizedPhone = "+6281234560505",
            courtCode = "05",
            source = BookingSource.ONLINE,
            startAtMillis = completedStart,
            endAtMillis = completedEnd,
            status = BookingStatus.COMPLETED,
            sessionStatus = SessionStatus.ENDED,
            actualStartMillis = completedStart,
            actualEndMillis = completedEnd,
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 30_000L,
            paymentId = "pay-b5",
            paymentStatus = PaymentStatus.PAID,
            createdAtMillis = today - 10 * GrahaConstants.ONE_HOUR_MS
        )
        val b6Unpaid = BookingEntity(
            id = "bkg-6",
            publicRef = "GA-0606",
            customerName = "Fajar Kurniawan (Dummy)",
            normalizedPhone = "+6281234560606",
            courtCode = "06",
            source = BookingSource.ONLINE,
            startAtMillis = BusinessRules.wibMillisAt(today, 9),
            endAtMillis = BusinessRules.wibMillisAt(today, 10),
            status = BookingStatus.COMPLETED,
            sessionStatus = SessionStatus.ENDED,
            actualStartMillis = BusinessRules.wibMillisAt(today, 9),
            actualEndMillis = BusinessRules.wibMillisAt(today, 10),
            rateSnapshot = 10_000L,
            minChargeSnapshot = 20_000L,
            rentAmount = 20_000L,
            paymentId = "pay-b6",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = today - 8 * GrahaConstants.ONE_HOUR_MS
        )
        listOf(b1, b2, b3, b4, b5, b6Unpaid).forEach { dao.upsertBooking(it) }

        // Maintenance Block on Court 06 afternoon
        dao.upsertBlock(
            CourtBlockEntity(
                id = "blk-1",
                courtCode = "06",
                startAtMillis = BusinessRules.wibMillisAt(today, 14),
                endAtMillis = BusinessRules.wibMillisAt(today, 16),
                reason = "Perawatan lampu & karpet lapangan"
            )
        )

        // Orders linked to active ONLINE playing booking b1
        val o1 = OrderEntity(
            id = "ord-1",
            publicRef = BusinessRules.formatOrderRef("01", "688187872178"),
            bookingId = b1.id,
            bookingRef = b1.publicRef,
            courtCode = "01",
            customerName = b1.customerName,
            status = OrderStatus.WAITING,
            total = 26_000L,
            paymentId = "pay-o1",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 8 * GrahaConstants.ONE_MINUTE_MS
        )
        val o2 = OrderEntity(
            id = "ord-2",
            publicRef = BusinessRules.formatOrderRef("01", "688187872291"),
            bookingId = b1.id,
            bookingRef = b1.publicRef,
            courtCode = "01",
            customerName = b1.customerName,
            status = OrderStatus.PROCESSING,
            total = 95_000L,
            paymentId = "pay-o2",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis - 18 * GrahaConstants.ONE_MINUTE_MS
        )
        dao.upsertOrder(o1)
        dao.upsertOrder(o2)

        dao.upsertOrderItem(OrderItemEntity("oi-1", o1.id, "prd-1", "Air Mineral 600ml", 5_000L, 2, OrderItemStatus.ACTIVE))
        dao.upsertOrderItem(OrderItemEntity("oi-2", o1.id, "prd-2", "Minuman Isotonik", 8_000L, 2, OrderItemStatus.ACTIVE))
        dao.upsertOrderItem(OrderItemEntity("oi-3", o2.id, "prd-6", "Shuttlecock Bulu (Tabung)", 95_000L, 1, OrderItemStatus.ACTIVE))

        // Receipts: Auto from b5, Manual direct canteen sale, Manual racket repair
        dao.upsertReceipt(
            ReceiptEntity(
                id = "rcp-1",
                number = "NT-AUTO-0001",
                sourceType = ReceiptSourceType.BOOKING,
                sourceId = b5.id,
                kind = ReceiptKind.AUTO,
                title = "Pembayaran Booking ${b5.publicRef}",
                description = "Lapangan 05 • 3 jam • ${b5.customerName}",
                amount = 30_000L,
                paidAtMillis = completedEnd
            )
        )
        dao.upsertReceipt(
            ReceiptEntity(
                id = "rcp-2",
                number = "NT-MAN-0002",
                sourceType = ReceiptSourceType.DIRECT_SALE,
                sourceId = null,
                kind = ReceiptKind.MANUAL,
                title = "Penjualan Langsung Kantin",
                description = "2x Es Teh Manis, 1x Mi Goreng Cup (pengunjung walk-in)",
                amount = 20_000L,
                paidAtMillis = nowMillis - 90 * GrahaConstants.ONE_MINUTE_MS
            )
        )
        dao.upsertReceipt(
            ReceiptEntity(
                id = "rcp-3",
                number = "NT-MAN-0003",
                sourceType = ReceiptSourceType.RACKET_REPAIR,
                sourceId = null,
                kind = ReceiptKind.MANUAL,
                title = "Jasa Perbaikan Frame Raket Onsite",
                description = "Perbaikan retak ringan + ganti 4 grommet (dicatat manual setelah selesai)",
                amount = 90_000L,
                paidAtMillis = nowMillis - 2 * GrahaConstants.ONE_HOUR_MS
            )
        )

        // Expenses
        dao.upsertExpense(
            ExpenseEntity(
                id = "exp-1",
                name = "Beli Galon Air Minum & Es Batu",
                category = ExpenseCategory.SUPPLIES,
                amount = 35_000L,
                expenseDateMillis = today + 9 * GrahaConstants.ONE_HOUR_MS,
                description = "Kebutuhan kantin harian"
            )
        )
        dao.upsertExpense(
            ExpenseEntity(
                id = "exp-2",
                name = "Pembersih Lantai Vinyl",
                category = ExpenseCategory.MAINTENANCE,
                amount = 45_000L,
                expenseDateMillis = today - 2 * GrahaConstants.ONE_DAY_MS,
                description = "Perawatan rutin karpet lapangan 01–06"
            )
        )

        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud-init",
                actor = "Sistem Simulasi",
                action = "DEMO_SEED",
                entityId = "local_db",
                summary = "Data simulasi lokal v3.2 dimuat untuk preview (bukan data produksi).",
                atMillis = nowMillis
            )
        )
    }
}
