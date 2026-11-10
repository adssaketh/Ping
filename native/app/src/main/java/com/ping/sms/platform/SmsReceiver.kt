package com.ping.sms.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.ping.sms.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Incoming text, delivered to the default SMS app (port of `SmsReceiver.java`; the work is in [ReceivePipeline]). */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isNullOrEmpty()) return

        val body = StringBuilder()
        var sender = ""
        var timestamp = System.currentTimeMillis()
        for (p in parts) if (p != null) {
            if (sender.isEmpty()) sender = p.displayOriginatingAddress ?: ""
            body.append(p.displayMessageBody ?: "")
            timestamp = p.timestampMillis
        }
        val sub = ReceiveRules.subscriptionId(intent.getIntExtra("subscription", -1), intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", -1))
        val sms = IncomingSms(sender, body.toString(), timestamp, sub)

        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val g = app.graph
                withTimeoutOrNull(9_000) { ReceivePipeline(g, Notifier(app)).handle(app, sms, storeInProvider = true) }
            } catch (e: Exception) {
                AppLog.log("receive: failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }
}
