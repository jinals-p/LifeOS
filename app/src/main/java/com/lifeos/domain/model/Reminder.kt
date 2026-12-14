package com.lifeos.domain.model

import java.time.Instant

enum class ReminderRelatedType { NONE, TASK, HABIT, CALENDAR_EVENT }

data class Reminder(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val reminderTime: Instant,
    val relatedType: ReminderRelatedType = ReminderRelatedType.NONE,
    val relatedId: Long? = null,
    val isEnabled: Boolean = true,
    val createdAt: Instant = Instant.now(),
)
