package com.ping.sms.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ping.sms.data.backup.BackupFormat
import com.ping.sms.data.backup.BackupRestorer
import com.ping.sms.data.backup.BackupWriter
import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.sms.RestoreResult
import com.ping.sms.data.sms.RestoreSms
import com.ping.sms.data.sms.SmsWriter
import com.ping.sms.data.sms.WriteResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Backup file (format 3, unchanged) and restore: invented data only. */
@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val db = newDb()
    @After fun close() = db.close()

    private class FakeWriter : SmsWriter {
        val restored = ArrayList<RestoreSms>(); var batches = 0
        override fun markThreadRead(address: String) = WriteResult.NotAvailableInTestBuild
        override fun delete(smsId: String) = WriteResult.NotAvailableInTestBuild
        override fun restore(messages: List<RestoreSms>): RestoreResult { batches++; restored += messages; return RestoreResult(messages.size, 0, WriteResult.Done(messages.size)) }
    }

    private suspend fun seed() {
        db.conversations().insertIgnore(listOf(
            ConversationEntity("conv-dev-7", "7", "AX-AXISBK-S", "AX-AXISBK-S", "", "transactions", isPinned = true, draftText = "hi", lastMessageText = "INR 5 debited", lastMessageTimestamp = 1000L),
            ConversationEntity("conv-dev-9", "9", "+919876500006", "Asha", "9876500006", "personal", isArchived = true, isBlocked = true, lastMessageTimestamp = 900L),
        ))
        db.messages().insertIgnore(listOf(
            MessageEntity("m-dev-100", "conv-dev-7", "100", "AX-AXISBK-S", false, "INR 5 debited", 1000L, "delivered", isStarred = true),
            MessageEntity("m-dev-101", "conv-dev-9", "101", "+919876500006", false, "hello", 900L, "delivered"),
            MessageEntity("m-sched-1", "conv-dev-9", null, null, true, "later", 950L, "sending", isScheduled = true, scheduledFor = 5000L),
        ))
        db.contacts().upsertIgnore(listOf(ContactEntity("contact-1-9876500006", "Asha", "+919876500006", "9876500006")))
    }

    private suspend fun backup(section: String?): String {
        val out = ByteArrayOutputStream()
        BackupWriter(db, ApplicationProvider.getApplicationContext<Context>().contentResolver, now = { 1_794_000_000_000L }).write(out, section, includeSms = false)
        return out.toString(Charsets.UTF_8)
    }

    @Test fun fileNamesAndMessages() {
        assertEquals("ping-sms-backup-2026-11-10.json", BackupFormat.fileName(null, "2026-11-10"))
        assertEquals("ping-sms-backup-transactions-2026-11-10.json", BackupFormat.fileName("transactions", "2026-11-10"))
        assertEquals("Backed up 12 messages", BackupFormat.savedMessage(12, null))
        assertEquals("Backed up 3 messages (personal)", BackupFormat.savedMessage(3, "personal"))
    }

    @Test fun fileHasTheOldShape() = runBlocking {
        seed()
        val json = backup(null)
        assertTrue(json.startsWith("{\"app\":\"Ping\",\"version\":3,\"createdAt\":\"2026-"))
        val o = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject
        assertEquals(listOf("app", "version", "createdAt", "sms", "section", "conversations", "messages", "contacts"), o.keys.toList())
        assertEquals(2, (o["conversations"] as kotlinx.serialization.json.JsonArray).size)
        assertEquals(3, (o["messages"] as kotlinx.serialization.json.JsonArray).size)
        assertTrue(json.contains("\"sender\":\"me\"") && json.contains("\"isScheduled\":true,\"scheduledFor\":5000"))
    }

    @Test fun oneSectionTakesOnlyItsOwnConversationsAndContacts() = runBlocking {
        seed()
        val json = backup("personal")
        assertTrue(json.contains("\"section\":\"personal\""))
        assertTrue(json.contains("conv-dev-9") && !json.contains("conv-dev-7"))
        assertTrue(json.contains("contact-1-9876500006"))
    }

    @Test fun restoreIntoAnotherPhoneBringsBackThePinsStarsAndScheduledText() = runBlocking {
        seed(); val json = backup(null)
        // a fresh phone: the same senders under DIFFERENT thread ids, the messages already restored by the provider
        val other = newDb()
        other.conversations().insertIgnore(listOf(
            ConversationEntity("conv-dev-70", "70", "AX-AXISBK-S", "AX-AXISBK-S", "", "transactions", lastMessageTimestamp = 1000L),
            ConversationEntity("conv-dev-90", "90", "+919876500006", "Asha", "9876500006", "personal", lastMessageTimestamp = 900L),
        ))
        other.messages().insertIgnore(listOf(MessageEntity("m-dev-1000", "conv-dev-70", "1000", "AX-AXISBK-S", false, "INR 5 debited", 1000L, "delivered")))
        val writer = FakeWriter()
        val r = BackupRestorer(other, writer, { true }).restore(ByteArrayInputStream(json.toByteArray()))
        assertTrue(r.ok); assertEquals("Restored your conversations in Ping.", r.message)
        val bank = other.conversations().get("conv-dev-70")!!
        assertTrue(bank.isPinned); assertEquals("hi", bank.draftText)
        val asha = other.conversations().get("conv-dev-90")!!
        assertTrue(asha.isArchived && asha.isBlocked)
        assertTrue(other.messages().get("m-dev-1000")!!.isStarred) // matched by time and text
        val scheduled = other.messages().getForConversation("conv-dev-90").single { it.isScheduled }
        assertEquals("later", scheduled.text); assertEquals(5000L, scheduled.scheduledFor)
        assertEquals(2, other.conversations().getAll().size) // nothing duplicated
        other.close()
    }

    @Test fun oldAppBackupWithPhoneMessagesIsWrittenBackInBatches() = runBlocking {
        val sms = (1..1203).joinToString(",") { """{"id":"$it","threadId":"7","address":"AX-AXISBK-S","body":"msg $it","date":${1000 + it},"isSent":${it % 2 == 0},"isRead":true}""" }
        val file = """{"app":"Ping","version":3,"createdAt":"2026-11-01T00:00:00.000Z","sms":[$sms],"conversations":[],"messages":[]}"""
        val w = FakeWriter()
        val r = BackupRestorer(db, w, { true }).restore(ByteArrayInputStream(file.toByteArray()))
        assertEquals("Restored 1203 messages to your phone (0 were already there).", r.message)
        assertEquals(3, w.batches); assertEquals(1203, w.restored.size)
        assertEquals(RestoreSms("AX-AXISBK-S", "msg 2", 1002L, true), w.restored[1])
    }

    @Test fun notDefaultSmsAppOnlyRestoresPingsOwnData() = runBlocking {
        val file = """{"app":"Ping","version":3,"sms":[{"id":"1","address":"X","body":"b","date":5,"isSent":false}],"conversations":[],"messages":[]}"""
        val w = FakeWriter()
        val r = BackupRestorer(db, w, { false }).restore(ByteArrayInputStream(file.toByteArray()))
        assertTrue(r.ok); assertTrue(r.message.endsWith("make Ping the default SMS app and restore again.")); assertTrue(w.restored.isEmpty())
    }

    @Test fun notABackupIsRefused() = runBlocking {
        for (bad in listOf("not json", "{}", """{"conversations":[]}""", "[1,2]")) {
            val r = BackupRestorer(db, FakeWriter(), { true }).restore(ByteArrayInputStream(bad.toByteArray()))
            assertFalse(bad, r.ok); assertEquals("That file is not a valid Ping backup.", r.message)
        }
    }
}
