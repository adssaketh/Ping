package com.ping.sms.platform

import android.content.ComponentName
import android.content.Intent
import com.ping.sms.domain.TransactionDetector
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hands ONE SMS to Paddhu Pusthakam (port of `PaddhuShare.java`; contract in master prompt A5.1, byte-compatible):
 * explicit `ACTION_SEND` to `ShareReceiverActivity`, type `text/plain`, the JSON in `EXTRA_TEXT`, `FLAG_ACTIVITY_NEW_TASK`.
 * The detection rules are NOT duplicated here: they live in [TransactionDetector] (proven against the old code by golden tests).
 * Phase 6 builds the other two paths (automatic send, date range) and the enrichment fields on top of this.
 */
object PaddhuShare {
    /** The ONE place the package is written for platform code (master prompt A1b). */
    const val PACKAGE = "com.mansaketh.paddhupusthakam"
    const val RECEIVER = "com.mansaketh.paddhupusthakam.ShareReceiverActivity"
    const val BUTTON_LABEL = "Add to Paddhu"

    /** `!spam && !looksLikePhoneNumber(sender) && isTransactionSms(body)` (the old notification: no button for spam or people). */
    fun offerButton(sender: String, body: String, quiet: Boolean): Boolean =
        !quiet && !TransactionDetector.looksLikePhoneNumber(sender) && TransactionDetector.isTransactionSms(body)

    /**
     * One SMS in the date-range export format: app, type, version 1, from = to = the SMS date, one item. Address and body are NOT altered.
     * [createdAt] (ISO, UTC) is sent only by the long-press path, like the old app; the notification button and automatic send leave it out.
     */
    fun exportJson(id: String, address: String, body: String, dateMs: Long, createdAt: String? = null): String {
        val sms = JSONObject().put("id", id).put("address", address).put("body", body).put("date", dateMs)
        val root = JSONObject().put("app", "Ping").put("type", "paddhu-sms-export").put("version", 1)
        if (createdAt != null) root.put("createdAt", createdAt)
        return root.put("from", dateMs).put("to", dateMs).put("sms", JSONArray().put(sms)).toString()
    }

    /** `new Date().toISOString()`: UTC with milliseconds. */
    fun isoNow(nowMs: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(nowMs))

    /** Long-press id: the phone's SMS `_id`, or `ping-<id>` for a message that only exists in Ping (`sendMessageToPaddhu`). */
    fun longPressId(smsId: String?, messageId: String): String = smsId ?: "ping-$messageId"

    const val MSG_OPENING = "Opening Paddhu Pusthakam"
    const val MSG_NOT_INSTALLED = "Paddhu Pusthakam is not installed on this phone"
    const val MSG_ONLY_RECEIVED = "Only received messages can be added"
    const val MSG_NOT_FOUND = "Message not found"
    const val MSG_COULD_NOT_OPEN = "Could not open Paddhu Pusthakam"
    const val MSG_DRY_RUN = "Test build: nothing was sent to Paddhu Pusthakam (the exact message is in Logs)"

    fun intentFor(json: String): Intent = Intent(Intent.ACTION_SEND).apply {
        component = ComponentName(PACKAGE, RECEIVER)
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, json)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
