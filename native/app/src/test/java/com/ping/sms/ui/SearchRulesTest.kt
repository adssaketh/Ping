package com.ping.sms.ui

import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.search.SearchMsg
import com.ping.sms.ui.search.SearchRules
import com.ping.sms.ui.search.Snippet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** The search rules READ from SearchResults.tsx (React code, so not golden vectors). Date parsing itself is golden-tested in Phase 2. */
class SearchRulesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun ms(y: Int, mo: Int, d: Int, h: Int = 10) = LocalDateTime.of(y, mo, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private val convs = listOf(
        InboxConv("c1", "AX-TESTBK-S", "AX-TESTBK-S", "transactions", lastText = "INR 50 debited"),
        InboxConv("c2", "Asha Demo", "+91 90000 00001", "personal", lastText = "Reaching soon"),
        InboxConv("c3", "Blocked Sender", "VM-BLOCKX", "services", isBlocked = true, lastText = "refund ready"),
    )
    private val msgs = listOf(
        SearchMsg("m1", "c1", ms(2026, 11, 7), false, "INR 50.00 debited. Refund pending"),
        SearchMsg("m2", "c2", ms(2026, 6, 22), true, "Call me about the refund"),
        SearchMsg("m3", "c2", ms(2025, 6, 22), false, "Reaching soon"),
        SearchMsg("m4", "c9", ms(2026, 11, 7), false, "refund from a conversation Ping does not know"),
        SearchMsg("m5", "c3", ms(2026, 11, 1), false, "refund ready"),
    )
    private fun run(q: String) = SearchRules.search(convs, msgs, q, zone)

    @Test fun wordsMatchMessagesNewestFirstIgnoringCaseAndUnknownChats() {
        val r = run("REFUND")
        assertEquals(listOf("m1", "m5", "m2"), r.hits.map { it.id })
    }

    @Test fun chatsMatchByNameOrNumberAndNeverBlockedOnes() {
        assertEquals(listOf("c2"), run("asha").chats.map { it.id })
        assertEquals(listOf("c1"), run("testbk").chats.map { it.id })
        assertTrue(run("blocked").chats.isEmpty())
    }

    @Test fun aTypedNumberMatchesDigitsWhateverTheWriting() {
        assertEquals(listOf("c2"), run("90000 00001").chats.map { it.id })
        assertEquals(listOf("c2"), run("(90000)").chats.map { it.id })
    }

    @Test fun aPureDateSearchHasNoChatsAndFiltersMessagesByDate() {
        val r = run("22 june 2026")
        assertTrue(r.chats.isEmpty()); assertEquals(listOf("m2"), r.hits.map { it.id })
        assertEquals(listOf("m2", "m3"), run("22 jun").hits.sortedBy { it.id }.map { it.id })
    }

    @Test fun wordsAndDateCombine() {
        val r = run("refund june")
        assertEquals("refund", r.parsed.text); assertEquals(listOf("m2"), r.hits.map { it.id })
    }

    @Test fun noMatchGivesNothing() { val r = run("zzzz"); assertTrue(r.chats.isEmpty() && r.hits.isEmpty()) }

    @Test fun snippetWithoutNeedleIsTheFirst160Characters() {
        val s = SearchRules.snippet("a ".repeat(200), "")
        assertEquals(160, s.before.length); assertEquals("", s.match)
    }

    @Test fun snippetMarksTheMatchAndCollapsesWhitespace() {
        assertEquals(Snippet(false, "Your OTP is ", "482913", ". Do not share"), SearchRules.snippet("Your OTP  is\n482913. Do not share", "482913"))
    }

    @Test fun snippetStartsFortyCharactersBeforeTheMatchWithAnEllipsis() {
        val text = "x".repeat(100) + "NEEDLE" + "y".repeat(200)
        val s = SearchRules.snippet(text, "needle")
        assertTrue(s.ellipsis); assertEquals(40, s.before.length); assertEquals("NEEDLE", s.match)
        // the window ends 160 characters after its start
        assertEquals(160, s.before.length + s.match.length + s.after.length)
    }

    @Test fun snippetWhenTheNeedleIsNotInTheTextFallsBackToTheStart() {
        val s = SearchRules.snippet("hello world", "zzz"); assertFalse(s.ellipsis); assertEquals("hello world", s.before)
    }

    @Test fun showMoreCountAndOlderHintAndHeading() {
        assertEquals(100, SearchRules.showMoreCount(500, 80)); assertEquals(20, SearchRules.showMoreCount(100, 80))
        assertTrue(SearchRules.moreToLoad(true, null)); assertTrue(SearchRules.moreToLoad(true, true))
        assertFalse(SearchRules.moreToLoad(true, false)); assertFalse(SearchRules.moreToLoad(false, true))
        assertEquals("1 message", SearchRules.hitsHeading(1, "")); assertEquals("3 messages containing “hdfc”", SearchRules.hitsHeading(3, "hdfc"))
    }
}
