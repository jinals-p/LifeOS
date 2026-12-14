package com.lifeos.data.repository

import com.lifeos.data.local.toDomain
import com.lifeos.data.local.toEntity
import com.lifeos.data.local.dao.CalendarEventDao
import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.repository.CalendarRepository
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class CalendarRepositoryImpl @Inject constructor(private val eventDao: CalendarEventDao) : CalendarRepository {
    override fun observeEvents(start: Instant, endExclusive: Instant): Flow<List<CalendarEvent>> {
        require(endExclusive > start) { "Range end must be after range start" }
        return eventDao.observeEventsInRange(start, endExclusive).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun insertEvent(event: CalendarEvent): Long = databaseOperation {
        require(event.endTime > event.startTime) { "Event end must be after its start" }
        eventDao.insertEvent(event.toEntity())
    }

    override suspend fun updateEvent(event: CalendarEvent): Boolean = databaseOperation {
        require(event.endTime > event.startTime) { "Event end must be after its start" }
        eventDao.updateEvent(event.toEntity()) > 0
    }

    override suspend fun deleteEvent(eventId: Long): Boolean = databaseOperation { eventDao.deleteEvent(eventId) > 0 }
}
