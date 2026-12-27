package com.example.core.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

/**
 * Pure authoritative business rules matching Graha Asoka v3.2 Requirements Baseline
 * and Shared Backend API Contract v3.2.
 */
object BusinessRules {
    private val wibZone: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val idLocale = Locale("in", "ID")

    /** total = max(rate * hours, minimumCharge) where minimumCharge is fixed Rp20.000. */
    fun calculateRentAmount(
        hours: Int,
        hourlyRate: Long,
        minimumBookingCharge: Long = GrahaConstants.MINIMUM_BOOKING_CHARGE
    ): Long {
        require(hours >= 1) { "Durasi minimal 1 jam" }
        require(hourlyRate >= 0L) { "Tarif per jam tidak valid" }
        return max(hourlyRate * hours.toLong(), minimumBookingCharge)
    }

    /** Half-open interval overlap check [aStart, aEnd) && [bStart, bEnd). Adjacent intervals do NOT overlap. */
    fun hasIntervalOverlap(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Boolean {
        if (aEnd <= aStart || bEnd <= bStart) return false
        return aStart < bEnd && bStart < aEnd
    }

    /** Normalize Indonesian WhatsApp phone number to 628... digits format (validates strictly). */
    fun normalizePhone(raw: String): String =
        IndonesianPhoneValidator.toWaDigitsOrNull(raw) ?: raw.filter { it.isDigit() }

    /** Strict E.164 normalization returning null when invalid. */
    fun normalizePhoneE164OrNull(raw: String): String? =
        IndonesianPhoneValidator.normalizeToE164OrNull(raw)

    /** Pending booking expires at or after scheduled start_at. */
    fun isPendingExpired(status: BookingStatus, startAtMillis: Long, serverNowMillis: Long): Boolean =
        status == BookingStatus.PENDING_APPROVAL && serverNowMillis >= startAtMillis

    /** Approval is forbidden at or after scheduled start_at. */
    fun canApproveBooking(status: BookingStatus, startAtMillis: Long, serverNowMillis: Long): Boolean =
        status == BookingStatus.PENDING_APPROVAL && serverNowMillis < startAtMillis

    /** Customer can cancel pending strictly before created_at + 2h (exclusive boundary). */
    fun canCustomerCancelPending(createdAtMillis: Long, serverNowMillis: Long): Boolean =
        serverNowMillis < createdAtMillis + GrahaConstants.PENDING_CANCEL_EXCLUSIVE_WINDOW_MS

    /** Customer can cancel approved only before scheduled start AND before actual session started. */
    fun canCustomerCancelApproved(
        startAtMillis: Long,
        sessionStatus: SessionStatus,
        serverNowMillis: Long
    ): Boolean = serverNowMillis < startAtMillis && sessionStatus == SessionStatus.NOT_STARTED

    /** After grace period (20 min) admin may mark no-show or continue playing. */
    fun isPastGracePeriod(
        startAtMillis: Long,
        serverNowMillis: Long,
        graceMinutes: Int = GrahaConstants.DEFAULT_GRACE_MINUTES
    ): Boolean = serverNowMillis >= startAtMillis + graceMinutes * GrahaConstants.ONE_MINUTE_MS

    /** Only ONLINE booking with active PLAYING session may place a new product order. */
    fun canPlaceOrder(bookingSource: BookingSource, sessionStatus: SessionStatus): Boolean =
        bookingSource == BookingSource.ONLINE && sessionStatus == SessionStatus.PLAYING

    /** Valid order state machine transitions per v3.2. */
    fun canTransitionOrder(current: OrderStatus, target: OrderStatus, isAdmin: Boolean): Boolean =
        when (current) {
            OrderStatus.WAITING -> target == OrderStatus.PROCESSING || target == OrderStatus.CANCELLED
            OrderStatus.PROCESSING -> isAdmin && (target == OrderStatus.COMPLETED || target == OrderStatus.CANCELLED)
            OrderStatus.COMPLETED, OrderStatus.CANCELLED -> false
        }

    /** Format order public ref: [01]688187872178 (court prefix + non-WA unique suffix). */
    fun formatOrderRef(courtCode: String, uniqueSuffix: String): String =
        "[${courtCode.padStart(2, '0')}]$uniqueSuffix"

    /** Surplus = actual net receipts (after corrections) minus expenses. NEVER includes unpaid. */
    fun calculateRecordedSurplus(netActualReceipts: Long, totalExpenses: Long): Long =
        netActualReceipts - totalExpenses

    fun calculateUtilizationPercent(minutes: Long, availableCourtMinutes: Long): Float {
        if (availableCourtMinutes <= 0L) return 0f
        return ((minutes.toFloat() / availableCourtMinutes.toFloat()) * 100f).coerceIn(0f, 100f)
    }

    /**
     * Resolve event lifecycle in WIB/UTC server time.
     * endAtMillis is exclusive (start of the day after Tanggal Berakhir).
     */
    fun resolveEventLifecycle(
        isPublished: Boolean,
        deletedAtMillis: Long?,
        startAtMillis: Long?,
        endAtMillis: Long?,
        nowMillis: Long
    ): EventLifecycle {
        if (deletedAtMillis != null) return EventLifecycle.EXPIRED
        if (endAtMillis != null && nowMillis >= endAtMillis) return EventLifecycle.EXPIRED
        if (!isPublished || startAtMillis == null || endAtMillis == null || endAtMillis <= startAtMillis) return EventLifecycle.UNPUBLISHED
        if (startAtMillis != null && nowMillis < startAtMillis) return EventLifecycle.SCHEDULED
        return EventLifecycle.ACTIVE
    }

    /** Public event visibility filter: published, not deleted, started (<= now), and not yet ended (> now). */
    fun isEventPubliclyVisible(
        isPublished: Boolean,
        deletedAtMillis: Long?,
        startAtMillis: Long?,
        endAtMillis: Long?,
        serverNowMillis: Long
    ): Boolean {
        if (!isPublished || deletedAtMillis != null) return false
        return startAtMillis != null && endAtMillis != null &&
            startAtMillis <= serverNowMillis && serverNowMillis < endAtMillis
    }

    /** Backwards-compatible overload when only end date is passed. */
    fun isEventPubliclyVisible(
        isPublished: Boolean,
        deletedAtMillis: Long?,
        endAtMillis: Long?,
        serverNowMillis: Long
    ): Boolean = isEventPubliclyVisible(isPublished, deletedAtMillis, null, endAtMillis, serverNowMillis)

    /** Validate event WIB calendar dates: start >= today for new events (or when changed), end >= start. */
    fun validateEventDateRange(
        startDayWibMillis: Long?,
        endDayWibMillis: Long?,
        todayStartWibMillis: Long,
        originalStartDayWibMillis: Long? = null
    ): String? {
        if (startDayWibMillis == null) return "Tanggal Mulai Berlaku wajib dipilih."
        if (endDayWibMillis == null) return "Tanggal Berakhir wajib dipilih."
        val startDay = startOfWibDay(startDayWibMillis)
        val endDay = startOfWibDay(endDayWibMillis)
        val today = startOfWibDay(todayStartWibMillis)
        val unchangedPastStart = originalStartDayWibMillis != null && startOfWibDay(originalStartDayWibMillis) == startDay
        if (!unchangedPastStart && startDay < today) {
            return "Tanggal mulai event tidak boleh di masa lalu."
        }
        if (endDay < startDay) {
            return "Tanggal berakhir harus sama dengan atau setelah tanggal mulai."
        }
        return null
    }

    /** Convert inclusive WIB end date (millis on that day) to exclusive start of next WIB day. */
    fun wibEndDateToExclusiveUtc(endDateMillis: Long): Long {
        val cal = Calendar.getInstance(wibZone).apply {
            timeInMillis = endDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    /** Convert exclusive endAtMillis back to inclusive WIB calendar day start for DatePicker display. */
    fun exclusiveEndToInclusiveWibDay(exclusiveEndMillis: Long): Long {
        return startOfWibDay(exclusiveEndMillis - 1L)
    }

    /** Convert UTC midnight millis emitted by Material 3 DatePicker into WIB day-start millis. */
    fun datePickerUtcToWibDayStart(pickerUtcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = pickerUtcMillis
        }
        val wibCal = Calendar.getInstance(wibZone).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return wibCal.timeInMillis
    }

    /** Convert WIB day-start millis into UTC midnight millis for Material 3 DatePicker selection. */
    fun wibDayStartToDatePickerUtc(wibMillis: Long): Long {
        val wibCal = Calendar.getInstance(wibZone).apply {
            timeInMillis = wibMillis
        }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, wibCal.get(Calendar.YEAR))
            set(Calendar.MONTH, wibCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, wibCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    /** Format event range like "26–30 Desember 2026" or "26 Desember 2026". */
    fun formatEventDateRangeWib(startAtMillis: Long?, endAtExclusiveMillis: Long?): String {
        if (startAtMillis == null && endAtExclusiveMillis == null) return "Tanpa batas tanggal"
        val fullFmt = SimpleDateFormat("d MMMM yyyy", idLocale).apply { timeZone = wibZone }
        val dayFmt = SimpleDateFormat("d", idLocale).apply { timeZone = wibZone }
        val dayMonthFmt = SimpleDateFormat("d MMMM", idLocale).apply { timeZone = wibZone }
        if (startAtMillis != null && endAtExclusiveMillis == null) {
            return "Mulai ${fullFmt.format(Date(startAtMillis))}"
        }
        if (startAtMillis == null && endAtExclusiveMillis != null) {
            val incEnd = exclusiveEndToInclusiveWibDay(endAtExclusiveMillis)
            return "Hingga ${fullFmt.format(Date(incEnd))}"
        }
        val start = startOfWibDay(startAtMillis!!)
        val incEnd = exclusiveEndToInclusiveWibDay(endAtExclusiveMillis!!)
        if (incEnd <= start) return fullFmt.format(Date(start))
        val sCal = Calendar.getInstance(wibZone).apply { timeInMillis = start }
        val eCal = Calendar.getInstance(wibZone).apply { timeInMillis = incEnd }
        return when {
            sCal.get(Calendar.YEAR) == eCal.get(Calendar.YEAR) && sCal.get(Calendar.MONTH) == eCal.get(Calendar.MONTH) ->
                "${dayFmt.format(Date(start))}–${fullFmt.format(Date(incEnd))}"
            sCal.get(Calendar.YEAR) == eCal.get(Calendar.YEAR) ->
                "${dayMonthFmt.format(Date(start))} – ${fullFmt.format(Date(incEnd))}"
            else ->
                "${fullFmt.format(Date(start))} – ${fullFmt.format(Date(incEnd))}"
        }
    }

    fun formatWibDateFull(epochMillis: Long): String =
        SimpleDateFormat("d MMMM yyyy", idLocale).apply { timeZone = wibZone }.format(Date(epochMillis))

    fun formatWibHourRange(startMillis: Long, endMillis: Long): String {
        val fmt = SimpleDateFormat("HH.mm", idLocale).apply { timeZone = wibZone }
        return "${fmt.format(Date(startMillis))}–${fmt.format(Date(endMillis))} WIB"
    }

    fun startOfWibDay(epochMillis: Long): Long {
        val cal = Calendar.getInstance(wibZone).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfWibDayExclusive(epochMillis: Long): Long =
        startOfWibDay(epochMillis) + GrahaConstants.ONE_DAY_MS

    fun wibHourOfDay(epochMillis: Long): Int {
        val cal = Calendar.getInstance(wibZone).apply { timeInMillis = epochMillis }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun wibMillisAt(baseDayMillis: Long, hour: Int, minute: Int = 0): Long {
        val cal = Calendar.getInstance(wibZone).apply {
            timeInMillis = startOfWibDay(baseDayMillis)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun isWithinBookingHorizon(
        targetStartMillis: Long,
        serverNowMillis: Long,
        horizonDays: Int = GrahaConstants.DEFAULT_BOOKING_HORIZON_DAYS
    ): Boolean {
        val todayStart = startOfWibDay(serverNowMillis)
        val maxDayExclusive = todayStart + (horizonDays + 1).toLong() * GrahaConstants.ONE_DAY_MS
        return targetStartMillis >= todayStart && targetStartMillis < maxDayExclusive
    }

    /** Walk-in may reserve the current WIB hour, but never an earlier hour or an out-of-horizon date. */
    fun isWalkInStartAllowed(startAtMillis: Long, nowMillis: Long): Boolean {
        val currentHourStart = wibMillisAt(startOfWibDay(nowMillis), wibHourOfDay(nowMillis))
        val alignedStart = wibMillisAt(startOfWibDay(startAtMillis), wibHourOfDay(startAtMillis))
        return startAtMillis == alignedStart && startAtMillis >= currentHourStart &&
            isWithinBookingHorizon(startAtMillis, nowMillis)
    }

    /** Return max consecutive free hours starting at [startHour] on [dayStartMillis] without hitting bookings/blocks/closingHour. */
    fun maxAvailableConsecutiveHours(
        startMillis: Long,
        closingHour: Int,
        activeIntervals: List<Pair<Long, Long>>
    ): Int {
        val dayStart = startOfWibDay(startMillis)
        val closingMillis = wibMillisAt(dayStart, closingHour)
        if (startMillis >= closingMillis) return 0
        var maxEnd = closingMillis
        activeIntervals.forEach { (s, e) ->
            if (e > startMillis && s < maxEnd) {
                if (s <= startMillis) return 0
                if (s < maxEnd) maxEnd = s
            }
        }
        return ((maxEnd - startMillis) / GrahaConstants.ONE_HOUR_MS).toInt().coerceAtLeast(0)
    }

    /** Count maximum simultaneous courts overlapping [startAt, endAt) for a normalized phone. */
    fun wouldExceedCustomerLimit(
        existingActiveIntervals: List<Pair<Long, Long>>,
        newStartMillis: Long,
        newEndMillis: Long,
        maxSimultaneous: Int = GrahaConstants.MAX_SIMULTANEOUS_COURTS
    ): Boolean {
        if (newEndMillis <= newStartMillis) return true
        val events = mutableListOf(newStartMillis to 1, newEndMillis to -1)
        existingActiveIntervals.forEach { (s, e) ->
            val lo = maxOf(s, newStartMillis)
            val hi = minOf(e, newEndMillis)
            if (lo < hi) { events.add(lo to 1); events.add(hi to -1) }
        }
        var count = 0
        return events.sortedWith(compareBy<Pair<Long, Int>> { it.first }.thenBy { it.second })
            .any { (_, delta) -> count += delta; count > maxSimultaneous }
    }

    /** Clean plain text check to forbid script/HTML tags in CMS fields. */
    fun sanitizePlainText(raw: String): String =
        raw.replace(Regex("<[^>]*>"), "").trim()

    /** Official WA contact URL with NO prefilled message per v3.2. */
    fun buildWhatsAppUrlNoPrefill(rawPhone: String): String {
        val waDigits = IndonesianPhoneValidator.toWaDigitsOrNull(rawPhone)
            ?: IndonesianPhoneValidator.toWaDigitsOrNull(IndonesianPhoneValidator.OFFICIAL_DEFAULT_LOCAL)
            ?: "6285230012179"
        return "https://wa.me/$waDigits"
    }
}
