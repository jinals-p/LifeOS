package com.lifeos.domain.repository

import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitCompletion
import kotlinx.coroutines.flow.Flow

interface HabitRepository {
    fun observeActiveHabits(): Flow<List<Habit>>
    fun observeAllHabits(): Flow<List<Habit>>
    fun observeAllCompletionHistory(): Flow<List<HabitCompletion>>
    fun observeCompletionHistory(habitId: Long): Flow<List<HabitCompletion>>
    suspend fun insertHabit(habit: Habit): Long
    suspend fun updateHabit(habit: Habit): Boolean
    suspend fun deleteHabit(habitId: Long): Boolean
    suspend fun recordCompletion(completion: HabitCompletion): Long
    suspend fun setCompletion(habitId: Long, date: java.time.LocalDate, isCompleted: Boolean): Long
}
