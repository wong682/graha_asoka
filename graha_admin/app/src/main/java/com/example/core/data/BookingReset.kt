package com.example.core.data

enum class BookingResetScope(val label:String) {
    DUMMY("Data dummy selesai"), CLOSED_UNPAID("Booking asli batal / kedaluwarsa tanpa transaksi")
}
data class BookingResetRow(val code:String,val date:String,val status:String,val orders:Int,val paid:Long,val receipts:Int)
data class BookingResetPreview(val range:ReportRange,val scope:BookingResetScope,val total:Int,val eligible:Int,val rows:List<BookingResetRow>,internal val serverRows:String)
