package com.example.tests

import com.example.core.data.*
import com.example.core.domain.*
import java.util.Calendar
import java.util.TimeZone

fun main() {
    val today=Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply { clear();set(2026,Calendar.DECEMBER,27) }.timeInMillis
    val hour=GrahaConstants.ONE_HOUR_MS
    fun booking(id:String,court:String,paid:Boolean,playing:Boolean=false)=BookingEntity(id=id,publicRef="GA-$id",customerName="TEST-$id",normalizedPhone="+6281234567890",courtCode=court,source=BookingSource.ONLINE,startAtMillis=today+9*hour,endAtMillis=today+11*hour,status=if(playing) BookingStatus.COMPLETED else BookingStatus.APPROVED,sessionStatus=if(playing)SessionStatus.ENDED else SessionStatus.NOT_STARTED,actualStartMillis=if(playing)today+9*hour else null,actualEndMillis=if(playing)today+10*hour else null,rateSnapshot=10000,minChargeSnapshot=20000,rentAmount=20000,paymentId="p-$id",paymentStatus=if(paid)PaymentStatus.PAID else PaymentStatus.UNPAID,createdAtMillis=today,updatedAtMillis=today)
    fun order(id:String,booking:String,paid:Boolean)=OrderEntity(id=id,publicRef="ORD-$id",bookingId=booking,bookingRef="GA-$booking",courtCode="01",customerName="TEST-$booking",status=OrderStatus.COMPLETED,total=5000,paymentId="p-$id",paymentStatus=if(paid)PaymentStatus.PAID else PaymentStatus.UNPAID,createdAtMillis=today+10*hour,updatedAtMillis=today)
    fun receipt(id:String,source:ReceiptSourceType,sourceId:String?,kind:ReceiptKind,amount:Long,parent:String?=null)=ReceiptEntity(id=id,number="NT-$id",sourceType=source,sourceId=sourceId,kind=kind,title=id,description="",amount=amount,parentReceiptId=parent,paidAtMillis=today+11*hour,createdAtMillis=today)
    val data=ReportDataset(BusinessSettingsEntity(),listOf(booking("real","01",true,true),booking("dummy","02",true,true),booking("dummy-unpaid","03",false),booking("real-unpaid","04",false)),listOf(order("real-order","real",true),order("dummy-order","dummy",true)),listOf(OrderItemEntity("i1","real-order","water","Air",5000,1),OrderItemEntity("i2","dummy-order","test","Produk dummy",5000,1)),listOf(
        receipt("r1",ReceiptSourceType.BOOKING,"real",ReceiptKind.AUTO,20000),
        receipt("r2",ReceiptSourceType.BOOKING,"dummy",ReceiptKind.AUTO,20000),
        receipt("r3",ReceiptSourceType.ORDER,"real-order",ReceiptKind.AUTO,5000),
        receipt("r4",ReceiptSourceType.ORDER,"dummy-order",ReceiptKind.AUTO,5000),
        receipt("r5",ReceiptSourceType.CORRECTION,"r2",ReceiptKind.CORRECTION,-2000,"r2"),
        receipt("r6",ReceiptSourceType.CORRECTION,"r1",ReceiptKind.CORRECTION,-1000,"r1"),
        receipt("m1",ReceiptSourceType.DIRECT_SALE,null,ReceiptKind.MANUAL,15000),
        receipt("m2",ReceiptSourceType.DIRECT_SALE,null,ReceiptKind.MANUAL,9000)
    ),listOf(ExpenseEntity("e1","Real",ExpenseCategory.OPERATIONAL,3000,today,""),ExpenseEntity("e2","Dummy",ExpenseCategory.OTHER,9000,today,"")),listOf(CourtBlockEntity("b1","05",today+8*hour,today+9*hour,"Real"),CourtBlockEntity("b2","06",today+8*hour,today+9*hour,"Dummy")),setOf(ReportKey(ReportRootType.BOOKING,"dummy"),ReportKey(ReportRootType.BOOKING,"dummy-unpaid"),ReportKey(ReportRootType.RECEIPT,"m2"),ReportKey(ReportRootType.EXPENSE,"e2"),ReportKey(ReportRootType.BLOCK,"b2")))
    val range=reportRange(ReportPeriod.TODAY,today,today,today+12*hour)
    val official=data.summary(range,ReportScope.OPERATIONAL);val dummy=data.summary(range,ReportScope.DUMMY);val all=data.summary(range,ReportScope.ALL)
    check(official.grossReceipts==40000L);check(official.correctionsTotal == -1000L);check(official.expensesTotal==3000L);check(official.recordedSurplus==36000L)
    check(dummy.grossReceipts==34000L);check(dummy.correctionsTotal == -2000L);check(dummy.expensesTotal==9000L)
    check(all.grossReceipts==74000L);check(all.correctionsTotal == -3000L);check(all.expensesTotal==12000L)
    check(official.totalBookings==2);check(dummy.totalBookings==2);check(official.unpaidCount==1);check(official.unpaidAmount==20000L);check(dummy.unpaidCount==1)
    check(official.actualPlayingMinutes==60L);check(official.bookedMinutes==240L);check(official.availableCourtMinutes==5340L);check(all.availableCourtMinutes==5280L)
    check(official.busyHours.single{it.hour==9}.bookedCount==2);check(official.bestSellers.single().productName=="Air")
    check(data.rows().single{it.id=="dummy-order"}.dummy);check(data.rows().single{it.id=="r5"}.dummy);check(data.rows().single{it.id=="r3"}.dummy.not())
    check(data.dashboard(today+12*hour).todayNetRevenue==39000L)
    val relabeled=data.copy(dummyRoots=data.dummyRoots-ReportKey(ReportRootType.BOOKING,"dummy"));check(relabeled.summary(range,ReportScope.OPERATIONAL).grossReceipts==65000L);check(relabeled.summary(range,ReportScope.OPERATIONAL).correctionsTotal == -3000L)
    check(runCatching { data.copy(bookings=emptyList()).filtered(ReportScope.OPERATIONAL) }.isFailure)
    check(reportRange(ReportPeriod.MONTH,today,today,today).from==today-26*GrahaConstants.ONE_DAY_MS)
    check(reportRange(ReportPeriod.CUSTOM,today,today,today).toExclusive==today+GrahaConstants.ONE_DAY_MS)
    check(runCatching { reportRange(ReportPeriod.CUSTOM,today,today-GrahaConstants.ONE_DAY_MS) }.isFailure)
    println("PASS: 31 assertions covering financial totals, corrections, inheritance, utilization, unpaid, best sellers, relabel, date range and orphan guard")
}
