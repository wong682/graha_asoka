package com.example.core.data

import com.example.core.domain.AnalyticsSummary
import com.example.core.domain.BestSellerProduct
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.DashboardSnapshot
import com.example.core.domain.GrahaConstants
import com.example.core.domain.HourlyBusyBucket
import com.example.core.domain.OrderItemStatus
import com.example.core.domain.OrderStatus
import com.example.core.domain.PaymentStatus
import com.example.core.domain.ReceiptKind
import com.example.core.domain.SessionStatus

object AnalyticsCalculator {
    fun buildDashboardSnapshot(
        bookings: List<BookingEntity>,
        orders: List<OrderEntity>,
        receipts: List<ReceiptEntity>,
        expenses: List<ExpenseEntity>,
        nowMillis: Long
    ): DashboardSnapshot {
        val todayStart = BusinessRules.startOfWibDay(nowMillis)
        val todayEnd = BusinessRules.endOfWibDayExclusive(nowMillis)

        val todayReceipts = receipts.filter { it.deletedAtMillis == null && it.paidAtMillis in todayStart until todayEnd }
        val gross = todayReceipts.filter { it.kind != ReceiptKind.CORRECTION }.sumOf { it.amount }
        val corrections = todayReceipts.filter { it.kind == ReceiptKind.CORRECTION }.sumOf { it.amount }
        val todayExp = expenses.filter { it.deletedAtMillis == null && it.expenseDateMillis in todayStart until todayEnd }.sumOf { it.amount }

        val pendingCount = bookings.count { it.status == BookingStatus.PENDING_APPROVAL && it.startAtMillis > nowMillis }
        val activeCourts = bookings.filter { it.sessionStatus == SessionStatus.PLAYING }.map { it.courtCode }.distinct().size
        val waitingOrders = orders.count { it.status == OrderStatus.WAITING }
        val activeOrders = orders.count { it.status == OrderStatus.WAITING || it.status == OrderStatus.PROCESSING }

        val unpaidBookings = bookings.filter {
            it.paymentStatus == PaymentStatus.UNPAID &&
                it.status in setOf(BookingStatus.APPROVED, BookingStatus.COMPLETED)
        }
        val unpaidOrders = orders.filter {
            it.paymentStatus == PaymentStatus.UNPAID && it.status != OrderStatus.CANCELLED
        }

        return DashboardSnapshot(
            todayActualRevenue = gross,
            todayNetRevenue = gross + corrections,
            todayCorrections = corrections,
            todayExpenses = todayExp,
            pendingBookingsCount = pendingCount,
            activeOrdersCount = activeOrders,
            waitingOrdersCount = waitingOrders,
            activeCourtsCount = activeCourts,
            unpaidCount = unpaidBookings.size + unpaidOrders.size,
            unpaidTotal = unpaidBookings.sumOf { it.rentAmount } + unpaidOrders.sumOf { it.total }
        )
    }

