package com.lifeos.core.database

import android.content.Context
import androidx.room.Room
import com.lifeos.data.local.dao.CalendarEventDao
import com.lifeos.data.local.dao.HabitCompletionDao
import com.lifeos.data.local.dao.HabitDao
import com.lifeos.data.local.dao.ReminderDao
import com.lifeos.data.local.dao.TaskDao
import com.lifeos.data.local.db.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideTaskDao(database: AppDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideHabitDao(database: AppDatabase): HabitDao = database.habitDao()

    @Provides
    fun provideHabitCompletionDao(database: AppDatabase): HabitCompletionDao = database.habitCompletionDao()

    @Provides
    fun provideCalendarEventDao(database: AppDatabase): CalendarEventDao = database.calendarEventDao()

    @Provides
    fun provideReminderDao(database: AppDatabase): ReminderDao = database.reminderDao()
}
