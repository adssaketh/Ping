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
     * One SMS item of the export. The first four fields are the contract of the old app and are sent exactly as before; the four
     * enrichment fields are OPTIONAL (contract/ping-paddhu/SPEC.md): an older Paddhu ignores them, and they are left out when null.
     * Never personal data: only what Ping already knows about the SENDER.
     */
    data class Item(
        val id: String, val address: String, val body: String, val date: Long,
        val brand: String? = null, val brandKey: String? = null, val kind: String? = null, val category: String? = null,
    )

    const val KIND_TRANSACTION = "transaction"
    const val KIND_FIXED_DEPOSIT = "fixed_deposit"

    /** `kind` of a message that passes the Paddhu filter: a fixed deposit wins when both patterns match (decision of 6a, written in SPEC.md); null = not for Paddhu. */
    fun kindOf(body: String): String? = when {
        TransactionDetector.isFixedDepositSms(body) -> KIND_FIXED_DEPOSIT
        TransactionDetector.isTransactionSms(body) -> KIND_TRANSACTION
        else -> null
    }

    /**
     * The export JSON for [items]. Field order: app, type, version, createdAt (only when given), from, to, sms; inside an item: id, address, body,
     * date, then the optional fields. Address and body are NOT altered (Paddhu de-duplicates on them).
     */
    fun exportJson(items: List<Item>, from: Long, to: Long, createdAt: String? = null): String {
        val list = JSONArray()
        for (i in items) {
            val o = JSONObject().put("id", i.id).put("address", i.address).put("body", i.body).put("date", i.date)
            i.brand?.let { o.put("brand", it) }
            i.brandKey?.let { o.put("brandKey", it) }
            i.kind?.let { o.put("kind", it) }
            i.category?.let { o.put("category", it) }
            list.put(o)
        }
        val root = JSONObject().put("app", "Ping").put("type", "paddhu-sms-export").put("version", 1)
        if (createdAt != null) root.put("createdAt", createdAt)
        return root.put("from", from).put("to", to).put("sms", list).toString()
    }

    /** One SMS in the date-range export format: app, type, version 1, from = to = the SMS date, one item. Address and body are NOT altered. */
    fun exportJson(id: String, address: String, body: String, dateMs: Long, createdAt: String? = null, brand: String? = null, brandKey: String? = null, kind: String? = null, category: String? = null): String =
        com.ping.sms.domain.BrandTable.forSender(address).takeIf { brand == null && brandKey == null }.let { known ->
            exportJson(listOf(Item(id, address, body, dateMs, brand ?: known?.name, brandKey ?: known?.key, kind, category)), dateMs, dateMs, createdAt)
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
