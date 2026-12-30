package com.ping.sms.data

import com.ping.sms.data.sms.ContactRepository
import com.ping.sms.data.sms.ConversationActions
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.data.sms.UndoHub
import com.ping.sms.domain.SmsCategory
import com.ping.sms.data.sms.RawContact
import com.ping.sms.data.sms.RestoreSms
import com.ping.sms.data.sms.ReadOnlySmsWriter
import com.ping.sms.data.sms.SmsRepository
import com.ping.sms.data.sms.SmsSyncer
import com.ping.sms.data.sms.SyncWindow
import com.ping.sms.data.sms.WriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val T0 = 1_794_000_000_000L // a Saturday in Nov 2026

@RunWith(RobolectricTestRunner::class)
class SmsSyncTest {
    private val db = newDb()
    private val source = FakeSmsSource()
    private val contactsSource = FakeContactsSource()
    private val writer = RecordingWriter()
    private val contacts = ContactRepository(db, contactsSource, Dispatchers.Unconfined)
    private val repo = SmsRepository(db, source, writer, contacts, Dispatchers.Unconfined)
    @After fun close() = db.close()

    private val bank = "INR 50.00 debited A/c no. XX0000 UPI/P2M/1/Shop"

    @Test fun buildsConversationsLikeTheOldSync() = runBlocking {
        source.all = listOf(
            sms(1, 10, "AX-AXISBK-S", bank, T0, read = false),
            sms(2, 10, "AX-AXISBK-S", "Your a/c statement is ready", T0 - 1000, read = false),
            sms(3, 10, "AX-AXISBK-S", "INR 20.00 credited to A/c XX0000 by NEFT", T0 - 2000),
            sms(4, 11, "+919876500006", "see you", T0 - 5000, sub = 2),
            sms(5, 11, "+919876500006", "ok", T0 - 4000, sent = true),
            sms(6, 12, "", "no address", T0 - 9000), // empty thread id handled below
        )
        val out = repo.syncLatest()
        assertEquals(6, out.read); assertFalse(out.olderAvailable)
        val c10 = db.conversations().get("conv-dev-10")!!
        assertEquals("transactions", c10.category) // 2 of 3 are real transactions
        assertEquals(2, c10.unreadCount); assertEquals(T0, c10.lastMessageTimestamp); assertEquals(bank, c10.lastMessageText); assertEquals("10", c10.threadId)
        val c11 = db.conversations().get("conv-dev-11")!!
        assertEquals("personal", c11.category); assertEquals(2, c11.subscriptionId); assertEquals("ok", c11.lastMessageText)
        val m = db.messages().get("m-dev-5")!!
        assertTrue(m.isMine); assertEquals("delivered", m.status); assertEquals("5", m.smsId); assertEquals("+919876500006", m.address)
        assertEquals(6, db.messages().countProvider())
    }

