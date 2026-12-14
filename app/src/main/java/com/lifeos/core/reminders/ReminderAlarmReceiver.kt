package com.lifeos.core.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.lifeos.MainActivity
import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.data.local.toDomain
import com.lifeos.domain.model.ReminderRelatedType
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var reminderDao: ReminderDao
    @Inject lateinit var scheduler: ReminderAlarmScheduler
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val preferences = context.getSharedPreferences(ReminderAlarmScheduler.PREFERENCES, Context.MODE_PRIVATE)
                if (preferences.getBoolean(deliveredKey(reminderId), false)) return@launch
                val reminderEntity = reminderDao.getReminderById(reminderId) ?: return@launch
                val reminder = reminderEntity.toDomain()
                if (!reminder.isEnabled) return@launch
                if (reminder.reminderTime > clock.instant()) {
                    scheduler.schedule(reminder)
                    return@launch
                }
                synchronized(deliveryLock) {
                    if (preferences.getBoolean(deliveredKey(reminderId), false) || !ReminderDeliveryGate.claim(reminderId)) return@synchronized
                    preferences.edit { putBoolean(deliveredKey(reminderId), true) }
                    showNotification(context, reminderId, reminder.relatedId ?: reminderId, reminder.title, reminder.description, reminder.relatedType)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, id: Long, relatedId: Long, title: String, description: String, type: ReminderRelatedType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            android.app.NotificationChannel(
                ReminderAlarmScheduler.NOTIFICATION_CHANNEL_ID,
                ReminderAlarmScheduler.NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { setDescription("Scheduled personal reminders") },
        )
        val destination = when (type) {
            ReminderRelatedType.TASK -> "tasks"
            ReminderRelatedType.CALENDAR_EVENT, ReminderRelatedType.NONE, ReminderRelatedType.HABIT -> "calendar"
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            ReminderAlarmScheduler.notificationId(id),
            Intent(context, MainActivity::class.java)
                .putExtra(ReminderAlarmScheduler.EXTRA_DESTINATION, destination)
                .putExtra(ReminderAlarmScheduler.EXTRA_RELATED_ID, relatedId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, ReminderAlarmScheduler.NOTIFICATION_CHANNEL_ID)
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(description.takeIf(String::isNotBlank) ?: "It's time for your reminder")
            .setStyle(Notification.BigTextStyle().bigText(description.takeIf(String::isNotBlank) ?: "It's time for your reminder"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
        manager.notify(ReminderAlarmScheduler.notificationId(id), notification)
    }

    companion object {
        private val deliveryLock = Any()
        private fun deliveredKey(id: Long) = "delivered_$id"
    }
}

@AndroidEntryPoint
class ReminderBootReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderAlarmScheduler
    @Inject lateinit var habitScheduler: HabitReminderAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
            )
        ) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                scheduler.rescheduleEnabledReminders()
                habitScheduler.rescheduleActiveHabits()
            }
            finally { pendingResult.finish() }
        }
    }
}
