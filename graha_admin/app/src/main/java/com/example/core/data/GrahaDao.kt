package com.example.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GrahaDao {
    @Query("SELECT * FROM business_settings WHERE id = 'singleton'")
    fun observeBusinessSettings(): Flow<BusinessSettingsEntity?>

    @Query("SELECT * FROM business_settings WHERE id = 'singleton'")
    suspend fun getBusinessSettings(): BusinessSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusinessSettings(settings: BusinessSettingsEntity)

    @Query("SELECT * FROM website_settings WHERE id = 'singleton'")
    fun observeWebsiteSettings(): Flow<WebsiteSettingsEntity?>

    @Query("SELECT * FROM website_settings WHERE id = 'singleton'")
    suspend fun getWebsiteSettings(): WebsiteSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWebsiteSettings(settings: WebsiteSettingsEntity)

    @Query("SELECT * FROM admin_profiles WHERE id = 'singleton'")
    fun observeAdminProfile(): Flow<AdminProfileEntity?>

    @Query("SELECT * FROM admin_profiles WHERE id = 'singleton'")
    suspend fun getAdminProfile(): AdminProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdminProfile(profile: AdminProfileEntity)

    @Query("SELECT * FROM events WHERE deletedAtMillis IS NULL ORDER BY sortOrder ASC, id ASC")
    fun observeEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE deletedAtMillis IS NULL")
    suspend fun getAllEvents(): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getEventById(id: String): EventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventEntity)

    @Query("SELECT * FROM racket_services WHERE deletedAtMillis IS NULL ORDER BY sortOrder ASC, id ASC")
    fun observeRacketServices(): Flow<List<RacketServiceEntity>>

    @Query("SELECT * FROM racket_services WHERE id = :id")
    suspend fun getRacketServiceById(id: String): RacketServiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRacketService(service: RacketServiceEntity)

    @Query("SELECT * FROM bookings ORDER BY startAtMillis ASC")
    fun observeBookings(): Flow<List<BookingEntity>>

    @Query("SELECT * FROM bookings")
    suspend fun getAllBookings(): List<BookingEntity>

    @Query("SELECT * FROM bookings WHERE id = :id")
    suspend fun getBookingById(id: String): BookingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooking(booking: BookingEntity)

    @Query("SELECT * FROM court_blocks WHERE active = 1 ORDER BY startAtMillis ASC")
    fun observeActiveBlocks(): Flow<List<CourtBlockEntity>>

    @Query("SELECT * FROM court_blocks WHERE active = 1")
    suspend fun getActiveBlocks(): List<CourtBlockEntity>

    @Query("SELECT * FROM court_blocks WHERE id = :id")
    suspend fun getBlockById(id: String): CourtBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(block: CourtBlockEntity)

    @Query("SELECT * FROM products WHERE deletedAtMillis IS NULL ORDER BY category ASC, name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Query("SELECT * FROM orders ORDER BY createdAtMillis DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders")
    suspend fun getAllOrders(): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getOrderById(id: String): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: OrderEntity)

    @Query("SELECT * FROM order_items")
    fun observeAllOrderItems(): Flow<List<OrderItemEntity>>

    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
    suspend fun getItemsForOrder(orderId: String): List<OrderItemEntity>

    @Query("SELECT * FROM order_items WHERE productId = :productId")
    suspend fun getItemsForProduct(productId: String): List<OrderItemEntity>

    @Query("SELECT * FROM order_items WHERE id = :itemId")
    suspend fun getOrderItemById(itemId: String): OrderItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrderItem(item: OrderItemEntity)

    @Query("SELECT * FROM receipts WHERE deletedAtMillis IS NULL ORDER BY paidAtMillis DESC")
    fun observeReceipts(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE sourceType = :sourceType AND sourceId = :sourceId AND kind = 'AUTO' AND deletedAtMillis IS NULL LIMIT 1")
    suspend fun findAutoReceiptForSource(sourceType: String, sourceId: String): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getReceiptById(id: String): ReceiptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipt(receipt: ReceiptEntity)

    @Query("SELECT * FROM expenses WHERE deletedAtMillis IS NULL ORDER BY expenseDateMillis DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM audit_logs ORDER BY atMillis DESC LIMIT 150")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT COUNT(*) FROM bookings")
    suspend fun countBookings(): Int

    @Query("DELETE FROM business_settings") suspend fun clearBusinessSettings()
    @Query("DELETE FROM admin_profiles") suspend fun clearAdminProfiles()
    @Query("DELETE FROM website_settings") suspend fun clearWebsiteSettings()
    @Query("DELETE FROM events") suspend fun clearEvents()
    @Query("DELETE FROM racket_services") suspend fun clearRacketServices()
    @Query("DELETE FROM bookings") suspend fun clearBookings()
    @Query("DELETE FROM court_blocks") suspend fun clearBlocks()
    @Query("DELETE FROM products") suspend fun clearProducts()
    @Query("DELETE FROM orders") suspend fun clearOrders()
    @Query("DELETE FROM order_items") suspend fun clearOrderItems()
    @Query("DELETE FROM receipts") suspend fun clearReceipts()
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()
}
