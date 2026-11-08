package com.ping.sms.ui

import com.ping.sms.data.db.MessageEntity
import com.ping.sms.domain.DateText
import com.ping.sms.domain.JvmIcuProvider
import com.ping.sms.ui.chat.AccountChip
import com.ping.sms.ui.chat.BubbleItem
import com.ping.sms.ui.chat.ChatFeed
import com.ping.sms.ui.chat.DayItem
import com.ping.sms.ui.chat.FeedItem
import com.ping.sms.ui.chat.MsgStatus
import com.ping.sms.ui.chat.ScheduledItem
import com.ping.sms.ui.chat.ShowEarlierItem
import com.ping.sms.ui.chat.SpamItem
import com.ping.sms.ui.chat.ThreadStartItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** Grouping, day chips and windowing of the chat feed (Appendix E3). These are rules of the NEW design, so there are no golden vectors. */
class ChatFeedTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 11, 8, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val locale = Locale("en", "IN")
    private val dates = DateText(JvmIcuProvider.dates(locale, zone), zone, locale) { now }

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()
    private fun msg(id: String, ts: Long, mine: Boolean = false, text: String = "hello $id", status: String = "delivered", scheduled: Boolean = false, starred: Boolean = false) =
        MessageEntity(id = id, conversationId = "c", smsId = id, isMine = mine, text = text, timestamp = ts, status = status, isScheduled = scheduled, scheduledFor = if (scheduled) ts + 3_600_000 else null, isStarred = starred)

    private fun build(list: List<MessageEntity>, total: Int = list.size, first: Long = list.firstOrNull()?.timestamp ?: 0L, spam: Boolean = false, chip: (String) -> AccountChip? = { null }) =
        ChatFeed.build(list, total, first, spam, dates, chip)

    private fun bubbles(f: List<FeedItem>) = f.filterIsInstance<BubbleItem>().map { it.ui }

    @Test fun sameSideWithinFiveMinutesIsOneGroup() {
        val t = at(2026, 11, 8, 9, 0)
        val b = bubbles(build(listOf(msg("1", t), msg("2", t + 60_000), msg("3", t + 4 * 60_000))))
        assertEquals(listOf(true, false, false), b.map { it.first })
        assertEquals(listOf(false, false, true), b.map { it.last })
    }

    @Test fun aGapOverFiveMinutesOrAChangeOfSideStartsANewGroup() {
        val t = at(2026, 11, 8, 9, 0)
        val b = bubbles(build(listOf(msg("1", t), msg("2", t + 6 * 60_000), msg("3", t + 7 * 60_000, mine = true), msg("4", t + 8 * 60_000, mine = true))))
        assertEquals(listOf(true, true, true, false), b.map { it.first })
        assertEquals(listOf(true, true, false, true), b.map { it.last })
    }

    @Test fun exactlyFiveMinutesStillCounts() {
        val t = at(2026, 11, 8, 9, 0)
        assertEquals(listOf(true, false), bubbles(build(listOf(msg("1", t), msg("2", t + 5 * 60_000)))).map { it.first })
    }

    @Test fun dayChipsSayTodayYesterdayThisYearAndOlder() {
        val feed = build(listOf(msg("1", at(2025, 3, 2, 10, 0)), msg("2", at(2026, 11, 7 - 3, 10, 0)), msg("3", at(2026, 11, 7, 10, 0)), msg("4", at(2026, 11, 8, 8, 0))))
        val chips = feed.filterIsInstance<DayItem>().map { it.text }
        assertEquals(4, chips.size)
        assertEquals("2 Mar 2025", chips[0])
        assertEquals("Wed, 4 Nov", chips[1])
        assertEquals("Yesterday", chips[2])
        assertEquals("Today", chips[3])
    }

    @Test fun aNewDayStartsANewGroupEvenWithinFiveMinutes() {
        val b = bubbles(build(listOf(msg("1", at(2026, 11, 7, 23, 59)), msg("2", at(2026, 11, 8, 0, 1)))))
        assertEquals(listOf(true, true), b.map { it.first }); assertEquals(listOf(true, true), b.map { it.last })
    }

    @Test fun oneDayChipPerDay() {
        val t = at(2026, 11, 8, 9, 0)
        assertEquals(1, build(listOf(msg("1", t), msg("2", t + 3_600_000), msg("3", t + 7_200_000))).count { it is DayItem })
    }

    @Test fun theOldestMessageLoadedShowsTheThreadStartOtherwiseShowEarlier() {
        val list = listOf(msg("5", at(2026, 11, 8, 9, 0)), msg("6", at(2026, 11, 8, 9, 1)))
        val partial = build(list, total = 30)
        assertTrue(partial.first() is ShowEarlierItem); assertEquals(28, (partial.first() as ShowEarlierItem).count)
        assertFalse(partial.any { it is ThreadStartItem })

        val all = build(list, total = 2, first = at(2024, 3, 4, 9, 12))
        assertEquals("2 messages · since 4 Mar 2024", (all.first() as ThreadStartItem).summary)
        assertEquals("1 message · since 8 Nov 2026", (build(list.take(1), 1, list[0].timestamp).first() as ThreadStartItem).summary)
    }

    @Test fun theSpamBannerIsTheFirstItem() {
        val f = build(listOf(msg("1", at(2026, 11, 8, 9, 0))), spam = true)
        assertTrue(f[0] is SpamItem); assertTrue(f[1] is ThreadStartItem)
    }

    @Test fun aScheduledMessageIsACardAndEndsTheGroup() {
        val t = at(2026, 11, 8, 9, 0)
        val f = build(listOf(msg("1", t, mine = true), msg("s", t + 60_000, mine = true, scheduled = true), msg("2", t + 120_000, mine = true)))
        assertEquals(1, f.count { it is ScheduledItem })
        val b = bubbles(f)
        assertEquals(listOf(true, true), b.map { it.first }); assertEquals(listOf(true, true), b.map { it.last })
    }

    @Test fun otpAndAccountChipOnlyOnReceivedMessages() {
        val t = at(2026, 11, 8, 9, 0)
        val f = build(listOf(msg("1", t, text = "Your code is 482915 for login"), msg("2", t + 1, mine = true, text = "Your code is 482915 for login")), chip = { AccountChip("SBI ••6919", true) })
        val b = bubbles(f)
        assertEquals("482915", b[0].otp); assertNull(b[1].otp)
        assertEquals("SBI ••6919", b[0].accountChip); assertTrue(b[0].accountClosed); assertNull(b[1].accountChip)
    }

    @Test fun statusAndStarCarryOver() {
        val t = at(2026, 11, 8, 9, 0)
        val b = bubbles(build(listOf(msg("1", t, mine = true, status = "sending"), msg("2", t + 400_000, mine = true, status = "sent"), msg("3", t + 900_000, mine = true, status = "failed"), msg("4", t + 1_500_000, mine = true, status = "delivered", starred = true))))
        assertEquals(listOf(MsgStatus.Sending, MsgStatus.Sent, MsgStatus.Failed, MsgStatus.Delivered), b.map { it.status })
        assertTrue(b[3].starred)
    }

    @Test fun jumpingToAnOldMessageWidensTheWindowWithRoomAbove() {
        assertEquals(16, ChatFeed.limitToShow(fromEnd = 10, current = 16))
        assertEquals(170, ChatFeed.limitToShow(fromEnd = 150, current = 80))
    }

    @Test fun windowNumbersAreTheOldOnes() {
        assertEquals(16, ChatFeed.FIRST_PAINT); assertEquals(80, ChatFeed.FULL); assertEquals(100, ChatFeed.EARLIER_STEP); assertEquals(380L, ChatFeed.FILL_IN_DELAY_MS)
    }

    @Test fun keysAreUniqueAndTypesDistinguishSides() {
        val t = at(2026, 11, 8, 9, 0)
        val f = build(listOf(msg("1", t), msg("2", t + 1, mine = true)))
        assertEquals(f.size, f.map { it.key }.toSet().size)
        assertEquals(listOf("received", "sent"), f.filterIsInstance<BubbleItem>().map { it.type })
    }
}

class DetailsCapsuleTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val dates = DateText(JvmIcuProvider.dates(Locale("en", "IN"), zone), zone, Locale("en", "IN")) { 0L }
    private val conv = com.ping.sms.data.db.ConversationEntity(id = "c", threadId = "1", address = "AX-TESTBK-S", displayName = "AX-TESTBK-S", phoneKey = "", category = "transactions", isPinned = true, isArchived = true)
    private val stats = com.ping.sms.data.db.ThreadStats(3, 3, 0, 1000, 2000)

    @Test fun simCapsuleComesAfterPinnedAndTheOthers() {
        val d = com.ping.sms.ui.chat.ChatController.details(conv, stats, dates, spam = false, simLabel = "SIM 2")
        assertEquals(listOf("Pinned", "Archived", "SIM 2"), d.flags)
        assertNull(d.sim) // no separate SIM row
    }

    @Test fun noSimCapsuleWhenUnknown() {
        assertEquals(listOf("Pinned", "Archived"), com.ping.sms.ui.chat.ChatController.details(conv, stats, dates, false).flags)
    }

    @Test fun slotsBecomeSim1AndSim2OnlyOnTwoSlotPhones() {
        assertEquals("SIM 1", com.ping.sms.platform.SimLabels.format(0, 2))
        assertEquals("SIM 2", com.ping.sms.platform.SimLabels.format(1, 2))
        assertNull(com.ping.sms.platform.SimLabels.format(0, 1))
        assertNull(com.ping.sms.platform.SimLabels.format(-1, 2))
    }
}
