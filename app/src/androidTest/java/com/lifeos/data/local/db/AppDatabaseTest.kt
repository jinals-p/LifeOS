package com.lifeos.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifeos.data.local.entity.HabitCompletionEntity
import com.lifeos.data.local.entity.HabitEntity
import com.lifeos.data.local.entity.TaskEntity
import com.lifeos.data.local.entity.CalendarEventEntity
import com.lifeos.data.local.entity.ReminderEntity
import com.lifeos.domain.model.HabitFrequency
import com.lifeos.domain.model.ReminderRelatedType
import com.lifeos.domain.model.TaskPriority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun taskDateRangeIsStartInclusiveAndEndExclusive() = runBlocking {
        val start = Instant.parse("2026-12-14T00:00:00Z")
        val end = Instant.parse("2026-12-15T00:00:00Z")
        database.taskDao().insertTask(task("Before", start.minusMillis(1)))
        database.taskDao().insertTask(task("Today", start))
        database.taskDao().insertTask(task("Next day", end))

        val today = database.taskDao().observeTasksDueBetween(start, end).first()

        assertEquals(listOf("Today"), today.map(TaskEntity::title))
    }

    @Test
    fun repeatedHabitCompletionForSameDateReplacesInsteadOfDuplicating() = runBlocking {
        val habitId = database.habitDao().insertHabit(
            HabitEntity(
                name = "Walk",
                description = "",
                frequency = HabitFrequency.DAILY,
                selectedDays = emptySet(),
                createdAt = Instant.parse("2026-12-14T00:00:00Z"),
                isActive = true,
            ),
        )
        val date = LocalDate.of(2026, 12, 14)
        database.recordHabitCompletion(HabitCompletionEntity(habitId = habitId, completionDate = date, isCompleted = true))
        database.recordHabitCompletion(HabitCompletionEntity(habitId = habitId, completionDate = date, isCompleted = false))

        val history = database.habitCompletionDao().observeCompletionHistory(habitId).first()

        assertEquals(1, history.size)
        assertEquals(false, history.single().isCompleted)
    }

    @Test
    fun deletingHabitCascadesToCompletionHistory() = runBlocking {
        val habitId = database.habitDao().insertHabit(
            HabitEntity(
                name = "Stretch",
                description = "",
                frequency = HabitFrequency.DAILY,
                selectedDays = emptySet(),
                createdAt = Instant.parse("2026-12-14T00:00:00Z"),
                isActive = true,
            ),
        )
        database.recordHabitCompletion(
            HabitCompletionEntity(habitId = habitId, completionDate = LocalDate.of(2026, 12, 14), isCompleted = true),
        )

        database.habitDao().deleteHabit(habitId)

        assertEquals(0, database.habitCompletionDao().observeCompletionHistory(habitId).first().size)
    }

    @Test
    fun habitCanBeEditedDeactivatedAndReactivated() = runBlocking {
        val id = database.habitDao().insertHabit(
            HabitEntity(
                name = "Read",
                description = "",
                frequency = HabitFrequency.DAILY,
                selectedDays = emptySet(),
                createdAt = Instant.parse("2026-12-14T00:00:00Z"),
                isActive = true,
            ),
        )
        val saved = database.habitDao().getHabitById(id)!!
        assertEquals(1, database.habitDao().updateHabit(saved.copy(name = "Read 20 minutes", preferredReminderTime = LocalTime.of(20, 0))))
        assertEquals("Read 20 minutes", database.habitDao().getHabitById(id)?.name)
        assertEquals(LocalTime.of(20, 0), database.habitDao().getHabitById(id)?.preferredReminderTime)

        database.habitDao().updateHabit(saved.copy(isActive = false))
        assertEquals(0, database.habitDao().observeActiveHabits().first().size)
        assertEquals(1, database.habitDao().observeAllHabits().first().size)
        database.habitDao().updateHabit(saved.copy(isActive = true))
        assertEquals(1, database.habitDao().observeActiveHabits().first().size)
    }

    @Test
    fun calendarEventsAndRemindersPersistThroughDaoOperations() = runBlocking {
        val start = Instant.parse("2026-12-14T10:00:00Z")
        val eventId = database.calendarEventDao().insertEvent(
            CalendarEventEntity(title = "Design review", description = "", startTime = start, endTime = start.plusSeconds(3600), createdAt = start),
        )
        assertEquals("Design review", database.calendarEventDao().observeEventsInRange(start, start.plusSeconds(7200)).first().single().title)
        val event = database.calendarEventDao().getEventById(eventId)!!
        database.calendarEventDao().updateEvent(event.copy(title = "Product review"))
        assertEquals("Product review", database.calendarEventDao().getEventById(eventId)?.title)
        database.calendarEventDao().deleteEvent(eventId)
        assertEquals(0, database.calendarEventDao().observeEventsInRange(start, start.plusSeconds(7200)).first().size)

        val reminderId = database.reminderDao().insertReminder(
            ReminderEntity(
                title = "Call dentist", description = "", reminderTime = start,
                relatedType = ReminderRelatedType.NONE, relatedId = null, isEnabled = true, createdAt = start,
            ),
        )
        database.reminderDao().setEnabled(reminderId, false)
        assertEquals(false, database.reminderDao().getReminderById(reminderId)?.isEnabled)
        database.reminderDao().deleteReminder(reminderId)
        assertEquals(null, database.reminderDao().getReminderById(reminderId))
    }

    private fun task(title: String, dueDate: Instant) = TaskEntity(
        title = title,
        description = "",
        priority = TaskPriority.MEDIUM,
        category = "",
        dueDate = dueDate,
        isCompleted = false,
        isRecurring = false,
        createdAt = dueDate,
        updatedAt = dueDate,
    )
}
