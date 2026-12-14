package com.lifeos.feature.dashboard

import com.lifeos.domain.model.Task
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardUiStateTest {
    @Test
    fun progressCountsTodayTasksAndMarksOverdueItems() {
        val now = Instant.parse("2026-12-14T10:00:00Z")
        val state = DashboardUiState.fromTasks(
            listOf(
                Task(id = 1, title = "Late", dueDate = now.minusSeconds(60)),
                Task(id = 2, title = "Done", dueDate = now.plusSeconds(3600), isCompleted = true),
                Task(id = 3, title = "Tomorrow", dueDate = now.plusSeconds(86_400)),
            ),
            now,
            ZoneId.of("UTC"),
        )

        assertEquals(2, state.totalToday)
        assertEquals(1, state.completedToday)
        assertEquals(1, state.pendingToday)
        assertEquals(0.5f, state.progress)
        assertTrue(state.todayTasks.first().isOverdue)
        assertFalse(state.todayTasks.last().isOverdue)
        assertEquals(listOf(3L), state.upcomingTasks.map { it.task.id })
    }

    @Test
    fun emptyDayHasZeroProgressAndGreetingUsesLocalHour() {
        val state = DashboardUiState.fromTasks(
            emptyList(),
            Instant.parse("2026-12-14T06:00:00Z"),
            ZoneId.of("UTC"),
        )
        assertEquals(0f, state.progress)
        assertEquals(0, state.pendingToday)
        assertEquals("Good morning", state.greeting)
    }
}
