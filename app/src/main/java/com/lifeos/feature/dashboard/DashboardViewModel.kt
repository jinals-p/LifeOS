package com.lifeos.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.domain.model.Task
import com.lifeos.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardTaskItem(val task: Task, val isOverdue: Boolean)

data class DashboardUiState(
    val greeting: String,
    val dateLabel: String,
    val todayTasks: List<DashboardTaskItem> = emptyList(),
    val upcomingTasks: List<DashboardTaskItem> = emptyList(),
    val totalToday: Int = 0,
    val completedToday: Int = 0,
    val pendingToday: Int = 0,
    val progress: Float = 0f,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    companion object {
        fun fromTasks(
            tasks: List<Task>,
            now: Instant,
            zone: ZoneId,
            locale: Locale = Locale.getDefault(),
        ): DashboardUiState {
            val today = now.atZone(zone).toLocalDate()
            val todayTasks = tasks.filter { it.dueDate.atZone(zone).toLocalDate() == today }.sortedBy(Task::dueDate)
            val completed = todayTasks.count(Task::isCompleted)
            val upcoming = tasks.asSequence()
                .filterNot(Task::isCompleted)
                .filter { it.dueDate > now }
                .filter { it.dueDate.atZone(zone).toLocalDate() > today }
                .sortedBy(Task::dueDate)
                .take(4)
                .map { task -> DashboardTaskItem(task, isOverdue = false) }
                .toList()
            return DashboardUiState(
                greeting = when (now.atZone(zone).hour) {
                    in 5..11 -> "Good morning"
                    in 12..16 -> "Good afternoon"
                    else -> "Good evening"
                },
                dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", locale)),
                todayTasks = todayTasks.map { task ->
                    DashboardTaskItem(task, isOverdue = !task.isCompleted && task.dueDate < now)
                },
                upcomingTasks = upcoming,
                totalToday = todayTasks.size,
                completedToday = completed,
                pendingToday = todayTasks.size - completed,
                progress = if (todayTasks.isEmpty()) 0f else completed.toFloat() / todayTasks.size,
            )
        }
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val clock: Clock,
) : ViewModel() {
    private val initial = DashboardUiState.fromTasks(emptyList(), clock.instant(), clock.zone).copy(isLoading = true)
    private val retrySignal = MutableStateFlow(0)
    private val operationError = MutableStateFlow<String?>(null)

    private val taskState = retrySignal.flatMapLatest {
        taskRepository.observeAllTasks()
            .map { tasks -> DashboardUiState.fromTasks(tasks, clock.instant(), clock.zone) }
            .onStart { emit(initial) }
            .catch { error ->
                emit(initial.copy(isLoading = false, errorMessage = error.message ?: "Couldn't load your tasks."))
            }
    }

    val uiState = combine(taskState, operationError) { state, error ->
        if (error == null) state else state.copy(errorMessage = error)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    fun retry() {
        operationError.value = null
        retrySignal.value += 1
    }

    fun setTaskCompleted(taskId: Long, completed: Boolean) {
        viewModelScope.launch {
            try {
                taskRepository.setTaskCompleted(taskId, completed)
                operationError.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                operationError.value = error.message ?: "Couldn't update the task. Please try again."
            }
        }
    }
}
