package com.lifeos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lifeos.domain.model.TaskPriority
import java.time.Instant

@Entity(
    tableName = "tasks",
    indices = [Index("dueDate"), Index("isCompleted"), Index("category")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val category: String,
    val dueDate: Instant,
    val isCompleted: Boolean,
    val isRecurring: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)
