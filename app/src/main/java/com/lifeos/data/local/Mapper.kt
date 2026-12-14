package com.lifeos.data.local

import com.lifeos.data.local.entity.CalendarEventEntity
import com.lifeos.data.local.entity.HabitCompletionEntity
import com.lifeos.data.local.entity.HabitEntity
import com.lifeos.data.local.entity.ReminderEntity
import com.lifeos.data.local.entity.TaskEntity
import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitCompletion
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.model.Task

fun TaskEntity.toDomain() = Task(
    id = id,
    title = title,
    description = description,
    priority = priority,
    category = category,
    dueDate = dueDate,
    isCompleted = isCompleted,
    isRecurring = isRecurring,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Task.toEntity() = TaskEntity(
    id = id,
    title = title,
    description = description,
    priority = priority,
    category = category,
    dueDate = dueDate,
    isCompleted = isCompleted,
    isRecurring = isRecurring,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun HabitEntity.toDomain() = Habit(id, name, description, frequency, selectedDays, createdAt, isActive, preferredReminderTime)
fun Habit.toEntity() = HabitEntity(id, name, description, frequency, selectedDays, createdAt, isActive, preferredReminderTime)

fun HabitCompletionEntity.toDomain() = HabitCompletion(id, habitId, completionDate, isCompleted)
fun HabitCompletion.toEntity() = HabitCompletionEntity(id, habitId, completionDate, isCompleted)

fun CalendarEventEntity.toDomain() = CalendarEvent(id, title, description, startTime, endTime, createdAt)
fun CalendarEvent.toEntity() = CalendarEventEntity(id, title, description, startTime, endTime, createdAt)

fun ReminderEntity.toDomain() = Reminder(id, title, description, reminderTime, relatedType, relatedId, isEnabled, createdAt)
fun Reminder.toEntity() = ReminderEntity(id, title, description, reminderTime, relatedType, relatedId, isEnabled, createdAt)
