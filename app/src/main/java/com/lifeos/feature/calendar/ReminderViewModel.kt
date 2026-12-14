package com.lifeos.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.core.reminders.ReminderAlarmScheduling
import com.lifeos.core.reminders.isFutureReminderTime
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.model.ReminderRelatedType
import com.lifeos.domain.repository.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReminderEditorInput(
    val title: String,
    val description: String,
    val reminderTime: Instant,
    val relatedType: ReminderRelatedType,
    val relatedId: Long?,
)

data class ReminderUiState(
    val reminders: List<Reminder> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val exactAlarmAvailable: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderAlarmScheduling,
    private val clock: Clock,
) : ViewModel() {
    private val isSaving = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private val info = MutableStateFlow<String?>(null)
    private val exactAlarm = MutableStateFlow(scheduler.canScheduleExactAlarms())
    private val retrySignal = MutableStateFlow(0)
    private val savedEvents = Channel<Unit>(Channel.BUFFERED)
    val reminderSaved = savedEvents.receiveAsFlow()

    private val reminderFeed = retrySignal.flatMapLatest {
        repository.observeReminders()
            .catch { cause -> error.value = cause.message ?: "Couldn't load reminders."; emit(emptyList()) }
    }

    private val reminderState = combine(reminderFeed, isSaving, error, info) { reminders, saving, failure, message ->
        ReminderUiState(
            reminders = reminders,
            isLoading = false,
            isSaving = saving,
            errorMessage = failure,
            infoMessage = message,
        )
    }
    val uiState = combine(reminderState, exactAlarm) { state, exactAvailable -> state.copy(exactAlarmAvailable = exactAvailable) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReminderUiState(exactAlarmAvailable = exactAlarm.value))

    fun saveReminder(existing: Reminder?, input: ReminderEditorInput) {
        val title = input.title.trim()
        if (title.isBlank()) { error.value = "Add a reminder title to continue."; return }
        if (!isFutureReminderTime(input.reminderTime, clock.instant())) { error.value = "Choose a reminder time in the future."; return }
        val reminder = Reminder(
            id = existing?.id ?: 0,
            title = title,
            description = input.description.trim(),
            reminderTime = input.reminderTime,
            relatedType = input.relatedType,
            relatedId = if (input.relatedType == ReminderRelatedType.NONE) null else input.relatedId,
            isEnabled = existing?.isEnabled ?: true,
            createdAt = existing?.createdAt ?: clock.instant(),
        )
        viewModelScope.launch {
            isSaving.value = true
            error.value = null
            info.value = null
            try {
                if (existing == null) {
                    val id = repository.insertReminder(reminder)
                    scheduler.schedule(reminder.copy(id = id))
                } else if (repository.updateReminder(reminder)) {
                    scheduler.schedule(reminder)
                }
                if (!scheduler.canScheduleExactAlarms()) info.value = "Android may delay this reminder while the device is idle. You can optionally enable precise alarms in Settings."
                savedEvents.send(Unit)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (cause: Exception) { error.value = cause.message ?: "Couldn't save the reminder." }
            finally { isSaving.value = false }
        }
    }

    fun deleteReminder(reminderId: Long) = operation {
        if (repository.deleteReminder(reminderId)) scheduler.cancel(reminderId)
    }

    fun setEnabled(reminder: Reminder, enabled: Boolean) = operation {
        if (enabled && !isFutureReminderTime(reminder.reminderTime, clock.instant())) {
            throw IllegalArgumentException("Choose a future time before enabling this reminder.")
        }
        if (repository.setReminderEnabled(reminder.id, enabled)) {
            if (enabled) scheduler.schedule(reminder.copy(isEnabled = true)) else scheduler.cancel(reminder.id)
        }
    }

    fun openExactAlarmSettings() = scheduler.openExactAlarmSettings()
    fun refreshExactAlarmAvailability() { exactAlarm.value = scheduler.canScheduleExactAlarms() }
    fun setNotificationDeniedInfo() { info.value = "Reminder saved. Allow notifications for LifeOS in system settings to see alerts." }
    fun clearMessages() { error.value = null; info.value = null }
    fun retry() { error.value = null; retrySignal.value++ }

    private fun operation(block: suspend () -> Unit) = viewModelScope.launch {
        error.value = null
        try { block() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (cause: Exception) { error.value = cause.message ?: "Couldn't update the reminder." }
    }
}
