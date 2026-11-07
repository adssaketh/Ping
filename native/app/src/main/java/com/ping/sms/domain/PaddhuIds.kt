package com.ping.sms.domain

/**
 * Id of one SMS as handed to Paddhu Pusthakam by the notification button and by automatic send
 * (PaddhuInbox.smsId). NEVER change: Paddhu de-duplicates by this id (master prompt A5.1). Also the primary key of the
 * outbox table, so the same message is never queued twice.
 */
object PaddhuIds {
    fun smsId(body: String, timestampMs: Long): String =
        "n" + timestampMs + "-" + Integer.toHexString(body.hashCode())
}
