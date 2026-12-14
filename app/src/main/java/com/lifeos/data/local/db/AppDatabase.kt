package com.lifeos.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lifeos.data.local.dao.CalendarEventDao
import com.lifeos.data.local.dao.HabitCompletionDao
import com.lifeos.data.local.dao.HabitDao
import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.data.local.dao.TaskDao
import com.lifeos.data.local.entity.CalendarEventEntity
import com.lifeos.data.local.entity.HabitCompletionEntity
import com.lifeos.data.local.entity.HabitEntity
import com.lifeos.data.local.entity.ReminderEntity
import com.lifeos.data.local.entity.TaskEntity

@Database(
    entities = [
        TaskEntity::class,
        HabitEntity::class,
        HabitCompletionEntity::class,
        CalendarEventEntity::class,
        ReminderEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun habitCompletionDao(): HabitCompletionDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun reminderDao(): ReminderDao

    /** Atomically validates the parent habit and records its daily completion. */
    suspend fun recordHabitCompletion(completion: HabitCompletionEntity): Long = withTransaction {
        val habit = habitDao().getHabitById(completion.habitId)
            ?: throw IllegalArgumentException("Habit ${completion.habitId} does not exist")
        check(habit.isActive) { "Inactive habits cannot be completed" }
        habitCompletionDao().recordCompletion(completion)
    }

    companion object {
        const val DATABASE_NAME = "lifeos_database"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN preferredReminderTime TEXT")
            }
        }
    }
}
