package com.ping.sms.data

import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.sms.ConversationActions
import com.ping.sms.data.sms.PhotoRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** `startNewConversation` (SMSContext.tsx 1185-1226) on invented numbers. */
@RunWith(RobolectricTestRunner::class)
class StartNewConversationTest {
    private val db = newDb()
    private val actions = ConversationActions(db, PhotoRepository(db))
    @After fun close() = db.close()

    private fun seed(id: String, address: String, archived: Boolean = false) = runBlocking {
        db.conversations().insertIgnore(listOf(ConversationEntity(id = id, threadId = id, address = address, displayName = address, phoneKey = "", category = "personal", isArchived = archived)))
    }

    @Test fun createsADraftConversationForANewNumber() = runBlocking {
        val id = actions.startNew(null, "  +91 90000 00002 ", now = 1_000L)
        assertEquals("conv-1000", id)
        val c = db.conversations().get(id)!!
        assertEquals("+91 90000 00002", c.address); assertEquals("+91 90000 00002", c.displayName)
        assertEquals("personal", c.category); assertEquals("Draft conversation", c.lastMessageText); assertEquals(1_000L, c.lastMessageTimestamp)
        assertNull(c.threadId); assertFalse(c.isPinned || c.isArchived || c.isBlocked); assertEquals(0, c.unreadCount)
        assertTrue(c.phoneKey.isNotEmpty())
    }

    @Test fun usesTheGivenNameElseTheSavedContactNameElseTheNumber() = runBlocking {
        val named = actions.startNew("Asha Demo", "+91 90000 00003", now = 1L)
        assertEquals("Asha Demo", db.conversations().get(named)!!.displayName)

        val key = com.ping.sms.domain.Phone.key("+91 90000 00004")
        db.contacts().upsert(listOf(ContactEntity(id = "k1", name = "Ravi Demo", phoneNumber = "+91 90000 00004", phoneKey = key)))
        val saved = actions.startNew(null, "+91 90000 00004", now = 2L)
        assertEquals("Ravi Demo", db.conversations().get(saved)!!.displayName)
    }

    @Test fun opensTheExistingChatForTheSameNumberWrittenAnotherWay() = runBlocking {
        seed("t1", "+91 90000 00005")
        assertEquals("t1", actions.startNew(null, "9000000005"))
        assertEquals(1, db.conversations().getAll().size)
    }

    @Test fun bringsAnArchivedChatBack() = runBlocking {
        seed("t2", "+91 90000 00006", archived = true)
        assertEquals("t2", actions.startNew("Anyone", "+91 90000 00006"))
        assertFalse(db.conversations().get("t2")!!.isArchived)
    }

    @Test fun aSenderNameMatchesIgnoringCaseAndIsNotMixedWithNumbers() = runBlocking {
        seed("t3", "AX-TESTBK-S")
        assertEquals("t3", actions.startNew(null, "ax-testbk-s"))
        val other = actions.startNew(null, "AX-OTHERX-S", now = 5L)
        assertEquals("conv-5", other)
        assertEquals("", db.conversations().get(other)!!.phoneKey)
    }
}
