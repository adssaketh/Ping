package com.ping.sms.platform

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.telephony.TelephonyManager

/** "Respond via message" (for example declining a call with a text): Android starts this with a `smsto:` URI and the reply (port of `HeadlessSmsSendService.java`). */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && TelephonyManager.ACTION_RESPOND_VIA_MESSAGE == intent.action) {
            val recipient = SendRules.respondRecipient(intent.data?.schemeSpecificPart) { Uri.decode(it) }
            val text = SendRules.respondText(intent.getStringExtra(Intent.EXTRA_TEXT), intent.getStringExtra("sms_body"))
            if (recipient != null && text != null) {
                try { SmsSending.send(this, recipient, text, null, null) }
                catch (e: Exception) { AppLog.log("respond via message: send failed: ${e.message}") }
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
