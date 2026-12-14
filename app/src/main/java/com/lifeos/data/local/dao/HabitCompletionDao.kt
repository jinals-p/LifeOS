package com.lifeos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lifeos.data.local.entity.HabitCompletionEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitCompletionDao {
    @Query("SELECT * FROM habit_completions ORDER BY completionDate DESC, habitId ASC")
    fun observeAllCompletionHistory(): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId ORDER BY completionDate DESC")
    fun observeCompletionHistory(habitId: Long): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId AND completionDate = :date LIMIT 1")
    suspend fun getCompletion(habitId: Long, date: LocalDate): HabitCompletionEntity?

    /** The unique (habitId, completionDate) index makes repeated recording idempotent. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordCompletion(completion: HabitCompletionEntity): Long
}
