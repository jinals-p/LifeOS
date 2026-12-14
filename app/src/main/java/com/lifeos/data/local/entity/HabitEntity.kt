package com.lifeos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lifeos.domain.model.HabitFrequency
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

@Entity(tableName = "habits", indices = [Index("isActive")])
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val frequency: HabitFrequency,
    val selectedDays: Set<DayOfWeek>,
    val createdAt: Instant,
    val isActive: Boolean,
    val preferredReminderTime: LocalTime? = null,
)
