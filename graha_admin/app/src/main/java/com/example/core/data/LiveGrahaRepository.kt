package com.example.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.core.auth.SupabaseAuthService
import com.example.core.domain.*
import com.example.core.network.SupabaseTransport
import com.example.core.network.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import android.util.Base64

private val wib = TimeZone.getTimeZone("Asia/Jakarta")
private fun dateFormat(pattern: String, zone: TimeZone = wib) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone; isLenient = false }
private fun iso(ms: Long): String = dateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", TimeZone.getTimeZone("UTC")).format(Date(ms))
private fun day(ms: Long): String = dateFormat("yyyy-MM-dd").format(Date(ms))
private fun dateMillis(value: String): Long = requireNotNull(dateFormat("yyyy-MM-dd").parse(value)).time
private fun timestamp(value: String): Long {
    // PostgreSQL emits offsets and up to six fractional digits; truncate only for display.
    val match = Regex("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}(?::?\\d{2})?)$").matchEntire(value)
        ?: error("Format waktu server tidak valid.")
    val offset = match.groupValues[3].let { if (it.length == 3 && it != "Z") "$it:00" else if (it.length == 5 && !it.contains(':')) it.take(3) + ":" + it.takeLast(2) else it }
    val input = match.groupValues[1] + "." + match.groupValues[2].padEnd(3,'0').take(3) + offset
    return requireNotNull(dateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", TimeZone.getTimeZone("UTC")).parse(input)).time
}
private fun JSONObject.str(key: String): String? = if (isNull(key) || !has(key)) null else getString(key)
private fun JSONObject.ms(key: String): Long = timestamp(getString(key))
private fun JSONObject.maybeMs(key: String): Long? = str(key)?.let(::timestamp)
private fun JSONObject.rows(key: String): List<JSONObject> = getJSONArray(key).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

private data class LiveSnapshot(
    val settings: BusinessSettingsEntity = BusinessSettingsEntity(), val profile: AdminProfileEntity = AdminProfileEntity(),
    val website: WebsiteSettingsEntity = WebsiteSettingsEntity(), val bookings: List<BookingEntity> = emptyList(),
    val blocks: List<CourtBlockEntity> = emptyList(), val products: List<ProductEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(), val items: List<OrderItemEntity> = emptyList(),
    val receipts: List<ReceiptEntity> = emptyList(), val expenses: List<ExpenseEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(), val services: List<RacketServiceEntity> = emptyList(),
    val audits: List<AuditLogEntity> = emptyList(), val versions: Map<String,String> = emptyMap(),
    val dummyRoots: Set<ReportKey> = emptySet(), val ready: Boolean = false
)

/** The original Compose screens consume these flows. No Room writes, seed data or local fallback. */
class LiveGrahaRepository(private val context: Context, private val api: SupabaseTransport, private val auth: SupabaseAuthService) {
    private val mutex = Mutex()
    private val actionGate = Mutex()
    private val snapshot = MutableStateFlow(LiveSnapshot())
    private val _problem = MutableStateFlow<String?>("Data belum dimuat dari Supabase.")
    val problem: StateFlow<String?> = _problem
    private val _testMode = MutableStateFlow(false)
    val testMode: StateFlow<Boolean> = _testMode
    fun setTestMode(enabled:Boolean) { _testMode.value=enabled }
    private fun LiveSnapshot.reportDataset() = if (ready) ReportDataset(settings,bookings,orders,items,receipts,expenses,blocks,dummyRoots) else null
    val reportData = snapshot.map { it.reportDataset() }
    fun currentReportData():ReportDataset? = snapshot.value.reportDataset()
    val businessSettings = snapshot.map { it.settings }
    val adminProfile = snapshot.map { it.profile }
    val websiteSettings = snapshot.map { it.website }
    val bookings = snapshot.map { it.bookings }
    val blocks = snapshot.map { it.blocks }
    val products = snapshot.map { it.products }
    val orders = snapshot.map { it.orders }
    val orderItems = snapshot.map { it.items }
    val receipts = snapshot.map { it.receipts }
    val expenses = snapshot.map { it.expenses }
    val events = snapshot.map { it.events }
    val racketServices = snapshot.map { it.services }
    val auditLogs = snapshot.map { it.audits }
    private data class ImageCache(val url: String, val expires: Long)
    private val imageCache = mutableMapOf<String,ImageCache>()

    private suspend fun rpc(name: String, args: JSONObject = json()): JSONObject {
        val raw = api.request("/rest/v1/rpc/$name", "POST", args, auth.accessToken())
        val obj = JSONObject(raw)
        if (obj.has("success") && !obj.optBoolean("success")) error(obj.optString("error", "Operasi ditolak server."))
        return obj
    }
    private suspend fun image(bucket: String, path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("https://")) return path
        val cacheKey = "$bucket/$path"
        imageCache[cacheKey]?.takeIf { it.expires > System.currentTimeMillis() }?.let { return it.url }
        val encoded = path.split('/').joinToString("/") { Uri.encode(it) }
        return try {
            val raw = JSONObject(api.request("/storage/v1/object/sign/$bucket/$encoded", "POST", json("expiresIn" to 600), auth.accessToken()))
            val signed = raw.str("signedURL") ?: raw.str("signedUrl") ?: error("URL media tidak tersedia.")
            val url = when {
                signed.startsWith("https://") -> signed
                signed.startsWith("/storage/v1/") -> api.base + signed
                else -> api.base + "/storage/v1" + signed
            }
            imageCache[cacheKey] = ImageCache(url, System.currentTimeMillis() + 480_000)
            url
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }
    private suspend fun upload(bucket: String, ref: String?, existing: String?): String? {
        if (ref.isNullOrBlank() || ref == existing || ref.startsWith("drawable:") || (existing != null && ref.substringBefore('?') == existing.substringBefore('?'))) return null
        if (ref.startsWith("https://")) error("Pilih foto dari perangkat untuk mengganti gambar.")
        val uri = Uri.parse(ref)
        require(uri.scheme == "content") { "Pilih gambar melalui Photo Picker." }
        val jpeg = withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= 100_000_000L) { "Gambar tidak valid atau terlalu besar." }
            var sample = 1
            while (maxOf(bounds.outWidth,bounds.outHeight) / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) } ?: error("Gambar tidak dapat dibaca.")
            try {
                ByteArrayOutputStream().use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)) { "Kompresi gambar gagal." }
                    out.toByteArray().also { require(it.size in 1..5_242_880) { "Ukuran gambar melebihi 5 MB." } }
                }
            } finally { bitmap.recycle() }
        }
        val token = auth.accessToken()
        val payload = JSONObject(String(Base64.decode(token.split('.')[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8))
        val uid = UUID.fromString(payload.getString("sub")).toString()
        val path = "admin/$uid/${UUID.randomUUID()}.jpg"
        api.request("/storage/v1/object/$bucket/$path", "POST", token = token, bytes = jpeg, mime = "image/jpeg")
        return path
    }
    private suspend fun load() {
        val j = rpc("admin_b811_snapshot")
        val s = j.getJSONObject("settings")
        val profile = j.getJSONObject("profile")
        val now = System.currentTimeMillis()
        val bookingRows = j.rows("bookings")
        val orderRows = j.rows("orders")
        val productRows = j.rows("products")
        val receiptRows = j.rows("receipts")
        val eventRows = j.rows("events")
        val serviceRows = j.rows("services")
        val expenseRows = j.rows("expenses")
        val booked = bookingRows.map { b ->
            val raw = b.getString("status")
            val status = when (raw) {
                "PENDING" -> if (b.ms("start_at") <= now) BookingStatus.EXPIRED else BookingStatus.PENDING_APPROVAL
                "PLAYING" -> BookingStatus.APPROVED
                else -> BookingStatus.valueOf(raw)
            }
            val session = when {
                b.str("actual_end_at") != null -> SessionStatus.ENDED
                raw == "PLAYING" -> SessionStatus.PLAYING
                raw == "NO_SHOW" -> SessionStatus.NO_SHOW
                else -> SessionStatus.NOT_STARTED
            }
            val pay = when {
                b.str("payment_status") == "PAID" -> PaymentStatus.PAID
                status in setOf(BookingStatus.EXPIRED,BookingStatus.CANCELLED,BookingStatus.REJECTED,BookingStatus.NO_SHOW) -> PaymentStatus.VOID
                else -> PaymentStatus.UNPAID
            }
            BookingEntity(id=b.getString("id"),publicRef=b.getString("booking_code"),customerName=b.getString("customer_name"),normalizedPhone=b.getString("whatsapp"),courtCode=b.getString("court_id"),source=BookingSource.valueOf(b.getString("source")),startAtMillis=b.ms("start_at"),endAtMillis=b.ms("end_at"),status=status,sessionStatus=session,actualStartMillis=b.maybeMs("actual_start_at"),actualEndMillis=b.maybeMs("actual_end_at"),rateSnapshot=b.getLong("hourly_rate"),minChargeSnapshot=20_000L,rentAmount=b.optLong("payment_amount",b.getLong("total_amount")),paymentId=b.str("payment_id").orEmpty(),paymentStatus=pay,rejectionReason=b.str("rejection_reason") ?: b.str("cancellation_reason"),createdAtMillis=b.ms("created_at"),updatedAtMillis=b.ms("updated_at"))
        }
        val ordered = orderRows.map { o -> OrderEntity(id=o.getString("id"),publicRef=o.getString("order_code"),bookingId=o.getString("booking_id"),bookingRef=o.getString("booking_code"),courtCode=o.getString("court_id"),customerName=o.getString("customer_name"),status=OrderStatus.valueOf(o.getString("status")),total=o.getLong("total_amount"),paymentId=o.str("payment_id").orEmpty(),paymentStatus=when { o.str("payment_status")=="PAID" -> PaymentStatus.PAID; o.getString("status")=="CANCELLED" -> PaymentStatus.VOID; else -> PaymentStatus.UNPAID },createdAtMillis=o.ms("created_at"),updatedAtMillis=o.ms("updated_at")) }
        val baseReceipts = receiptRows.map { r ->
            val source = when (r.getString("source")) { "BOOKING" -> ReceiptSourceType.BOOKING; "ORDER" -> ReceiptSourceType.ORDER; else -> if(r.str("manual_kind")=="RACKET_REPAIR") ReceiptSourceType.RACKET_REPAIR else ReceiptSourceType.DIRECT_SALE }
            ReceiptEntity(id=r.getString("id"),number=r.getString("receipt_code"),sourceType=source,sourceId=r.str("source_id"),kind=if(r.getString("source")=="MANUAL") ReceiptKind.MANUAL else ReceiptKind.AUTO,title=r.str("title") ?: r.getString("description"),description=r.getString("description"),amount=r.getLong("total_amount"),paidAtMillis=r.ms("transaction_at"),createdAtMillis=r.ms("created_at"))
        }
        val corrections = j.rows("adjustments").map { a -> ReceiptEntity(id=a.getString("id"),number="KOR-${a.getString("id").take(8)}",sourceType=ReceiptSourceType.CORRECTION,sourceId=a.getString("receipt_id"),kind=ReceiptKind.CORRECTION,title="Koreksi penerimaan",description=a.getString("reason"),amount=a.getLong("delta"),parentReceiptId=a.getString("receipt_id"),correctionReason=a.getString("reason"),paidAtMillis=a.ms("created_at"),createdAtMillis=a.ms("created_at")) }
        val versions = (bookingRows+orderRows+productRows+receiptRows+eventRows+serviceRows+expenseRows).associate { it.getString("id") to it.getString("updated_at") }
        val loaded = LiveSnapshot(
            settings=BusinessSettingsEntity(openingHour=s.getInt("open_hour"),closingHour=s.getInt("close_hour"),hourlyRate=s.getLong("hourly_rate"),minimumBookingCharge=s.getLong("minimum_booking_charge"),version=s.getInt("version"),updatedAtMillis=s.ms("updated_at")),
            profile=AdminProfileEntity(displayName=profile.getString("display_name"),avatarImageRef=image("admin-avatars",profile.str("avatar_url")),updatedAtMillis=profile.ms("updated_at")),
            website=WebsiteSettingsEntity(heroImageRef=s.getString("hero_image_url"),greeting=s.getString("hero_greeting"),whatsapp=s.getString("whatsapp_number"),address=s.getString("venue_address"),description=s.getString("venue_description"),version=s.getInt("version"),updatedAtMillis=s.ms("updated_at")),
            bookings=booked,orders=ordered,
            blocks=j.rows("blocks").map { b -> CourtBlockEntity(b.getString("id"),b.getString("court_id"),b.ms("start_at"),b.ms("end_at"),b.getString("reason"),b.getBoolean("is_active"),b.ms("created_at")) },
            products=productRows.map { p -> ProductEntity(id=p.getString("id"),name=p.getString("name"),description=p.getString("description"),category=ProductCategory.valueOf(p.getString("category")),price=p.getLong("price"),availability=if(p.getBoolean("is_available")) ProductAvailability.AVAILABLE else ProductAvailability.OUT_OF_STOCK,imageRef=image("product-images",p.str("image_path")),updatedAtMillis=p.ms("updated_at")) },
            items=j.rows("items").map { i -> OrderItemEntity(i.getString("id"),i.getString("order_id"),i.getString("product_id"),i.getString("product_name"),i.getLong("unit_price"),i.getInt("quantity"),if(i.getBoolean("is_cancelled")) OrderItemStatus.CANCELLED else OrderItemStatus.ACTIVE,i.str("cancellation_reason")) },
            receipts=(baseReceipts+corrections).sortedByDescending { it.paidAtMillis },
            expenses=expenseRows.map { e -> ExpenseEntity(id=e.getString("id"),name=e.getString("name"),category=ExpenseCategory.entries.firstOrNull { it.name==e.getString("category") || it.label==e.getString("category") } ?: ExpenseCategory.OTHER,amount=e.getLong("amount"),expenseDateMillis=dateMillis(e.getString("expense_date")),description=e.getString("description"),proofImageRef=image("expense-proofs",e.str("proof_storage_path")),createdAtMillis=e.ms("created_at")) },
            events=eventRows.map { e -> val end=dateMillis(e.getString("end_date"))+GrahaConstants.ONE_DAY_MS; EventEntity(id=e.getString("id"),title=e.getString("title"),description=e.getString("description"),imageRef=image(e.str("bucket") ?: "event-images",e.str("image_path")),startAtMillis=dateMillis(e.getString("start_date")),endAtMillis=end,isPublished=e.getBoolean("is_published") && !e.getBoolean("is_deleted") && end>now,sortOrder=e.getInt("sort_order"),archivedAtMillis=if(end<=now) end else null,createdAtMillis=e.ms("created_at"),updatedAtMillis=e.ms("updated_at")) },
            services=serviceRows.map { e -> RacketServiceEntity(id=e.getString("id"),title=e.getString("title"),description=e.getString("description"),imageRef=image(e.str("bucket") ?: "racket-service-images",e.str("image_path")),priceText=e.str("price_text"),isPublished=e.getBoolean("is_published"),sortOrder=e.getInt("sort_order"),createdAtMillis=e.ms("created_at"),updatedAtMillis=e.ms("updated_at")) },
            dummyRoots=j.rows("report_classifications").filter { it.getBoolean("is_dummy") }.map { ReportKey(ReportRootType.valueOf(it.getString("type")),it.getString("id")) }.toSet(), ready=true,
            audits=j.rows("audit").map { a -> AuditLogEntity(a.getString("id"),a.getString("actor_type"),a.getString("action"),a.str("entity_id").orEmpty(),a.str("reason") ?: a.getString("action"),a.ms("created_at")) },versions=versions
        )
        // Validate source relationships before accepting a financial snapshot.
        loaded.reportDataset()?.filtered(ReportScope.OPERATIONAL)
        snapshot.value=loaded
        _problem.value=null
    }
    fun currentOrders(): List<OrderEntity> = snapshot.value.orders
    fun currentBookings(): List<BookingEntity> = snapshot.value.bookings
    suspend fun refresh(): DomainResult<Unit> = mutex.withLock {
        try { load(); DomainResult.Success(Unit) }
        catch(e: CancellationException){ throw e }
        catch(e: Exception){ val msg=e.message ?: "Gagal memuat data Supabase."; _problem.value=msg; DomainResult.Error("LOAD_FAILED",msg) }
    }
    suspend fun clear() = mutex.withLock { _testMode.value=false; snapshot.value=LiveSnapshot(); imageCache.clear(); _problem.value="Data belum dimuat dari Supabase." }
    private fun <T> unavailable(message: String): DomainResult<T> = DomainResult.Error("NOT_AVAILABLE",message)
    private suspend fun <T> action(block: suspend () -> T): DomainResult<T> {
        if (!actionGate.tryLock()) return DomainResult.Error("BUSY","Operasi lain sedang berlangsung.")
        try {
            return mutex.withLock {
                if (_problem.value != null) return@withLock DomainResult.Error("LOAD_REQUIRED","Muat ulang data sebelum melakukan perubahan.")
                try { DomainResult.Success(block()) }
                catch(e: CancellationException){ throw e }
                catch(e: java.io.IOException){
                    val msg = "Koneksi terputus. Status operasi belum pasti; muat ulang sebelum mengulangi transaksi."
                    _problem.value=msg
                    DomainResult.Error("NETWORK_UNCERTAIN",msg)
                }
                catch(e: Exception){ DomainResult.Error("SERVER_ERROR",e.message ?: "Operasi gagal. Muat ulang untuk memastikan status server.") }
            }
        } finally { actionGate.unlock() }
    }
    private suspend fun reloadAfterMutation() {
        try { load() } catch(e: CancellationException){ throw e } catch(e: Exception){
            _problem.value = "Perubahan diterima server, tetapi data terbaru gagal dimuat. Jangan ulangi transaksi; pilih Muat ulang."
            error(_problem.value!!)
        }
    }
    private suspend fun mutate(name: String, data: JSONObject, dummy: Boolean = _testMode.value): JSONObject {
        val result = rpc("admin_b811_mutate",json("p_action" to name,"p_data" to data,"p_dummy" to dummy))
        reloadAfterMutation()
        return result
    }
    suspend fun issueWebTestCode():DomainResult<String> = action {
        require(_testMode.value) { "Aktifkan Mode Pengujian dahulu." }
        rpc("admin_b811_issue_web_code").getString("code")
    }
    suspend fun classifyReportRows(rows: List<ReportClassification>,dummy:Boolean,reason:String):DomainResult<Unit> = action {
        require(rows.size in 1..100 && rows.map{it.key}.distinct().size==rows.size && reason.trim().length in 1..500) { "Pilih 1–100 transaksi dan isi alasan." }
        val payload=JSONArray()
        rows.forEach { row -> payload.put(json("type" to row.key.type.name,"id" to row.key.id,"expected_dummy" to row.expectedDummy)) }
        rpc("admin_b811_classify",json("p_rows" to payload,"p_dummy" to dummy,"p_reason" to reason.trim()))
        reloadAfterMutation()
    }
    suspend fun previewBookingReset(range:ReportRange,scope:BookingResetScope):DomainResult<BookingResetPreview> = action {
        val raw=rpc("admin_b812_preview_booking_reset",json("p_from" to day(range.from),"p_to" to day(range.toExclusive-1),"p_scope" to scope.name))
        val rows=raw.getJSONArray("rows")
        BookingResetPreview(range,scope,raw.getInt("total"),raw.getInt("eligible"),(0 until rows.length()).map { i ->
            val row=rows.getJSONObject(i)
            BookingResetRow(row.getString("code"),row.getString("date_wib"),row.getString("status"),row.getInt("order_count"),row.getLong("paid_amount"),row.getInt("receipt_count"))
        },rows.toString())
    }
    suspend fun executeBookingReset(preview:BookingResetPreview,reason:String):DomainResult<Int> = action {
        require(preview.rows.size in 1..100 && reason.trim().length in 1..500) { "Pratinjau harus berisi 1–100 booking dan alasan wajib." }
        val result=rpc("admin_b812_execute_booking_reset",json("p_from" to day(preview.range.from),"p_to" to day(preview.range.toExclusive-1),"p_scope" to preview.scope.name,"p_rows" to JSONArray(preview.serverRows),"p_reason" to reason.trim()))
        reloadAfterMutation()
        result.getInt("deleted")
    }
    private fun version(id: String?): String? = id?.let { snapshot.value.versions[it] ?: error("Data tidak ditemukan. Muat ulang.") }
    private fun booking(id: String) = snapshot.value.bookings.firstOrNull{it.id==id} ?: error("Booking tidak ditemukan.")
    private fun order(id: String) = snapshot.value.orders.firstOrNull{it.id==id} ?: error("Pesanan tidak ditemukan.")
    private fun normalizedPhone(value: String) = BusinessRules.normalizePhoneE164OrNull(value) ?: error("Nomor WhatsApp Indonesia tidak valid.")

    suspend fun createWalkInBooking(customerName:String,rawPhone:String,courtCode:String,startAtMillis:Long,durationHours:Int):DomainResult<BookingEntity> = action {
        require(durationHours>0) { "Durasi minimal 1 jam." }
        val now = System.currentTimeMillis()
        require(BusinessRules.isWalkInStartAllowed(startAtMillis, now)) { "Walk-in hanya boleh memilih jam berjalan atau berikutnya dalam rentang booking (WIB)." }
        val total=BusinessRules.calculateRentAmount(durationHours,snapshot.value.settings.hourlyRate)
        val res=rpc("admin_b811_walk_in",json("p_name" to customerName.trim(),"p_whatsapp" to normalizedPhone(rawPhone),"p_court_id" to courtCode,"p_start_at" to iso(startAtMillis),"p_end_at" to iso(startAtMillis+durationHours*GrahaConstants.ONE_HOUR_MS),"p_expected_total" to total,"p_dummy" to _testMode.value))
        val id=res.getJSONObject("booking").getString("id"); reloadAfterMutation(); booking(id)
    }
    suspend fun approveBooking(id:String):DomainResult<BookingEntity> = action { rpc("admin_decide_booking",json("p_booking_id" to id,"p_approve" to true)); reloadAfterMutation(); booking(id) }
    suspend fun rejectBooking(id:String,reason:String):DomainResult<BookingEntity> = action { require(reason.isNotBlank()); rpc("admin_decide_booking",json("p_booking_id" to id,"p_approve" to false,"p_reason" to reason)); reloadAfterMutation(); booking(id) }
    suspend fun cancelBooking(id:String,reason:String):DomainResult<BookingEntity> = action { mutate("BOOKING_CANCEL",json("id" to id,"reason" to reason)); booking(id) }
    suspend fun rescheduleBooking(id:String,newCourtCode:String,newStartMillis:Long):DomainResult<BookingEntity> = action { mutate("BOOKING_RESCHEDULE",json("id" to id,"court_id" to newCourtCode,"start_at" to iso(newStartMillis))); booking(id) }
    suspend fun startSession(id:String):DomainResult<BookingEntity> = action { rpc("admin_start_session",json("p_booking_id" to id)); reloadAfterMutation(); booking(id) }
    suspend fun endSession(id:String):DomainResult<BookingEntity> = action { rpc("admin_end_session",json("p_booking_id" to id)); reloadAfterMutation(); booking(id) }
    suspend fun extendSession(id:String,extraHours:Int):DomainResult<BookingEntity> = unavailable("Perpanjangan belum diaktifkan: kebijakan tarif tambahan belum disepakati. Tidak ada perubahan data.")
    suspend fun markNoShow(id:String):DomainResult<BookingEntity> = action { mutate("BOOKING_NO_SHOW",json("id" to id)); booking(id) }
    suspend fun addCourtBlock(courtCode:String,startMillis:Long,endMillis:Long,reason:String):DomainResult<CourtBlockEntity> = action {
        val id=mutate("BLOCK_ADD",json("court_id" to courtCode,"start_date" to day(startMillis),"end_date" to day(endMillis-1),"reason" to reason)).getString("id")
        snapshot.value.blocks.first { it.id==id }
    }
    suspend fun removeCourtBlock(id:String):DomainResult<Unit> = action { mutate("BLOCK_REMOVE",json("id" to id)); Unit }
    private suspend fun payment(source:String,id:String,amount:Long):ReceiptEntity {
        val receiptId=rpc("admin_confirm_onsite_payment",json("p_source" to source,"p_source_id" to id,"p_expected_amount" to amount)).getJSONObject("receipt").getString("id")
        reloadAfterMutation(); return snapshot.value.receipts.first { it.id==receiptId }
    }
    suspend fun confirmBookingPayment(bookingId:String):DomainResult<ReceiptEntity> = action { payment("BOOKING",bookingId,booking(bookingId).rentAmount) }
    suspend fun transitionOrder(orderId:String,target:OrderStatus,reason:String?=null):DomainResult<OrderEntity> = action {
        if(target==OrderStatus.CANCELLED) mutate("ORDER_CANCEL",json("id" to orderId,"reason" to reason))
        else { rpc("admin_live_order_transition",json("p_order_id" to orderId,"p_target" to target.name)); reloadAfterMutation() }; order(orderId)
    }
    suspend fun cancelOrderItem(orderId:String,itemId:String,reason:String):DomainResult<OrderEntity> = action { mutate("ORDER_ITEM_CANCEL",json("id" to orderId,"item_id" to itemId,"reason" to reason)); order(orderId) }
    suspend fun confirmOrderPayment(orderId:String):DomainResult<ReceiptEntity> = action { payment("ORDER",orderId,order(orderId).total) }
    suspend fun simulateIncomingOrder():DomainResult<OrderEntity> = unavailable("Simulasi tidak tersedia pada aplikasi yang terhubung ke database nyata.")
    suspend fun saveProduct(id:String?,name:String,description:String,category:ProductCategory,price:Long,availability:ProductAvailability,imageRef:String?):DomainResult<ProductEntity> = action {
        val old=snapshot.value.products.firstOrNull{it.id==id}; val path=upload("product-images",imageRef,old?.imageRef)
        val key=mutate("PRODUCT_SAVE",json("id" to id,"expected_updated_at" to version(id),"name" to name,"description" to description,"category" to category.name,"price" to price,"is_available" to (availability==ProductAvailability.AVAILABLE),"image_path" to path)).getString("id")
        snapshot.value.products.first{it.id==key}
    }
    suspend fun toggleProductAvailability(id:String):DomainResult<Int> = action { val p=snapshot.value.products.first{it.id==id}; mutate("PRODUCT_AVAILABILITY",json("id" to id,"expected_updated_at" to version(id),"is_available" to (p.availability!=ProductAvailability.AVAILABLE))).getInt("affected") }
    suspend fun softDeleteProduct(id:String):DomainResult<Int> = action { mutate("PRODUCT_DELETE",json("id" to id,"expected_updated_at" to version(id))).getInt("affected") }
    suspend fun saveManualReceipt(id:String?,sourceType:ReceiptSourceType,title:String,description:String,amount:Long):DomainResult<ReceiptEntity> = action {
        val key=mutate("RECEIPT_SAVE",json("id" to id,"expected_updated_at" to version(id),"manual_kind" to sourceType.name,"title" to title,"description" to description,"amount" to amount)).getString("id"); snapshot.value.receipts.first{it.id==key}
    }
    suspend fun softDeleteManualReceipt(id:String):DomainResult<Unit> = action { mutate("RECEIPT_DELETE",json("id" to id,"expected_updated_at" to version(id))); Unit }
    suspend fun correctAutoReceipt(receiptId:String,correctedAmount:Long,reason:String):DomainResult<ReceiptEntity> = action { val key=mutate("RECEIPT_CORRECT",json("id" to receiptId,"expected_updated_at" to version(receiptId),"amount" to correctedAmount,"reason" to reason)).getString("id"); snapshot.value.receipts.first{it.id==key} }
    suspend fun saveExpense(id:String?,name:String,category:ExpenseCategory,amount:Long,description:String,proofImageRef:String?):DomainResult<ExpenseEntity> = action {
        val dummy=_testMode.value; val old=snapshot.value.expenses.firstOrNull{it.id==id}; val path=upload("expense-proofs",proofImageRef,old?.proofImageRef)
        val key=mutate("EXPENSE_SAVE",json("id" to id,"expected_updated_at" to version(id),"name" to name,"category" to category.name,"amount" to amount,"description" to description,"image_path" to path),dummy=dummy).getString("id"); snapshot.value.expenses.first{it.id==key}
    }
    suspend fun softDeleteExpense(id:String):DomainResult<Unit> = action { mutate("EXPENSE_DELETE",json("id" to id,"expected_updated_at" to version(id))); Unit }
    suspend fun updateBusinessSettings(openingHour:Int,closingHour:Int,hourlyRate:Long):DomainResult<BusinessSettingsEntity> = action { mutate("BUSINESS_SETTINGS",json("version" to snapshot.value.settings.version,"open_hour" to openingHour,"close_hour" to closingHour,"hourly_rate" to hourlyRate)); snapshot.value.settings }
    suspend fun updateAdminProfile(displayName:String,avatarImageRef:String?,officialWhatsapp:String):DomainResult<AdminProfileEntity> = action {
        val path=upload("admin-avatars",avatarImageRef,snapshot.value.profile.avatarImageRef)
        mutate("PROFILE_SAVE",json("version" to snapshot.value.settings.version,"display_name" to displayName,"whatsapp" to normalizedPhone(officialWhatsapp),"image_path" to path)); snapshot.value.profile
    }
    suspend fun updateWebsiteSettings(heroImageRef:String,greeting:String,whatsapp:String,address:String,description:String):DomainResult<WebsiteSettingsEntity> = action {
        val path=upload("graha-hero-images",heroImageRef,snapshot.value.website.heroImageRef)
        mutate("WEBSITE_SETTINGS",json("version" to snapshot.value.settings.version,"image_path" to path,"hero_url" to path?.let { api.base+"/storage/v1/object/public/graha-hero-images/"+it },"greeting" to greeting,"whatsapp" to normalizedPhone(whatsapp),"address" to address,"description" to description)); snapshot.value.website
    }
    suspend fun saveEvent(id:String?,title:String,description:String,imageRef:String?,startAtMillis:Long?,endAtMillis:Long?,isPublished:Boolean,sortOrder:Int):DomainResult<EventEntity> = action {
        val start=startAtMillis ?: error("Tanggal mulai wajib diisi."); val end=endAtMillis ?: error("Tanggal akhir wajib diisi.")
        val path=upload("event-images",imageRef,snapshot.value.events.firstOrNull{it.id==id}?.imageRef)
        val key=mutate("EVENT_SAVE",json("id" to id,"expected_updated_at" to version(id),"title" to title,"description" to description,"image_path" to path,"start_date" to day(start),"end_date" to day(end-1),"is_published" to isPublished,"sort_order" to sortOrder.coerceAtLeast(0))).getString("id"); snapshot.value.events.first{it.id==key}
    }
    suspend fun softDeleteEvent(id:String):DomainResult<Unit> = action { mutate("EVENT_DELETE",json("id" to id,"expected_updated_at" to version(id))); Unit }
    suspend fun saveRacketService(id:String?,title:String,description:String,imageRef:String?,priceText:String?,isPublished:Boolean,sortOrder:Int):DomainResult<RacketServiceEntity> = action {
        val path=upload("racket-service-images",imageRef,snapshot.value.services.firstOrNull{it.id==id}?.imageRef)
        val key=mutate("SERVICE_SAVE",json("id" to id,"expected_updated_at" to version(id),"title" to title,"description" to description,"image_path" to path,"price_text" to priceText,"is_published" to isPublished,"sort_order" to sortOrder.coerceAtLeast(0))).getString("id"); snapshot.value.services.first{it.id==key}
    }
    suspend fun softDeleteRacketService(id:String):DomainResult<Unit> = action { mutate("SERVICE_DELETE",json("id" to id,"expected_updated_at" to version(id))); Unit }
    suspend fun issueCustomerRecoveryToken(rawPhone:String):DomainResult<String> = unavailable("Pemulihan sesi pelanggan belum tersedia pada Graha Shop; token simulasi tidak diterbitkan.")
}
