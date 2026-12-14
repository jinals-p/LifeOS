package com.lifeos.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class HabitFrequency { DAILY, SELECTED_DAYS }

data class Habit(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val selectedDays: Set<DayOfWeek> = emptySet(),
    val createdAt: Instant = Instant.now(),
    val isActive: Boolean = true,
    val preferredReminderTime: LocalTime? = null,
)

data class HabitCompletion(
    val id: Long = 0,
    val habitId: Long,
    val completionDate: LocalDate,
    val isCompleted: Boolean,
)
