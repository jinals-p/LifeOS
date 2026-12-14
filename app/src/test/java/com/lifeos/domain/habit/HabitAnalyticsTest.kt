package com.lifeos.domain.habit

import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitFrequency
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitAnalyticsTest {
    private val zone = ZoneId.of("UTC")
    private val monday = LocalDate.of(2026, 12, 14)
    private val created = Instant.parse("2026-12-01T08:00:00Z")

    @Test
    fun selectedWeekdaysDoNotBreakConsecutiveStreak() {
        val habit = habit(days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val completions = setOf(
            LocalDate.of(2026, 12, 9), // Wednesday
            LocalDate.of(2026, 12, 11), // Friday
            LocalDate.of(2026, 12, 14), // Monday
        )

        assertEquals(HabitStreak(current = 3, longest = 3), habit.calculateStreak(completions, monday))
    }

    @Test
    fun missingScheduledDayBreaksCurrentButKeepsLongestHistory() {
        val habit = habit(days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val completions = setOf(
            LocalDate.of(2026, 12, 4),
            LocalDate.of(2026, 12, 7),
            LocalDate.of(2026, 12, 11),
        )

        assertEquals(HabitStreak(current = 1, longest = 2), habit.calculateStreak(completions, monday))
    }

    @Test
    fun currentStreakIgnoresFutureDatesAndKeepsGraceDuringToday() {
        val habit = habit()
        val completions = setOf(monday.minusDays(1), monday.plusDays(1))

        assertEquals(HabitStreak(current = 1, longest = 1), habit.calculateStreak(completions, monday))
    }

    @Test
    fun ratesCountOnlyScheduledDatesFromCreationThroughToday() {
        val daily = habit(id = 1)
        val selected = habit(id = 2, days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
        val inactive = habit(id = 3, active = false)
        val rate = calculateHabitRate(
            listOf(daily, selected, inactive),
            mapOf(1L to setOf(monday.minusDays(1), monday)),
            monday.minusDays(6),
            monday,
            zone,
        )

        // Daily contributes seven opportunities. The selected schedule contributes both Wednesday and Monday.
        assertEquals(HabitRate(completed = 2, scheduled = 9), rate)
    }

    private fun habit(
        id: Long = 1,
        days: Set<DayOfWeek> = emptySet(),
        active: Boolean = true,
    ) = Habit(
        id = id,
        name = "Practice",
        frequency = if (days.isEmpty()) HabitFrequency.DAILY else HabitFrequency.SELECTED_DAYS,
        selectedDays = days,
        createdAt = created,
        isActive = active,
    )
}
