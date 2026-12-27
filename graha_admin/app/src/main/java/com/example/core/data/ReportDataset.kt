package com.example.core.data

import com.example.core.domain.*
import java.util.Calendar
import java.util.TimeZone

enum class ReportScope(val label: String) { OPERATIONAL("Operasional"), DUMMY("Dummy"), ALL("Semua") }
enum class ReportRootType { BOOKING, RECEIPT, EXPENSE, BLOCK }
data class ReportKey(val type: ReportRootType, val id: String)
data class ReportClassification(val key: ReportKey, val expectedDummy: Boolean)
enum class ReportRowType(val label: String) { BOOKING("Booking"), ORDER("Pesanan"), RECEIPT("Nota"), CORRECTION("Koreksi"), EXPENSE("Pengeluaran"), BLOCK("Maintenance") }
data class ReportRow(val type: ReportRowType, val id: String, val root: ReportKey, val title: String, val reference: String, val date: Long, val amount: Long?, val status: String, val dummy: Boolean)
data class ReportRange(val from: Long, val toExclusive: Long, val label: String)

fun reportRange(period: ReportPeriod, customFrom: Long, customTo: Long, now: Long = System.currentTimeMillis()): ReportRange {
    val today = BusinessRules.startOfWibDay(now)
    val tomorrow = today + GrahaConstants.ONE_DAY_MS
    return when (period) {
        ReportPeriod.TODAY -> ReportRange(today,tomorrow,"Hari Ini")
        ReportPeriod.WEEK -> ReportRange(today-6*GrahaConstants.ONE_DAY_MS,tomorrow,"7 Hari Terakhir")
        ReportPeriod.MONTH -> {
            val cal=Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply { timeInMillis=today; set(Calendar.DAY_OF_MONTH,1) }
            ReportRange(cal.timeInMillis,tomorrow,"Bulan Ini")
        }
        ReportPeriod.CUSTOM -> {
            val from=BusinessRules.startOfWibDay(customFrom)
            val to=BusinessRules.wibEndDateToExclusiveUtc(customTo)
            require(to>from && to-from<=366*GrahaConstants.ONE_DAY_MS) { "Pilih rentang tanggal yang valid (maksimal 366 hari)." }
            ReportRange(from,to,"Periode Kustom")
        }
    }
}

/** All collections and flags originate from one authenticated server snapshot. */
data class ReportDataset(
    val settings: BusinessSettingsEntity,
    val bookings: List<BookingEntity>, val orders: List<OrderEntity>, val items: List<OrderItemEntity>,
    val receipts: List<ReceiptEntity>, val expenses: List<ExpenseEntity>, val blocks: List<CourtBlockEntity>,
    val dummyRoots: Set<ReportKey>
) {
    private val ordersById=orders.associateBy { it.id }
    private val receiptsById=receipts.associateBy { it.id }
    private val bookingIds=bookings.map { it.id }.toSet()
    fun bookingRoot(id:String)=ReportKey(ReportRootType.BOOKING,id)
    fun orderRoot(o:OrderEntity):ReportKey { require(o.bookingId in bookingIds) { "Relasi booking pesanan belum lengkap." }; return bookingRoot(o.bookingId) }
    fun receiptRoot(r:ReceiptEntity):ReportKey = when(r.kind) {
        ReceiptKind.MANUAL -> ReportKey(ReportRootType.RECEIPT,r.id)
        ReceiptKind.CORRECTION -> {
            val parent=receiptsById[r.parentReceiptId ?: r.sourceId] ?: error("Nota asal koreksi tidak ditemukan.")
            require(parent.kind != ReceiptKind.CORRECTION) { "Relasi koreksi tidak valid." }; receiptRoot(parent)
        }
        ReceiptKind.AUTO -> when(r.sourceType) {
            ReceiptSourceType.BOOKING -> bookingRoot(requireNotNull(r.sourceId).also { require(it in bookingIds) { "Booking nota tidak ditemukan." } })
            ReceiptSourceType.ORDER -> orderRoot(ordersById[r.sourceId] ?: error("Pesanan nota tidak ditemukan."))
            else -> error("Sumber nota otomatis tidak valid.")
        }
    }
    fun expenseRoot(e:ExpenseEntity)=ReportKey(ReportRootType.EXPENSE,e.id)
    fun blockRoot(b:CourtBlockEntity)=ReportKey(ReportRootType.BLOCK,b.id)
    fun isDummy(k:ReportKey)=k in dummyRoots
    private fun includes(k:ReportKey,scope:ReportScope)=scope==ReportScope.ALL || (isDummy(k)==(scope==ReportScope.DUMMY))
    fun filtered(scope:ReportScope):ReportDataset {
        val o=orders.filter { includes(orderRoot(it),scope) }; val ids=o.map { it.id }.toSet()
        return copy(bookings=bookings.filter{ includes(bookingRoot(it.id),scope) },orders=o,items=items.filter{it.orderId in ids},
            receipts=receipts.filter { includes(receiptRoot(it),scope) }, expenses=expenses.filter { includes(expenseRoot(it),scope) },blocks=blocks.filter { includes(blockRoot(it),scope) })
    }
    fun summary(range:ReportRange,scope:ReportScope):AnalyticsSummary {
        val d=filtered(scope)
        return AnalyticsCalculator.buildAnalyticsSummary(range.label,range.from,range.toExclusive,d.settings,d.bookings,d.orders,d.items,d.receipts,d.expenses,d.blocks)
    }
    fun dashboard(now:Long):DashboardSnapshot {
        val d=filtered(ReportScope.OPERATIONAL)
        val official=AnalyticsCalculator.buildDashboardSnapshot(d.bookings,d.orders,d.receipts,d.expenses,now)
        // Live task counts deliberately retain tests; do not hide an active reservation/order from the employee.
        val live=AnalyticsCalculator.buildDashboardSnapshot(bookings,orders,receipts,expenses,now)
        return official.copy(pendingBookingsCount=live.pendingBookingsCount,activeOrdersCount=live.activeOrdersCount,waitingOrdersCount=live.waitingOrdersCount,activeCourtsCount=live.activeCourtsCount)
    }
    fun rows():List<ReportRow> {
        fun row(type:ReportRowType,id:String,root:ReportKey,title:String,ref:String,date:Long,amount:Long?,status:String)=ReportRow(type,id,root,title,ref,date,amount,status,isDummy(root))
        return (bookings.map { row(ReportRowType.BOOKING,it.id,bookingRoot(it.id),"Lap ${it.courtCode} • ${it.customerName}",it.publicRef,it.startAtMillis,it.rentAmount,"${it.status.label} • ${it.paymentStatus.label}") } +
            orders.map { row(ReportRowType.ORDER,it.id,orderRoot(it),"Lap ${it.courtCode} • ${it.customerName}",it.publicRef,it.createdAtMillis,it.total,"${it.status.label} • ${it.paymentStatus.label}") } +
            receipts.map { row(if(it.kind==ReceiptKind.CORRECTION) ReportRowType.CORRECTION else ReportRowType.RECEIPT,it.id,receiptRoot(it),it.title,it.number,it.paidAtMillis,it.amount,it.kind.label) } +
            expenses.map { row(ReportRowType.EXPENSE,it.id,expenseRoot(it),it.name,it.id,it.expenseDateMillis,it.amount,it.category.label) } +
            blocks.map { row(ReportRowType.BLOCK,it.id,blockRoot(it),"Lap ${it.courtCode} • ${it.reason}",it.id,it.startAtMillis,null,"Maintenance") }).sortedByDescending { it.date }
    }
}
