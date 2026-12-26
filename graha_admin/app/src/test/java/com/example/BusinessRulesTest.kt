package com.example

import com.example.core.domain.BookingSource
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.EventLifecycle
import com.example.core.domain.GrahaConstants
import com.example.core.domain.IndonesianPhoneValidator
import com.example.core.domain.OrderStatus
import com.example.core.domain.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Graha Asoka v3.2 business rules, conflict prevention,
 * strict Indonesian WhatsApp validation, and event date lifecycle rules.
 */
class BusinessRulesTest {

    @Test
    fun pricing_enforcesMinimumCharge20000() {
        assertEquals(20_000L, BusinessRules.calculateRentAmount(hours = 1, hourlyRate = 10_000L))
        assertEquals(20_000L, BusinessRules.calculateRentAmount(hours = 2, hourlyRate = 10_000L))
        assertEquals(30_000L, BusinessRules.calculateRentAmount(hours = 3, hourlyRate = 10_000L))
        assertEquals(40_000L, BusinessRules.calculateRentAmount(hours = 4, hourlyRate = 10_000L))
        assertEquals(20_000L, BusinessRules.calculateRentAmount(hours = 1, hourlyRate = 15_000L))
        assertEquals(30_000L, BusinessRules.calculateRentAmount(hours = 2, hourlyRate = 15_000L))
    }

    @Test
    fun intervals_adjacentDoesNotOverlap_overlappingDetected() {
        val h10 = 10 * GrahaConstants.ONE_HOUR_MS
        val h12 = 12 * GrahaConstants.ONE_HOUR_MS
        val h14 = 14 * GrahaConstants.ONE_HOUR_MS
        // Adjacent [10, 12) and [12, 14) must NOT overlap
        assertFalse(BusinessRules.hasIntervalOverlap(h10, h12, h12, h14))
        // Partial overlap [10, 12) and [11, 13) MUST overlap
        assertTrue(BusinessRules.hasIntervalOverlap(h10, h12, 11 * GrahaConstants.ONE_HOUR_MS, 13 * GrahaConstants.ONE_HOUR_MS))
        // Contained overlap [10, 14) and [11, 12) MUST overlap
        assertTrue(BusinessRules.hasIntervalOverlap(h10, h14, 11 * GrahaConstants.ONE_HOUR_MS, h12))
    }

    @Test
    fun maxAvailableConsecutiveHours_respectsNextBookingAndClosing() {
        val day = BusinessRules.startOfWibDay(System.currentTimeMillis())
        val existing = listOf(
            BusinessRules.wibMillisAt(day, 14) to BusinessRules.wibMillisAt(day, 16)
        )
        // Starting at 12:00 with next booking at 14:00 => max 2 hours
        assertEquals(2, BusinessRules.maxAvailableConsecutiveHours(BusinessRules.wibMillisAt(day, 12), 23, existing))
        // Starting inside [14, 16) => 0 hours
        assertEquals(0, BusinessRules.maxAvailableConsecutiveHours(BusinessRules.wibMillisAt(day, 14), 23, existing))
        // Starting at 21:00 with closing 23:00 => max 2 hours
        assertEquals(2, BusinessRules.maxAvailableConsecutiveHours(BusinessRules.wibMillisAt(day, 21), 23, existing))
    }

    @Test
    fun bookingHorizon_todayToPlus20Inclusive() {
        val now = System.currentTimeMillis()
        val today = BusinessRules.startOfWibDay(now)
        assertTrue(BusinessRules.isWithinBookingHorizon(today, now, 20))
        assertTrue(BusinessRules.isWithinBookingHorizon(today + 20 * GrahaConstants.ONE_DAY_MS, now, 20))
        assertFalse(BusinessRules.isWithinBookingHorizon(today - GrahaConstants.ONE_DAY_MS, now, 20))
        assertFalse(BusinessRules.isWithinBookingHorizon(today + 21 * GrahaConstants.ONE_DAY_MS, now, 20))
    }

