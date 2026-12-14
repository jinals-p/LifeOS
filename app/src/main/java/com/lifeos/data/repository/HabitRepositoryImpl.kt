package com.lifeos.data.repository

import com.lifeos.data.local.toDomain
import com.lifeos.data.local.toEntity
import com.lifeos.data.local.dao.HabitCompletionDao
import com.lifeos.data.local.dao.HabitDao
import com.lifeos.data.local.db.AppDatabase
import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitCompletion
import com.lifeos.domain.repository.HabitRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class HabitRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val habitDao: HabitDao,
    private val completionDao: HabitCompletionDao,
) : HabitRepository {
    override fun observeActiveHabits(): Flow<List<Habit>> = habitDao.observeActiveHabits().map { list -> list.map { it.toDomain() } }

    override fun observeAllHabits(): Flow<List<Habit>> = habitDao.observeAllHabits().map { list -> list.map { it.toDomain() } }

    override fun observeAllCompletionHistory(): Flow<List<HabitCompletion>> =
        completionDao.observeAllCompletionHistory().map { list -> list.map { it.toDomain() } }

    override fun observeCompletionHistory(habitId: Long): Flow<List<HabitCompletion>> =
        completionDao.observeCompletionHistory(habitId).map { list -> list.map { it.toDomain() } }

    override suspend fun insertHabit(habit: Habit): Long = databaseOperation { habitDao.insertHabit(habit.toEntity()) }

    override suspend fun updateHabit(habit: Habit): Boolean = databaseOperation { habitDao.updateHabit(habit.toEntity()) > 0 }

    override suspend fun deleteHabit(habitId: Long): Boolean = databaseOperation { habitDao.deleteHabit(habitId) > 0 }

    override suspend fun recordCompletion(completion: HabitCompletion): Long = databaseOperation {
        database.recordHabitCompletion(completion.toEntity())
    }

    override suspend fun setCompletion(habitId: Long, date: java.time.LocalDate, isCompleted: Boolean): Long =
        recordCompletion(HabitCompletion(habitId = habitId, completionDate = date, isCompleted = isCompleted))
}
