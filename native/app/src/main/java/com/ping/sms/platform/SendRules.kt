package com.ping.sms.platform

import android.app.Activity
import android.provider.Telephony

/** What the phone reports for one part of an outgoing text. */
enum class SendAction { SENT, DELIVERED }

/** What to do after one report: the new status for Ping's own copy (null = none) and what to write into the phone's SMS store. */
data class StatusOutcome(val uiStatus: String?, val providerType: Int?, val providerStatus: Int?)

/**
 * Pure rules of the send path, ported from `SmsSender.java`, `SmsStatusReceiver.java`, `HeadlessSmsSendService.java` and the
 * send / schedule code of `SMSContext.tsx`. Everything that needs no Android object lives here so it can be tested exactly.
 */
object SendRules {
    const val ACTION_SENT = "com.ping.sms.SMS_SENT"
    const val ACTION_DELIVERED = "com.ping.sms.SMS_DELIVERED"
    const val EXTRA_MESSAGE_ID = "messageId"
    const val EXTRA_URI = "providerUri"
    const val EXTRA_PART_INDEX = "partIndex"
    const val EXTRA_PART_COUNT = "partCount"

    /** How often the open app looks for scheduled texts that are due (`setInterval(..., 2000)`). */
    const val SCHEDULE_TICK_MS = 2000L

    /**
     * `resolveSubscriptionId`: the SIM asked for if it is valid, else the phone's default SMS SIM if valid, else -1.
     * (The old code passed `-1` when the conversation had no SIM.)
     */
    fun resolveSubscriptionId(requested: Int?, isValid: (Int) -> Boolean, defaultSmsSubscription: Int): Int {
        if (requested != null && requested >= 0 && isValid(requested)) return requested
        if (isValid(defaultSmsSubscription)) return defaultSmsSubscription
        return -1
    }

    /** A delivery report is asked for on the LAST part only, to avoid noisy duplicates. */
    /**
     * The delivery report is asked for on the LAST part only. [enabled] is the "SMS Delivery Reports" switch: the old app never read it (it
     * always asked); since 10 Nov 2026 it is real. Off = the text stays "sent" and never becomes "delivered".
     */
    fun wantsDeliveryReport(partIndex: Int, partCount: Int, enabled: Boolean = true): Boolean = enabled && partIndex == partCount - 1

    /**
     * `SmsStatusReceiver.onReceive`. A failed part marks the whole message failed; "sent" counts only when the LAST part went out;
     * a delivery report that says OK is "delivered", one that says not OK only changes the phone's status column.
     */
    fun outcome(action: SendAction, resultCode: Int, partIndex: Int, partCount: Int): StatusOutcome = when (action) {
        SendAction.SENT ->
            if (resultCode != Activity.RESULT_OK) StatusOutcome("failed", Telephony.Sms.MESSAGE_TYPE_FAILED, null)
            else if (partIndex >= partCount - 1) StatusOutcome("sent", Telephony.Sms.MESSAGE_TYPE_SENT, null)
            else StatusOutcome(null, null, null)
        SendAction.DELIVERED ->
            if (resultCode == Activity.RESULT_OK) StatusOutcome("delivered", null, Telephony.Sms.STATUS_COMPLETE)
            else StatusOutcome(null, null, Telephony.Sms.STATUS_FAILED)
    }

    /** `Message id` Ping gives a text it sends (`m-<ms>-<5 random chars>`). */
    fun newMessageId(nowMs: Long, random: String): String = "m-$nowMs-$random"

    /**
     * `HeadlessSmsSendService`: the first recipient of a `smsto:` URI (query string and extra recipients dropped, percent-decoded,
     * trimmed), or null when there is none.
     */
    fun respondRecipient(schemeSpecificPart: String?, decode: (String) -> String): String? {
        var r = schemeSpecificPart ?: return null
        val q = r.indexOf('?'); if (q >= 0) r = r.substring(0, q)
        val comma = r.indexOf(','); if (comma >= 0) r = r.substring(0, comma)
        r = decode(r).trim()
        return r.ifEmpty { null }
    }

    /** The reply text of a respond-via-message request: `EXTRA_TEXT`, else `sms_body`; blank means do not send. */
    fun respondText(extraText: String?, smsBody: String?): String? = (extraText ?: smsBody)?.takeIf { it.isNotBlank() }

    /** The scheduled texts that are due now and were not handed to the radio yet, in the order they were scheduled. */
    fun dueIds(scheduled: List<Pair<String, Long?>>, now: Long, alreadyDispatched: Set<String>): List<String> =
        scheduled.filter { (id, at) -> at != null && at <= now && id !in alreadyDispatched }.map { it.first }
}
