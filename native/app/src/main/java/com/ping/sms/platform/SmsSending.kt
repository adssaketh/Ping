package com.ping.sms.platform

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import java.util.concurrent.atomic.AtomicInteger

/**
 * Hands one text to the radio (port of `SmsSender.java`): chooses the SIM, records the text in the phone's store as OUTBOX (only
 * possible while Ping is the default SMS app) and wires the "sent" and "delivered" reports to [SmsStatusReceiver].
 * `prod` only: `dev` never reaches this (its [com.ping.sms.data.sms.MessageSender] is a no-op).
 */
object SmsSending {
    class Result(val timestamp: Long, val subscriptionId: Int)

    private val requestCodes = AtomicInteger(1)

    /** @param subscriptionId the SIM to use, or null / -1 for the phone's default SMS SIM */
    @Throws(Exception::class)
    fun send(context: Context, to: String, message: String, messageId: String?, subscriptionId: Int?, deliveryReports: Boolean = true): Result {
        val app = context.applicationContext
        val subId = SendRules.resolveSubscriptionId(subscriptionId, { SubscriptionManager.isValidSubscriptionId(it) }, SubscriptionManager.getDefaultSmsSubscriptionId())
        val manager = smsManager(app, subId)
        val now = System.currentTimeMillis()
        val providerUri = insertOutbox(app, to, message, now, subId)

        val parts = manager.divideMessage(message)
        val count = maxOf(parts.size, 1)
        val sent = ArrayList<PendingIntent>(count)
        val delivered = ArrayList<PendingIntent?>(count)
        for (i in 0 until count) {
            sent.add(statusIntent(app, SendRules.ACTION_SENT, messageId, providerUri, i, count))
            delivered.add(if (SendRules.wantsDeliveryReport(i, count, deliveryReports)) statusIntent(app, SendRules.ACTION_DELIVERED, messageId, providerUri, i, count) else null)
        }
        try {
            if (count > 1) manager.sendMultipartTextMessage(to, null, parts, sent, delivered)
            else manager.sendTextMessage(to, null, message, sent[0], delivered[0])
        } catch (e: Exception) {
            SmsStatusReceiver.updateProviderType(app, providerUri, Telephony.Sms.MESSAGE_TYPE_FAILED)
            throw e
        }
        return Result(now, subId)
    }

    private fun smsManager(context: Context, subId: Int): SmsManager {
        val base = context.getSystemService(SmsManager::class.java)
        return if (subId >= 0 && base != null) base.createForSubscriptionId(subId) else base ?: @Suppress("DEPRECATION") SmsManager.getDefault()
    }

    private fun insertOutbox(context: Context, to: String, message: String, now: Long, subId: Int): Uri? = try {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, to)
            put(Telephony.Sms.BODY, message)
            put(Telephony.Sms.DATE, now)
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
            if (subId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
        }
        // Only succeeds while Ping is the default SMS app; otherwise Android refuses the write.
        context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
    } catch (e: Exception) { null }

    private fun statusIntent(context: Context, action: String, messageId: String?, uri: Uri?, index: Int, count: Int): PendingIntent {
        val intent = Intent(context, SmsStatusReceiver::class.java).setAction(action)
        if (messageId != null) intent.putExtra(SendRules.EXTRA_MESSAGE_ID, messageId)
        if (uri != null) intent.putExtra(SendRules.EXTRA_URI, uri.toString())
        intent.putExtra(SendRules.EXTRA_PART_INDEX, index)
        intent.putExtra(SendRules.EXTRA_PART_COUNT, count)
        return PendingIntent.getBroadcast(context, requestCodes.getAndIncrement(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
