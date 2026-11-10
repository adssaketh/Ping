package com.ping.sms.data.backup

import android.content.ContentResolver
import android.net.Uri
import com.ping.sms.data.db.PingDatabase
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Streams a backup into the file the user chose (`saveBackupFile`): the phone's messages are read straight from the system store and
 * written one row at a time, then the app's own data. Whole backup, or ONE section: the section takes exactly the phone messages Ping shows
 * in it (matched by `_id`, so another thread's messages from the same sender are never pulled in). Reading only: the `dev` build may do this.
 */
class BackupWriter(private val db: PingDatabase, private val resolver: ContentResolver, private val now: () -> Long = System::currentTimeMillis) {
    /** [sms] = phone messages written; [appMessages] = the app's own messages in the file. The toast says `sms || appMessages` (old `res.count || msgs.length`). */
    data class Result(val sms: Int, val appMessages: Int) { val shown: Int get() = if (sms > 0) sms else appMessages }

    suspend fun write(out: OutputStream, section: String?, includeSms: Boolean): Result {
        var convs = db.conversations().getAll()
        var msgs = db.messages().getAll()
        var contacts = db.contacts().getAll()
        var allowed: Set<String>? = null
        if (section != null) {
            convs = convs.filter { it.category == section }
            val ids = convs.mapTo(HashSet()) { it.id }
            msgs = msgs.filter { it.conversationId in ids }
            val keys = convs.mapNotNull { it.phoneKey.takeIf { k -> k.isNotEmpty() } }.toSet()
            contacts = contacts.filter { it.phoneKey in keys }
            allowed = msgs.mapNotNull { it.smsId }.toHashSet()
        }
        val w = BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8), 65536)
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        w.write(BackupFormat.header(iso.format(Date(now()))))
        var count = 0
        if (includeSms) {
            resolver.query(Uri.parse("content://sms/"), arrayOf("_id", "thread_id", "address", "body", "date", "read", "type"), null, null, "date DESC")?.use { c ->
                val iId = c.getColumnIndexOrThrow("_id"); val iThread = c.getColumnIndexOrThrow("thread_id"); val iAddr = c.getColumnIndexOrThrow("address")
                val iBody = c.getColumnIndexOrThrow("body"); val iDate = c.getColumnIndexOrThrow("date"); val iRead = c.getColumnIndexOrThrow("read"); val iType = c.getColumnIndexOrThrow("type")
                while (c.moveToNext()) {
                    val smsId = c.getString(iId)
                    if (allowed != null && smsId !in allowed) continue
                    if (count > 0) w.write(",")
                    w.write(BackupFormat.smsRow(smsId ?: "", c.getString(iThread) ?: "", c.getString(iAddr), c.getString(iBody), c.getLong(iDate), c.getInt(iType) == 2, c.getInt(iRead) == 1))
                    count++
                }
            }
        }
        w.write(BackupFormat.tail(section, convs, msgs, contacts))
        w.flush()
        return Result(count, msgs.size)
    }
}
