package com.ping.sms.ui

import com.ping.sms.ui.components.CategoryArt
import com.ping.sms.ui.inbox.DateGroups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class RowLooksTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(y: Int, m: Int, d: Int) = ZonedDateTime.of(y, m, d, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun dateHeaders() {
        fun l(t: Long) = DateGroups.label(t, at(2026, 12, 31), zone, Locale.ENGLISH)
        assertEquals("Today", l(at(2026, 12, 31)))
        assertEquals("Yesterday", l(at(2026, 12, 30)))
        assertEquals("This week", l(at(2026, 12, 25)))
        assertEquals("Earlier this month", l(at(2026, 12, 24)))
        assertEquals("November", l(at(2026, 11, 16)))
        assertEquals("November 2025", l(at(2025, 11, 16)))
    }

    @Test fun rowPictures() {
        assertNull(CategoryArt.of("personal", "Amma", "order pizza", false))
        assertEquals(CategoryArt.Code, CategoryArt.of("services", "UIDAI", "code", true))
        assertEquals(CategoryArt.Travel, CategoryArt.of("services", "Indian Railways", "new time table", false))
        assertEquals(CategoryArt.Bills, CategoryArt.of("transactions", "SBI Card", "paid", false))
        assertNull(CategoryArt.of("services", "Yes Bank", "important update", false))
    }
}
