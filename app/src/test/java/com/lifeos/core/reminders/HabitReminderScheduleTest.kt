package com.lifeos.core.reminders

import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitFrequency
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitReminderScheduleTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun dailyReminderPicksTodayWhenTimeIsStillAhead() {
        val today = LocalDate.of(2026, 12, 14)
        val habit = Habit(
            id = 1,
            name = "Read",
            createdAt = today.minusDays(2).atStartOfDay(zone).toInstant(),
            preferredReminderTime = LocalTime.of(18, 0),
        )

        val result = nextHabitReminder(habit, today.atTime(17, 30).atZone(zone).toInstant(), zone)

        assertEquals(today, result?.date)
        assertEquals(today.atTime(18, 0).atZone(zone).toInstant(), result?.instant)
    }

    @Test
    fun selectedWeekdaysSkipUnscheduledDaysAndPastTime() {
        val monday = LocalDate.of(2026, 12, 14)
        val habit = Habit(
            id = 2,
            name = "Practice",
            frequency = HabitFrequency.SELECTED_DAYS,
            selectedDays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            createdAt = monday.minusDays(7).atStartOfDay(zone).toInstant(),
            preferredReminderTime = LocalTime.of(9, 0),
        )

        val result = nextHabitReminder(habit, monday.atTime(10, 0).atZone(zone).toInstant(), zone)

        assertEquals(LocalDate.of(2026, 12, 17), result?.date)
        assertEquals(ZonedDateTime.of(2026, 12, 17, 9, 0, 0, 0, zone).toInstant(), result?.instant)
    }

    @Test
    fun inactiveOrHabitWithoutReminderHasNoAlarm() {
        val now = Instant.parse("2026-12-14T08:00:00Z")
        val inactive = Habit(id = 3, name = "Read", isActive = false, preferredReminderTime = LocalTime.NOON)
        val noReminder = Habit(id = 4, name = "Walk")

        assertNull(nextHabitReminder(inactive, now, zone))
        assertNull(nextHabitReminder(noReminder, now, zone))
    }
}
