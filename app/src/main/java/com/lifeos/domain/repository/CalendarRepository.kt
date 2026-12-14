package com.lifeos.domain.repository

import com.lifeos.domain.model.CalendarEvent
import java.time.Instant
import kotlinx.coroutines.flow.Flow

interface CalendarRepository {
    fun observeEvents(start: Instant, endExclusive: Instant): Flow<List<CalendarEvent>>
    suspend fun insertEvent(event: CalendarEvent): Long
    suspend fun updateEvent(event: CalendarEvent): Boolean
    suspend fun deleteEvent(eventId: Long): Boolean
}