    @Test
    fun pendingCancel_exclusiveTwoHourBoundary() {
        val created = 1_000_000L
        val exactTwoHours = created + 2 * GrahaConstants.ONE_HOUR_MS
        assertTrue(BusinessRules.canCustomerCancelPending(created, exactTwoHours - 1))
        assertFalse(BusinessRules.canCustomerCancelPending(created, exactTwoHours))
        assertFalse(BusinessRules.canCustomerCancelPending(created, exactTwoHours + 1))
    }

    @Test
    fun pendingExpiry_andApprovalGuard() {
        val start = 10 * GrahaConstants.ONE_HOUR_MS
        assertFalse(BusinessRules.isPendingExpired(BookingStatus.PENDING_APPROVAL, start, start - 1))
        assertTrue(BusinessRules.isPendingExpired(BookingStatus.PENDING_APPROVAL, start, start))
        assertTrue(BusinessRules.canApproveBooking(BookingStatus.PENDING_APPROVAL, start, start - 1))
        assertFalse(BusinessRules.canApproveBooking(BookingStatus.PENDING_APPROVAL, start, start))
    }

    @Test
    fun customerLimit_maxThreeSimultaneousCourts() {
        val t1 = 10 * GrahaConstants.ONE_HOUR_MS to 12 * GrahaConstants.ONE_HOUR_MS
        assertFalse(BusinessRules.wouldExceedCustomerLimit(listOf(t1, t1), 10 * GrahaConstants.ONE_HOUR_MS, 12 * GrahaConstants.ONE_HOUR_MS))
        assertTrue(BusinessRules.wouldExceedCustomerLimit(listOf(t1, t1, t1), 11 * GrahaConstants.ONE_HOUR_MS, 13 * GrahaConstants.ONE_HOUR_MS))
    }

    @Test
    fun productOrder_onlyOnlineActivePlayingSessionAllowed() {
        assertTrue(BusinessRules.canPlaceOrder(BookingSource.ONLINE, SessionStatus.PLAYING))
        assertFalse(BusinessRules.canPlaceOrder(BookingSource.ONLINE, SessionStatus.NOT_STARTED))
        assertFalse(BusinessRules.canPlaceOrder(BookingSource.ONLINE, SessionStatus.ENDED))
        assertFalse(BusinessRules.canPlaceOrder(BookingSource.WALK_IN, SessionStatus.PLAYING))
    }

    @Test
    fun orderStateMachine_enforcesTerminalAndAdminTransitions() {
        assertTrue(BusinessRules.canTransitionOrder(OrderStatus.WAITING, OrderStatus.PROCESSING, isAdmin = true))
        assertTrue(BusinessRules.canTransitionOrder(OrderStatus.WAITING, OrderStatus.CANCELLED, isAdmin = false))
        assertFalse(BusinessRules.canTransitionOrder(OrderStatus.PROCESSING, OrderStatus.CANCELLED, isAdmin = false))
        assertTrue(BusinessRules.canTransitionOrder(OrderStatus.PROCESSING, OrderStatus.COMPLETED, isAdmin = true))
        assertFalse(BusinessRules.canTransitionOrder(OrderStatus.COMPLETED, OrderStatus.CANCELLED, isAdmin = true))
        assertFalse(BusinessRules.canTransitionOrder(OrderStatus.CANCELLED, OrderStatus.WAITING, isAdmin = true))
    }

    @Test
    fun indonesianPhoneValidator_acceptsValidFormats_andNormalizesToE164() {
        val validInputs = listOf(
            "085230012179",
            "6285230012179",
            "+6285230012179",
            "0852-3001-2179",
            "0852 3001 2179",
            "+62 852 3001 2179"
        )
        validInputs.forEach { raw ->
            val res = IndonesianPhoneValidator.validate(raw, required = true)
            assertTrue("Expected valid for '$raw'", res is IndonesianPhoneValidator.ValidationResult.Valid)
            assertEquals("+6285230012179", (res as IndonesianPhoneValidator.ValidationResult.Valid).e164)
            assertEquals("6285230012179", res.waDigits)
        }
        val url = BusinessRules.buildWhatsAppUrlNoPrefill("0852-3001-2179")
        assertEquals("https://wa.me/6285230012179", url)
        assertFalse(url.contains("?text="))
    }

