package com.lifeos.core.reminders

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulingTest {
    @Test
    fun alarmFallsBackWhenExactAccessIsUnavailable() {
        assertEquals(ReminderAlarmPrecision.EXACT, alarmPrecision(exactAlarmAvailable = true))
        assertEquals(ReminderAlarmPrecision.INEXACT, alarmPrecision(exactAlarmAvailable = false))
    }

    @Test
    fun remindersMustBeScheduledInTheFuture() {
        val now = Instant.parse("2026-12-14T10:00:00Z")
        assertTrue(isFutureReminderTime(now.plusSeconds(1), now))
        assertFalse(isFutureReminderTime(now, now))
        assertFalse(isFutureReminderTime(now.minusSeconds(1), now))
    }

    @Test
    fun notificationIdsAreStableAndDistinctForDifferentReminderIds() {
        assertEquals(ReminderAlarmScheduler.notificationId(1024), ReminderAlarmScheduler.notificationId(1024))
        assertTrue(ReminderAlarmScheduler.notificationId(1024) != ReminderAlarmScheduler.notificationId(1025))
    }

    @Test
    fun deliveryGatePreventsDuplicateDeliveryUntilRescheduled() {
        val reminderId = 50_012L
        ReminderDeliveryGate.reset(reminderId)
        assertTrue(ReminderDeliveryGate.claim(reminderId))
        assertFalse(ReminderDeliveryGate.claim(reminderId))
        ReminderDeliveryGate.reset(reminderId)
        assertTrue(ReminderDeliveryGate.claim(reminderId))
        ReminderDeliveryGate.reset(reminderId)
    }
}
