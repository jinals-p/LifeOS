package com.lifeos.data.repository

import com.lifeos.data.local.dao.TaskDao
import com.lifeos.data.local.entity.TaskEntity
import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRepositoryImplTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC)
    private val dao = FakeTaskDao()
    private val repository = TaskRepositoryImpl(dao, clock)

    @Test
    fun insertAndCompletionUpdatesAreReflectedInObservedLists() = runBlocking {
        val task = Task(
            title = "Read",
            priority = TaskPriority.LOW,
            dueDate = Instant.parse("2026-12-14T12:00:00Z"),
            createdAt = clock.instant(),
            updatedAt = clock.instant(),
        )

        val id = repository.insertTask(task)
        assertEquals(1L, id)
        assertEquals(1, repository.observePendingTasks().first().size)
        assertTrue(repository.setTaskCompleted(id, true))
        assertTrue(repository.observePendingTasks().first().isEmpty())
        assertEquals("Read", repository.observeCompletedTasks().first().single().title)
    }

    @Test
    fun updateAndDeletePersistThroughRepository() = runBlocking {
        val id = repository.insertTask(Task(title = "Draft", dueDate = clock.instant().plusSeconds(3600)))
        val original = repository.observeAllTasks().first().single()
        repository.updateTask(original.copy(title = "Write draft", priority = TaskPriority.HIGH))
        assertEquals("Write draft", repository.observeAllTasks().first().single().title)
        assertEquals(TaskPriority.HIGH, repository.observeAllTasks().first().single().priority)

        repository.deleteTask(id)
        assertTrue(repository.observeAllTasks().first().isEmpty())
    }

    @Test
    fun completionCanBeReopenedAndMovesBetweenObservedLists() = runBlocking {
        val id = repository.insertTask(Task(title = "Call", dueDate = clock.instant().plusSeconds(3600)))
        repository.setTaskCompleted(id, true)
        repository.setTaskCompleted(id, false)
        assertEquals("Call", repository.observePendingTasks().first().single().title)
        assertTrue(repository.observeCompletedTasks().first().isEmpty())
    }

    private class FakeTaskDao : TaskDao {
        private val rows = MutableStateFlow<List<TaskEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllTasks(): Flow<List<TaskEntity>> = rows
        override fun observePendingTasks(): Flow<List<TaskEntity>> = rows.map { list -> list.filterNot(TaskEntity::isCompleted) }
        override fun observeCompletedTasks(): Flow<List<TaskEntity>> = rows.map { list -> list.filter(TaskEntity::isCompleted) }
        override fun observeTasksDueBetween(startInclusive: Instant, endExclusive: Instant): Flow<List<TaskEntity>> =
            rows.map { list -> list.filter { it.dueDate >= startInclusive && it.dueDate < endExclusive } }
        override suspend fun getTaskById(id: Long): TaskEntity? = rows.value.firstOrNull { it.id == id }

        override suspend fun insertTask(task: TaskEntity): Long {
            val id = nextId++
            rows.value = rows.value + task.copy(id = id)
            return id
        }

        override suspend fun updateTask(task: TaskEntity): Int {
            val exists = rows.value.any { it.id == task.id }
            if (exists) rows.value = rows.value.map { if (it.id == task.id) task else it }
            return if (exists) 1 else 0
        }

        override suspend fun deleteTask(taskId: Long): Int {
            val before = rows.value.size
            rows.value = rows.value.filterNot { it.id == taskId }
            return before - rows.value.size
        }

        override suspend fun updateCompletionStatus(taskId: Long, isCompleted: Boolean, updatedAt: Instant): Int {
            val task = getTaskById(taskId) ?: return 0
            return updateTask(task.copy(isCompleted = isCompleted, updatedAt = updatedAt))
        }
    }
}
