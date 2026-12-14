package com.lifeos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(tableName = "calendar_events", indices = [Index("startTime"), Index("endTime")])
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val startTime: Instant,
    val endTime: Instant,
    val createdAt: Instant,
)
