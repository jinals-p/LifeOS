package com.lifeos.feature.calendar

import com.lifeos.TestMainDispatcherRule
import com.lifeos.core.reminders.ReminderAlarmScheduling
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.repository.ReminderRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReminderViewModelTest {
    @get:Rule val mainDispatcherRule = TestMainDispatcherRule()

    @Test
    fun createEditDisableEnableAndDeleteSchedulesOrCancelsAlarm() = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-12-14T08:00:00Z"), ZoneOffset.UTC)
        val repository = FakeReminderRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = ReminderViewModel(repository, scheduler, clock)
        val collector = launch { viewModel.uiState.collect {} }
        val time = clock.instant().plusSeconds(3600)

        viewModel.saveReminder(null, ReminderEditorInput("Call", "Dentist", time, com.lifeos.domain.model.ReminderRelatedType.NONE, null))
        withTimeout(5_000) { viewModel.reminderSaved.first() }
        val inserted = repository.rows.value.single()
        assertEquals("Call", inserted.title)
        assertEquals(listOf(inserted.id), scheduler.scheduled.map(Reminder::id))

        viewModel.saveReminder(inserted, ReminderEditorInput("Call clinic", "At 2 PM", time.plusSeconds(60), inserted.relatedType, null))
        withTimeout(5_000) { viewModel.reminderSaved.first() }
        assertEquals("Call clinic", repository.rows.value.single().title)
        assertEquals(time.plusSeconds(60), scheduler.scheduled.last().reminderTime)

        viewModel.setEnabled(repository.rows.value.single(), false)
        withTimeout(5_000) { viewModel.uiState.first { it.reminders.singleOrNull()?.isEnabled == false } }
        assertEquals(inserted.id, scheduler.cancelled.last())

        viewModel.setEnabled(repository.rows.value.single(), true)
        withTimeout(5_000) { viewModel.uiState.first { it.reminders.singleOrNull()?.isEnabled == true } }
        assertEquals(inserted.id, scheduler.scheduled.last().id)

        viewModel.deleteReminder(inserted.id)
        withTimeout(5_000) { viewModel.uiState.first { it.reminders.isEmpty() } }
        assertTrue(repository.rows.value.isEmpty())
        assertEquals(inserted.id, scheduler.cancelled.last())
        assertFalse(scheduler.scheduled.isEmpty())
        collector.cancel()
    }

    private class FakeReminderRepository : ReminderRepository {
        val rows = MutableStateFlow<List<Reminder>>(emptyList())
        private var nextId = 1L
        override fun observeReminders(): Flow<List<Reminder>> = rows
        override suspend fun insertReminder(reminder: Reminder): Long {
            val id = nextId++
            rows.value = rows.value + reminder.copy(id = id)
            return id
        }
        override suspend fun updateReminder(reminder: Reminder): Boolean {
            if (rows.value.none { it.id == reminder.id }) return false
            rows.value = rows.value.map { if (it.id == reminder.id) reminder else it }
            return true
        }
        override suspend fun deleteReminder(reminderId: Long): Boolean {
            val size = rows.value.size
            rows.value = rows.value.filterNot { it.id == reminderId }
            return rows.value.size < size
        }
        override suspend fun setReminderEnabled(reminderId: Long, enabled: Boolean): Boolean {
            val reminder = rows.value.firstOrNull { it.id == reminderId } ?: return false
            return updateReminder(reminder.copy(isEnabled = enabled))
        }
    }

    private class FakeReminderScheduler : ReminderAlarmScheduling {
        val scheduled = mutableListOf<Reminder>()
        val cancelled = mutableListOf<Long>()
        override fun schedule(reminder: Reminder) { scheduled += reminder }
        override fun cancel(reminderId: Long) { cancelled += reminderId }
        override fun canScheduleExactAlarms() = true
        override fun openExactAlarmSettings() = Unit
        override suspend fun rescheduleEnabledReminders() = Unit
    }
}
