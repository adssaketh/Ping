package com.ping.sms

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.ping.sms.data.backup.BackupRestorer
import com.ping.sms.data.backup.BackupWriter
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.platform.CopyOtpReceiver
import com.ping.sms.platform.DefaultSmsRole
import com.ping.sms.platform.ReceiveRules
import com.ping.sms.platform.ScheduledSendReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Phase 4 on a real Android (emulator), `prod` build, with Ping as the DEFAULT SMS APP. Runs ONLY in .github/workflows/native-messaging.yml, which
 * first makes Ping the default app, grants the permissions and injects two texts through the emulator's modem (`adb emu sms send`), so the
 * real SMS_DELIVER broadcast reaches [com.ping.sms.platform.SmsReceiver]. Skipped everywhere else (no `messaging` argument).
 * Tests run in name order because they share what the injected texts left behind (notifications, inbox rows).
 * NEVER RUN YET: the first run is the first proof. Invented senders and texts only.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MessagingEmulatorTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val g get() = ctx.graph
    private val manager get() = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val otpSender = "AX-AXISBK-S"
    private val otpBody = "Your OTP is 482913. Do not share."
    private val bankSender = "AX-HDFCBK-S"
    private val bankBody = "INR 50.00 debited A/c no. XX0000 07-11-26. UPI/P2M/242037265935/Test shop"

    @Before fun onlyInTheMessagingJob() {
        assumeTrue("needs the messaging emulator job", InstrumentationRegistry.getArguments().getString("messaging") == "1" && ctx.packageName == "com.ping.sms")
    }

    private fun eventually(what: String, timeoutMs: Long = 20_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) { if (runCatching(check).getOrDefault(false)) return; Thread.sleep(300) }
        throw AssertionError("timed out waiting for: $what")
    }

    private fun active() = manager.activeNotifications.filter { it.id != ReceiveRules.SUMMARY_ID && it.id != ReceiveRules.SPAM_SUMMARY_ID }
    private fun title(n: android.service.notification.StatusBarNotification) = n.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun inboxBodies(): List<String> {
        val out = ArrayList<String>()
        ctx.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("body"), null, null, null)?.use { while (it.moveToNext()) out += it.getString(0) }
        return out
    }

    @Test fun t01_pingIsTheDefaultSmsApp() {
        assertTrue("the workflow could not make Ping the default SMS app", DefaultSmsRole.isDefault(ctx))
    }

    @Test fun t02_injectedTextsAreStoredInThePhonesInbox() {
        eventually("both texts in content://sms/inbox") { inboxBodies().containsAll(listOf(otpBody, bankBody)) }
    }

    @Test fun t03_otpTextIsNotifiedWithACopyButton() {
        eventually("the OTP notification") { active().any { title(it) == otpSender } }
        val n = active().first { title(it) == otpSender }.notification
        assertEquals(ReceiveRules.CHANNEL_ID, n.channelId)
        assertTrue("buttons: ${n.actions?.map { it.title }}", n.actions.orEmpty().any { it.title.toString() == "Copy OTP 482913" })
    }

    @Test fun t04_bankTextGetsAddToPaddhu() {
        eventually("the bank notification") { active().any { title(it) == bankSender } }
        val n = active().first { title(it) == bankSender }.notification
        assertTrue("buttons: ${n.actions?.map { it.title }}", n.actions.orEmpty().any { it.title.toString() == "Add to Paddhu" })
    }

    @Test fun t05_textsAreGroupedUnderOneSummary() {
        eventually("the group summary") { manager.activeNotifications.any { it.id == ReceiveRules.SUMMARY_ID && it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 } }
        assertTrue(active().filter { it.notification.group == ReceiveRules.GROUP_KEY }.size >= 2)
    }

    @Test fun t06_pingsOwnCopyKnowsTheConversationsAndUnreadCount() = runBlocking {
        g.sync.syncNow()
        val conv = g.db.conversations().getAll().firstOrNull { it.address == otpSender }
        assertNotNull("conversation of $otpSender", conv)
        assertTrue("unread: ${conv!!.unreadCount}", conv.unreadCount >= 1)
    }

    @Test fun t07_copyOtpButtonDismissesTheNotification() {
        val n = active().first { title(it) == otpSender }
        val intent = Intent(ctx, CopyOtpReceiver::class.java).setAction(CopyOtpReceiver.ACTION_COPY_OTP)
            .putExtra(CopyOtpReceiver.EXTRA_OTP, "482913").putExtra(CopyOtpReceiver.EXTRA_NOTIFICATION_ID, n.id)
        ctx.sendBroadcast(intent)
        eventually("the OTP notification to go away") { active().none { title(it) == otpSender } }
    }

    @Test fun t08_aSentTextLeavesTheSendingState() = runBlocking {
        val db = g.db
        db.conversations().insertIgnore(listOf(ConversationEntity("conv-emu", null, "5556", "5556", "5556", "personal", lastMessageTimestamp = 1L)))
        g.sender.send("conv-emu", "hello from the emulator test")
        val msg = db.messages().getForConversation("conv-emu").single { it.isMine }
        eventually("status to leave 'sending'", 30_000) { runBlocking { db.messages().get(msg.id)!!.status } != "sending" }
        val status = db.messages().get(msg.id)!!.status
        // the emulator's modem accepts the text; 'failed' would mean the send path itself is broken
        assertTrue("status was $status", status == "sent" || status == "delivered")
    }

    @Test fun t09_aDueScheduledTextGoesOutWithoutOpeningTheApp() = runBlocking {
        val db = g.db
        db.conversations().insertIgnore(listOf(ConversationEntity("conv-emu2", null, "5558", "5558", "5558", "personal", lastMessageTimestamp = 1L)))
        val now = System.currentTimeMillis()
        db.messages().insertOrReplace(MessageEntity("m-sched-emu", "conv-emu2", null, null, true, "scheduled hello", now, "sending", isScheduled = true, scheduledFor = now - 1_000))
        ctx.sendBroadcast(Intent(ctx, ScheduledSendReceiver::class.java).setAction("com.ping.sms.action.SCHEDULED_DUE"))
        eventually("the scheduled text to be released", 30_000) { runBlocking { db.messages().get("m-sched-emu")!!.let { !it.isScheduled && it.status != "sending" } } }
        assertTrue(runBlocking { db.messages().get("m-sched-emu")!!.status } in listOf("sent", "delivered"))
    }

    @Test fun t10_backupHoldsThePhonesMessagesAndRestoreFindsThemAlreadyThere() = runBlocking {
        val out = ByteArrayOutputStream()
        val written = BackupWriter(g.db, ctx.contentResolver).write(out, null, includeSms = true)
        val text = out.toString(Charsets.UTF_8)
        assertTrue("sms rows: ${written.sms}", written.sms >= 2)
        assertTrue(text.contains(otpBody) && text.contains(bankBody))
        val r = BackupRestorer(g.db, g.writer, g::isDefaultSmsApp).restore(ByteArrayInputStream(out.toByteArray()))
        assertTrue(r.message, r.ok)
        // every message of the file is already in the phone: nothing may be added twice
        assertTrue(r.message, r.message.contains("(${written.sms} were already there)") || r.message.contains(" 0 messages to your phone"))
    }
}
