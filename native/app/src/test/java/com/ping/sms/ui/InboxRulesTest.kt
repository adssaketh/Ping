package com.ping.sms.ui

import com.ping.sms.ui.inbox.Incoming
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic conversations only. The expectations are the rules of ConversationList.tsx as read from the code. */
class InboxRulesTest {
    private fun c(id: String, cat: String, ts: Long, name: String = "AX-$id", pinned: Boolean = false, archived: Boolean = false, blocked: Boolean = false, unread: Int = 0, text: String? = "hello $id") =
        InboxConv(id, name, "", cat, pinned, archived, blocked, unread, text, ts)

    private val all = listOf(
        c("A", "transactions", 500, unread = 1),
        c("B", "services", 400),
        c("C", "promotions", 300, pinned = true),
        c("D", "personal", 200, name = "Asha Rao"),
        c("E", "services", 100, archived = true),
        c("F", "promotions", 90, blocked = true),
    )

    private fun ids(f: InboxFilter, q: String = "", spam: Set<String> = emptySet()) = all.filter { InboxRules.matches(it, f, q, it.id in spam) }.map { it.id }

    @Test fun tabsFilterByCategoryAndHideArchivedAndBlocked() {
        assertEquals(listOf("A", "B", "C", "D"), ids(InboxFilter.All))
        assertEquals(listOf("D"), ids(InboxFilter.Personal))
        assertEquals(listOf("A"), ids(InboxFilter.Transactions))
        assertEquals(listOf("B"), ids(InboxFilter.Services))
        assertEquals(listOf("C"), ids(InboxFilter.Promotions))
        assertEquals(listOf("A"), ids(InboxFilter.Unread))
        assertEquals(listOf("E"), ids(InboxFilter.Archived))
        assertEquals(listOf("F"), ids(InboxFilter.Blocked))
    }

    @Test fun spamOnlyShowsInSpamArchivedAndBlocked() {
        val spam = setOf("B", "E", "F")
        assertEquals(listOf("A", "C", "D"), ids(InboxFilter.All, spam = spam))
        assertEquals(listOf("B"), ids(InboxFilter.Spam, spam = spam)) // archived / blocked spam is not in Spam
        assertEquals(listOf("E"), ids(InboxFilter.Archived, spam = spam))
        assertEquals(listOf("F"), ids(InboxFilter.Blocked, spam = spam))
    }

    @Test fun searchMatchesNamePhoneAndLastTextIgnoringCase() {
        assertEquals(listOf("D"), ids(InboxFilter.All, "asha"))
        assertEquals(listOf("B"), ids(InboxFilter.All, "  HELLO b "))
        assertEquals(emptyList<String>(), ids(InboxFilter.All, "zzz"))
        val withPhone = InboxConv("P", "Mom", "+91 98765 43210", "personal")
        assertTrue(InboxRules.matches(withPhone, InboxFilter.All, "98765", false))
    }

    private fun inc(vararg p: Pair<String, Long>) = p.associate { it.first to Incoming(it.first, it.second, "t") }

    @Test fun featuredIsTheNewestIncomingOfTheTabAndLeftOutOfTheLists() {
        val incoming = inc("A" to 500, "B" to 400, "C" to 300, "D" to 200)
        val allTab = InboxRules.sections(all.filter { InboxRules.matches(it, InboxFilter.All, "", false) }, incoming, InboxFilter.All, "")
        assertEquals("A", allTab.featured!!.first.id)
        assertEquals(listOf("C"), allTab.pinned.map { it.id })
        assertEquals(listOf("B", "D"), allTab.others.map { it.id }) // A is not repeated in the list, also in All
        val services = InboxRules.sections(all.filter { InboxRules.matches(it, InboxFilter.Services, "", false) }, incoming, InboxFilter.Services, "")
        assertEquals("B", services.featured!!.first.id)
        assertTrue(services.others.isEmpty())
    }

    @Test fun noFeaturedWhenMyReplyIsNewestOrInStarredOrWhileSearching() {
        val list = listOf(c("A", "services", 500), c("B", "services", 400))
        // A's newest message is mine (the newest incoming one is older than the conversation's last message)
        assertEquals("B", InboxRules.featured(list, inc("A" to 450, "B" to 400), InboxFilter.All, "")!!.first.id)
        assertNull(InboxRules.featured(list, inc("A" to 450, "B" to 300), InboxFilter.All, ""))
        assertNull(InboxRules.featured(list, inc("A" to 500), InboxFilter.Starred, ""))
        assertNull(InboxRules.featured(list, inc("A" to 500), InboxFilter.All, "hello"))
        assertNull(InboxRules.featured(list, emptyMap(), InboxFilter.All, ""))
    }

    @Test fun tieKeepsTheFirstConversation() {
        val list = listOf(c("X", "services", 500), c("Y", "services", 500))
        assertEquals("X", InboxRules.featured(list, inc("X" to 500, "Y" to 500), InboxFilter.All, "")!!.first.id)
    }

    @Test fun previewAndEmptyTexts() {
        assertEquals("No messages yet", InboxRules.preview(""))
        assertEquals("No messages yet", InboxRules.preview(null))
        assertEquals("hi", InboxRules.preview("hi"))
        assertEquals("No transaction or bank alerts", InboxRules.emptyTitle(InboxFilter.Transactions, false))
        assertEquals("No matching SMS conversations", InboxRules.emptyTitle(InboxFilter.All, true))
        assertFalse(InboxRules.emptyBody(InboxFilter.All, false).isEmpty())
    }
}
