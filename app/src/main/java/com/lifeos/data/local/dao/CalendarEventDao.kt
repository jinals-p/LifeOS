package com.lifeos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lifeos.data.local.entity.CalendarEventEntity
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: Long): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events WHERE endTime > :rangeStart AND startTime < :rangeEnd ORDER BY startTime ASC, id ASC")
    fun observeEventsInRange(rangeStart: Instant, rangeEnd: Instant): Flow<List<CalendarEventEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: CalendarEventEntity): Long

    @Update
    suspend fun updateEvent(event: CalendarEventEntity): Int

    @Query("DELETE FROM calendar_events WHERE id = :eventId")
    suspend fun deleteEvent(eventId: Long): Int
}
