package com.lifeos.core.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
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
import com.lifeos.data.local.dao.HabitDao
import com.lifeos.data.local.toDomain
import com.lifeos.domain.model.HabitFrequency
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HabitReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var habitDao: HabitDao
    @Inject lateinit var scheduler: HabitReminderAlarmScheduler
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != HabitReminderAlarmScheduler.ACTION_FIRE_HABIT_REMINDER) return
        val habitId = intent.getLongExtra(HabitReminderAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0) return
        val expectedEpochDay = intent.getLongExtra(HabitReminderAlarmScheduler.EXTRA_EXPECTED_EPOCH_DAY, Long.MIN_VALUE)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val habit = habitDao.getHabitById(habitId)?.toDomain()
                if (habit == null || !habit.isActive || habit.preferredReminderTime == null) {
                    scheduler.cancel(habitId)
                    return@launch
                }
                val now = clock.instant()
                val today = now.atZone(clock.zone).toLocalDate()
                val preferences = context.getSharedPreferences(HabitReminderAlarmScheduler.PREFERENCES, Context.MODE_PRIVATE)
                synchronized(deliveryLock) {
                    if (expectedEpochDay == today.toEpochDay() &&
                        today.dayOfWeek.let { habit.frequency == HabitFrequency.DAILY || it in habit.selectedDays } &&
                        preferences.getLong(deliveredKey(habitId), Long.MIN_VALUE) != expectedEpochDay
                    ) {
                        preferences.edit { putLong(deliveredKey(habitId), expectedEpochDay) }
                        showNotification(context, habitId, habit.name, habit.description)
                    }
                }
                scheduler.schedule(habit)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, habitId: Long, name: String, description: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                HabitReminderAlarmScheduler.CHANNEL_ID,
                HabitReminderAlarmScheduler.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { setDescription("Scheduled habit notifications") },
        )
        val content = PendingIntent.getActivity(
            context,
            HabitReminderAlarmScheduler.notificationId(habitId),
            Intent(context, MainActivity::class.java)
                .putExtra(HabitReminderAlarmScheduler.EXTRA_DESTINATION, "habits")
                .putExtra(HabitReminderAlarmScheduler.EXTRA_HABIT_ID, habitId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val message = description.ifBlank { "It's time for your habit." }
        val notification = Notification.Builder(context, HabitReminderAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time for $name")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(content)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
        manager.notify(HabitReminderAlarmScheduler.notificationId(habitId), notification)
    }

    private fun deliveredKey(id: Long) = "delivered_$id"

    companion object { private val deliveryLock = Any() }
}
