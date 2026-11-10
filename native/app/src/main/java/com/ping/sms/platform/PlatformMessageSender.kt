package com.ping.sms.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.sms.MessageSender
import com.ping.sms.data.sms.WriteResult

/**
 * The real sender of the `prod` build (port of `deliverOutgoing`, the scheduler ticker, `sendScheduledNow` and `sendMessage` in
 * `SMSContext.tsx`). The text first appears in the chat as "sending", then goes to the radio; the carrier's reports (see
 * [SmsStatusReceiver]) move it to sent / delivered / failed. A text that could not be handed over stays in the chat as "failed".
 */
class PlatformMessageSender(
    private val app: Context,
    private val db: PingDatabase,
    /** plays the "sent" chime when the setting allows (the old `soundFx.playSent()`) */
    private val onSent: suspend () -> Unit,
    private val radio: (to: String, text: String, messageId: String, subscriptionId: Int?, deliveryReports: Boolean) -> Unit =
        { to, text, id, sub, reports -> SmsSending.send(app, to, text, id, sub, reports) },
    /** the "SMS Delivery Reports" switch, read at the moment of sending */
    private val deliveryReports: suspend () -> Boolean = { true },
    private val canSend: () -> Boolean = { ContextCompat.checkSelfPermission(app, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED },
) : MessageSender {
    private val dispatched = HashSet<String>()

    override suspend fun send(conversationId: String, text: String): WriteResult {
        val conv = db.conversations().get(conversationId) ?: return WriteResult.Failed("Conversation not found")
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return WriteResult.Failed("Nothing to send")
        val now = System.currentTimeMillis()
        val id = SendRules.newMessageId(now, java.lang.Long.toString((Math.random() * 36 * 36 * 36 * 36 * 36).toLong(), 36).padStart(5, '0'))
        db.messages().insertOrReplace(
            MessageEntity(id = id, conversationId = conversationId, smsId = null, isMine = true, text = trimmed, timestamp = now, status = "sending", subscriptionId = conv.subscriptionId)
        )
        touchConversation(conv.id, trimmed, now)
        playSent()
        deliver(id, conv.address, conv.subscriptionId, trimmed)
        return WriteResult.Done()
    }

    /** Releases the scheduled texts that are due (called every 2 s while the app is open, like the old ticker). Returns how many. */
    override suspend fun releaseDue(now: Long): Int {
        val due = SendRules.dueIds(db.messages().scheduled().map { it.id to it.scheduledFor }, now, dispatched)
        due.forEach { release(it, now) }
        return due.size
    }

    override suspend fun sendScheduledNow(messageId: String): WriteResult {
        if (messageId in dispatched) return WriteResult.Done(0)
        return if (release(messageId, System.currentTimeMillis())) WriteResult.Done() else WriteResult.Done(0)
    }

    private suspend fun release(messageId: String, now: Long): Boolean {
        val msg = db.messages().get(messageId)?.takeIf { it.isScheduled } ?: return false
        if (!dispatched.add(messageId)) return false
        if (db.messages().releaseScheduled(messageId, now) == 0) return false
        val conv = db.conversations().get(msg.conversationId)
        if (conv != null) touchConversation(conv.id, msg.text, now)
        playSent()
        if (conv == null) db.messages().setStatus(messageId, "failed") else deliver(messageId, conv.address, conv.subscriptionId, msg.text)
        return true
    }

    private suspend fun deliver(messageId: String, to: String, subscriptionId: Int?, text: String) {
        try {
            if (!canSend()) throw SecurityException("SEND_SMS permission is required")
            radio(to, text, messageId, subscriptionId, deliveryReports())
            // handed to the radio; the carrier's result arrives later as a report
            db.messages().advanceStatus(messageId, "sent")
        } catch (e: Exception) {
            AppLog.log("send: failed: ${e.message}")
            db.messages().setStatus(messageId, "failed")
        }
    }

    private suspend fun touchConversation(id: String, text: String, at: Long) {
        val c = db.conversations().get(id) ?: return
        db.conversations().updateDerived(c.id, c.threadId, c.address, c.displayName, c.phoneKey, c.category, c.unreadCount, text, at)
    }

    private suspend fun playSent() = onSent()
}
