package com.ping.sms.ui.inbox

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The header of the card a row sits in: Today, Yesterday, This week, Earlier this month, then month names. */
object DateGroups {
    fun label(timestamp: Long, now: Long, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when {
            !date.isBefore(today) -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            date.isAfter(today.minusDays(7)) -> "This week"
            date.year == today.year && date.month == today.month -> "Earlier this month"
            else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "LLLL" else "LLLL yyyy", locale))
        }
    }
}
