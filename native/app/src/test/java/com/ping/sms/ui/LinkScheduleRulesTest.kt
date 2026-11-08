package com.ping.sms.ui

import com.ping.sms.ui.sheets.LinkSheetRules
import com.ping.sms.ui.sheets.SchedulePresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Rules READ from LinkSheet.tsx and ScheduleModal.tsx (React code, so these are not golden vectors). */
class LinkScheduleRulesTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) = LocalDateTime.of(y, mo, d, h, mi).atZone(ist).toInstant().toEpochMilli()

    @Test fun anOrdinaryLinkIsNotRiskyAndShowsTheHostWithoutWww() {
        val v = LinkSheetRules.verdict("https://www.example.in/path?a=1", warn = false)
        assertEquals("example.in", v.host); assertFalse(v.risky)
        assertTrue(v.note.startsWith("Links in text messages can be fake"))
    }

    @Test fun aNumberAddressIsRisky() {
        val v = LinkSheetRules.verdict("http://192.168.10.5/login", warn = false)
        assertTrue(v.risky); assertTrue(v.note.startsWith("This link goes to a number address"))
    }

    @Test fun aSpamChatWarnsFirst() {
        val v = LinkSheetRules.verdict("http://192.168.10.5/x", warn = true)
        assertTrue(v.risky); assertTrue(v.note.startsWith("This chat looks like spam"))
        assertTrue(LinkSheetRules.verdict("https://example.in", warn = true).risky)
    }

    @Test fun morningOffersAllFourPresets() {
        val p = SchedulePresets.build(ms(2026, 11, 8, 9), ist)
        assertEquals(listOf("Later today", "Later tonight", "Tomorrow morning", "Tomorrow afternoon"), p.map { it.label })
        assertEquals(listOf("6:00 PM", "9:00 PM", "8:00 AM", "1:00 PM"), p.map { it.timeLabel })
        assertEquals(ms(2026, 11, 8, 18), p[0].timestamp); assertEquals(ms(2026, 11, 8, 21), p[1].timestamp)
        assertEquals(ms(2026, 11, 9, 8), p[2].timestamp); assertEquals(ms(2026, 11, 9, 13), p[3].timestamp)
    }

    @Test fun laterTodayStopsAtFiveAndTonightAtEight() {
        assertEquals(listOf("Later tonight", "Tomorrow morning", "Tomorrow afternoon"), SchedulePresets.build(ms(2026, 11, 8, 17), ist).map { it.label })
        assertEquals(listOf("Later today", "Later tonight", "Tomorrow morning", "Tomorrow afternoon"), SchedulePresets.build(ms(2026, 11, 8, 16, 59), ist).map { it.label })
        assertEquals(listOf("Tomorrow morning", "Tomorrow afternoon"), SchedulePresets.build(ms(2026, 11, 8, 20), ist).map { it.label })
    }

    @Test fun tomorrowRollsOverTheMonthEnd() {
        assertEquals(ms(2026, 12, 1, 8), SchedulePresets.build(ms(2026, 11, 30, 22), ist).first().timestamp)
    }

    @Test fun customStartsAtTheNextFullHourInLocalTime() {
        assertEquals(LocalDateTime.of(2026, 11, 8, 15, 0), SchedulePresets.defaultCustom(ms(2026, 11, 8, 14, 35), ist))
    }

    @Test fun customAfterElevenPmGoesToMidnightOfTheNextDayInsteadOfTheOldInvalid2400() {
        assertEquals(LocalDateTime.of(2026, 11, 9, 0, 0), SchedulePresets.defaultCustom(ms(2026, 11, 8, 23, 20), ist))
    }

    @Test fun customJustAfterLocalMidnightUsesTheLocalDateNotTheUtcDate() {
        // 00:30 on 8 Nov in India is still 7 Nov in UTC: the old toISOString() date would have said 7 Nov
        assertEquals(LocalDateTime.of(2026, 11, 8, 1, 0), SchedulePresets.defaultCustom(ms(2026, 11, 8, 0, 30), ist))
    }
}
