package com.lifeos.feature.tasks

import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskFilter(val label: String) { ALL("All"), PENDING("Pending"), COMPLETED("Completed"), TODAY("Today"), UPCOMING("Upcoming") }
enum class TaskSort(val label: String) { DUE_DATE("Due date"), PRIORITY("Priority"), RECENTLY_CREATED("Recently created") }

fun filterAndSortTasks(
    tasks: List<Task>,
    filter: TaskFilter,
    sort: TaskSort,
    query: String,
    today: LocalDate,
    now: Instant,
    zone: ZoneId,
): List<Task> {
    val normalizedQuery = query.trim().lowercase()
    val filtered = tasks.asSequence()
        .filter { task ->
            when (filter) {
                TaskFilter.ALL -> true
                TaskFilter.PENDING -> !task.isCompleted
                TaskFilter.COMPLETED -> task.isCompleted
                TaskFilter.TODAY -> task.dueDate.atZone(zone).toLocalDate() == today
                TaskFilter.UPCOMING -> !task.isCompleted && task.dueDate > now
            }
        }
        .filter { task ->
            normalizedQuery.isEmpty() || task.title.contains(normalizedQuery, ignoreCase = true) ||
                task.description.contains(normalizedQuery, ignoreCase = true) ||
                task.category.contains(normalizedQuery, ignoreCase = true)
        }
        .toList()

    return when (sort) {
        TaskSort.DUE_DATE -> filtered.sortedWith(compareBy<Task> { it.dueDate }.thenBy { it.title.lowercase() })
        TaskSort.PRIORITY -> filtered.sortedWith(compareByDescending<Task> { priorityRank(it.priority) }.thenBy { it.dueDate })
        TaskSort.RECENTLY_CREATED -> filtered.sortedWith(compareByDescending<Task> { it.createdAt }.thenBy { it.title.lowercase() })
    }
}

fun Task.isOverdue(now: Instant): Boolean = !isCompleted && dueDate < now

private fun priorityRank(priority: TaskPriority): Int = when (priority) {
    TaskPriority.HIGH -> 3
    TaskPriority.MEDIUM -> 2
    TaskPriority.LOW -> 1
}
