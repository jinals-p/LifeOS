package com.lifeos.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import androidx.core.net.toUri
import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.data.local.toDomain
import com.lifeos.domain.model.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.ConcurrentHashMap

@Singleton
class ReminderAlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reminderDao: ReminderDao,
    private val clock: Clock,
) : ReminderAlarmScheduling {
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun schedule(reminder: Reminder) {
        cancel(reminder.id)
        if (!reminder.isEnabled || reminder.reminderTime <= clock.instant()) return
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit { remove(deliveredKey(reminder.id)) }
        ReminderDeliveryGate.reset(reminder.id)
        val pendingIntent = broadcastPendingIntent(reminder.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val triggerAt = reminder.reminderTime.toEpochMilli()
        if (alarmPrecision(canScheduleExactAlarms()) == ReminderAlarmPrecision.EXACT) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    override fun cancel(reminderId: Long) {
        val pendingIntent = broadcastPendingIntent(reminderId, PendingIntent.FLAG_NO_CREATE)
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        context.getSystemService(NotificationManager::class.java).cancel(notificationId(reminderId))
    }

    override fun canScheduleExactAlarms(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExactAlarms()) {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData("package:${context.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    override suspend fun rescheduleEnabledReminders() {
        reminderDao.getEnabledReminders(clock.instant()).forEach { schedule(it.toDomain()) }
    }

    private fun broadcastPendingIntent(reminderId: Long, mode: Int): PendingIntent? {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .setAction(ACTION_FIRE_REMINDER)
            .putExtra(EXTRA_REMINDER_ID, reminderId)
        val flags = mode or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, notificationId(reminderId), intent, flags)
    }

    private fun deliveredKey(id: Long) = "delivered_$id"

    companion object {
        const val ACTION_FIRE_REMINDER = "com.lifeos.action.FIRE_REMINDER"
        const val EXTRA_REMINDER_ID = "com.lifeos.extra.REMINDER_ID"
        const val EXTRA_DESTINATION = "com.lifeos.extra.DESTINATION"
        const val EXTRA_RELATED_ID = "com.lifeos.extra.RELATED_ID"
        const val NOTIFICATION_CHANNEL_ID = "lifeos_reminders"
        const val NOTIFICATION_CHANNEL_NAME = "LifeOS reminders"
        const val PREFERENCES = "lifeos_delivered_reminders"

        fun notificationId(reminderId: Long): Int = Math.floorMod(reminderId, Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
    }
}

interface ReminderAlarmScheduling {
    fun schedule(reminder: Reminder)
    fun cancel(reminderId: Long)
    fun canScheduleExactAlarms(): Boolean
    fun openExactAlarmSettings()
    suspend fun rescheduleEnabledReminders()
}

enum class ReminderAlarmPrecision { EXACT, INEXACT }

fun alarmPrecision(exactAlarmAvailable: Boolean): ReminderAlarmPrecision =
    if (exactAlarmAvailable) ReminderAlarmPrecision.EXACT else ReminderAlarmPrecision.INEXACT

fun isFutureReminderTime(reminderTime: Instant, now: Instant): Boolean = reminderTime > now

object ReminderDeliveryGate {
    private val deliveredIds = ConcurrentHashMap.newKeySet<Long>()
    fun claim(reminderId: Long): Boolean = deliveredIds.add(reminderId)
    fun reset(reminderId: Long) { deliveredIds.remove(reminderId) }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderStartupEntryPoint {
    fun reminderScheduler(): ReminderAlarmScheduler
    fun habitReminderAlarmScheduler(): HabitReminderAlarmScheduler
}
