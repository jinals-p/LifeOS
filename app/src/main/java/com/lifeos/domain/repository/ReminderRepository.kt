package com.lifeos.domain.repository

import com.lifeos.domain.model.Reminder
import kotlinx.coroutines.flow.Flow

interface ReminderRepository {
    fun observeReminders(): Flow<List<Reminder>>
    suspend fun insertReminder(reminder: Reminder): Long
    suspend fun updateReminder(reminder: Reminder): Boolean
    suspend fun deleteReminder(reminderId: Long): Boolean
    suspend fun setReminderEnabled(reminderId: Long, enabled: Boolean): Boolean
}
