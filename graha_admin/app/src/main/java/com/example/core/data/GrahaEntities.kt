package com.example.core.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.domain.BookingSource
import com.example.core.domain.BookingStatus
import com.example.core.domain.ExpenseCategory
import com.example.core.domain.OrderItemStatus
import com.example.core.domain.OrderStatus
import com.example.core.domain.PaymentStatus
import com.example.core.domain.ProductAvailability
import com.example.core.domain.ProductCategory
import com.example.core.domain.ReceiptKind
import com.example.core.domain.ReceiptSourceType
import com.example.core.domain.SessionStatus

@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: String = "singleton",
    val openingHour: Int = 8,
    val closingHour: Int = 23,
    val hourlyRate: Long = 10_000L,
    val minimumBookingCharge: Long = 20_000L,
    val bookingHorizonDays: Int = 20,
    val graceMinutes: Int = 20,
    val version: Int = 1,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "admin_profiles")
data class AdminProfileEntity(
    @PrimaryKey val id: String = "singleton",
    val displayName: String = "Admin Graha Asoka",
    val avatarImageRef: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "website_settings")
data class WebsiteSettingsEntity(
    @PrimaryKey val id: String = "singleton",
    val heroImageRef: String = "drawable:img_gor_hero",
    val greeting: String = "Selamat datang di GOR Badminton Graha Asoka Sokosari",
    val whatsapp: String = "+6285230012179",
    val address: String = "Sokosari, Indonesia",
    val description: String = "GOR Badminton 6 lapangan vinyl standar (Lapangan 01–06). Booking online tanpa akun, bayar di tempat setelah bermain.",
    val version: Int = 1,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val imageRef: String?,
    val startAtMillis: Long?,
    val endAtMillis: Long?,
    val isPublished: Boolean = false,
    val sortOrder: Int = 0,
    val archivedAtMillis: Long? = null,
    val deletedAtMillis: Long? = null,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "racket_services")
data class RacketServiceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val imageRef: String?,
    val priceText: String?,
    val isPublished: Boolean = false,
    val sortOrder: Int = 0,
    val deletedAtMillis: Long? = null,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookings")
data class BookingEntity(
    @PrimaryKey val id: String,
    val publicRef: String,
    val customerName: String,
    val normalizedPhone: String,
    val courtCode: String,
    val source: BookingSource,
    val startAtMillis: Long,
    val endAtMillis: Long,
    val status: BookingStatus,
    val sessionStatus: SessionStatus,
    val actualStartMillis: Long? = null,
    val actualEndMillis: Long? = null,
    val rateSnapshot: Long,
    val minChargeSnapshot: Long,
    val rentAmount: Long,
    val paymentId: String,
    val paymentStatus: PaymentStatus,
    val rejectionReason: String? = null,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "court_blocks")
data class CourtBlockEntity(
    @PrimaryKey val id: String,
    val courtCode: String,
    val startAtMillis: Long,
    val endAtMillis: Long,
    val reason: String,
    val active: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: ProductCategory,
    val price: Long,
    val availability: ProductAvailability = ProductAvailability.AVAILABLE,
    val imageRef: String? = null,
    val deletedAtMillis: Long? = null,
    val version: Int = 1,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val publicRef: String,
    val bookingId: String,
    val bookingRef: String,
    val courtCode: String,
    val customerName: String,
    val status: OrderStatus,
    val total: Long,
    val paymentId: String,
    val paymentStatus: PaymentStatus,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "order_items")
data class OrderItemEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val productId: String,
    val nameSnapshot: String,
    val unitPriceSnapshot: Long,
    val qty: Int,
    val status: OrderItemStatus = OrderItemStatus.ACTIVE,
    val cancelReason: String? = null
)

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey val id: String,
    val number: String,
    val sourceType: ReceiptSourceType,
    val sourceId: String?,
    val kind: ReceiptKind,
    val title: String,
    val description: String,
    val amount: Long,
    val parentReceiptId: String? = null,
    val correctionReason: String? = null,
    val paidAtMillis: Long,
    val deletedAtMillis: Long? = null,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: ExpenseCategory,
    val amount: Long,
    val expenseDateMillis: Long,
    val description: String,
    val proofImageRef: String? = null,
    val deletedAtMillis: Long? = null,
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actor: String,
    val action: String,
    val entityId: String,
    val summary: String,
    val atMillis: Long = System.currentTimeMillis()
)
