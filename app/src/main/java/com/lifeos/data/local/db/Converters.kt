package com.lifeos.data.local.db

import androidx.room.TypeConverter
import com.lifeos.domain.model.HabitFrequency
import com.lifeos.domain.model.ReminderRelatedType
import com.lifeos.domain.model.TaskPriority
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class Converters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant): Long = value.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long): Instant = Instant.ofEpochMilli(value)

    @TypeConverter
    fun localDateToEpochDay(value: LocalDate): Long = value.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)

    @TypeConverter
    fun localTimeToString(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalTime(value: String?): LocalTime? = value?.let(LocalTime::parse)

    @TypeConverter
    fun taskPriorityToString(value: TaskPriority): String = value.name

    @TypeConverter
    fun stringToTaskPriority(value: String): TaskPriority = TaskPriority.valueOf(value)

    @TypeConverter
    fun habitFrequencyToString(value: HabitFrequency): String = value.name

    @TypeConverter
    fun stringToHabitFrequency(value: String): HabitFrequency = HabitFrequency.valueOf(value)

    @TypeConverter
    fun relatedTypeToString(value: ReminderRelatedType): String = value.name

    @TypeConverter
    fun stringToRelatedType(value: String): ReminderRelatedType = ReminderRelatedType.valueOf(value)

    @TypeConverter
    fun selectedDaysToString(value: Set<DayOfWeek>): String =
        value.sortedBy(DayOfWeek::getValue).joinToString(",") { it.value.toString() }

    @TypeConverter
    fun stringToSelectedDays(value: String): Set<DayOfWeek> = value
        .split(',')
        .mapNotNull { token -> token.toIntOrNull()?.let { runCatching { DayOfWeek.of(it) }.getOrNull() } }
        .toSet()
}
