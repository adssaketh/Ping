package com.ping.sms.platform

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import com.ping.sms.AppGraph
import com.ping.sms.domain.OtpExtractor
import com.ping.sms.domain.Phone
import com.ping.sms.ui.banner.BannerItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What happens when a text arrives (old order: store in the phone, tell the app, notify, hand to Paddhu), as ONE place:
 * 1. store in the phone's SMS store (only as default SMS app; `dev` never gets here), 2. system notification at once,
 * 3. bring Ping's own database up to date, 4. in-app banner and chime when the app is open.
 * The hand-over to Paddhu Pusthakam is [afterStored] (Phase 6a).
 */
open class ReceivePipeline(
    private val graph: AppGraph,
    private val notifier: Notifier,
    private val chime: Chime = Chime(),
    private val spam: SpamCheck = graph.spam,
    private val appOpen: () -> Boolean = { AppForeground.isOpen },
    private val log: (String) -> Unit = { AppLog.log("receive: $it") },
) {
    /** [storeInProvider] is false for the `dev` test broadcast (read-only build: nothing is written to the phone). */
    suspend fun handle(context: Context, sms: IncomingSms, storeInProvider: Boolean) = withContext(Dispatchers.IO) {
        if (storeInProvider) runCatching { store(context, sms) }.onFailure { log("store failed: ${it.message}") }

        val settings = graph.settings.current()
        val sender = ReceiveRules.cleanSender(sms.sender)
        val blocked = isBlocked(sender)
        val quiet = ReceiveRules.isQuiet(runCatching { spam.isSpam(sms.sender, sms.body) }.getOrDefault(false), blocked)
        notifier.show(sms, quiet)

        if (storeInProvider) runCatching { graph.sync.syncNow() }.onFailure { log("sync failed: ${it.message}") }
        afterStored(sms, quiet)

        val open = appOpen()
        if (ReceiveRules.playChime(settings, quiet, open)) chime.playReceived()
        if (ReceiveRules.showBanner(settings, quiet, open)) {
            val conv = graph.db.conversations().findForSender(Phone.key(sender), sender)
            val body = ReceiveRules.cleanBody(sms.body)
            graph.banner.show(
                BannerItem(
                    id = "notif-${System.currentTimeMillis()}", conversationId = conv?.id ?: "", senderName = conv?.displayName ?: sender,
                    phoneNumber = conv?.address ?: sender, text = body, timestamp = System.currentTimeMillis(), otpCode = OtpExtractor.extract(body),
                ),
            )
        }
    }

    /**
     * Hands a new bank message to Paddhu Pusthakam when the switch is on (Room outbox + WorkManager, never on the receiver's thread; `dev` only logs).
     * Spam is never sent (old rule); a blocked sender is not either.
     */
    protected open suspend fun afterStored(sms: IncomingSms, quiet: Boolean) {
        if (quiet) return
        val sender = ReceiveRules.cleanSender(sms.sender)
        val category = runCatching { graph.db.conversations().findForSender(Phone.key(sender), sender)?.category }.getOrNull()
        graph.paddhuAutoSend.onNewSms(sms.sender, sms.body, sms.timestamp, category)
    }

    private suspend fun isBlocked(sender: String): Boolean =
        graph.db.conversations().findForSender(Phone.key(sender), sender)?.isBlocked == true

    /** `SmsReceiver` step 1: put the message into the phone's inbox (unread, with the SIM when known). */
    private fun store(context: Context, sms: IncomingSms) {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, sms.sender)
            put(Telephony.Sms.BODY, sms.body)
            put(Telephony.Sms.DATE, sms.timestamp)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            if (sms.subscriptionId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, sms.subscriptionId)
        }
        context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
    }
}
