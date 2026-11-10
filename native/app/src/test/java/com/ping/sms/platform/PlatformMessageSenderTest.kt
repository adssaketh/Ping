package com.ping.sms.platform

import androidx.test.core.app.ApplicationProvider
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.newDb
import com.ping.sms.data.sms.WriteResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The send flow of `prod` with a fake radio: what the chat shows at each step, and what is never done twice. */
@RunWith(RobolectricTestRunner::class)
class PlatformMessageSenderTest {
    private val db = newDb()
    @After fun close() = db.close()

    private class Radio { val sent = mutableListOf<List<Any?>>(); val reports = mutableListOf<Boolean>(); var fail: Exception? = null }
    private var reportsOn = true
    private val radio = Radio()
    private var chimes = 0
    private var allowed = true

    private fun sender() = PlatformMessageSender(
        ApplicationProvider.getApplicationContext(), db, onSent = { chimes++ },
        radio = { to, text, id, sub, reports -> radio.fail?.let { throw it }; radio.sent += listOf(to, text, id, sub); radio.reports += reports },
        deliveryReports = { reportsOn },
        canSend = { allowed },
    )

    private suspend fun conv(sub: Int? = null) {
        db.conversations().insertIgnore(listOf(ConversationEntity(id = "c1", threadId = null, address = "+919876500006", displayName = "Asha", phoneKey = "9876500006", category = "personal", lastMessageText = "old", lastMessageTimestamp = 1L, subscriptionId = sub)))
    }

    @Test fun sendShowsTheTextAtOnceAndHandsItToTheRadio() = runBlocking {
        conv(sub = 2)
        assertTrue(sender().send("c1", "  Running late  ") is WriteResult.Done)
        val m = db.messages().getForConversation("c1").single()
        assertTrue(m.isMine); assertEquals("Running late", m.text); assertEquals("sent", m.status) // handed over; the carrier report comes later
        assertTrue(m.id.startsWith("m-")); assertNull(m.smsId); assertFalse(m.isScheduled)
        assertEquals(listOf<Any?>("+919876500006", "Running late", m.id, 2), radio.sent.single()) // the conversation's SIM
        val c = db.conversations().get("c1")!!
        assertEquals("Running late", c.lastMessageText); assertEquals(m.timestamp, c.lastMessageTimestamp)
        assertEquals(1, chimes)
    }

    @Test fun aFailureLeavesTheTextInTheChatAsFailed() = runBlocking {
        conv(); radio.fail = IllegalStateException("radio off")
        assertTrue(sender().send("c1", "hello") is WriteResult.Done) // the text stays, the box clears, the bubble shows the failure
        assertEquals("failed", db.messages().getForConversation("c1").single().status)
    }

    @Test fun withoutTheSendPermissionTheTextFails() = runBlocking {
        conv(); allowed = false
        sender().send("c1", "hello")
        assertEquals("failed", db.messages().getForConversation("c1").single().status); assertTrue(radio.sent.isEmpty())
    }

    @Test fun blankTextAndUnknownConversationAreRefused() = runBlocking {
        conv()
        assertTrue(sender().send("c1", "   ") is WriteResult.Failed)
        assertTrue(sender().send("nope", "hi") is WriteResult.Failed)
        assertEquals(0, db.messages().count())
    }

    @Test fun reportsMoveTheStatusButNeverBackwards() = runBlocking {
        conv(); sender().send("c1", "hi")
        val id = db.messages().getForConversation("c1").single().id
        db.messages().advanceStatus(id, "delivered"); db.messages().advanceStatus(id, "sent") // a late "sent"
        assertEquals("delivered", db.messages().get(id)!!.status)
        db.messages().advanceStatus(id, "failed") // delivered is final too
        assertEquals("delivered", db.messages().get(id)!!.status)
    }

    private suspend fun scheduled(id: String, at: Long) = db.messages().insertOrReplace(
        MessageEntity(id = id, conversationId = "c1", smsId = null, isMine = true, text = "later $id", timestamp = 5L, status = "sending", isScheduled = true, scheduledFor = at)
    )

    @Test fun dueScheduledTextsAreReleasedOnceAndOnlyWhenDue() = runBlocking {
        conv(); scheduled("m-sched-1", 1000L); scheduled("m-sched-2", 9000L)
        val s = sender()
        assertEquals(1, s.releaseDue(2000L))
        val m1 = db.messages().get("m-sched-1")!!
        assertFalse(m1.isScheduled); assertNull(m1.scheduledFor); assertEquals(2000L, m1.timestamp); assertEquals("sent", m1.status)
        assertTrue(db.messages().get("m-sched-2")!!.isScheduled) // not yet
        assertEquals(0, s.releaseDue(2500L)) // not twice
        assertEquals(1, radio.sent.size); assertEquals("later m-sched-1", db.conversations().get("c1")!!.lastMessageText)
        assertEquals(1, s.releaseDue(9000L)); assertEquals(2, radio.sent.size)
    }

    @Test fun sendNowReleasesOneScheduledText() = runBlocking {
        conv(); scheduled("m-sched-1", 99_000_000_000_000L)
        val s = sender()
        assertTrue(s.sendScheduledNow("m-sched-1") is WriteResult.Done)
        assertFalse(db.messages().get("m-sched-1")!!.isScheduled); assertEquals(1, radio.sent.size)
        s.sendScheduledNow("m-sched-1"); assertEquals(1, radio.sent.size) // a second tap does nothing
        s.sendScheduledNow("unknown"); assertEquals(1, radio.sent.size)
    }

    @Test fun deliveryReportSwitchReachesTheRadio() = runBlocking {
        conv(); reportsOn = true
        sender().send("c1", "one"); reportsOn = false; sender().send("c1", "two")
        assertEquals(listOf(true, false), radio.reports) // read at the moment of sending
    }
}
