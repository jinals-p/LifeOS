package com.lifeos.data.repository

import com.lifeos.data.local.toDomain
import com.lifeos.data.local.toEntity
import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.repository.ReminderRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class ReminderRepositoryImpl @Inject constructor(private val reminderDao: ReminderDao) : ReminderRepository {
    override fun observeReminders(): Flow<List<Reminder>> = reminderDao.observeReminders().map { list -> list.map { it.toDomain() } }

    override suspend fun insertReminder(reminder: Reminder): Long = databaseOperation { reminderDao.insertReminder(reminder.toEntity()) }

    override suspend fun updateReminder(reminder: Reminder): Boolean = databaseOperation { reminderDao.updateReminder(reminder.toEntity()) > 0 }

    override suspend fun deleteReminder(reminderId: Long): Boolean = databaseOperation { reminderDao.deleteReminder(reminderId) > 0 }

    override suspend fun setReminderEnabled(reminderId: Long, enabled: Boolean): Boolean = databaseOperation {
        reminderDao.setEnabled(reminderId, enabled) > 0
    }
}
