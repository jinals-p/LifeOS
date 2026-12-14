package com.lifeos.feature.tasks

import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskListLogicTest {
    private val zone = ZoneId.of("UTC")
    private val now = Instant.parse("2026-12-14T10:00:00Z")
    private val today = LocalDate.of(2026, 12, 14)
    private val tasks = listOf(
        Task(id = 1, title = "Overdue work", category = "Work", priority = TaskPriority.HIGH, dueDate = now.minusSeconds(60), createdAt = now.minusSeconds(500)),
        Task(id = 2, title = "Later work", category = "Work", priority = TaskPriority.MEDIUM, dueDate = now.plusSeconds(3600), createdAt = now.minusSeconds(100)),
        Task(id = 3, title = "Tomorrow", category = "Personal", priority = TaskPriority.LOW, dueDate = now.plusSeconds(86_400), createdAt = now),
        Task(id = 4, title = "Finished", category = "Personal", isCompleted = true, dueDate = now.plusSeconds(120), createdAt = now.minusSeconds(200)),
    )

    @Test
    fun filtersPendingCompletedTodayAndUpcoming() {
        assertEquals(listOf(1L, 2L, 3L), filter(TaskFilter.PENDING).map(Task::id))
        assertEquals(listOf(4L), filter(TaskFilter.COMPLETED).map(Task::id))
        assertEquals(listOf(1L, 4L, 2L), filter(TaskFilter.TODAY).map(Task::id))
        assertEquals(listOf(2L, 3L), filter(TaskFilter.UPCOMING).map(Task::id))
    }

    @Test
    fun searchAndPrioritySortAreApplied() {
        val result = filterAndSortTasks(tasks, TaskFilter.ALL, TaskSort.PRIORITY, "work", today, now, zone)
        assertEquals(listOf(1L, 2L), result.map(Task::id))
        assertTrue(result.first().priority == TaskPriority.HIGH)
    }

    @Test
    fun overdueDoesNotIncludeCompletedTasks() {
        assertTrue(tasks.first().isOverdue(now))
        assertFalse(tasks.last().isOverdue(now))
    }

    private fun filter(value: TaskFilter) = filterAndSortTasks(tasks, value, TaskSort.DUE_DATE, "", today, now, zone)
}
