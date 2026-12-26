package com.example.core.domain

enum class BookingSource(val label: String) {
    ONLINE("Online"),
    WALK_IN("Walk-in")
}

enum class BookingStatus(val label: String) {
    PENDING_APPROVAL("Menunggu Konfirmasi"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak"),
    EXPIRED("Kedaluwarsa"),
    CANCELLED("Dibatalkan"),
    COMPLETED("Selesai"),
    NO_SHOW("No-Show")
}

enum class SessionStatus(val label: String) {
    NOT_STARTED("Belum Mulai"),
    PLAYING("Sedang Bermain"),
    ENDED("Selesai"),
    NO_SHOW("No-Show")
}

enum class PaymentStatus(val label: String) {
    UNPAID("Belum Dibayar"),
    PAID("Lunas"),
    VOID("Batal/Void")
}

enum class CourtOccupancy(val label: String) {
    EMPTY("Kosong"),
    BOOKED("Dipesan"),
    OCCUPIED("Sedang Dipakai"),
    BLOCKED("Maintenance")
}

enum class OrderStatus(val label: String) {
    WAITING("Menunggu"),
    PROCESSING("Diproses"),
    COMPLETED("Selesai"),
    CANCELLED("Cancel")
}

enum class OrderItemStatus(val label: String) {
    ACTIVE("Aktif"),
    CANCELLED("Dibatalkan")
}

enum class ProductCategory(val label: String) {
    FOOD("Makanan"),
    DRINK("Minuman"),
    EQUIPMENT("Perlengkapan")
}

enum class ProductAvailability(val label: String) {
    AVAILABLE("Tersedia"),
    OUT_OF_STOCK("Stok Habis")
}

enum class ReceiptSourceType(val label: String) {
    BOOKING("Booking Lapangan"),
    ORDER("Order Produk"),
    DIRECT_SALE("Penjualan Langsung"),
    RACKET_REPAIR("Jasa Perbaikan Frame Raket"),
    CORRECTION("Koreksi Penerimaan")
}

enum class ReceiptKind(val label: String) {
    AUTO("Otomatis"),
    MANUAL("Manual"),
    CORRECTION("Koreksi Audit")
}

enum class ExpenseCategory(val label: String) {
    UTILITIES("Listrik & Air"),
    MAINTENANCE("Perawatan Lapangan"),
    SUPPLIES("Belanja Kantin/Perlengkapan"),
    OPERATIONAL("Operasional GOR"),
    OTHER("Lainnya")
}

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulan Ini"),
    CUSTOM("Kustom")
}

enum class EventLifecycle(val label: String) {
    SCHEDULED("Terjadwal"),
    ACTIVE("Aktif"),
    EXPIRED("Kedaluwarsa"),
    UNPUBLISHED("Draft")
}

object GrahaConstants {
    val COURT_CODES = listOf("01", "02", "03", "04", "05", "06")
    const val MINIMUM_BOOKING_CHARGE: Long = 20_000L
    const val DEFAULT_HOURLY_RATE: Long = 10_000L
    const val DEFAULT_OPENING_HOUR: Int = 8
    const val DEFAULT_CLOSING_HOUR: Int = 23
    const val DEFAULT_GRACE_MINUTES: Int = 20
    const val DEFAULT_BOOKING_HORIZON_DAYS: Int = 20
    const val MAX_SIMULTANEOUS_COURTS: Int = 3
    const val PENDING_CANCEL_EXCLUSIVE_WINDOW_MS: Long = 2 * 60 * 60 * 1000L
    const val ONE_HOUR_MS: Long = 60 * 60 * 1000L
    const val ONE_MINUTE_MS: Long = 60 * 1000L
    const val ONE_DAY_MS: Long = 24 * 60 * 60 * 1000L
    const val MAX_IMAGE_BYTES: Long = 5L * 1024L * 1024L
    const val TITLE_MAX_LEN = 120
    const val DESC_MAX_LEN = 3000
    const val PRICE_TEXT_MAX_LEN = 120
}

sealed interface DomainResult<out T> {
    data class Success<T>(val data: T) : DomainResult<T>
    data class Error(val code: String, val message: String) : DomainResult<Nothing>
}

data class DashboardSnapshot(
    val todayActualRevenue: Long,
    val todayNetRevenue: Long,
    val todayCorrections: Long,
    val todayExpenses: Long,
    val pendingBookingsCount: Int,
    val activeOrdersCount: Int,
    val waitingOrdersCount: Int,
    val activeCourtsCount: Int,
    val unpaidCount: Int,
    val unpaidTotal: Long,
    val totalCourts: Int = 6
)

data class HourlyBusyBucket(
    val hour: Int,
    val bookedCount: Int
)

data class BestSellerProduct(
    val productName: String,
    val qtySold: Int,
    val totalRevenue: Long
)

data class AnalyticsSummary(
    val periodLabel: String,
    val fromMillis: Long,
    val toMillis: Long,
    val grossReceipts: Long,
    val correctionsTotal: Long,
    val netReceipts: Long,
    val expensesTotal: Long,
    val recordedSurplus: Long,
    val unpaidCount: Int,
    val unpaidAmount: Long,
    val totalBookings: Int,
    val approvedBookings: Int,
    val completedBookings: Int,
    val cancelledBookings: Int,
    val noShowBookings: Int,
    val actualPlayingMinutes: Long,
    val bookedMinutes: Long,
    val availableCourtMinutes: Long,
    val actualUtilizationPercent: Float,
    val bookedUtilizationPercent: Float,
    val busyHours: List<HourlyBusyBucket>,
    val bestSellers: List<BestSellerProduct>
)

data class CourtSlotView(
    val courtCode: String,
    val startMillis: Long,
    val endMillis: Long,
    val occupancy: CourtOccupancy,
    val bookingId: String?,
    val bookingRef: String?,
    val customerName: String?,
    val blockId: String?,
    val blockReason: String?
)
