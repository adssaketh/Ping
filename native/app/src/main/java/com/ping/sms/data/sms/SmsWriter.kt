package com.ping.sms.data.sms

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.telephony.PhoneNumberUtils

/** A message to put back into the phone's SMS store (old `BackupSms`). */
data class RestoreSms(val address: String, val body: String, val date: Long, val isSent: Boolean)

/**
 * Everything that CHANGES the phone's SMS store. Two implementations: [ProviderSmsWriter] (`prod`) and
 * [ReadOnlySmsWriter] (`dev`, master prompt A1b: shows "Not available in the test build" and touches nothing).
 */
interface SmsWriter {
    /** Marks unread received messages from this address as read in the system store (only works as the default SMS app). */
    fun markThreadRead(address: String): WriteResult
    /** Removes one message by its `_id` in the system store (only works as the default SMS app). */
    fun delete(smsId: String): WriteResult
    /** Puts backed-up messages back (Ping must be the default SMS app); skips the ones already there. */
    fun restore(messages: List<RestoreSms>): RestoreResult
}

data class RestoreResult(val inserted: Int, val skipped: Int, val outcome: WriteResult)

class ReadOnlySmsWriter : SmsWriter {
    override fun markThreadRead(address: String): WriteResult = WriteResult.NotAvailableInTestBuild
    override fun delete(smsId: String): WriteResult = WriteResult.NotAvailableInTestBuild
    override fun restore(messages: List<RestoreSms>): RestoreResult = RestoreResult(0, 0, WriteResult.NotAvailableInTestBuild)
}

class ProviderSmsWriter(private val context: Context, private val isDefaultSmsApp: () -> Boolean) : SmsWriter {
    private val cr: ContentResolver get() = context.contentResolver

    override fun markThreadRead(address: String): WriteResult {
        if (address.isBlank()) return WriteResult.Failed("address is required")
        return try {
            var updated = 0
            cr.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf("_id", "address"), "read = 0", null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow("_id")
                val iAddr = c.getColumnIndexOrThrow("address")
                while (c.moveToNext()) {
                    val rowAddress = c.getString(iAddr)
                    if (rowAddress != null && PhoneNumberUtils.compare(rowAddress, address)) {
                        val values = ContentValues().apply { put(Telephony.Sms.READ, 1); put(Telephony.Sms.SEEN, 1) }
                        updated += cr.update(Uri.parse("content://sms/${c.getLong(iId)}"), values, null, null)
                    }
                }
            }
            WriteResult.Done(updated)
        } catch (e: Exception) {
            WriteResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    override fun delete(smsId: String): WriteResult = try {
        val rows = cr.delete(Uri.parse("content://sms/$smsId"), null, null)
        if (rows > 0) WriteResult.Done(rows) else WriteResult.Failed("nothing deleted")
    } catch (e: Exception) {
        WriteResult.Failed(e.message ?: e.javaClass.simpleName)
    }

    override fun restore(messages: List<RestoreSms>): RestoreResult {
        if (!isDefaultSmsApp()) return RestoreResult(0, 0, WriteResult.NotDefaultSmsApp)
        var inserted = 0
        var skipped = 0
        return try {
            for (m in messages) {
                if (m.address.isEmpty() || m.body.isEmpty() || m.date <= 0L) continue
                val exists = cr.query(
                    Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms._ID),
                    "${Telephony.Sms.ADDRESS}=? AND ${Telephony.Sms.DATE}=? AND ${Telephony.Sms.BODY}=?",
                    arrayOf(m.address, m.date.toString(), m.body), null,
                )?.use { it.moveToFirst() } ?: false
                if (exists) { skipped++; continue }
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, m.address)
                    put(Telephony.Sms.BODY, m.body)
                    put(Telephony.Sms.DATE, m.date)
                    put(Telephony.Sms.DATE_SENT, m.date)
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                    put(Telephony.Sms.TYPE, if (m.isSent) Telephony.Sms.MESSAGE_TYPE_SENT else Telephony.Sms.MESSAGE_TYPE_INBOX)
                }
                if (cr.insert(Telephony.Sms.CONTENT_URI, values) != null) inserted++
            }
            RestoreResult(inserted, skipped, WriteResult.Done(inserted))
        } catch (e: Exception) {
            RestoreResult(inserted, skipped, WriteResult.Failed(e.message ?: e.javaClass.simpleName))
        }
    }
}
