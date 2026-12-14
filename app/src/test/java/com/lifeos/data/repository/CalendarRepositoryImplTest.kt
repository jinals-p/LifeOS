package com.lifeos.data.repository

import com.lifeos.data.local.dao.CalendarEventDao
import com.lifeos.data.local.entity.CalendarEventEntity
import com.lifeos.domain.model.CalendarEvent
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRepositoryImplTest {
    private val dao = FakeCalendarEventDao()
    private val repository = CalendarRepositoryImpl(dao)

    @Test
    fun eventCanBeCreatedEditedAndDeleted() = runBlocking {
        val start = Instant.parse("2026-12-14T10:00:00Z")
        val id = repository.insertEvent(CalendarEvent(title = "Planning", startTime = start, endTime = start.plusSeconds(1800)))
        val original = repository.observeEvents(start.minusSeconds(1), start.plusSeconds(3600)).first().single()
        assertEquals(id, original.id)
        assertTrue(repository.updateEvent(original.copy(title = "Weekly planning")))
        assertEquals("Weekly planning", repository.observeEvents(start.minusSeconds(1), start.plusSeconds(3600)).first().single().title)
        assertTrue(repository.deleteEvent(id))
        assertTrue(repository.observeEvents(start.minusSeconds(1), start.plusSeconds(3600)).first().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun eventWithEndBeforeStartIsRejected() = runBlocking {
        val start = Instant.parse("2026-12-14T10:00:00Z")
        repository.insertEvent(CalendarEvent(title = "Invalid", startTime = start, endTime = start))
        Unit
    }

    @Test
    fun missingEventCannotBeUpdated() = runBlocking {
        val start = Instant.parse("2026-12-14T10:00:00Z")
        assertFalse(repository.updateEvent(CalendarEvent(id = 55, title = "Missing", startTime = start, endTime = start.plusSeconds(1))))
    }

    private class FakeCalendarEventDao : CalendarEventDao {
        private val rows = MutableStateFlow<List<CalendarEventEntity>>(emptyList())
        private var nextId = 1L

        override fun observeEventsInRange(rangeStart: Instant, rangeEnd: Instant): Flow<List<CalendarEventEntity>> =
            rows.map { all -> all.filter { it.endTime > rangeStart && it.startTime < rangeEnd }.sortedBy(CalendarEventEntity::startTime) }

        override suspend fun getEventById(eventId: Long): CalendarEventEntity? = rows.value.firstOrNull { it.id == eventId }
        override suspend fun insertEvent(event: CalendarEventEntity): Long {
            val id = nextId++
            rows.value = rows.value + event.copy(id = id)
            return id
        }
        override suspend fun updateEvent(event: CalendarEventEntity): Int {
            if (rows.value.none { it.id == event.id }) return 0
            rows.value = rows.value.map { if (it.id == event.id) event else it }
            return 1
        }
        override suspend fun deleteEvent(eventId: Long): Int {
            val previousSize = rows.value.size
            rows.value = rows.value.filterNot { it.id == eventId }
            return previousSize - rows.value.size
        }
    }
}
