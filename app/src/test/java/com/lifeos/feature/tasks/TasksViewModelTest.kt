package com.lifeos.feature.tasks

import com.lifeos.TestMainDispatcherRule
import com.lifeos.domain.model.Task
import com.lifeos.domain.repository.TaskRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TasksViewModelTest {
    @get:Rule val mainDispatcherRule = TestMainDispatcherRule()

    @Test
    fun taskCrudCompletionAndFilterStateStayReactive() = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-12-14T08:00:00Z"), ZoneOffset.UTC)
        val repository = FakeTaskRepository(clock)
        val viewModel = TasksViewModel(repository, clock)
        val collector = launch { viewModel.uiState.collect {} }

        val newInput = TaskEditorInput(" Read daily ", " 20 pages ", com.lifeos.domain.model.TaskPriority.HIGH, "Personal", LocalDate.of(2026, 12, 14), java.time.LocalTime.NOON, false)
        viewModel.saveTask(null, newInput)
        withTimeout(5_000) { viewModel.taskEffects.first() }
        val inserted = repository.rows.value.single()
        assertEquals("Read daily", inserted.title)
        assertEquals("20 pages", inserted.description)

        viewModel.saveTask(inserted, newInput.copy(title = "Read every day"))
        withTimeout(5_000) { viewModel.taskEffects.first() }
        assertEquals("Read every day", repository.rows.value.single().title)

        viewModel.setCompleted(inserted.id, true)
        withTimeout(5_000) { viewModel.uiState.first { it.items.singleOrNull()?.task?.isCompleted == true } }
        viewModel.setFilter(TaskFilter.PENDING)
        withTimeout(5_000) { viewModel.uiState.first { it.selectedFilter == TaskFilter.PENDING && it.items.isEmpty() } }
        viewModel.setFilter(TaskFilter.COMPLETED)
        withTimeout(5_000) { viewModel.uiState.first { it.selectedFilter == TaskFilter.COMPLETED && it.items.size == 1 } }

        viewModel.deleteTask(inserted.id)
        withTimeout(5_000) { viewModel.uiState.first { it.items.isEmpty() } }
        assertTrue(repository.rows.value.isEmpty())
        collector.cancel()
    }

    private class FakeTaskRepository(private val clock: Clock) : TaskRepository {
        val rows = MutableStateFlow<List<Task>>(emptyList())
        private var nextId = 1L
        override fun observeAllTasks(): Flow<List<Task>> = rows
        override fun observePendingTasks(): Flow<List<Task>> = rows.map { it.filterNot(Task::isCompleted) }
        override fun observeCompletedTasks(): Flow<List<Task>> = rows.map { it.filter(Task::isCompleted) }
        override fun observeTodayTasks(): Flow<List<Task>> = observeTasksDueBetween(
            LocalDate.now(clock).atStartOfDay(clock.zone).toInstant(), LocalDate.now(clock).plusDays(1).atStartOfDay(clock.zone).toInstant(),
        )
        override fun observeTasksDueBetween(startInclusive: Instant, endExclusive: Instant): Flow<List<Task>> =
            rows.map { all -> all.filter { it.dueDate >= startInclusive && it.dueDate < endExclusive } }
        override suspend fun insertTask(task: Task): Long {
            val id = nextId++
            rows.value = rows.value + task.copy(id = id)
            return id
        }
        override suspend fun updateTask(task: Task): Boolean {
            if (rows.value.none { it.id == task.id }) return false
            rows.value = rows.value.map { if (it.id == task.id) task else it }
            return true
        }
        override suspend fun deleteTask(taskId: Long): Boolean {
            val size = rows.value.size
            rows.value = rows.value.filterNot { it.id == taskId }
            return rows.value.size < size
        }
        override suspend fun setTaskCompleted(taskId: Long, isCompleted: Boolean): Boolean {
            val task = rows.value.firstOrNull { it.id == taskId } ?: return false
            return updateTask(task.copy(isCompleted = isCompleted, updatedAt = clock.instant()))
        }
    }
}
