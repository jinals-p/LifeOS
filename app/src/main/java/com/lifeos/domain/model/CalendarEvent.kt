package com.lifeos.domain.model

import java.time.Instant

data class CalendarEvent(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val startTime: Instant,
    val endTime: Instant,
    val createdAt: Instant = Instant.now(),
)
