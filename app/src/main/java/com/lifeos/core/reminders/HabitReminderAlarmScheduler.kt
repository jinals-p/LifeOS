package com.lifeos.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import com.lifeos.data.local.dao.HabitDao
import com.lifeos.data.local.toDomain
import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitFrequency
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HabitReminderAlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val habitDao: HabitDao,
    private val clock: Clock,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(habit: Habit) {
        cancelAlarm(habit.id)
        if (habit.id <= 0 || !habit.isActive || habit.preferredReminderTime == null) return
        val next = nextHabitReminder(habit, clock.instant(), clock.zone) ?: return
        val pendingIntent = pendingIntent(habit.id, next.date.toEpochDay(), PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit { remove(deliveredKey(habit.id)) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.instant.toEpochMilli(), pendingIntent)
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.instant.toEpochMilli(), pendingIntent)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.instant.toEpochMilli(), pendingIntent)
        }
    }

    fun cancel(habitId: Long) {
        if (habitId <= 0) return
        cancelAlarm(habitId)
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit { remove(deliveredKey(habitId)) }
        context.getSystemService(android.app.NotificationManager::class.java).cancel(notificationId(habitId))
    }

    private fun cancelAlarm(habitId: Long) {
        pendingIntent(habitId, 0L, PendingIntent.FLAG_NO_CREATE)?.let { pendingIntent ->
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    suspend fun rescheduleActiveHabits() {
        habitDao.getActiveHabitsWithReminders().forEach { schedule(it.toDomain()) }
    }

    private fun pendingIntent(habitId: Long, expectedEpochDay: Long, flags: Int): PendingIntent? {
        val intent = Intent(context, HabitReminderReceiver::class.java)
            .setAction(ACTION_FIRE_HABIT_REMINDER)
            .putExtra(EXTRA_HABIT_ID, habitId)
            .putExtra(EXTRA_EXPECTED_EPOCH_DAY, expectedEpochDay)
        return PendingIntent.getBroadcast(
            context,
            notificationId(habitId),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun deliveredKey(id: Long) = "delivered_$id"

    companion object {
        const val ACTION_FIRE_HABIT_REMINDER = "com.lifeos.action.FIRE_HABIT_REMINDER"
        const val EXTRA_HABIT_ID = "com.lifeos.extra.HABIT_ID"
        const val EXTRA_EXPECTED_EPOCH_DAY = "com.lifeos.extra.HABIT_EXPECTED_EPOCH_DAY"
        const val EXTRA_DESTINATION = "com.lifeos.extra.DESTINATION"
        const val PREFERENCES = "lifeos_delivered_habit_reminders"
        const val CHANNEL_ID = "lifeos_habits"
        const val CHANNEL_NAME = "Habit reminders"

        fun notificationId(habitId: Long): Int = (habitId.hashCode() xor 0x40000000).coerceAtLeast(1)
    }
}

data class HabitReminderOccurrence(val date: LocalDate, val instant: Instant)

fun nextHabitReminder(habit: Habit, now: Instant, zone: ZoneId): HabitReminderOccurrence? {
    val time = habit.preferredReminderTime ?: return null
    if (!habit.isActive) return null
    val today = now.atZone(zone).toLocalDate()
    val firstDate = maxOf(today, habit.createdAt.atZone(zone).toLocalDate())
    for (offset in 0L..7L) {
        val date = firstDate.plusDays(offset)
        val scheduled = habit.frequency == HabitFrequency.DAILY || date.dayOfWeek in habit.selectedDays
        if (!scheduled) continue
        val candidate = date.atTime(time).atZone(zone).toInstant()
        if (candidate > now) return HabitReminderOccurrence(date, candidate)
    }
    return null
}
