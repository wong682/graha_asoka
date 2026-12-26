package com.example.core.data

import com.example.core.domain.BookingSource
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.DomainResult
import com.example.core.domain.ExpenseCategory
import com.example.core.domain.GrahaConstants
import com.example.core.domain.IndonesianPhoneValidator
import com.example.core.domain.OrderItemStatus
import com.example.core.domain.OrderStatus
import com.example.core.domain.PaymentStatus
import com.example.core.domain.ProductAvailability
import com.example.core.domain.ProductCategory
import com.example.core.domain.ReceiptKind
import com.example.core.domain.ReceiptSourceType
import com.example.core.domain.SessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.random.Random

/**
 * Single source of truth repository enforcing v3.2 atomic validations,
 * optimistic version checks, soft deletes, auto-receipts once per payment,
 * and audit logs on every mutation.
 */
class GrahaRepository(
    private val dao: GrahaDao,
    private val actorName: () -> String = { "Admin" }
) {
    val businessSettings: Flow<BusinessSettingsEntity> =
        dao.observeBusinessSettings().map { it ?: BusinessSettingsEntity() }
    val adminProfile: Flow<AdminProfileEntity> =
        dao.observeAdminProfile().map { it ?: AdminProfileEntity() }
    val websiteSettings: Flow<WebsiteSettingsEntity> =
        dao.observeWebsiteSettings().map { it ?: WebsiteSettingsEntity() }
    val events: Flow<List<EventEntity>> = dao.observeEvents()
    val racketServices: Flow<List<RacketServiceEntity>> = dao.observeRacketServices()
    val bookings: Flow<List<BookingEntity>> = dao.observeBookings()
    val blocks: Flow<List<CourtBlockEntity>> = dao.observeActiveBlocks()
    val products: Flow<List<ProductEntity>> = dao.observeProducts()
    val orders: Flow<List<OrderEntity>> = dao.observeOrders()
    val orderItems: Flow<List<OrderItemEntity>> = dao.observeAllOrderItems()
    val receipts: Flow<List<ReceiptEntity>> = dao.observeReceipts()
    val expenses: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    suspend fun ensureSeeded() {
        if (dao.countBookings() == 0 && dao.getBusinessSettings() == null) {
            DemoSeedData.seed(dao)
        }
        if (dao.getAdminProfile() == null) {
            dao.upsertAdminProfile(AdminProfileEntity())
        }
        expireDuePendingBookings()
        expireDueEvents()
    }

    suspend fun resetDemoData() {
        dao.clearBusinessSettings()
        dao.clearAdminProfiles()
        dao.clearWebsiteSettings()
        dao.clearEvents()
        dao.clearRacketServices()
        dao.clearBookings()
        dao.clearBlocks()
        dao.clearProducts()
        dao.clearOrders()
        dao.clearOrderItems()
        dao.clearReceipts()
        dao.clearExpenses()
        dao.clearAuditLogs()
        DemoSeedData.seed(dao)
    }

    private suspend fun audit(action: String, entityId: String, summary: String) {
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = actorName(),
                action = action,
                entityId = entityId,
                summary = summary
            )
        )
    }

    suspend fun expireDuePendingBookings(nowMillis: Long = System.currentTimeMillis()): Int {
        var expiredCount = 0
        dao.getAllBookings().forEach { b ->
            if (BusinessRules.isPendingExpired(b.status, b.startAtMillis, nowMillis)) {
                dao.upsertBooking(
                    b.copy(
                        status = BookingStatus.EXPIRED,
                        paymentStatus = PaymentStatus.VOID,
                        version = b.version + 1,
                        updatedAtMillis = nowMillis
                    )
                )
                audit("BOOKING_EXPIRED", b.id, "Booking ${b.publicRef} otomatis kedaluwarsa saat jadwal mulai")
                expiredCount++
            }
        }
        return expiredCount
    }

    suspend fun expireDueEvents(nowMillis: Long = System.currentTimeMillis()): Int {
        return expireDueEventsFromList(dao.getAllEvents(), nowMillis)
    }

    suspend fun expireDueEventsFromList(eventsList: List<EventEntity>, nowMillis: Long = System.currentTimeMillis()): Int {
        var archivedCount = 0
        eventsList.forEach { e ->
            if (e.deletedAtMillis == null &&
                e.archivedAtMillis == null &&
                e.endAtMillis != null &&
                nowMillis >= e.endAtMillis
            ) {
                dao.upsertEvent(
                    e.copy(
                        isPublished = false,
                        archivedAtMillis = nowMillis,
                        version = e.version + 1,
                        updatedAtMillis = nowMillis
                    )
                )
                audit("EVENT_AUTO_EXPIRED", e.id, "Event '${e.title}' otomatis kedaluwarsa & dipindahkan ke arsip")
                archivedCount++
            }
        }
        return archivedCount
    }

    private suspend fun findCourtConflictMessage(
        courtCode: String,
        startMillis: Long,
        endMillis: Long,
        excludeBookingId: String? = null
    ): String? {
        val bookingConflict = dao.getAllBookings().firstOrNull { b ->
            val isBlockingStatus = b.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) ||
                b.sessionStatus == SessionStatus.PLAYING
            b.id != excludeBookingId &&
                b.courtCode == courtCode &&
                isBlockingStatus &&
                BusinessRules.hasIntervalOverlap(b.startAtMillis, b.endAtMillis, startMillis, endMillis)
        }
        if (bookingConflict != null) {
            val range = BusinessRules.formatWibHourRange(bookingConflict.startAtMillis, bookingConflict.endAtMillis)
            return "Lapangan $courtCode sudah dipesan (${bookingConflict.publicRef}) pada pukul $range. Silakan pilih jadwal atau lapangan lain."
        }
        val blockConflict = dao.getActiveBlocks().firstOrNull { blk ->
            blk.courtCode == courtCode &&
                BusinessRules.hasIntervalOverlap(blk.startAtMillis, blk.endAtMillis, startMillis, endMillis)
        }
        if (blockConflict != null) {
            val range = BusinessRules.formatWibHourRange(blockConflict.startAtMillis, blockConflict.endAtMillis)
            return "Lapangan $courtCode sedang diblokir maintenance pada pukul $range (${blockConflict.reason})."
        }
        return null
    }

    private suspend fun hasCourtConflict(
        courtCode: String,
        startMillis: Long,
        endMillis: Long,
        excludeBookingId: String? = null
    ): Boolean = findCourtConflictMessage(courtCode, startMillis, endMillis, excludeBookingId) != null

    suspend fun createWalkInBooking(
        customerName: String,
        rawPhone: String,
        courtCode: String,
        startAtMillis: Long,
        durationHours: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): DomainResult<BookingEntity> {
        expireDuePendingBookings(nowMillis)
        val cleanName = BusinessRules.sanitizePlainText(customerName)
        if (cleanName.isBlank()) return DomainResult.Error("VALIDATION", "Nama pelanggan wajib diisi.")
        if (durationHours < 1) return DomainResult.Error("VALIDATION", "Durasi minimal 1 jam.")

        val phoneResult = IndonesianPhoneValidator.validate(rawPhone, required = true)
        val normalizedE164 = when (phoneResult) {
            is IndonesianPhoneValidator.ValidationResult.Valid -> phoneResult.e164
            is IndonesianPhoneValidator.ValidationResult.Invalid -> {
                return DomainResult.Error("INVALID_PHONE", phoneResult.message)
            }
        }

        val settings = dao.getBusinessSettings() ?: BusinessSettingsEntity()
        val endAtMillis = startAtMillis + durationHours * GrahaConstants.ONE_HOUR_MS

        // Prevent booking in the past (allow current hour only if not yet started more than grace margin? strict: slot end must be future and start >= current hour start)
        if (startAtMillis < nowMillis - GrahaConstants.ONE_HOUR_MS + 1L) {
            return DomainResult.Error("PAST_SLOT", "Tidak dapat membuat booking pada waktu yang sudah berlalu.")
        }
        if (!BusinessRules.isWithinBookingHorizon(startAtMillis, nowMillis, settings.bookingHorizonDays)) {
            return DomainResult.Error("OUTSIDE_HORIZON", "Booking hanya dapat dibuat dari hari ini hingga ${settings.bookingHorizonDays} hari ke depan.")
        }

        val startHour = BusinessRules.wibHourOfDay(startAtMillis)
        val endHour = BusinessRules.wibHourOfDay(endAtMillis)
        val endDiffDay = BusinessRules.startOfWibDay(endAtMillis) > BusinessRules.startOfWibDay(startAtMillis)
        if (startHour < settings.openingHour || (endDiffDay && endHour > 0) || (!endDiffDay && endHour > settings.closingHour)) {
            return DomainResult.Error("OUTSIDE_HOURS", "Slot berada di luar jam operasional (${settings.openingHour}:00–${settings.closingHour}:00 WIB).")
        }
        findCourtConflictMessage(courtCode, startAtMillis, endAtMillis)?.let { conflictMsg ->
            return DomainResult.Error("SLOT_CONFLICT", conflictMsg)
        }

        val activeIntervals = dao.getAllBookings()
            .filter {
                val samePhone = IndonesianPhoneValidator.toWaDigitsOrNull(it.normalizedPhone) ==
                    IndonesianPhoneValidator.toWaDigitsOrNull(normalizedE164)
                samePhone && (it.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) || it.sessionStatus == SessionStatus.PLAYING)
            }
            .map { it.startAtMillis to it.endAtMillis }
        if (BusinessRules.wouldExceedCustomerLimit(activeIntervals, startAtMillis, endAtMillis)) {
            return DomainResult.Error("CUSTOMER_LIMIT", "Maksimal 3 lapangan pada waktu bersamaan per nomor WA.")
        }

        val rent = BusinessRules.calculateRentAmount(durationHours, settings.hourlyRate, settings.minimumBookingCharge)
        val id = UUID.randomUUID().toString()
        val ref = "WI-$courtCode${Random.nextInt(10, 99)}${Random.nextInt(10, 99)}"
        val booking = BookingEntity(
            id = id,
            publicRef = ref,
            customerName = cleanName,
            normalizedPhone = normalizedE164,
            courtCode = courtCode,
            source = BookingSource.WALK_IN,
            startAtMillis = startAtMillis,
            endAtMillis = endAtMillis,
            status = BookingStatus.APPROVED,
            sessionStatus = SessionStatus.NOT_STARTED,
            rateSnapshot = settings.hourlyRate,
            minChargeSnapshot = settings.minimumBookingCharge,
            rentAmount = rent,
            paymentId = "pay-${UUID.randomUUID().toString().take(8)}",
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis
        )
        dao.upsertBooking(booking)
        audit("WALK_IN_CREATE", id, "Walk-in $ref Lapangan $courtCode (${durationHours}j, Rp$rent)")
        return DomainResult.Success(booking)
    }

    suspend fun approveBooking(id: String, nowMillis: Long = System.currentTimeMillis()): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (!BusinessRules.canApproveBooking(b.status, b.startAtMillis, nowMillis)) {
            return DomainResult.Error("INVALID_TRANSITION", "Booking sudah melewati jadwal mulai atau bukan Menunggu Konfirmasi.")
        }
        val updated = b.copy(status = BookingStatus.APPROVED, version = b.version + 1, updatedAtMillis = nowMillis)
        dao.upsertBooking(updated)
        audit("BOOKING_APPROVE", id, "Menyetujui booking ${b.publicRef}")
        return DomainResult.Success(updated)
    }

    suspend fun rejectBooking(id: String, reason: String): DomainResult<BookingEntity> {
        val cleanReason = BusinessRules.sanitizePlainText(reason)
        if (cleanReason.isBlank()) return DomainResult.Error("VALIDATION", "Alasan penolakan wajib diisi.")
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.status != BookingStatus.PENDING_APPROVAL) {
            return DomainResult.Error("INVALID_TRANSITION", "Hanya booking Menunggu Konfirmasi yang dapat ditolak.")
        }
        val updated = b.copy(
            status = BookingStatus.REJECTED,
            paymentStatus = PaymentStatus.VOID,
            rejectionReason = cleanReason,
            version = b.version + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertBooking(updated)
        audit("BOOKING_REJECT", id, "Menolak ${b.publicRef}: $cleanReason")
        return DomainResult.Success(updated)
    }

    suspend fun cancelBooking(id: String, reason: String): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.status !in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) || b.sessionStatus == SessionStatus.PLAYING) {
            return DomainResult.Error("INVALID_TRANSITION", "Booking yang sedang bermain atau sudah selesai tidak bisa dibatalkan.")
        }
        val updated = b.copy(
            status = BookingStatus.CANCELLED,
            paymentStatus = PaymentStatus.VOID,
            rejectionReason = BusinessRules.sanitizePlainText(reason).ifBlank { "Dibatalkan admin" },
            version = b.version + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertBooking(updated)
        audit("BOOKING_CANCEL", id, "Membatalkan ${b.publicRef} dan melepas reservasi")
        return DomainResult.Success(updated)
    }

    suspend fun rescheduleBooking(
        id: String,
        newCourtCode: String,
        newStartMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.status != BookingStatus.APPROVED || b.sessionStatus != SessionStatus.NOT_STARTED) {
            return DomainResult.Error("INVALID_TRANSITION", "Reschedule hanya untuk booking Disetujui yang belum mulai.")
        }
        val durationMs = b.endAtMillis - b.startAtMillis
        val newEndMillis = newStartMillis + durationMs
        val settings = dao.getBusinessSettings() ?: BusinessSettingsEntity()
        if (newStartMillis < nowMillis - GrahaConstants.ONE_HOUR_MS + 1L) {
            return DomainResult.Error("PAST_SLOT", "Jadwal baru tidak boleh berada di waktu yang sudah berlalu.")
        }
        if (!BusinessRules.isWithinBookingHorizon(newStartMillis, nowMillis, settings.bookingHorizonDays)) {
            return DomainResult.Error("OUTSIDE_HORIZON", "Jadwal baru harus berada dalam ${settings.bookingHorizonDays} hari ke depan.")
        }
        val sH = BusinessRules.wibHourOfDay(newStartMillis)
        val eH = BusinessRules.wibHourOfDay(newEndMillis)
        val endDiffDay = BusinessRules.startOfWibDay(newEndMillis) > BusinessRules.startOfWibDay(newStartMillis)
        if (sH < settings.openingHour || (endDiffDay && eH > 0) || (!endDiffDay && eH > settings.closingHour)) {
            return DomainResult.Error("OUTSIDE_HOURS", "Jadwal baru di luar jam operasional (${settings.openingHour}:00–${settings.closingHour}:00 WIB).")
        }
        findCourtConflictMessage(newCourtCode, newStartMillis, newEndMillis, excludeBookingId = b.id)?.let { conflictMsg ->
            return DomainResult.Error("SLOT_CONFLICT", conflictMsg)
        }
        val updated = b.copy(
            courtCode = newCourtCode,
            startAtMillis = newStartMillis,
            endAtMillis = newEndMillis,
            version = b.version + 1,
            updatedAtMillis = nowMillis
        )
        dao.upsertBooking(updated)
        audit("BOOKING_RESCHEDULE", id, "Reschedule ${b.publicRef} ke Lapangan $newCourtCode (durasi & harga tetap sama)")
        return DomainResult.Success(updated)
    }

    suspend fun startSession(id: String, nowMillis: Long = System.currentTimeMillis()): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.status != BookingStatus.APPROVED || b.sessionStatus != SessionStatus.NOT_STARTED) {
            return DomainResult.Error("INVALID_TRANSITION", "Sesi hanya bisa dimulai untuk booking Disetujui yang belum mulai.")
        }
        val otherPlaying = dao.getAllBookings().any { it.id != b.id && it.courtCode == b.courtCode && it.sessionStatus == SessionStatus.PLAYING }
        if (otherPlaying) {
            return DomainResult.Error("SLOT_CONFLICT", "Lapangan ${b.courtCode} sedang dipakai sesi lain.")
        }
        val updated = b.copy(
            sessionStatus = SessionStatus.PLAYING,
            actualStartMillis = nowMillis,
            version = b.version + 1,
            updatedAtMillis = nowMillis
        )
        dao.upsertBooking(updated)
        audit("SESSION_START", id, "Mulai sesi ${b.publicRef} di Lapangan ${b.courtCode}")
        return DomainResult.Success(updated)
    }

    suspend fun endSession(id: String, nowMillis: Long = System.currentTimeMillis()): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.sessionStatus != SessionStatus.PLAYING) {
            return DomainResult.Error("INVALID_TRANSITION", "Sesi belum dimulai.")
        }
        val updated = b.copy(
            status = BookingStatus.COMPLETED,
            sessionStatus = SessionStatus.ENDED,
            actualEndMillis = nowMillis,
            version = b.version + 1,
            updatedAtMillis = nowMillis
        )
        dao.upsertBooking(updated)
        audit("SESSION_END", id, "Akhiri sesi ${b.publicRef} (status bayar tetap ${b.paymentStatus.label})")
        return DomainResult.Success(updated)
    }

    suspend fun extendSession(id: String, extraHours: Int): DomainResult<BookingEntity> {
        if (extraHours < 1) return DomainResult.Error("VALIDATION", "Tambahan minimal 1 jam.")
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.sessionStatus != SessionStatus.PLAYING) {
            return DomainResult.Error("INVALID_TRANSITION", "Perpanjangan hanya untuk sesi yang sedang bermain.")
        }
        val newEnd = b.endAtMillis + extraHours * GrahaConstants.ONE_HOUR_MS
        if (hasCourtConflict(b.courtCode, b.endAtMillis, newEnd, excludeBookingId = b.id)) {
            return DomainResult.Error("SLOT_CONFLICT", "Tidak bisa diperpanjang karena slot berikutnya sudah terisi.")
        }
        val extraCost = b.rateSnapshot * extraHours.toLong()
        val updated = b.copy(
            endAtMillis = newEnd,
            rentAmount = b.rentAmount + extraCost,
            version = b.version + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertBooking(updated)
        audit("SESSION_EXTEND", id, "Extend ${b.publicRef} +${extraHours}j (+Rp$extraCost)")
        return DomainResult.Success(updated)
    }

    suspend fun markNoShow(id: String, nowMillis: Long = System.currentTimeMillis()): DomainResult<BookingEntity> {
        val b = dao.getBookingById(id) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        val settings = dao.getBusinessSettings() ?: BusinessSettingsEntity()
        if (b.status != BookingStatus.APPROVED || b.sessionStatus != SessionStatus.NOT_STARTED) {
            return DomainResult.Error("INVALID_TRANSITION", "No-show hanya untuk booking Disetujui yang belum hadir.")
        }
        if (!BusinessRules.isPastGracePeriod(b.startAtMillis, nowMillis, settings.graceMinutes)) {
            return DomainResult.Error("GRACE_ACTIVE", "Masih dalam toleransi ${settings.graceMinutes} menit keterlambatan.")
        }
        val updated = b.copy(
            status = BookingStatus.NO_SHOW,
            sessionStatus = SessionStatus.NO_SHOW,
            paymentStatus = PaymentStatus.VOID,
            version = b.version + 1,
            updatedAtMillis = nowMillis
        )
        dao.upsertBooking(updated)
        audit("BOOKING_NO_SHOW", id, "No-show ${b.publicRef} setelah toleransi ${settings.graceMinutes} menit (tanpa penalti otomatis)")
        return DomainResult.Success(updated)
    }

    suspend fun addCourtBlock(courtCode: String, startMillis: Long, endMillis: Long, reason: String): DomainResult<CourtBlockEntity> {
        val cleanReason = BusinessRules.sanitizePlainText(reason)
        if (courtCode !in GrahaConstants.COURT_CODES || startMillis < BusinessRules.startOfWibDay(System.currentTimeMillis()) || startMillis != BusinessRules.startOfWibDay(startMillis) || endMillis != BusinessRules.startOfWibDay(endMillis)) return DomainResult.Error("VALIDATION", "Rentang tanggal atau lapangan tidak valid.")
        if (cleanReason.isBlank()) return DomainResult.Error("VALIDATION", "Alasan penonaktifan wajib diisi.")
        expireDuePendingBookings()
        if (endMillis <= startMillis) return DomainResult.Error("VALIDATION", "Jam selesai harus lebih besar dari jam mulai.")
        findCourtConflictMessage(courtCode, startMillis, endMillis)?.let { conflictMsg ->
            return DomainResult.Error("SLOT_CONFLICT", conflictMsg)
        }
        val blk = CourtBlockEntity(UUID.randomUUID().toString(), courtCode, startMillis, endMillis, cleanReason, true)
        dao.upsertBlock(blk)
        audit("BLOCK_ADD", blk.id, "Maintenance Lapangan $courtCode: $cleanReason")
        return DomainResult.Success(blk)
    }

    suspend fun removeCourtBlock(id: String) {
        val blk = dao.getBlockById(id) ?: return
        dao.upsertBlock(blk.copy(active = false))
        audit("BLOCK_REMOVE", id, "Melepas maintenance Lapangan ${blk.courtCode}")
    }

    suspend fun confirmBookingPayment(bookingId: String): DomainResult<ReceiptEntity> {
        val b = dao.getBookingById(bookingId) ?: return DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")
        if (b.paymentStatus == PaymentStatus.PAID) {
            return DomainResult.Error("DUPLICATE_PAYMENT", "Pembayaran booking ini sudah dikonfirmasi.")
        }
        val existingAuto = dao.findAutoReceiptForSource(ReceiptSourceType.BOOKING.name, b.id)
        if (existingAuto != null) return DomainResult.Error("DUPLICATE_RECEIPT", "Nota otomatis sudah tercatat.")
        val now = System.currentTimeMillis()
        dao.upsertBooking(b.copy(paymentStatus = PaymentStatus.PAID, version = b.version + 1, updatedAtMillis = now))
        val receipt = ReceiptEntity(
            id = UUID.randomUUID().toString(),
            number = "NT-BKG-${b.publicRef}",
            sourceType = ReceiptSourceType.BOOKING,
            sourceId = b.id,
            kind = ReceiptKind.AUTO,
            title = "Pembayaran Booking ${b.publicRef}",
            description = "Lapangan ${b.courtCode} • ${b.customerName} (Bayar di tempat)",
            amount = b.rentAmount,
            paidAtMillis = now
        )
        dao.upsertReceipt(receipt)
        audit("PAYMENT_CONFIRM_BOOKING", b.id, "Konfirmasi uang diterima ${b.publicRef} Rp${b.rentAmount} -> ${receipt.number}")
        return DomainResult.Success(receipt)
    }

    suspend fun transitionOrder(orderId: String, target: OrderStatus, reason: String? = null): DomainResult<OrderEntity> {
        val o = dao.getOrderById(orderId) ?: return DomainResult.Error("NOT_FOUND", "Order tidak ditemukan.")
        if (!BusinessRules.canTransitionOrder(o.status, target, isAdmin = true)) {
            return DomainResult.Error("INVALID_TRANSITION", "Transisi dari ${o.status.label} ke ${target.label} tidak diizinkan.")
        }
        val updated = o.copy(status = target, version = o.version + 1, updatedAtMillis = System.currentTimeMillis())
        dao.upsertOrder(updated)
        audit("ORDER_TRANSITION", orderId, "Order ${o.publicRef}: ${o.status.label} -> ${target.label}${reason?.let { " ($it)" } ?: ""}")
        return DomainResult.Success(updated)
    }

    suspend fun cancelOrderItem(orderId: String, itemId: String, reason: String): DomainResult<OrderEntity> {
        val o = dao.getOrderById(orderId) ?: return DomainResult.Error("NOT_FOUND", "Order tidak ditemukan.")
        if (o.status == OrderStatus.COMPLETED || o.status == OrderStatus.CANCELLED) {
            return DomainResult.Error("INVALID_TRANSITION", "Order selesai/batal tidak dapat diubah.")
        }
        val item = dao.getOrderItemById(itemId) ?: return DomainResult.Error("NOT_FOUND", "Item tidak ditemukan.")
        dao.upsertOrderItem(item.copy(status = OrderItemStatus.CANCELLED, cancelReason = reason.ifBlank { "Dibatalkan admin" }))
        val allItems = dao.getItemsForOrder(orderId)
        val activeItems = allItems.filter { it.status == OrderItemStatus.ACTIVE }
        val newTotal = activeItems.sumOf { it.qty.toLong() * it.unitPriceSnapshot }
        val newStatus = if (activeItems.isEmpty()) OrderStatus.CANCELLED else o.status
        val newPay = if (newStatus == OrderStatus.CANCELLED && o.paymentStatus == PaymentStatus.UNPAID) PaymentStatus.VOID else o.paymentStatus
        val updated = o.copy(status = newStatus, total = newTotal, paymentStatus = newPay, version = o.version + 1, updatedAtMillis = System.currentTimeMillis())
        dao.upsertOrder(updated)
        audit("ORDER_ITEM_CANCEL", orderId, "Batal item ${item.nameSnapshot} di ${o.publicRef}. Total baru Rp$newTotal")
        return DomainResult.Success(updated)
    }

    suspend fun confirmOrderPayment(orderId: String): DomainResult<ReceiptEntity> {
        val o = dao.getOrderById(orderId) ?: return DomainResult.Error("NOT_FOUND", "Order tidak ditemukan.")
        if (o.status == OrderStatus.CANCELLED) return DomainResult.Error("INVALID_TRANSITION", "Order batal tidak dapat dikonfirmasi bayar.")
        if (o.paymentStatus == PaymentStatus.PAID) return DomainResult.Error("DUPLICATE_PAYMENT", "Order ini sudah lunas.")
        val existingAuto = dao.findAutoReceiptForSource(ReceiptSourceType.ORDER.name, o.id)
        if (existingAuto != null) return DomainResult.Error("DUPLICATE_RECEIPT", "Nota otomatis sudah tercatat.")
        val now = System.currentTimeMillis()
        dao.upsertOrder(o.copy(paymentStatus = PaymentStatus.PAID, version = o.version + 1, updatedAtMillis = now))
        val receipt = ReceiptEntity(
            id = UUID.randomUUID().toString(),
            number = "NT-ORD-${o.publicRef}",
            sourceType = ReceiptSourceType.ORDER,
            sourceId = o.id,
            kind = ReceiptKind.AUTO,
            title = "Pembayaran Order ${o.publicRef}",
            description = "Lapangan ${o.courtCode} • ${o.customerName}",
            amount = o.total,
            paidAtMillis = now
        )
        dao.upsertReceipt(receipt)
        audit("PAYMENT_CONFIRM_ORDER", o.id, "Konfirmasi bayar order ${o.publicRef} Rp${o.total} -> ${receipt.number}")
        return DomainResult.Success(receipt)
    }

    suspend fun simulateIncomingOrder(): DomainResult<OrderEntity> {
        val eligible = dao.getAllBookings().firstOrNull {
            BusinessRules.canPlaceOrder(it.source, it.sessionStatus)
        } ?: return DomainResult.Error("SESSION_INACTIVE", "Tidak ada booking ONLINE dengan sesi aktif (PLAYING).")

        val availProducts = listOf("Air Mineral 600ml" to 5_000L, "Es Teh Manis" to 5_000L, "Overgrip Karet" to 15_000L)
        val picked = availProducts.random()
        val suffix = Random.nextInt(100000, 999999).toString() + Random.nextInt(100000, 999999).toString()
        val ref = BusinessRules.formatOrderRef(eligible.courtCode, suffix)
        val qty = Random.nextInt(1, 3)
        val total = picked.second * qty
        val order = OrderEntity(
            id = UUID.randomUUID().toString(),
            publicRef = ref,
            bookingId = eligible.id,
            bookingRef = eligible.publicRef,
            courtCode = eligible.courtCode,
            customerName = eligible.customerName,
            status = OrderStatus.WAITING,
            total = total,
            paymentId = "pay-${UUID.randomUUID().toString().take(8)}",
            paymentStatus = PaymentStatus.UNPAID
        )
        dao.upsertOrder(order)
        dao.upsertOrderItem(
            OrderItemEntity(
                id = UUID.randomUUID().toString(),
                orderId = order.id,
                productId = "prd-sim",
                nameSnapshot = picked.first,
                unitPriceSnapshot = picked.second,
                qty = qty,
                status = OrderItemStatus.ACTIVE
            )
        )
        audit("ORDER_SIMULATED", order.id, "Simulasi order masuk $ref untuk tes ding")
        return DomainResult.Success(order)
    }

    suspend fun saveProduct(
        id: String?,
        name: String,
        description: String,
        category: ProductCategory,
        price: Long,
        availability: ProductAvailability,
        imageRef: String?
    ): DomainResult<ProductEntity> {
        val cleanName = BusinessRules.sanitizePlainText(name)
        if (cleanName.isBlank()) return DomainResult.Error("VALIDATION", "Nama produk wajib diisi.")
        if (price <= 0L) return DomainResult.Error("VALIDATION", "Harga produk harus lebih dari Rp0.")
        val existing = id?.let { dao.getProductById(it) }
        val product = ProductEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            description = BusinessRules.sanitizePlainText(description),
            category = category,
            price = price,
            availability = availability,
            imageRef = imageRef,
            version = (existing?.version ?: 0) + 1
        )
        dao.upsertProduct(product)
        if (availability == ProductAvailability.OUT_OF_STOCK) {
            cancelWaitingOrderItemsForProduct(product.id, "Stok produk habis")
        }
        audit("PRODUCT_SAVE", product.id, "Simpan produk ${product.name} (${availability.label})")
        return DomainResult.Success(product)
    }

    suspend fun toggleProductAvailability(id: String): DomainResult<Int> {
        val p = dao.getProductById(id) ?: return DomainResult.Error("NOT_FOUND", "Produk tidak ditemukan.")
        val next = if (p.availability == ProductAvailability.AVAILABLE) ProductAvailability.OUT_OF_STOCK else ProductAvailability.AVAILABLE
        dao.upsertProduct(p.copy(availability = next, version = p.version + 1, updatedAtMillis = System.currentTimeMillis()))
        val cancelledItems = if (next == ProductAvailability.OUT_OF_STOCK) {
            cancelWaitingOrderItemsForProduct(p.id, "Produk stok habis")
        } else 0
        audit("PRODUCT_AVAILABILITY", p.id, "${p.name} -> ${next.label} (item WAITING batal: $cancelledItems)")
        return DomainResult.Success(cancelledItems)
    }

    suspend fun softDeleteProduct(id: String): DomainResult<Int> {
        val p = dao.getProductById(id) ?: return DomainResult.Error("NOT_FOUND", "Produk tidak ditemukan.")
        dao.upsertProduct(p.copy(deletedAtMillis = System.currentTimeMillis(), version = p.version + 1))
        val cancelledItems = cancelWaitingOrderItemsForProduct(p.id, "Produk dihapus dari katalog")
        audit("PRODUCT_DELETE", p.id, "Hapus (soft) ${p.name} (item WAITING batal: $cancelledItems)")
        return DomainResult.Success(cancelledItems)
    }

    /** Per v3.2: out-of-stock or deleted product auto-cancels WAITING order items and recalculates total. */
    private suspend fun cancelWaitingOrderItemsForProduct(productId: String, reason: String): Int {
        var count = 0
        val relatedItems = dao.getItemsForProduct(productId).filter { it.status == OrderItemStatus.ACTIVE }
        relatedItems.forEach { item ->
            val order = dao.getOrderById(item.orderId) ?: return@forEach
            if (order.status == OrderStatus.WAITING) {
                dao.upsertOrderItem(item.copy(status = OrderItemStatus.CANCELLED, cancelReason = reason))
                val updatedItems = dao.getItemsForOrder(order.id)
                val active = updatedItems.filter { it.status == OrderItemStatus.ACTIVE }
                val total = active.sumOf { it.qty.toLong() * it.unitPriceSnapshot }
                val nextStatus = if (active.isEmpty()) OrderStatus.CANCELLED else order.status
                val nextPay = if (nextStatus == OrderStatus.CANCELLED && order.paymentStatus == PaymentStatus.UNPAID) PaymentStatus.VOID else order.paymentStatus
                dao.upsertOrder(order.copy(status = nextStatus, total = total, paymentStatus = nextPay, version = order.version + 1))
                count++
            }
        }
        return count
    }

    suspend fun saveManualReceipt(
        id: String?,
        sourceType: ReceiptSourceType,
        title: String,
        description: String,
        amount: Long
    ): DomainResult<ReceiptEntity> {
        val cleanTitle = BusinessRules.sanitizePlainText(title)
        if (cleanTitle.isBlank() || amount <= 0L) return DomainResult.Error("VALIDATION", "Judul dan nominal wajib valid.")
        val existing = id?.let { dao.getReceiptById(it) }
        if (existing != null && existing.kind != ReceiptKind.MANUAL) {
            return DomainResult.Error("INVALID_TRANSITION", "Nota otomatis hanya dapat dikoreksi melalui aksi koreksi audit.")
        }
        val receipt = ReceiptEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            number = existing?.number ?: "NT-MAN-${Random.nextInt(1000, 9999)}",
            sourceType = sourceType,
            sourceId = null,
            kind = ReceiptKind.MANUAL,
            title = cleanTitle,
            description = BusinessRules.sanitizePlainText(description),
            amount = amount,
            paidAtMillis = existing?.paidAtMillis ?: System.currentTimeMillis(),
            version = (existing?.version ?: 0) + 1
        )
        dao.upsertReceipt(receipt)
        audit(if (existing == null) "RECEIPT_MANUAL_CREATE" else "RECEIPT_MANUAL_EDIT", receipt.id, "${receipt.number}: ${receipt.title} Rp${receipt.amount}")
        return DomainResult.Success(receipt)
    }

    suspend fun softDeleteManualReceipt(id: String): DomainResult<Unit> {
        val r = dao.getReceiptById(id) ?: return DomainResult.Error("NOT_FOUND", "Nota tidak ditemukan.")
        if (r.kind != ReceiptKind.MANUAL) {
            return DomainResult.Error("INVALID_TRANSITION", "Nota otomatis tidak boleh dihapus. Gunakan Koreksi Audit.")
        }
        dao.upsertReceipt(r.copy(deletedAtMillis = System.currentTimeMillis(), version = r.version + 1))
        audit("RECEIPT_MANUAL_DELETE", r.id, "Hapus (soft) nota manual ${r.number}")
        return DomainResult.Success(Unit)
    }

    suspend fun correctAutoReceipt(receiptId: String, correctedAmount: Long, reason: String): DomainResult<ReceiptEntity> {
        val cleanReason = BusinessRules.sanitizePlainText(reason)
        if (cleanReason.isBlank()) return DomainResult.Error("VALIDATION", "Alasan koreksi wajib diisi.")
        val orig = dao.getReceiptById(receiptId) ?: return DomainResult.Error("NOT_FOUND", "Nota tidak ditemukan.")
        val delta = correctedAmount - orig.amount
        val correction = ReceiptEntity(
            id = UUID.randomUUID().toString(),
            number = "NT-KOR-${Random.nextInt(1000, 9999)}",
            sourceType = ReceiptSourceType.CORRECTION,
            sourceId = orig.id,
            kind = ReceiptKind.CORRECTION,
            title = "Koreksi ${orig.number}",
            description = cleanReason,
            amount = delta,
            parentReceiptId = orig.id,
            correctionReason = cleanReason,
            paidAtMillis = System.currentTimeMillis()
        )
        dao.upsertReceipt(correction)
        audit("RECEIPT_CORRECTION", correction.id, "Koreksi ${orig.number}: selisih Rp$delta ($cleanReason)")
        return DomainResult.Success(correction)
    }

    suspend fun saveExpense(
        id: String?,
        name: String,
        category: ExpenseCategory,
        amount: Long,
        description: String,
        proofImageRef: String?
    ): DomainResult<ExpenseEntity> {
        val cleanName = BusinessRules.sanitizePlainText(name)
        if (cleanName.isBlank() || amount <= 0L) return DomainResult.Error("VALIDATION", "Nama dan nominal pengeluaran wajib valid.")
        val existing = id?.let { dao.getExpenseById(it) }
        val expense = ExpenseEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            category = category,
            amount = amount,
            expenseDateMillis = existing?.expenseDateMillis ?: System.currentTimeMillis(),
            description = BusinessRules.sanitizePlainText(description),
            proofImageRef = proofImageRef,
            version = (existing?.version ?: 0) + 1
        )
        dao.upsertExpense(expense)
        audit(if (existing == null) "EXPENSE_CREATE" else "EXPENSE_EDIT", expense.id, "${expense.name} Rp${expense.amount}")
        return DomainResult.Success(expense)
    }

    suspend fun softDeleteExpense(id: String) {
        val e = dao.getExpenseById(id) ?: return
        dao.upsertExpense(e.copy(deletedAtMillis = System.currentTimeMillis(), version = e.version + 1))
        audit("EXPENSE_DELETE", id, "Hapus (soft) pengeluaran ${e.name}")
    }

    suspend fun updateBusinessSettings(openingHour: Int, closingHour: Int, hourlyRate: Long): DomainResult<BusinessSettingsEntity> {
        if (openingHour < 0 || closingHour > 24 || closingHour <= openingHour) {
            return DomainResult.Error("VALIDATION", "Jam tutup harus lebih besar dari jam buka.")
        }
        if (hourlyRate < 1_000L) return DomainResult.Error("VALIDATION", "Tarif per jam tidak valid.")
        val conflicts = dao.getAllBookings().filter { b ->
            b.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) &&
                b.endAtMillis > System.currentTimeMillis() &&
                (BusinessRules.wibHourOfDay(b.startAtMillis) < openingHour || BusinessRules.wibHourOfDay(b.endAtMillis) > closingHour)
        }
        if (conflicts.isNotEmpty()) {
            return DomainResult.Error("SLOT_CONFLICT", "Ada ${conflicts.size} booking aktif di luar jam operasional baru. Selesaikan konflik dahulu.")
        }
        val current = dao.getBusinessSettings() ?: BusinessSettingsEntity()
        val updated = current.copy(
            openingHour = openingHour,
            closingHour = closingHour,
            hourlyRate = hourlyRate,
            minimumBookingCharge = GrahaConstants.MINIMUM_BOOKING_CHARGE,
            version = current.version + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertBusinessSettings(updated)
        audit("SETTINGS_UPDATE", "business", "Jam ${openingHour}:00–${closingHour}:00 WIB, Tarif Rp$hourlyRate/jam (min tetap Rp20.000)")
        return DomainResult.Success(updated)
    }

    suspend fun updateAdminProfile(
        displayName: String,
        avatarImageRef: String?,
        officialWhatsapp: String
    ): DomainResult<AdminProfileEntity> {
        val cleanName = BusinessRules.sanitizePlainText(displayName)
        if (cleanName.isBlank() || cleanName.length > 80) {
            return DomainResult.Error("VALIDATION", "Nama profil 1–80 karakter wajib diisi.")
        }
        val phoneResult = IndonesianPhoneValidator.validate(officialWhatsapp, required = true)
        val normalizedWa = when (phoneResult) {
            is IndonesianPhoneValidator.ValidationResult.Valid -> phoneResult.e164
            is IndonesianPhoneValidator.ValidationResult.Invalid -> {
                return DomainResult.Error("INVALID_PHONE", phoneResult.message)
            }
        }
        val now = System.currentTimeMillis()
        val profile = AdminProfileEntity(
            id = "singleton",
            displayName = cleanName,
            avatarImageRef = avatarImageRef,
            updatedAtMillis = now
        )
        dao.upsertAdminProfile(profile)

        // Single Source of Truth sync: keep website_settings.whatsapp updated atomically.
        val currentWeb = dao.getWebsiteSettings() ?: WebsiteSettingsEntity()
        dao.upsertWebsiteSettings(
            currentWeb.copy(
                whatsapp = normalizedWa,
                version = currentWeb.version + 1,
                updatedAtMillis = now
            )
        )
        audit("ADMIN_PROFILE_UPDATE", "admin_profile", "Perbarui profil '$cleanName' & WA resmi $normalizedWa")
        return DomainResult.Success(profile)
    }

    suspend fun updateWebsiteSettings(
        heroImageRef: String,
        greeting: String,
        whatsapp: String,
        address: String,
        description: String
    ): DomainResult<WebsiteSettingsEntity> {
        val phoneResult = IndonesianPhoneValidator.validate(whatsapp, required = true)
        val normalizedWa = when (phoneResult) {
            is IndonesianPhoneValidator.ValidationResult.Valid -> phoneResult.e164
            is IndonesianPhoneValidator.ValidationResult.Invalid -> {
                return DomainResult.Error("INVALID_PHONE", phoneResult.message)
            }
        }
        val current = dao.getWebsiteSettings() ?: WebsiteSettingsEntity()
        val updated = current.copy(
            heroImageRef = heroImageRef.ifBlank { current.heroImageRef },
            greeting = BusinessRules.sanitizePlainText(greeting).take(GrahaConstants.TITLE_MAX_LEN),
            whatsapp = normalizedWa,
            address = BusinessRules.sanitizePlainText(address),
            description = BusinessRules.sanitizePlainText(description).take(GrahaConstants.DESC_MAX_LEN),
            version = current.version + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertWebsiteSettings(updated)
        audit("WEBSITE_SETTINGS_UPDATE", "website", "Perbarui informasi, hero & WA resmi $normalizedWa")
        return DomainResult.Success(updated)
    }

    suspend fun saveEvent(
        id: String?,
        title: String,
        description: String,
        imageRef: String?,
        startAtMillis: Long?,
        endAtMillis: Long?,
        isPublished: Boolean,
        sortOrder: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): DomainResult<EventEntity> {
        val cleanTitle = BusinessRules.sanitizePlainText(title)
        if (cleanTitle.isBlank() || cleanTitle.length > GrahaConstants.TITLE_MAX_LEN) {
            return DomainResult.Error("VALIDATION", "Judul event 1–120 karakter wajib diisi.")
        }
        if (isPublished && imageRef.isNullOrBlank()) {
            return DomainResult.Error("VALIDATION", "Event yang dipublikasikan membutuhkan banner/foto.")
        }
        val existing = id?.let { dao.getEventById(it) }
        val inclusiveEndDay = endAtMillis?.let { BusinessRules.exclusiveEndToInclusiveWibDay(it) }
        val rangeError = BusinessRules.validateEventDateRange(
            startDayWibMillis = startAtMillis,
            endDayWibMillis = inclusiveEndDay,
            todayStartWibMillis = BusinessRules.startOfWibDay(nowMillis),
            originalStartDayWibMillis = existing?.startAtMillis
        )
        if (rangeError != null) {
            return DomainResult.Error("VALIDATION", rangeError)
        }
        val isFutureOrActiveEnd = endAtMillis == null || endAtMillis > nowMillis
        val event = EventEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            description = BusinessRules.sanitizePlainText(description).take(GrahaConstants.DESC_MAX_LEN),
            imageRef = imageRef,
            startAtMillis = startAtMillis,
            endAtMillis = endAtMillis,
            isPublished = isPublished && isFutureOrActiveEnd,
            sortOrder = sortOrder.coerceAtLeast(0),
            archivedAtMillis = if (isFutureOrActiveEnd) null else (existing?.archivedAtMillis ?: nowMillis),
            version = (existing?.version ?: 0) + 1,
            createdAtMillis = existing?.createdAtMillis ?: nowMillis,
            updatedAtMillis = nowMillis
        )
        dao.upsertEvent(event)
        audit(
            "EVENT_SAVE",
            event.id,
            "Event '${event.title}' (${BusinessRules.formatEventDateRangeWib(startAtMillis, endAtMillis)}) • ${if (event.isPublished) "Publik" else "Draft"}"
        )
        return DomainResult.Success(event)
    }

    suspend fun softDeleteEvent(id: String) {
        val e = dao.getEventById(id) ?: return
        dao.upsertEvent(e.copy(deletedAtMillis = System.currentTimeMillis(), isPublished = false, version = e.version + 1))
        audit("EVENT_DELETE", id, "Hapus (soft) event '${e.title}'")
    }

    suspend fun saveRacketService(
        id: String?,
        title: String,
        description: String,
        imageRef: String?,
        priceText: String?,
        isPublished: Boolean,
        sortOrder: Int
    ): DomainResult<RacketServiceEntity> {
        val cleanTitle = BusinessRules.sanitizePlainText(title)
        if (cleanTitle.isBlank() || cleanTitle.length > GrahaConstants.TITLE_MAX_LEN) {
            return DomainResult.Error("VALIDATION", "Nama layanan 1–120 karakter wajib diisi.")
        }
        if (isPublished && imageRef.isNullOrBlank()) {
            return DomainResult.Error("VALIDATION", "Layanan yang dipublikasikan membutuhkan foto.")
        }
        val existing = id?.let { dao.getRacketServiceById(it) }
        val service = RacketServiceEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            description = BusinessRules.sanitizePlainText(description).take(GrahaConstants.DESC_MAX_LEN),
            imageRef = imageRef,
            priceText = priceText?.let { BusinessRules.sanitizePlainText(it).take(GrahaConstants.PRICE_TEXT_MAX_LEN) }?.ifBlank { null },
            isPublished = isPublished,
            sortOrder = sortOrder.coerceAtLeast(0),
            version = (existing?.version ?: 0) + 1,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertRacketService(service)
        audit("RACKET_SERVICE_SAVE", service.id, "Layanan '${service.title}' (${if (isPublished) "Publik" else "Draft"})")
        return DomainResult.Success(service)
    }

    suspend fun softDeleteRacketService(id: String) {
        val s = dao.getRacketServiceById(id) ?: return
        dao.upsertRacketService(s.copy(deletedAtMillis = System.currentTimeMillis(), isPublished = false, version = s.version + 1))
        audit("RACKET_SERVICE_DELETE", id, "Hapus (soft) layanan '${s.title}'")
    }

    suspend fun issueCustomerRecoveryToken(rawPhone: String): DomainResult<String> {
        val result = IndonesianPhoneValidator.validate(rawPhone, required = true)
        val e164 = when (result) {
            is IndonesianPhoneValidator.ValidationResult.Valid -> result.e164
            is IndonesianPhoneValidator.ValidationResult.Invalid -> {
                return DomainResult.Error("INVALID_PHONE", result.message)
            }
        }
        val token = "RCV-" + UUID.randomUUID().toString().take(8).uppercase()
        audit("RECOVERY_TOKEN_ISSUED", e164, "Token pemulihan sekali pakai diterbitkan untuk WA ****${e164.takeLast(4)}")
        return DomainResult.Success(token)
    }
}
