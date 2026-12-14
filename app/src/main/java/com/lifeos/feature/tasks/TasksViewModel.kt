package com.lifeos.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import com.lifeos.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskEditorInput(
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val category: String,
    val dueDate: LocalDate,
    val dueTime: LocalTime,
    val isRecurring: Boolean,
)

data class TaskListItem(val task: Task, val isOverdue: Boolean)

data class TasksUiState(
    val items: List<TaskListItem> = emptyList(),
    val selectedFilter: TaskFilter = TaskFilter.ALL,
    val selectedSort: TaskSort = TaskSort.DUE_DATE,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface TasksEffect {
    data object Saved : TasksEffect
}

private sealed interface TaskFeed {
    data object Loading : TaskFeed
    data class Success(val tasks: List<Task>) : TaskFeed
    data class Failure(val message: String) : TaskFeed
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasksViewModel @Inject constructor(
    private val repository: TaskRepository,
    private val clock: Clock,
) : ViewModel() {
    private val retrySignal = MutableStateFlow(0)
    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val sort = MutableStateFlow(TaskSort.DUE_DATE)
    private val query = MutableStateFlow("")
    private val isSaving = MutableStateFlow(false)
    private val operationError = MutableStateFlow<String?>(null)
    private val effects = Channel<TasksEffect>(Channel.BUFFERED)
    val taskEffects = effects.receiveAsFlow()

    private val taskFeed = retrySignal.flatMapLatest {
        repository.observeAllTasks()
            .map<List<Task>, TaskFeed> { TaskFeed.Success(it) }
            .onStart { emit(TaskFeed.Loading) }
            .catch { error -> emit(TaskFeed.Failure(error.message ?: "Couldn't load tasks.")) }
    }

    private val filteredState = combine(taskFeed, filter, sort, query) { feed, selectedFilter, selectedSort, search ->
        when (feed) {
            TaskFeed.Loading -> TasksUiState(isLoading = true, selectedFilter = selectedFilter, selectedSort = selectedSort, searchQuery = search)
            is TaskFeed.Failure -> TasksUiState(
                selectedFilter = selectedFilter,
                selectedSort = selectedSort,
                searchQuery = search,
                isLoading = false,
                errorMessage = feed.message,
            )
            is TaskFeed.Success -> {
                val now = clock.instant()
                val visible = filterAndSortTasks(feed.tasks, selectedFilter, selectedSort, search, LocalDate.now(clock), now, clock.zone)
                TasksUiState(
                    items = visible.map { task -> TaskListItem(task, task.isOverdue(now)) },
                    selectedFilter = selectedFilter,
                    selectedSort = selectedSort,
                    searchQuery = search,
                    isLoading = false,
                )
            }
        }
    }

    val uiState = combine(filteredState, isSaving, operationError) { state, saving, operationFailure ->
        state.copy(isSaving = saving, errorMessage = operationFailure ?: state.errorMessage)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    fun setFilter(value: TaskFilter) { filter.value = value }
    fun setSort(value: TaskSort) { sort.value = value }
    fun setSearchQuery(value: String) { query.value = value }
    fun clearError() { operationError.value = null }
    fun retry() { retrySignal.value += 1 }

    fun saveTask(existing: Task?, input: TaskEditorInput) {
        val title = input.title.trim()
        if (title.isBlank()) {
            operationError.value = "Add a task title to continue."
            return
        }
        val now = clock.instant()
        val task = Task(
            id = existing?.id ?: 0L,
            title = title,
            description = input.description.trim(),
            priority = input.priority,
            category = input.category.trim(),
            dueDate = LocalDateTime.of(input.dueDate, input.dueTime).atZone(clock.zone).toInstant(),
            isCompleted = existing?.isCompleted ?: false,
            isRecurring = input.isRecurring,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        viewModelScope.launch {
            isSaving.value = true
            operationError.value = null
            try {
                if (existing == null) repository.insertTask(task) else repository.updateTask(task)
                effects.send(TasksEffect.Saved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                operationError.value = error.message ?: "Couldn't save the task. Please try again."
            } finally {
                isSaving.value = false
            }
        }
    }

    fun setCompleted(taskId: Long, completed: Boolean) = viewModelScope.launch {
        operationError.value = null
        try {
            repository.setTaskCompleted(taskId, completed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            operationError.value = error.message ?: "Couldn't update the task. Please try again."
        }
    }

    fun deleteTask(taskId: Long) = viewModelScope.launch {
        operationError.value = null
        try {
            repository.deleteTask(taskId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            operationError.value = error.message ?: "Couldn't delete the task. Please try again."
        }
    }
}
