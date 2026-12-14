package com.lifeos.core.di

import com.lifeos.data.repository.CalendarRepositoryImpl
import com.lifeos.data.repository.HabitRepositoryImpl
import com.lifeos.data.repository.ReminderRepositoryImpl
import com.lifeos.data.repository.TaskRepositoryImpl
import com.lifeos.core.reminders.ReminderAlarmScheduler
import com.lifeos.core.reminders.ReminderAlarmScheduling
import com.lifeos.domain.repository.CalendarRepository
import com.lifeos.domain.repository.HabitRepository
import com.lifeos.domain.repository.ReminderRepository
import com.lifeos.domain.repository.TaskRepository
import dagger.Module
import dagger.Provides
import dagger.Binds
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindTaskRepository(implementation: TaskRepositoryImpl): TaskRepository

    @Binds
    @Singleton
    abstract fun bindHabitRepository(implementation: HabitRepositoryImpl): HabitRepository

    @Binds
    @Singleton
    abstract fun bindCalendarRepository(implementation: CalendarRepositoryImpl): CalendarRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(implementation: ReminderRepositoryImpl): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindReminderAlarmScheduler(implementation: ReminderAlarmScheduler): ReminderAlarmScheduling

    companion object {
        @Provides
        @Singleton
        fun provideClock(): Clock = Clock.systemDefaultZone()
    }
}
