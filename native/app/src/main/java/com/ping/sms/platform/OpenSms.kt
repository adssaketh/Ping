package com.ping.sms.platform

import android.content.Intent
import com.ping.sms.AppGraph
import kotlinx.coroutines.channels.Channel

/**
 * "View SMS in Ping" (A5.2 item 6): Paddhu Pusthakam opens Ping on one message with an intent to `com.ping.sms`, action
 * `com.ping.sms.action.OPEN_SMS`, extras `address` (raw sender), `date` (ms, long) and `smsId` (the phone's SMS `_id`, the id Ping exported).
 * Everything is validated; anything unusable or a message that no longer exists does nothing but show "Message not found" (fails safe).
 * The intent only moves Ping's own screen to a message, it changes nothing.
 */
object OpenSmsRules {
    const val ACTION = "com.ping.sms.action.OPEN_SMS"
    const val EXTRA_ADDRESS = "address"
    const val EXTRA_DATE = "date"
    const val EXTRA_SMS_ID = "smsId"
    const val MSG_NOT_FOUND = "Message not found"
    private const val MAX_ADDRESS = 64
    private const val MAX_ID = 40
    private val ID = Regex("^[A-Za-z0-9_\\-]+$")

    data class Request(val address: String?, val date: Long?, val smsId: String?)

    /** null = not for us or nothing usable. At least a valid `smsId`, or an `address` together with a `date`, is required. */
    fun parse(action: String?, address: String?, date: Long?, smsId: String?): Request? {
        if (action != ACTION) return null
        val a = address?.takeIf { it.isNotEmpty() && it.length <= MAX_ADDRESS && it.none { c -> c.isISOControl() } }
        val d = date?.takeIf { it > 0 }
        val id = smsId?.takeIf { it.length <= MAX_ID && ID.matches(it) }
        if (id == null && (a == null || d == null)) return null
        return Request(a, d, id)
    }

    fun parse(intent: Intent?): Request? {
        intent ?: return null
        val raw = intent.extras?.get(EXTRA_DATE)
        val date = when (raw) { is Long -> raw; is Int -> raw.toLong(); is String -> raw.toLongOrNull(); else -> null }
        val sid = intent.extras?.get(EXTRA_SMS_ID)?.toString()
        return parse(intent.action, intent.getStringExtra(EXTRA_ADDRESS), date, sid)
    }

    /** The chat to open and the message to scroll to (and highlight), or null when it no longer exists. */
    data class Target(val conversationId: String, val messageId: String)

    suspend fun resolve(graph: AppGraph, r: Request): Target? {
        val bySms = r.smsId?.let { graph.db.messages().bySmsId(it) }
        val m = bySms ?: if (r.address != null && r.date != null) graph.db.messages().byAddressAndDate(r.address, r.date) else null
        return m?.let { Target(it.conversationId, it.id) }
    }
}

/** Carries the request from the activity to the UI exactly once (same pattern as [ShortcutHub]); the action is cleared so a rotation does not run it again. */
object OpenSmsHub {
    private val channel = Channel<OpenSmsRules.Request>(Channel.CONFLATED)
    val requests get() = channel

    fun handle(intent: Intent?): Boolean {
        val r = OpenSmsRules.parse(intent) ?: return false
        intent?.action = Intent.ACTION_MAIN
        channel.trySend(r)
        return true
    }
}