    @Test fun anUnchangedInboxWritesNothing() = runBlocking {
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0))
        repo.syncLatest()
        val again = repo.syncLatest()
        assertEquals(0, again.stats.inserted); assertEquals(0, again.stats.updated); assertEquals(0, again.stats.deleted); assertEquals(0, again.stats.conversationsRecomputed)
    }

    /** Found on the phone: with a full 200-message window the oldest read message looked "new" at every sync. */
    @Test fun aFullWindowSettlesToZeroWrites() = runBlocking {
        source.all = (1..260).map { sms(it, 10 + it % 7, "AX-AXISBK-S", "INR $it.00 debited A/c XX0000", T0 + it, read = it % 3 == 0) }
        val first = repo.syncLatest(limit = 200)
        assertTrue(first.olderAvailable)
        repeat(3) {
            val again = repo.syncLatest(limit = 200)
            assertEquals("pass $it", com.ping.sms.data.sms.SyncStats(0, 0, 0, 0), again.stats)
        }
        // messages with the same time as the oldest read one, beyond the limit, are not deleted by a later window
        source.all = source.all + (1..3).map { sms(900 + it, 10, "AX-AXISBK-S", "tie $it", T0 + 61) }
        repo.syncLatest(limit = 400)
        val withTies = db.messages().countProvider()
        repo.syncLatest(limit = 200)
        assertEquals(withTies, db.messages().countProvider())
    }

    @Test fun userStateSurvivesSyncsAlsoForBusinessSenders() = runBlocking {
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0), sms(2, 11, "+919876500006", "hi", T0 - 10))
        repo.syncLatest()
        db.conversations().setPinned("conv-dev-10", true); db.conversations().setArchived("conv-dev-10", true); db.conversations().setBlocked("conv-dev-11", true)
        db.conversations().setDraft("conv-dev-11", "typing..."); db.messages().setStarred("m-dev-1", true)
        source.all = source.all + sms(3, 10, "AX-AXISBK-S", "INR 1.00 debited A/c XX0000", T0 + 5000, read = false)
        repo.syncLatest()
        val c = db.conversations().get("conv-dev-10")!!
        assertTrue(c.isPinned && c.isArchived); assertEquals(1, c.unreadCount); assertEquals(T0 + 5000, c.lastMessageTimestamp)
        assertTrue(db.conversations().get("conv-dev-11")!!.isBlocked); assertEquals("typing...", db.conversations().get("conv-dev-11")!!.draftText)
        assertTrue(db.messages().get("m-dev-1")!!.isStarred)
    }

    @Test fun loadingAnOlderYearNeverMovesTheLastMessageBack() = runBlocking {
        val y2023 = java.time.ZonedDateTime.of(2023, 5, 5, 10, 0, 0, 0, java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        source.all = (1..250).map { sms(it, 10, "AX-AXISBK-S", "INR $it.00 debited A/c XX0000", T0 + it) } + sms(900, 10, "AX-AXISBK-S", "INR 9.00 debited old A/c XX0000", y2023)
        val first = repo.syncLatest(limit = 200)
        assertTrue(first.olderAvailable)
        assertEquals(200, db.messages().countProvider()) // the old one is not loaded yet, and was not "deleted" either
        val before = db.conversations().get("conv-dev-10")!!
        repo.loadYear(2023, java.time.ZoneId.of("UTC"))
        val after = db.conversations().get("conv-dev-10")!!
        assertEquals(before.lastMessageTimestamp, after.lastMessageTimestamp); assertEquals(before.lastMessageText, after.lastMessageText)
        assertEquals(201, db.messages().countProvider()); assertEquals(listOf(2023), db.loadedYears().years())
        // the next latest-sync must not drop the year that was loaded (its date is older than the 200-window)
        repo.syncLatest(limit = 200)
        assertEquals(201, db.messages().countProvider())
    }

    @Test fun messagesDeletedElsewhereDisappearAndEmptyUnmarkedChatsGo() = runBlocking {
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0), sms(2, 11, "BANKX", "x", T0 - 1), sms(3, 12, "OTHER", "y", T0 - 2))
        repo.syncLatest()
        db.conversations().setPinned("conv-dev-12", true)
        source.all = emptyList()
        val out = repo.syncLatest()
        assertEquals(3, out.stats.deleted)
        assertNull(db.conversations().get("conv-dev-10")); assertNull(db.conversations().get("conv-dev-11"))
        assertTrue("pinned chats stay even without messages", db.conversations().get("conv-dev-12") != null)
    }

    @Test fun pingOnlyMessagesAreNeverTouchedBySync() = runBlocking {
        source.all = listOf(sms(1, 10, "+919876500006", "hi", T0))
        repo.syncLatest()
        db.messages().insertOrReplace(com.ping.sms.data.db.MessageEntity("m-sched-1", "conv-dev-10", null, null, true, "later", T0 + 10, "sending", isScheduled = true, scheduledFor = T0 + 99))
        db.messages().insertOrReplace(com.ping.sms.data.db.MessageEntity("m-2", "conv-dev-10", null, null, true, "failed one", T0 + 20, "failed"))
        source.all = emptyList() // the phone lost everything
        repo.syncLatest()
        assertEquals(2, db.messages().count()) // both Ping-only messages remain, so the chat remains too
        assertTrue(db.conversations().get("conv-dev-10") != null)
        db.messages().insertOrReplace(com.ping.sms.data.db.MessageEntity("m-3", "conv-dev-10", null, null, true, "done", T0, "delivered"))
        assertEquals(0, SmsSyncer(db).pruneSentCopies(false)); assertEquals(1, SmsSyncer(db).pruneSentCopies(true))
        assertEquals(2, db.messages().count())
    }

    @Test fun aChatStartedInPingBecomesTheThreadWhenTheFirstMessageArrives() = runBlocking {
        db.conversations().insertIgnore(listOf(com.ping.sms.data.db.ConversationEntity("conv-1", null, "+919876500006", "+919876500006", "9876500006", "personal", isPinned = true, draftText = "hey")))
        db.messages().insertOrReplace(com.ping.sms.data.db.MessageEntity("m-sched-9", "conv-1", null, null, true, "later", T0, "sending", isScheduled = true, scheduledFor = T0 + 1))
        source.all = listOf(sms(1, 10, "+91 98765 00006", "hello", T0))
        repo.syncLatest()
        assertNull(db.conversations().get("conv-1"))
        val c = db.conversations().get("conv-dev-10")!!
        assertTrue(c.isPinned); assertEquals("hey", c.draftText)
        assertEquals("conv-dev-10", db.messages().get("m-sched-9")!!.conversationId)
    }

    @Test fun contactsNamePeopleAndRecategorise() = runBlocking {
        source.all = listOf(sms(1, 10, "+919876500006", "Rs 100 debited, a/c XX1", T0), sms(2, 11, "+919876500006", "Rs 5 debited a/c XX1", T0 - 5))
        repo.syncLatest()
        assertEquals("+919876500006", db.conversations().get("conv-dev-10")!!.displayName)
        contactsSource.contacts = listOf(RawContact("5", "Mom", "+91 98765 00006".replace(" ", ""), true, "77"), RawContact("5", "Mom", "+919876500006", true, "77"))
        contactsSource.photos = mapOf("5" to byteArrayOf(1, 2, 3))
        val o = contacts.sync()
        assertTrue(o.changed); assertEquals(1, db.contacts().count()) // the same person and number twice is one contact
        repo.refreshAfterContactsChanged()
        assertEquals("Mom", db.conversations().get("conv-dev-10")!!.displayName)
        assertEquals("personal", db.conversations().get("conv-dev-10")!!.category) // a contact is always personal
        assertEquals("77", db.pictures().contactFileIds().single().fileId)
        assertFalse(contacts.sync().changed); assertEquals(1, contactsSource.photoReads) // unchanged: nothing fetched again
        contactsSource.contacts = listOf(RawContact("5", "Mom", "+919876500006", false, ""))
        contacts.sync()
        assertEquals(0, db.pictures().count("CONTACT")) // photo removed on the phone -> forgotten
    }

    @Test fun actionsGoThroughTheWriter() = runBlocking {
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0, read = false), sms(2, 10, "AX-AXISBK-S", "x", T0 - 1, read = false))
        repo.syncLatest()
        assertEquals(WriteResult.Done(), repo.markConversationRead("conv-dev-10"))
        assertEquals(listOf("AX-AXISBK-S"), writer.markRead); assertEquals(0, db.conversations().get("conv-dev-10")!!.unreadCount)
        repo.deleteMessage("m-dev-2")
        assertEquals(listOf("2"), writer.deleted); assertNull(db.messages().get("m-dev-2"))
        repo.deleteConversation("conv-dev-10")
        assertEquals(listOf("2", "1"), writer.deleted); assertNull(db.conversations().get("conv-dev-10"))
        assertEquals(2, repo.restore(listOf(RestoreSms("A", "b", 1, false), RestoreSms("A", "c", 2, true))).inserted)
    }

    @Test fun deletedMessagesGoToTheBinAndComeBack() = runBlocking {
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0), sms(2, 10, "AX-AXISBK-S", "x", T0 - 1))
        repo.syncLatest()
        repo.deleteMessage("m-dev-2", now = 1000L)
        assertEquals(listOf("m-dev-2"), db.trash().get(listOf("m-dev-2")).map { it.id })
        repo.deleteMessage("m-dev-1", toBin = false) // the OTP cleaner: not kept
        assertEquals(1, db.trash().get(listOf("m-dev-1", "m-dev-2")).size)
        assertEquals(WriteResult.Done(), repo.restoreFromBin(listOf("m-dev-2")))
        assertEquals(0, db.trash().get(listOf("m-dev-2")).size)
        repo.deleteMessage("m-dev-2", now = 1000L) // restore re-read it from the phone, so it can be deleted (and binned) again
        assertEquals(1, repo.emptyExpiredBin(now = 1000L + SmsRepository.BIN_DAYS * 86_400_000L + 1))
    }

    @Test fun aChosenTabIsRememberedForTheSender() = runBlocking {
        val actions = ConversationActions(db, PhotoRepository(db))
        source.all = listOf(sms(1, 10, "VM-HDFCBK-T", bank, T0))
        repo.syncLatest()
        actions.moveToTab("conv-dev-10", SmsCategory.PROMOTIONS)
        assertEquals("promotions", db.conversations().get("conv-dev-10")!!.category)
        // a new text from the same company (other operator letters) and a full recompute: the chosen tab stays
        source.all = listOf(sms(2, 10, "AX-HDFCBK-S", bank, T0 + 1), sms(1, 10, "VM-HDFCBK-T", bank, T0))
        repo.syncLatest(); repo.refreshAfterContactsChanged()
        assertEquals("promotions", db.conversations().get("conv-dev-10")!!.category)
        actions.moveToTab("conv-dev-10", null)
        repo.refreshAfterContactsChanged()
        assertTrue("automatic again", db.conversations().get("conv-dev-10")!!.category != "promotions")
    }

    @Test fun undoPutsADeletedMessageBack() = runBlocking {
        val undo = UndoHub(db, repo, kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined), showMs = 60_000)
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0), sms(2, 10, "AX-AXISBK-S", "x", T0 - 1))
        repo.syncLatest()
        repo.deleteMessage("m-dev-2")
        assertTrue(undo.offer("Message deleted", listOf("m-dev-2")))
        assertEquals("Message deleted", undo.item.value!!.label)
        assertEquals(WriteResult.Done(), undo.undo())
        assertNull(undo.item.value); assertEquals(0, db.trash().get(listOf("m-dev-2")).size)
        assertTrue("nothing to undo twice", undo.undo() == null)
        assertTrue("an id that never reached the bin shows no banner", !undo.offer("x", listOf("m-sched-1")))
        repo.deleteMessage("m-dev-2", now = 5L); undo.offer("again", listOf("m-dev-2")); undo.dismiss()
        assertNull(undo.item.value); assertEquals(1, db.trash().get(listOf("m-dev-2")).size) // dismissed: still in the bin
    }

    @Test fun theTestBuildChangesNothingOnThePhoneNorInTheMirror() = runBlocking {
        val dev = SmsRepository(db, source, ReadOnlySmsWriter(), contacts, Dispatchers.Unconfined)
        source.all = listOf(sms(1, 10, "AX-AXISBK-S", bank, T0))
        dev.syncLatest()
        assertEquals(WriteResult.NotAvailableInTestBuild, dev.deleteMessage("m-dev-1"))
        assertEquals(WriteResult.NotAvailableInTestBuild, dev.deleteConversation("conv-dev-10"))
        assertTrue(db.messages().get("m-dev-1") != null && db.conversations().get("conv-dev-10") != null)
        assertEquals(WriteResult.NotAvailableInTestBuild, dev.restore(listOf(RestoreSms("A", "b", 1, false))).outcome)
        assertEquals(WriteResult.NotAvailableInTestBuild, dev.markConversationRead("conv-dev-10"))
    }

    @Test fun liveChangesTriggerAfterAPause() = runBlocking {
        val first = kotlinx.coroutines.withTimeout(5000) {
            kotlinx.coroutines.coroutineScope {
                val job = this.async(Dispatchers.Default) { repo.liveChanges().first() }
                kotlinx.coroutines.delay(200); source.changed.emit(Unit); source.changed.emit(Unit); job.await()
            }
        }
        assertEquals(Unit, first)
    }

    @Test fun yearsAreCountedPerYear() = runBlocking {
        val y = { yr: Int -> java.time.ZonedDateTime.of(yr, 6, 1, 0, 0, 0, 0, java.time.ZoneId.of("UTC")).toInstant().toEpochMilli() }
        source.all = listOf(sms(1, 1, "A", "a", y(2025)), sms(2, 1, "A", "b", y(2025) + 1), sms(3, 1, "A", "c", y(2021)))
        assertEquals(listOf(2025 to 2, 2021 to 1), repo.years().map { it.year to it.count })
    }

    @Test fun windowRules() {
        val raw = (1..5).map { sms(it, 1, "A", "x", 100L + it) }
        assertEquals(SyncWindow(0, Long.MAX_VALUE), SyncWindow.of(raw, 10, 0, 0))
        assertEquals(SyncWindow(101, Long.MAX_VALUE, limited = true), SyncWindow.of(raw, 5, 0, 0)) // oldest read is 101: compared, never deleted
        assertEquals(SyncWindow(50, 200), SyncWindow.of(raw, 10, 50, 200))
    }
}
