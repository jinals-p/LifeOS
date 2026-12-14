package com.lifeos.domain.repository

import com.lifeos.domain.model.Task
import java.time.Instant
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeAllTasks(): Flow<List<Task>>
    fun observePendingTasks(): Flow<List<Task>>
    fun observeCompletedTasks(): Flow<List<Task>>
    fun observeTodayTasks(): Flow<List<Task>>
    fun observeTasksDueBetween(startInclusive: Instant, endExclusive: Instant): Flow<List<Task>>
    suspend fun insertTask(task: Task): Long
    suspend fun updateTask(task: Task): Boolean
    suspend fun deleteTask(taskId: Long): Boolean
    suspend fun setTaskCompleted(taskId: Long, isCompleted: Boolean): Boolean
}
