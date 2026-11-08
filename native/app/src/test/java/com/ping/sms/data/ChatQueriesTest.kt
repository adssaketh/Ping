package com.ping.sms.data

import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.sms.ConversationActions
import com.ping.sms.data.sms.InboxStore
import com.ping.sms.data.sms.InstrumentStore
import com.ping.sms.data.sms.PhotoRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChatQueriesTest {
    private val db = newDb()
    @After fun close() = db.close()

    private fun conv(id: String, address: String = "AX-TESTBK-S", category: String = "transactions", unread: Int = 0, last: Long = 0L) =
        ConversationEntity(id = id, threadId = id, address = address, displayName = address, phoneKey = "", category = category, unreadCount = unread, lastMessageTimestamp = last)

    private fun msg(id: String, conv: String, ts: Long, mine: Boolean = false, text: String = "t$id", scheduled: Boolean = false, starred: Boolean = false) =
        MessageEntity(id = id, conversationId = conv, smsId = if (scheduled) null else id, isMine = mine, text = text, timestamp = ts, status = "delivered", isScheduled = scheduled, scheduledFor = if (scheduled) ts + 1000 else null, isStarred = starred)

    private fun seed(vararg c: ConversationEntity, messages: List<MessageEntity>) = runBlocking {
        db.conversations().insertIgnore(c.toList()); db.messages().insertIgnore(messages)
    }

    @Test fun newestWindowComesOldestFirst_andTheCountIsTheWholeThread() = runBlocking {
        seed(conv("c"), messages = (1..30).map { msg("m$it", "c", it * 1000L) })
        val w = db.messages().observeNewest("c", 5).first()
        assertEquals(listOf("m26", "m27", "m28", "m29", "m30"), w.map { it.id })
        assertEquals(30, db.messages().observeCount("c").first())
    }

    @Test fun otherConversationsDoNotLeakIntoAChat() = runBlocking {
        seed(conv("c"), conv("d"), messages = listOf(msg("a", "c", 1000), msg("b", "d", 2000)))
        assertEquals(listOf("a"), db.messages().observeNewest("c", 10).first().map { it.id })
    }

    @Test fun countFromMessageGivesTheWindowThatShowsIt() = runBlocking {
        seed(conv("c"), messages = (1..30).map { msg("m$it", "c", it * 1000L) })
        assertEquals(1, db.messages().countFromMessage("m30"))
        assertEquals(11, db.messages().countFromMessage("m20"))
        assertEquals(30, db.messages().countFromMessage("m1"))
        assertEquals(0, db.messages().countFromMessage("nope"))
    }

    @Test fun messagesWithTheSameTimeAreOrderedByIdBothWays() = runBlocking {
        seed(conv("c"), messages = listOf(msg("a", "c", 1000), msg("b", "c", 1000), msg("c1", "c", 1000)))
        assertEquals(listOf("a", "b", "c1"), db.messages().observeNewest("c", 10).first().map { it.id })
        assertEquals(2, db.messages().countFromMessage("b")) // b and c1
    }

    @Test fun statsLeaveOutScheduledMessages() = runBlocking {
        seed(conv("c"), messages = listOf(msg("1", "c", 1000), msg("2", "c", 2000, mine = true), msg("3", "c", 3000), msg("s", "c", 9000, mine = true, scheduled = true)))
        val st = db.messages().observeStats("c").first()
        assertEquals(3, st.total); assertEquals(2, st.received); assertEquals(1, st.sent); assertEquals(1000, st.firstTs); assertEquals(3000, st.lastTs)
    }

    @Test fun statsOfAnEmptyThreadAreZero() = runBlocking {
        seed(conv("c"), messages = emptyList())
        val st = db.messages().observeStats("c").first()
        assertEquals(0, st.total); assertEquals(0L, st.firstTs)
    }

    @Test fun latestIncomingIsTheNewestMessageFromSomeoneElse() = runBlocking {
        seed(conv("c"), conv("d"), messages = listOf(
            msg("1", "c", 1000), msg("2", "c", 5000), msg("3", "c", 9000, mine = true), msg("s", "c", 9500, scheduled = true),
            msg("4", "d", 2000, mine = true),
        ))
        val rows = db.messages().observeLatestIncoming().first()
        assertEquals(listOf("c"), rows.map { it.conversationId }) // d has only my own message
        assertEquals(5000L, rows[0].timestamp); assertEquals("t2", rows[0].text)
    }

    @Test fun transactionTextsComeFromReceivedMessagesOfBankConversationsOnly() = runBlocking {
        seed(conv("b", "AX-TESTBK-S", "transactions"), conv("p", "+919000000001", "personal"), messages = listOf(
            msg("1", "b", 1000), msg("2", "b", 2000, mine = true), msg("3", "p", 3000)))
        val rows = db.messages().observeTransactionTexts().first()
        assertEquals(listOf("1"), rows.map { it.id }); assertEquals("AX-TESTBK-S", rows[0].address)
    }

    @Test fun actionsToggleAndReturnTheNewValue() = runBlocking {
        seed(conv("c"), messages = listOf(msg("1", "c", 1000)))
        val a = ConversationActions(db, PhotoRepository(db))
        assertTrue(a.togglePin("c")); assertTrue(db.conversations().get("c")!!.isPinned)
        assertFalse(a.togglePin("c"))
        assertTrue(a.toggleArchive("c")); assertTrue(a.toggleBlock("c"))
        assertTrue(a.toggleStar("1")); assertTrue(db.messages().get("1")!!.isStarred)
        assertFalse(a.toggleStar("1"))
    }

    @Test fun draftsAreSavedAndAnEmptyDraftIsRemoved() = runBlocking {
        seed(conv("c"), messages = emptyList())
        val a = ConversationActions(db, PhotoRepository(db))
        a.setDraft("c", "half a thought"); assertEquals("half a thought", db.conversations().get("c")!!.draftText)
        a.setDraft("c", ""); assertNull(db.conversations().get("c")!!.draftText)
    }

    @Test fun aScheduledMessageIsKeptInPingUntilItsTime() = runBlocking {
        seed(conv("c"), messages = emptyList())
        val a = ConversationActions(db, PhotoRepository(db))
        val id = a.schedule("c", "  see you  ", scheduledFor = 5_000_000, now = 1_000_000)
        val m = db.messages().get(id)!!
        assertTrue(m.isScheduled); assertEquals("see you", m.text); assertEquals(5_000_000L, m.scheduledFor); assertNull(m.smsId)
        a.cancelScheduled(id); assertNull(db.messages().get(id))
    }

    @Test fun theInboxSnapshotCarriesFlagsLatestIncomingAndBadges() = runBlocking {
        seed(conv("b", "AX-TESTBK-S", "transactions", unread = 1, last = 5000), conv("p", "+919000000001", "personal", unread = 0, last = 9000),
            messages = listOf(msg("1", "b", 5000), msg("2", "p", 9000, mine = true)))
        val store = InboxStore(db, CoroutineScope(SupervisorJob() + Dispatchers.Default))
        val snap = withTimeout(5000) { store.snapshot.first { it.ready && it.conversations.size == 2 } }
        assertEquals(listOf("p", "b"), snap.conversations.map { it.id })
        assertEquals(listOf("b"), snap.incoming.keys.toList())
        assertEquals(listOf(1, 0, 1, 0, 0), snap.unreadByTab)
    }

    @Test fun anUnknownKeyHasNoAccountChip() { assertNull(InstrumentStore.chipFor(null)); assertNull(InstrumentStore.chipFor("nobody:account:")) }
}
