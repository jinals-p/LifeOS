package com.lifeos.data.repository

import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.data.local.entity.ReminderEntity
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.model.ReminderRelatedType
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderRepositoryImplTest {
    private val dao = FakeReminderDao()
    private val repository = ReminderRepositoryImpl(dao)

    @Test
    fun createUpdateToggleAndDeleteReminder() = runBlocking {
        val due = Instant.parse("2026-12-14T10:00:00Z")
        val id = repository.insertReminder(Reminder(title = "Call", reminderTime = due))
        assertEquals("Call", repository.observeReminders().first().single().title)
        val saved = repository.observeReminders().first().single()
        assertTrue(repository.updateReminder(saved.copy(title = "Call clinic")))
        assertEquals("Call clinic", repository.observeReminders().first().single().title)
        assertTrue(repository.setReminderEnabled(id, false))
        assertFalse(repository.observeReminders().first().single().isEnabled)
        assertTrue(repository.deleteReminder(id))
        assertTrue(repository.observeReminders().first().isEmpty())
    }

    private class FakeReminderDao : ReminderDao {
        private val rows = MutableStateFlow<List<ReminderEntity>>(emptyList())
        private var nextId = 1L
        override fun observeReminders(): Flow<List<ReminderEntity>> = rows
        override fun observeEnabledReminders(fromTime: Instant): Flow<List<ReminderEntity>> =
            rows.map { it.filter { row -> row.isEnabled && row.reminderTime >= fromTime } }
        override suspend fun getReminderById(reminderId: Long) = rows.value.firstOrNull { it.id == reminderId }
        override suspend fun getEnabledReminders(fromTime: Instant) = rows.value.filter { it.isEnabled && it.reminderTime >= fromTime }
        override suspend fun insertReminder(reminder: ReminderEntity): Long {
            val id = nextId++
            rows.value = rows.value + reminder.copy(id = id)
            return id
        }
        override suspend fun updateReminder(reminder: ReminderEntity): Int {
            if (rows.value.none { it.id == reminder.id }) return 0
            rows.value = rows.value.map { if (it.id == reminder.id) reminder else it }
            return 1
        }
        override suspend fun deleteReminder(reminderId: Long): Int {
            val size = rows.value.size
            rows.value = rows.value.filterNot { it.id == reminderId }
            return size - rows.value.size
        }
        override suspend fun setEnabled(reminderId: Long, enabled: Boolean): Int {
            val reminder = getReminderById(reminderId) ?: return 0
            return updateReminder(reminder.copy(isEnabled = enabled))
        }
    }
}
