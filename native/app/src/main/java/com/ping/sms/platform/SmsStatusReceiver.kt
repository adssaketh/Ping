package com.ping.sms.platform

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import com.ping.sms.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The "sent" and "delivered" results of texts sent with [SmsSending] (port of `SmsStatusReceiver.java`). It updates the phone's
 * SMS store and Ping's own copy of the message (the old app only told the screen while it was open; the database now always knows).
 */
class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = when (intent?.action) {
            SendRules.ACTION_SENT -> SendAction.SENT
            SendRules.ACTION_DELIVERED -> SendAction.DELIVERED
            else -> return
        }
        val messageId = intent.getStringExtra(SendRules.EXTRA_MESSAGE_ID)
        val uri = intent.getStringExtra(SendRules.EXTRA_URI)?.let(Uri::parse)
        val partIndex = intent.getIntExtra(SendRules.EXTRA_PART_INDEX, 0)
        val partCount = intent.getIntExtra(SendRules.EXTRA_PART_COUNT, 1)
        val out = SendRules.outcome(action, resultCode, partIndex, partCount)

        out.providerType?.let { updateProviderType(context, uri, it) }
        out.providerStatus?.let { updateProviderStatus(context, uri, it) }
        val status = out.uiStatus
        if (status != null && messageId != null) {
            val app = context.applicationContext
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try { app.graph.db.messages().advanceStatus(messageId, status) }
                catch (e: Exception) { AppLog.log("send: status update failed: ${e.message}") }
                finally { pending.finish() }
            }
        }
    }

    companion object {
        fun updateProviderType(context: Context, uri: Uri?, type: Int) = update(context, uri, Telephony.Sms.TYPE, type)
        private fun updateProviderStatus(context: Context, uri: Uri?, status: Int) = update(context, uri, Telephony.Sms.STATUS, status)

        private fun update(context: Context, uri: Uri?, column: String, value: Int) {
            if (uri == null) return
            try { context.contentResolver.update(uri, ContentValues().apply { put(column, value) }, null, null) }
            catch (e: Exception) { /* not the default SMS app any more, or the row was deleted */ }
        }
    }
}
