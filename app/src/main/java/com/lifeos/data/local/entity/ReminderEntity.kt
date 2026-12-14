package com.lifeos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lifeos.domain.model.ReminderRelatedType
import java.time.Instant

@Entity(
    tableName = "reminders",
    indices = [Index("reminderTime"), Index(value = ["relatedType", "relatedId"])],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val reminderTime: Instant,
    val relatedType: ReminderRelatedType,
    val relatedId: Long?,
    val isEnabled: Boolean,
    val createdAt: Instant,
)
