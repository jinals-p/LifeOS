package com.lifeos.data.repository

import com.lifeos.data.local.toDomain
import com.lifeos.data.local.toEntity
import com.lifeos.data.local.dao.TaskDao
import com.lifeos.domain.model.Task
import com.lifeos.domain.repository.TaskRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class TaskRepositoryImpl @Inject constructor(
    private val taskDao: TaskDao,
    private val clock: Clock,
) : TaskRepository {
    override fun observeAllTasks(): Flow<List<Task>> = taskDao.observeAllTasks().map { list -> list.map { it.toDomain() } }
    override fun observePendingTasks(): Flow<List<Task>> = taskDao.observePendingTasks().map { list -> list.map { it.toDomain() } }
    override fun observeCompletedTasks(): Flow<List<Task>> = taskDao.observeCompletedTasks().map { list -> list.map { it.toDomain() } }

    override fun observeTodayTasks(): Flow<List<Task>> {
        val today = LocalDate.now(clock)
        val start = today.atStartOfDay(clock.zone).toInstant()
        val end = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
        return taskDao.observeTasksDueBetween(start, end).map { list -> list.map { it.toDomain() } }
    }

    override fun observeTasksDueBetween(startInclusive: java.time.Instant, endExclusive: java.time.Instant): Flow<List<Task>> =
        taskDao.observeTasksDueBetween(startInclusive, endExclusive).map { list -> list.map { it.toDomain() } }

    override suspend fun insertTask(task: Task): Long = databaseOperation { taskDao.insertTask(task.toEntity()) }

    override suspend fun updateTask(task: Task): Boolean = databaseOperation {
        taskDao.updateTask(task.copy(updatedAt = clock.instant()).toEntity()) > 0
    }

    override suspend fun deleteTask(taskId: Long): Boolean = databaseOperation { taskDao.deleteTask(taskId) > 0 }

    override suspend fun setTaskCompleted(taskId: Long, isCompleted: Boolean): Boolean = databaseOperation {
        taskDao.updateCompletionStatus(taskId, isCompleted, clock.instant()) > 0
    }
}