    fun buildAnalyticsSummary(
        label: String,
        fromMillis: Long,
        toMillisExclusive: Long,
        settings: BusinessSettingsEntity,
        bookings: List<BookingEntity>,
        orders: List<OrderEntity>,
        orderItems: List<OrderItemEntity>,
        receipts: List<ReceiptEntity>,
        expenses: List<ExpenseEntity>
    ): AnalyticsSummary {
        val periodReceipts = receipts.filter { it.deletedAtMillis == null && it.paidAtMillis in fromMillis until toMillisExclusive }
        val gross = periodReceipts.filter { it.kind != ReceiptKind.CORRECTION }.sumOf { it.amount }
        val corrections = periodReceipts.filter { it.kind == ReceiptKind.CORRECTION }.sumOf { it.amount }
        val net = gross + corrections
        val expTotal = expenses.filter { it.deletedAtMillis == null && it.expenseDateMillis in fromMillis until toMillisExclusive }.sumOf { it.amount }
        val surplus = BusinessRules.calculateRecordedSurplus(net, expTotal)

        val periodBookings = bookings.filter { it.startAtMillis in fromMillis until toMillisExclusive }
        val approvedOrDone = periodBookings.filter { it.status == BookingStatus.APPROVED || it.status == BookingStatus.COMPLETED }

        val unpaidBookings = approvedOrDone.filter { it.paymentStatus == PaymentStatus.UNPAID }
        val periodOrders = orders.filter { it.createdAtMillis in fromMillis until toMillisExclusive && it.status != OrderStatus.CANCELLED }
        val unpaidOrders = periodOrders.filter { it.paymentStatus == PaymentStatus.UNPAID }

        val daysCount = ((toMillisExclusive - fromMillis) / GrahaConstants.ONE_DAY_MS).coerceAtLeast(1L)
        val hoursOpen = (settings.closingHour - settings.openingHour).coerceAtLeast(1)
        val availableCourtMinutes = daysCount * 6L * hoursOpen * 60L

        val bookedMinutes = approvedOrDone.sumOf { ((it.endAtMillis - it.startAtMillis) / GrahaConstants.ONE_MINUTE_MS).coerceAtLeast(0L) }
        val actualPlayingMinutes = periodBookings.sumOf { b ->
            val aStart = b.actualStartMillis ?: return@sumOf 0L
            val aEnd = b.actualEndMillis ?: System.currentTimeMillis().coerceAtMost(b.endAtMillis)
            ((aEnd - aStart) / GrahaConstants.ONE_MINUTE_MS).coerceAtLeast(0L)
        }

        val busyCounts = mutableMapOf<Int, Int>()
        for (h in settings.openingHour until settings.closingHour) busyCounts[h] = 0
        approvedOrDone.forEach { b ->
            val sH = BusinessRules.wibHourOfDay(b.startAtMillis)
            val eH = BusinessRules.wibHourOfDay(b.endAtMillis)
            for (h in sH until eH.coerceAtLeast(sH + 1)) {
                if (busyCounts.containsKey(h)) {
                    busyCounts[h] = (busyCounts[h] ?: 0) + 1
                }
            }
        }
        val busyHours = busyCounts.entries.sortedBy { it.key }.map { HourlyBusyBucket(it.key, it.value) }

        val validOrderIds = periodOrders.map { it.id }.toSet()
        val bestSellers = orderItems
            .filter { it.orderId in validOrderIds && it.status == OrderItemStatus.ACTIVE }
            .groupBy { it.nameSnapshot }
            .map { (name, list) ->
                BestSellerProduct(
                    productName = name,
                    qtySold = list.sumOf { it.qty },
                    totalRevenue = list.sumOf { it.qty.toLong() * it.unitPriceSnapshot }
                )
            }
            .sortedByDescending { it.qtySold }

        return AnalyticsSummary(
            periodLabel = label,
            fromMillis = fromMillis,
            toMillis = toMillisExclusive,
            grossReceipts = gross,
            correctionsTotal = corrections,
            netReceipts = net,
            expensesTotal = expTotal,
            recordedSurplus = surplus,
            unpaidCount = unpaidBookings.size + unpaidOrders.size,
            unpaidAmount = unpaidBookings.sumOf { it.rentAmount } + unpaidOrders.sumOf { it.total },
            totalBookings = periodBookings.size,
            approvedBookings = periodBookings.count { it.status == BookingStatus.APPROVED },
            completedBookings = periodBookings.count { it.status == BookingStatus.COMPLETED },
            cancelledBookings = periodBookings.count { it.status == BookingStatus.CANCELLED },
            noShowBookings = periodBookings.count { it.status == BookingStatus.NO_SHOW },
            actualPlayingMinutes = actualPlayingMinutes,
            bookedMinutes = bookedMinutes,
            availableCourtMinutes = availableCourtMinutes,
            actualUtilizationPercent = BusinessRules.calculateUtilizationPercent(actualPlayingMinutes, availableCourtMinutes),
            bookedUtilizationPercent = BusinessRules.calculateUtilizationPercent(bookedMinutes, availableCourtMinutes),
            busyHours = busyHours,
            bestSellers = bestSellers
        )
    }
}
