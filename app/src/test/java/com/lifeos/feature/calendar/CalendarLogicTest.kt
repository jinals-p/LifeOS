package com.lifeos.feature.calendar

import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.model.Task
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarLogicTest {
    private val zone = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 12, 14)
    private val start = Instant.parse("2026-12-14T00:00:00Z")

    @Test
    fun calendarBuildsMonthGridAndNavigatesAcrossYear() {
        val days = calendarDays(YearMonth.of(2026, 12))
        assertEquals(null, days.first()) // December 1, 2026 is Tuesday.
        assertEquals(date, days[14])
        assertEquals(YearMonth.of(2027, 1), changeMonth(YearMonth.of(2026, 12), 1))
        assertEquals(YearMonth.of(2026, 11), changeMonth(YearMonth.of(2026, 12), -1))
        assertEquals(CalendarDateSelection(YearMonth.of(2027, 1), LocalDate.of(2027, 1, 31)),
            navigateCalendarSelection(CalendarDateSelection(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 31)), 1))
        assertEquals(CalendarDateSelection(YearMonth.of(2027, 2), LocalDate.of(2027, 2, 28)),
            navigateCalendarSelection(CalendarDateSelection(YearMonth.of(2027, 1), LocalDate.of(2027, 1, 31)), 1))
        assertEquals(CalendarDateSelection(YearMonth.of(2028, 2), LocalDate.of(2028, 2, 29)),
            selectCalendarDate(LocalDate.of(2028, 2, 29)))
    }

    @Test
    fun agendaMergesTasksAndEventsChronologicallyWithoutCopyingTasks() {
        val task = Task(id = 10, title = "Send report", dueDate = start.plusSeconds(3600), isCompleted = true)
        val event = CalendarEvent(id = 20, title = "Team sync", startTime = start.plusSeconds(1800), endTime = start.plusSeconds(5400))
        val nextDay = Task(id = 11, title = "Tomorrow", dueDate = start.plusSeconds(86_400))
        val agenda = buildAgenda(date, listOf(task, nextDay), listOf(event), zone)

        assertEquals(listOf(AgendaKind.EVENT, AgendaKind.TASK), agenda.map(CalendarAgendaItem::kind))
        assertEquals(listOf("Team sync", "Send report"), agenda.map(CalendarAgendaItem::title))
        assertTrue(agenda.last().isCompleted)
        assertEquals(setOf(date, date.plusDays(1)), calendarMarkerDates(YearMonth.from(date), listOf(task, nextDay), listOf(event), zone))
    }

    @Test
    fun overlappingMultiDayEventAppearsOnEachDateAndInvalidTimeIsRejected() {
        val event = CalendarEvent(
            id = 1,
            title = "Conference",
            startTime = start.minusSeconds(3600),
            endTime = start.plusSeconds(90_000),
        )
        val agenda = buildAgenda(date, emptyList(), listOf(event), zone)
        assertEquals(1, agenda.size)
        assertTrue(isValidEventTime(event.startTime, event.endTime))
        assertFalse(isValidEventTime(event.startTime, event.startTime))
        assertEquals(setOf(date.minusDays(1), date, date.plusDays(1)), calendarMarkerDates(YearMonth.from(date), emptyList(), listOf(event), zone))
    }
}
