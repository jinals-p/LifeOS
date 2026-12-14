package com.lifeos.domain.habit

import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitFrequency
import java.time.LocalDate
import java.time.ZoneId

data class HabitStreak(val current: Int, val longest: Int)

data class HabitRate(val completed: Int, val scheduled: Int) {
    val percentage: Int get() = if (scheduled == 0) 0 else (completed * 100f / scheduled).toInt()
}

fun Habit.isScheduledOn(date: LocalDate): Boolean = when (frequency) {
    HabitFrequency.DAILY -> true
    HabitFrequency.SELECTED_DAYS -> date.dayOfWeek in selectedDays
}

fun Habit.scheduledDates(fromInclusive: LocalDate, toInclusive: LocalDate): Sequence<LocalDate> =
    if (fromInclusive > toInclusive) emptySequence()
    else generateSequence(fromInclusive) { date -> if (date < toInclusive) date.plusDays(1) else null }
        .filter(::isScheduledOn)

/** Current streak is held through the current scheduled day and ends after that day is missed. */
fun Habit.calculateStreak(completedDates: Set<LocalDate>, today: LocalDate): HabitStreak {
    val completions = completedDates.filter { it <= today && isScheduledOn(it) }.toSet()
    val streakEndingAt = if (isScheduledOn(today) && today !in completions) {
        previousScheduledDate(today)
    } else {
        latestScheduledDate(today)
    }
    val current = countBack(streakEndingAt, completions)

    val streakByDate = mutableMapOf<LocalDate, Int>()
    var longest = 0
    completions.sorted().forEach { date ->
        val previous = previousScheduledDate(date)
        val streak = if (previous != null && previous in completions) (streakByDate[previous] ?: 1) + 1 else 1
        streakByDate[date] = streak
        longest = maxOf(longest, streak)
    }
    return HabitStreak(current, longest)
}

fun calculateHabitRate(
    habits: List<Habit>,
    completedByHabit: Map<Long, Set<LocalDate>>,
    fromInclusive: LocalDate,
    toInclusive: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): HabitRate {
    var scheduled = 0
    var completed = 0
    habits.filter(Habit::isActive).forEach { habit ->
        val history = completedByHabit[habit.id].orEmpty()
        val createdDate = habit.createdAt.atZone(zone).toLocalDate()
        habit.scheduledDates(maxOf(fromInclusive, createdDate), toInclusive).forEach { date ->
            scheduled++
            if (date in history) completed++
        }
    }
    return HabitRate(completed, scheduled)
}

private fun Habit.latestScheduledDate(onOrBefore: LocalDate): LocalDate? =
    generateSequence(onOrBefore) { it.minusDays(1) }.firstOrNull(::isScheduledOn)

private fun Habit.previousScheduledDate(before: LocalDate): LocalDate? =
    generateSequence(before.minusDays(1)) { it.minusDays(1) }.firstOrNull(::isScheduledOn)

private fun Habit.countBack(start: LocalDate?, completions: Set<LocalDate>): Int {
    var cursor = start ?: return 0
    if (cursor !in completions) return 0
    var count = 0
    while (cursor in completions) {
        count++
        cursor = previousScheduledDate(cursor) ?: break
    }
    return count
}
