package com.lifeos.domain.model

import java.time.Instant

enum class TaskPriority { LOW, MEDIUM, HIGH }

data class Task(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: String = "",
    val dueDate: Instant,
    val isCompleted: Boolean = false,
    val isRecurring: Boolean = false,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)
