package com.lifeos.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.model.Task
import com.lifeos.domain.repository.CalendarRepository
import com.lifeos.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val events: List<CalendarEvent> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val agenda: List<CalendarAgendaItem> = emptyList(),
    val markedDates: Set<LocalDate> = emptySet(),
    val today: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

data class CalendarEventInput(
    val title: String,
    val description: String,
    val startDate: LocalDate,
    val startTime: LocalTime,
    val endDate: LocalDate,
    val endTime: LocalTime,
)

sealed interface CalendarEffect { data object EventSaved : CalendarEffect }

private data class MonthData(val events: List<CalendarEvent>, val tasks: List<Task>, val loading: Boolean = false, val error: String? = null)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val calendarRepository: CalendarRepository,
    private val taskRepository: TaskRepository,
    private val clock: Clock,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val selectedDate = MutableStateFlow(LocalDate.now(clock))
    private val retrySignal = MutableStateFlow(0)
    private val isSaving = MutableStateFlow(false)
    private val operationError = MutableStateFlow<String?>(null)
    private val effects = Channel<CalendarEffect>(Channel.BUFFERED)
    val calendarEffects = effects.receiveAsFlow()

    private val monthData = retrySignal.flatMapLatest {
        month.flatMapLatest { shownMonth ->
            val start = shownMonth.atDay(1).atStartOfDay(clock.zone).toInstant()
            val end = shownMonth.plusMonths(1).atDay(1).atStartOfDay(clock.zone).toInstant()
            combine(calendarRepository.observeEvents(start, end), taskRepository.observeTasksDueBetween(start, end), ::MonthData)
                .onStart { emit(MonthData(emptyList(), emptyList(), loading = true)) }
                .catch { error -> emit(MonthData(emptyList(), emptyList(), error = error.message ?: "Couldn't load this month.")) }
        }
    }

    val uiState = combine(monthData, month, selectedDate, isSaving, operationError) { data, shownMonth, selected, saving, failure ->
        CalendarUiState(
            month = shownMonth,
            selectedDate = selected,
            events = data.events,
            tasks = data.tasks,
            agenda = buildAgenda(selected, data.tasks, data.events, clock.zone),
            markedDates = calendarMarkerDates(shownMonth, data.tasks, data.events, clock.zone),
            today = LocalDate.now(clock),
            isLoading = data.loading,
            isSaving = saving,
            errorMessage = failure ?: data.error,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CalendarUiState(month = month.value, selectedDate = selectedDate.value, today = LocalDate.now(clock)),
    )

    fun selectDate(date: LocalDate) {
        val selection = selectCalendarDate(date)
        selectedDate.value = selection.selectedDate
        if (month.value != selection.month) month.value = selection.month
    }

    fun navigateMonth(amount: Long) {
        val selection = navigateCalendarSelection(CalendarDateSelection(month.value, selectedDate.value), amount)
        month.value = selection.month
        selectedDate.value = selection.selectedDate
    }

    fun saveEvent(existing: CalendarEvent?, input: CalendarEventInput) {
        val title = input.title.trim()
        if (title.isBlank()) { operationError.value = "Add an event title to continue."; return }
        val start = input.startDate.atTime(input.startTime).atZone(clock.zone).toInstant()
        val end = input.endDate.atTime(input.endTime).atZone(clock.zone).toInstant()
        if (!isValidEventTime(start, end)) { operationError.value = "The end time must be after the start time."; return }
        val event = CalendarEvent(existing?.id ?: 0L, title, input.description.trim(), start, end, existing?.createdAt ?: clock.instant())
        viewModelScope.launch {
            isSaving.value = true
            operationError.value = null
            try {
                if (existing == null) calendarRepository.insertEvent(event) else calendarRepository.updateEvent(event)
                selectDate(input.startDate)
                effects.send(CalendarEffect.EventSaved)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { operationError.value = error.message ?: "Couldn't save the event." }
            finally { isSaving.value = false }
        }
    }

    fun deleteEvent(id: Long) = operation { calendarRepository.deleteEvent(id) }
    fun setTaskCompleted(taskId: Long, completed: Boolean) = operation { taskRepository.setTaskCompleted(taskId, completed) }
    fun clearError() { operationError.value = null }
    fun retry() { operationError.value = null; retrySignal.value++ }

    private fun operation(block: suspend () -> Any?) = viewModelScope.launch {
        operationError.value = null
        try { block() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { operationError.value = error.message ?: "Couldn't update your schedule." }
    }
}