    @Test
    fun indonesianPhoneValidator_rejectsInvalidDummyAndForeignNumbers() {
        val invalidInputs = listOf(
            "",
            "123456789",
            "000000000000",
            "111111111111",
            "081",
            "abc123456",
            "081234567890",
            "080000000000",
            "0215551234",
            "+14155550100",
            "0852300121799999"
        )
        invalidInputs.forEach { raw ->
            val res = IndonesianPhoneValidator.validate(raw, required = true)
            assertTrue("Expected invalid for '$raw'", res is IndonesianPhoneValidator.ValidationResult.Invalid)
        }
    }

    @Test
    fun eventLifecycle_andPublicVisibility_checksStartAndEnd() {
        val day = BusinessRules.startOfWibDay(System.currentTimeMillis())
        val tomorrow = day + GrahaConstants.ONE_DAY_MS
        val yesterday = day - GrahaConstants.ONE_DAY_MS

        // Scheduled future event is NOT publicly visible yet
        assertEquals(
            EventLifecycle.SCHEDULED,
            BusinessRules.resolveEventLifecycle(true, null, tomorrow, tomorrow + 2 * GrahaConstants.ONE_DAY_MS, day)
        )
        assertFalse(BusinessRules.isEventPubliclyVisible(true, null, tomorrow, tomorrow + 2 * GrahaConstants.ONE_DAY_MS, day))

        // Active event IS publicly visible
        assertEquals(
            EventLifecycle.ACTIVE,
            BusinessRules.resolveEventLifecycle(true, null, day, BusinessRules.wibEndDateToExclusiveUtc(tomorrow), day)
        )
        assertTrue(BusinessRules.isEventPubliclyVisible(true, null, day, BusinessRules.wibEndDateToExclusiveUtc(tomorrow), day))

        // Expired event is hidden
        assertEquals(
            EventLifecycle.EXPIRED,
            BusinessRules.resolveEventLifecycle(true, null, yesterday, day, day)
        )
        assertFalse(BusinessRules.isEventPubliclyVisible(true, null, yesterday, day, day))

        // Draft event is hidden
        assertEquals(
            EventLifecycle.UNPUBLISHED,
            BusinessRules.resolveEventLifecycle(false, null, day, BusinessRules.wibEndDateToExclusiveUtc(tomorrow), day)
        )
    }

    @Test
    fun eventDateRangeValidation_enforcesWibRules() {
        val today = BusinessRules.startOfWibDay(System.currentTimeMillis())
        val yesterday = today - GrahaConstants.ONE_DAY_MS
        val tomorrow = today + GrahaConstants.ONE_DAY_MS

        // Same-day event is valid
        assertNull(BusinessRules.validateEventDateRange(today, today, today))
        // Multi-day event is valid
        assertNull(BusinessRules.validateEventDateRange(today, tomorrow, today))
        // New event starting yesterday is rejected
        assertNotNull(BusinessRules.validateEventDateRange(yesterday, tomorrow, today))
        // Editing existing active event with unchanged past start date is allowed
        assertNull(BusinessRules.validateEventDateRange(yesterday, tomorrow, today, originalStartDayWibMillis = yesterday))
        // End before start is rejected
        assertNotNull(BusinessRules.validateEventDateRange(tomorrow, today, today))
    }

    @Test
    fun surplusAndOrderRefFormat() {
        assertEquals(60_000L, BusinessRules.calculateRecordedSurplus(netActualReceipts = 140_000L, totalExpenses = 80_000L))
        assertEquals("[01]688187872178", BusinessRules.formatOrderRef("01", "688187872178"))
    }
}
