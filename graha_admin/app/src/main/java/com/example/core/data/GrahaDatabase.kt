package com.example.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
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

class GrahaTypeConverters {
    @TypeConverter fun fromBookingSource(v: BookingSource): String = v.name
    @TypeConverter fun toBookingSource(v: String): BookingSource = BookingSource.valueOf(v)
    @TypeConverter fun fromBookingStatus(v: BookingStatus): String = v.name
    @TypeConverter fun toBookingStatus(v: String): BookingStatus = BookingStatus.valueOf(v)
    @TypeConverter fun fromSessionStatus(v: SessionStatus): String = v.name
    @TypeConverter fun toSessionStatus(v: String): SessionStatus = SessionStatus.valueOf(v)
    @TypeConverter fun fromPaymentStatus(v: PaymentStatus): String = v.name
    @TypeConverter fun toPaymentStatus(v: String): PaymentStatus = PaymentStatus.valueOf(v)
    @TypeConverter fun fromOrderStatus(v: OrderStatus): String = v.name
    @TypeConverter fun toOrderStatus(v: String): OrderStatus = OrderStatus.valueOf(v)
    @TypeConverter fun fromOrderItemStatus(v: OrderItemStatus): String = v.name
    @TypeConverter fun toOrderItemStatus(v: String): OrderItemStatus = OrderItemStatus.valueOf(v)
    @TypeConverter fun fromProductCategory(v: ProductCategory): String = v.name
    @TypeConverter fun toProductCategory(v: String): ProductCategory = ProductCategory.valueOf(v)
    @TypeConverter fun fromProductAvailability(v: ProductAvailability): String = v.name
    @TypeConverter fun toProductAvailability(v: String): ProductAvailability = ProductAvailability.valueOf(v)
    @TypeConverter fun fromReceiptSourceType(v: ReceiptSourceType): String = v.name
    @TypeConverter fun toReceiptSourceType(v: String): ReceiptSourceType = ReceiptSourceType.valueOf(v)
    @TypeConverter fun fromReceiptKind(v: ReceiptKind): String = v.name
    @TypeConverter fun toReceiptKind(v: String): ReceiptKind = ReceiptKind.valueOf(v)
    @TypeConverter fun fromExpenseCategory(v: ExpenseCategory): String = v.name
    @TypeConverter fun toExpenseCategory(v: String): ExpenseCategory = ExpenseCategory.valueOf(v)
}

@Database(
    entities = [
        BusinessSettingsEntity::class,
        AdminProfileEntity::class,
        WebsiteSettingsEntity::class,
        EventEntity::class,
        RacketServiceEntity::class,
        BookingEntity::class,
        CourtBlockEntity::class,
        ProductEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        ReceiptEntity::class,
        ExpenseEntity::class,
        AuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(GrahaTypeConverters::class)
abstract class GrahaDatabase : RoomDatabase() {
    abstract fun dao(): GrahaDao

    companion object {
        @Volatile
        private var instance: GrahaDatabase? = null

        fun getInstance(context: Context): GrahaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GrahaDatabase::class.java,
                    "graha_admin_local_preview.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
