package com.lifeos.feature.calendar

import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.model.Task
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class AgendaKind { TASK, EVENT }

data class CalendarDateSelection(val month: YearMonth, val selectedDate: LocalDate)

data class CalendarAgendaItem(
    val id: Long,
    val kind: AgendaKind,
    val title: String,
    val description: String,
    val start: Instant,
    val end: Instant?,
    val isCompleted: Boolean = false,
)

fun calendarDays(month: YearMonth): List<LocalDate?> {
    val offset = month.atDay(1).dayOfWeek.value - 1
    return List(offset) { null } + (1..month.lengthOfMonth()).map(month::atDay)
}

fun changeMonth(month: YearMonth, amount: Long): YearMonth = month.plusMonths(amount)

fun selectCalendarDate(date: LocalDate): CalendarDateSelection = CalendarDateSelection(YearMonth.from(date), date)

fun navigateCalendarSelection(selection: CalendarDateSelection, amount: Long): CalendarDateSelection {
    val month = changeMonth(selection.month, amount)
    return CalendarDateSelection(month, month.atDay(minOf(selection.selectedDate.dayOfMonth, month.lengthOfMonth())))
}

fun isValidEventTime(start: Instant, end: Instant): Boolean = end > start

fun buildAgenda(
    date: LocalDate,
    tasks: List<Task>,
    events: List<CalendarEvent>,
    zone: ZoneId,
): List<CalendarAgendaItem> {
    val dayStart = date.atStartOfDay(zone).toInstant()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
    val taskItems = tasks.asSequence()
        .filter { it.dueDate >= dayStart && it.dueDate < dayEnd }
        .map { CalendarAgendaItem(it.id, AgendaKind.TASK, it.title, it.description, it.dueDate, null, it.isCompleted) }
    val eventItems = events.asSequence()
        .filter { it.startTime < dayEnd && it.endTime > dayStart }
        .map { CalendarAgendaItem(it.id, AgendaKind.EVENT, it.title, it.description, it.startTime, it.endTime) }
    return (taskItems + eventItems).toList().sortedWith(compareBy(CalendarAgendaItem::start).thenBy { it.kind.ordinal }.thenBy(CalendarAgendaItem::id))
}

fun calendarMarkerDates(month: YearMonth, tasks: List<Task>, events: List<CalendarEvent>, zone: ZoneId): Set<LocalDate> {
    val start = month.atDay(1).atStartOfDay(zone).toInstant()
    val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
    val marked = tasks.asSequence()
        .map { it.dueDate.atZone(zone).toLocalDate() }
        .filter { YearMonth.from(it) == month }
        .toMutableSet()
    events.filter { it.startTime < end && it.endTime > start }.forEach { event ->
        var date = maxOf(event.startTime.atZone(zone).toLocalDate(), month.atDay(1))
        val lastDate = minOf(event.endTime.minusNanos(1).atZone(zone).toLocalDate(), month.atEndOfMonth())
        while (date <= lastDate) {
            marked += date
            date = date.plusDays(1)
        }
    }
    return marked
}
