package com.lifeos.feature.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.core.reminders.HabitReminderAlarmScheduler
import com.lifeos.domain.habit.HabitRate
import com.lifeos.domain.habit.HabitStreak
import com.lifeos.domain.habit.calculateHabitRate
import com.lifeos.domain.habit.calculateStreak
import com.lifeos.domain.habit.isScheduledOn
import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitCompletion
import com.lifeos.domain.model.HabitFrequency
import com.lifeos.domain.repository.HabitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitEditorInput(
    val name: String,
    val description: String,
    val frequency: HabitFrequency,
    val selectedDays: Set<DayOfWeek>,
    val preferredReminderTime: LocalTime?,
)

data class HabitDayStatus(val date: LocalDate, val isScheduled: Boolean, val isCompleted: Boolean)

data class HabitCardState(
    val habit: Habit,
    val isScheduledToday: Boolean,
    val isCompletedToday: Boolean,
    val streak: HabitStreak,
    val weeklyCompleted: Int,
    val weeklyScheduled: Int,
    val weeklyDays: List<HabitDayStatus>,
)

data class HabitsUiState(
    val cards: List<HabitCardState> = emptyList(),
    val inactiveHabits: List<Habit> = emptyList(),
    val totalActive: Int = 0,
    val completedToday: Int = 0,
    val remainingToday: Int = 0,
    val dailyRate: HabitRate = HabitRate(0, 0),
    val weeklyRate: HabitRate = HabitRate(0, 0),
    val monthlyRate: HabitRate = HabitRate(0, 0),
    val longestStreak: Int = 0,
    val historyHabitId: Long? = null,
    val historyMonth: LocalDate = LocalDate.now(),
    val historyDays: List<HabitDayStatus> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

private data class HabitFeed(val habits: List<Habit>, val completions: List<HabitCompletion>)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val repository: HabitRepository,
    private val clock: Clock,
    private val reminderScheduler: HabitReminderAlarmScheduler,
) : ViewModel() {
    private val isSaving = MutableStateFlow(false)
    private val operationError = MutableStateFlow<String?>(null)
    private val historyHabitId = MutableStateFlow<Long?>(null)
    private val historyMonth = MutableStateFlow(LocalDate.now(clock).withDayOfMonth(1))
    private val savedEvents = Channel<Unit>(Channel.BUFFERED)
    val habitSaved = savedEvents.receiveAsFlow()

    private val retrySignal = MutableStateFlow(0)
    private val selection = combine(historyHabitId, historyMonth) { id, month -> id to month }
    private val feed = retrySignal.flatMapLatest {
        val data = combine(repository.observeAllHabits(), repository.observeAllCompletionHistory(), ::HabitFeed)
        combine(data, selection) { value, selected -> buildState(value, clock, selected.first, selected.second) }
            .onStart { emit(HabitsUiState(isLoading = true, historyMonth = historyMonth.value)) }
            .catch { error -> emit(HabitsUiState(isLoading = false, errorMessage = error.message ?: "Couldn't load habits.")) }
    }

    val uiState = combine(feed, isSaving, operationError) { state, saving, failure ->
        state.copy(isSaving = saving, errorMessage = failure ?: state.errorMessage)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState(historyMonth = historyMonth.value))

    fun saveHabit(existing: Habit?, input: HabitEditorInput) {
        val name = input.name.trim()
        if (name.isBlank()) { operationError.value = "Add a habit name to continue."; return }
        if (input.frequency == HabitFrequency.SELECTED_DAYS && input.selectedDays.isEmpty()) {
            operationError.value = "Choose at least one weekday."; return
        }
        val habit = Habit(
            id = existing?.id ?: 0,
            name = name,
            description = input.description.trim(),
            frequency = input.frequency,
            selectedDays = if (input.frequency == HabitFrequency.DAILY) emptySet() else input.selectedDays,
            createdAt = existing?.createdAt ?: clock.instant(),
            isActive = existing?.isActive ?: true,
            preferredReminderTime = input.preferredReminderTime,
        )
        viewModelScope.launch {
            isSaving.value = true
            operationError.value = null
            try {
                val savedHabit = if (existing == null) {
                    habit.copy(id = repository.insertHabit(habit))
                } else {
                    repository.updateHabit(habit)
                    habit
                }
                try {
                    syncReminder(savedHabit)
                } catch (error: Exception) {
                    operationError.value = "Habit saved, but its reminder couldn't be scheduled. Try editing it again."
                }
                savedEvents.send(Unit)
            }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { operationError.value = error.message ?: "Couldn't save this habit." }
            finally { isSaving.value = false }
        }
    }

    fun setActive(habit: Habit, active: Boolean) = launchOperation {
        val updated = habit.copy(isActive = active)
        if (repository.updateHabit(updated)) syncReminder(updated)
    }

    fun deleteHabit(id: Long) = launchOperation {
        if (repository.deleteHabit(id)) reminderScheduler.cancel(id)
    }

    fun setCompleted(habitId: Long, completed: Boolean) = launchOperation {
        repository.setCompletion(habitId, LocalDate.now(clock), completed)
    }

    fun selectHistoryHabit(id: Long?) { historyHabitId.value = id }
    fun changeHistoryMonth(month: LocalDate) { historyMonth.value = month.withDayOfMonth(1) }
    fun dismissError() { operationError.value = null }
    fun retry() { operationError.value = null; retrySignal.value += 1 }

    private fun syncReminder(habit: Habit) {
        if (habit.isActive && habit.preferredReminderTime != null) reminderScheduler.schedule(habit)
        else reminderScheduler.cancel(habit.id)
    }

    private fun launchOperation(block: suspend () -> Any?) = viewModelScope.launch {
        operationError.value = null
        try { block() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { operationError.value = error.message ?: "Couldn't update habits." }
    }
}

private fun buildState(feed: HabitFeed, clock: Clock, selectedId: Long?, month: LocalDate): HabitsUiState {
    val today = LocalDate.now(clock)
    val active = feed.habits.filter(Habit::isActive)
    val completionMap = feed.completions.asSequence().filter(HabitCompletion::isCompleted)
        .groupBy(HabitCompletion::habitId) { it.completionDate }.mapValues { (_, dates) -> dates.toSet() }
    val cards = active.map { habit ->
        val history = completionMap[habit.id].orEmpty()
        val streak = habit.calculateStreak(history, today)
        val weekStart = today.minusDays(6)
        val createdDate = habit.createdAt.atZone(clock.zone).toLocalDate()
        val weekDays = (0L..6L).map { weekStart.plusDays(it) }.map { date ->
            HabitDayStatus(date, habit.isScheduledOn(date) && date >= createdDate, date in history)
        }
        val expectedWeek = weekDays.filter { it.isScheduled && it.date >= createdDate }
        HabitCardState(habit, habit.isScheduledOn(today), today in history, streak,
            expectedWeek.count { it.isCompleted }, expectedWeek.size, weekDays)
    }
    val scheduledToday = active.filter { it.isScheduledOn(today) }
    val first = month.withDayOfMonth(1)
    val last = minOf(month.withDayOfMonth(month.lengthOfMonth()), today)
    val historyHabit = feed.habits.firstOrNull { it.id == selectedId }
    val historyDates = completionMap[historyHabit?.id].orEmpty()
    val historyDays = if (last < first) emptyList() else (1..last.dayOfMonth).map { day ->
        val date = first.withDayOfMonth(day)
        val createdDate = historyHabit?.createdAt?.atZone(clock.zone)?.toLocalDate()
        HabitDayStatus(date, historyHabit?.isScheduledOn(date) == true && createdDate != null && date >= createdDate, date in historyDates)
    }
    val weekly = calculateHabitRate(active, completionMap, today.minusDays(6), today, clock.zone)
    val monthly = calculateHabitRate(active, completionMap, today.withDayOfMonth(1), today, clock.zone)
    return HabitsUiState(
        cards = cards,
        inactiveHabits = feed.habits.filterNot(Habit::isActive),
        totalActive = active.size,
        completedToday = scheduledToday.count { today in completionMap[it.id].orEmpty() },
        remainingToday = scheduledToday.count { today !in completionMap[it.id].orEmpty() },
        dailyRate = calculateHabitRate(active, completionMap, today, today, clock.zone),
        weeklyRate = weekly,
        monthlyRate = monthly,
        longestStreak = cards.maxOfOrNull { it.streak.longest } ?: 0,
        historyHabitId = selectedId,
        historyMonth = month,
        historyDays = historyDays,
        isLoading = false,
    )
}
