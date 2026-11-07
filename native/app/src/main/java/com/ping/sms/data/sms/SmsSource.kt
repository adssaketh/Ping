package com.ping.sms.data.sms

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant
import java.time.ZoneId

/** Reads the phone's SMS store. Needs READ_SMS. Blocking: call from a background dispatcher. */
interface SmsSource {
    /** Newest first, at most [limit], optionally only `after <= date < before` (ms; 0 = no bound). */
    fun read(limit: Int, after: Long = 0L, before: Long = 0L): List<RawSms>

    /** How many messages the phone holds per year, newest year first. */
    fun years(): List<YearCount>

    /** Emits whenever the phone's SMS store changes (another app received or changed a message). */
    fun changes(): Flow<Unit>
}

class TelephonySmsSource(private val context: Context, private val zone: ZoneId = ZoneId.systemDefault()) : SmsSource {
    private val resolver: ContentResolver get() = context.contentResolver

    override fun read(limit: Int, after: Long, before: Long): List<RawSms> {
        val selection = StringBuilder()
        val args = ArrayList<String>()
        if (after > 0) { selection.append("date >= ?"); args.add(after.toString()) }
        if (before > 0) {
            if (selection.isNotEmpty()) selection.append(" AND ")
            selection.append("date < ?"); args.add(before.toString())
        }
        val out = ArrayList<RawSms>()
        // Same query shape as the old app (proven on the phone): "date DESC LIMIT n" in the sort order.
        resolver.query(
            Uri.parse("content://sms/"),
            arrayOf("_id", "thread_id", "address", "body", "date", "read", "type", Telephony.Sms.SUBSCRIPTION_ID),
            selection.takeIf { it.isNotEmpty() }?.toString(),
            args.takeIf { it.isNotEmpty() }?.toTypedArray(),
            "date DESC LIMIT $limit",
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow("_id")
            val iThread = c.getColumnIndexOrThrow("thread_id")
            val iAddr = c.getColumnIndexOrThrow("address")
            val iBody = c.getColumnIndexOrThrow("body")
            val iDate = c.getColumnIndexOrThrow("date")
            val iRead = c.getColumnIndexOrThrow("read")
            val iType = c.getColumnIndexOrThrow("type")
            val iSub = c.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)
            while (c.moveToNext()) {
                val sub = if (iSub >= 0 && !c.isNull(iSub)) c.getInt(iSub).takeIf { it >= 0 } else null
                out.add(
                    RawSms(
                        id = c.getString(iId),
                        threadId = c.getString(iThread) ?: "",
                        address = c.getString(iAddr) ?: "Unknown",
                        body = c.getString(iBody) ?: "",
                        date = c.getLong(iDate),
                        isRead = c.getInt(iRead) == 1,
                        isSent = c.getInt(iType) == 2, // 1 = inbox, 2 = sent
                        subscriptionId = sub,
                    )
                )
            }
        }
        return out
    }

    override fun years(): List<YearCount> {
        val counts = java.util.TreeMap<Int, Int>(java.util.Collections.reverseOrder())
        resolver.query(Uri.parse("content://sms/"), arrayOf("date"), null, null, "date DESC")?.use { c ->
            val iDate = c.getColumnIndexOrThrow("date")
            var yearStart = Long.MAX_VALUE
            var yearEnd = Long.MIN_VALUE
            var year = 0
            while (c.moveToNext()) {
                val date = c.getLong(iDate)
                if (date < yearStart || date >= yearEnd) { // only re-work the calendar when the year changes
                    year = Instant.ofEpochMilli(date).atZone(zone).year
                    yearStart = java.time.LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
                    yearEnd = java.time.LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
                }
                counts[year] = (counts[year] ?: 0) + 1
            }
        }
        return counts.map { YearCount(it.key, it.value) }
    }

    override fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        resolver.registerContentObserver(Uri.parse("content://sms"), true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }
}
