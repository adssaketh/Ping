package com.ping.sms.data.backup

import android.util.JsonReader
import android.util.JsonToken
import androidx.room.withTransaction
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.migration.LegacyState
import com.ping.sms.data.sms.RestoreSms
import com.ping.sms.data.sms.SmsWriter
import com.ping.sms.data.sms.WriteResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.InputStream

/**
 * Restore SMS (`restoreSmsFromJson` + `restoreSms`). The file is read as a STREAM (an 80 MB backup is never held as one string):
 * the phone's messages go back in batches of 500 while the file is read, the app's own state is applied at the end.
 *
 * State is MERGED, never replaced and never deleted (the old app replaced it for a full backup; merging cannot lose what you have now):
 * a conversation is matched by id, else by sender; pin, archive, block, draft and category come from the backup; a message matches by
 * time and text and takes its star; a waiting scheduled text that is not here yet is added. The phone's store stays the truth for
 * message content, so [afterRestore] runs a sync.
 */
class BackupRestorer(private val db: PingDatabase, private val writer: SmsWriter, private val isDefaultSmsApp: () -> Boolean) {
    data class Outcome(val ok: Boolean, val message: String)

    private class Found(var sms: Int = 0, var inserted: Int = 0, var skipped: Int = 0, var smsFailed: Boolean = false,
                        var sawConversations: Boolean = false, var sawMessages: Boolean = false, var section: String? = null,
                        val conversations: ArrayList<JsonObject> = ArrayList(), val messages: ArrayList<JsonObject> = ArrayList(), val contacts: ArrayList<JsonObject> = ArrayList())

    suspend fun restore(input: InputStream, afterRestore: suspend () -> Unit = {}): Outcome {
        val found = Found()
        val canWrite = isDefaultSmsApp()
        try {
            JsonReader(input.bufferedReader(Charsets.UTF_8)).use { r -> readFile(r, found, canWrite) }
        } catch (e: Exception) {
            return Outcome(false, BackupFormat.NOT_VALID)
        }
        // the old check: state counts only when conversations AND messages are both lists
        val hasState = found.sawConversations && found.sawMessages
        if (!hasState && found.sms == 0) return Outcome(false, BackupFormat.NOT_VALID)
        var note = if (hasState) BackupFormat.restoredConversations(found.section) else ""
        if (hasState) applyState(found)
        if (found.sms > 0) {
            if (canWrite) {
                note = if (found.smsFailed) "$note${BackupFormat.COULD_NOT_WRITE}" else BackupFormat.restoredToPhone(found.inserted, found.skipped)
                runCatching { afterRestore() }
            } else note += BackupFormat.NEEDS_DEFAULT
        }
        return Outcome(true, note.trim())
    }

    private suspend fun readFile(r: JsonReader, f: Found, canWrite: Boolean) {
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "sms" -> readSms(r, f, canWrite)
                "section" -> f.section = if (r.peek() == JsonToken.STRING) r.nextString() else { r.skipValue(); null }
                "conversations" -> { f.sawConversations = r.peek() == JsonToken.BEGIN_ARRAY; readObjects(r, f.conversations) }
                "messages" -> { f.sawMessages = r.peek() == JsonToken.BEGIN_ARRAY; readObjects(r, f.messages) }
                "contacts" -> readObjects(r, f.contacts)
                else -> r.skipValue()
            }
        }
        r.endObject()
    }

    private suspend fun readSms(r: JsonReader, f: Found, canWrite: Boolean) {
        val batch = ArrayList<RestoreSms>(BATCH)
        suspend fun flush() {
            if (batch.isEmpty()) return
            if (canWrite) {
                val res = writer.restore(ArrayList(batch))
                f.inserted += res.inserted; f.skipped += res.skipped
                if (res.outcome is WriteResult.Failed) f.smsFailed = true
            }
            batch.clear()
        }
        r.beginArray()
        while (r.hasNext()) {
            var address = ""; var body = ""; var date = 0L; var sent = false
            r.beginObject()
            while (r.hasNext()) when (r.nextName()) {
                "address" -> address = r.nextStringOrEmpty()
                "body" -> body = r.nextStringOrEmpty()
                "date" -> date = if (r.peek() == JsonToken.NUMBER) r.nextDouble().toLong() else { r.skipValue(); 0L }
                "isSent" -> sent = if (r.peek() == JsonToken.BOOLEAN) r.nextBoolean() else { r.skipValue(); false }
                else -> r.skipValue()
            }
            r.endObject()
            f.sms++
            batch.add(RestoreSms(address, body, date, sent))
            if (batch.size >= BATCH) flush()
        }
        r.endArray()
        flush()
    }

    private fun JsonReader.nextStringOrEmpty(): String = if (peek() == JsonToken.STRING) nextString() else { skipValue(); "" }

    private fun readObjects(r: JsonReader, into: MutableList<JsonObject>) {
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return }
        r.beginArray()
        while (r.hasNext()) (readValue(r) as? JsonObject)?.let { into.add(it) }
        r.endArray()
    }

    private fun readValue(r: JsonReader): JsonElement = when (r.peek()) {
        JsonToken.BEGIN_OBJECT -> { val m = LinkedHashMap<String, JsonElement>(); r.beginObject(); while (r.hasNext()) m[r.nextName()] = readValue(r); r.endObject(); JsonObject(m) }
        JsonToken.BEGIN_ARRAY -> { val l = ArrayList<JsonElement>(); r.beginArray(); while (r.hasNext()) l.add(readValue(r)); r.endArray(); JsonArray(l) }
        JsonToken.STRING -> JsonPrimitive(r.nextString())
        JsonToken.NUMBER -> JsonPrimitive(r.nextString().let { s -> s.toLongOrNull() ?: s.toDouble() })
        JsonToken.BOOLEAN -> JsonPrimitive(r.nextBoolean())
        else -> { r.nextNull(); JsonNull }
    }

    /** Merge the app's own state (see the class comment). */
    private suspend fun applyState(f: Found) {
        val backupConvs = f.conversations.mapNotNull { LegacyState.conversation(it) }
        val backupMsgs = f.messages.mapNotNull { LegacyState.message(it) }
        db.withTransaction {
            val existing = db.conversations().getAll()
            val byId = existing.associateBy { it.id }
            val idMap = HashMap<String, String>() // backup conversation id -> the id it has in Ping now
            for (b in backupConvs) {
                val match = byId[b.id] ?: existing.firstOrNull { sameSender(it, b) }
                if (match != null) {
                    idMap[b.id] = match.id
                    db.conversations().setPinned(match.id, b.isPinned); db.conversations().setArchived(match.id, b.isArchived); db.conversations().setBlocked(match.id, b.isBlocked)
                    if (b.draftText != null) db.conversations().setDraft(match.id, b.draftText)
                } else {
                    db.conversations().insertIgnore(listOf(b.copy(unreadCount = 0)))
                    idMap[b.id] = b.id
                }
            }
            val cache = HashMap<String, List<MessageEntity>>()
            for (m in backupMsgs) {
                if (!m.isStarred && !m.isScheduled) continue
                val convId = idMap[m.conversationId] ?: continue
                val here = cache[convId] ?: db.messages().getForConversation(convId).also { cache[convId] = it }
                val twin = here.firstOrNull { it.timestamp == m.timestamp && it.text == m.text && it.isMine == m.isMine }
                when {
                    twin != null && m.isStarred -> db.messages().setStarred(twin.id, true)
                    twin == null && m.isScheduled -> db.messages().insertIgnore(listOf(m.copy(conversationId = convId)))
                    twin == null && m.isStarred && db.messages().get(m.id) == null -> db.messages().insertIgnore(listOf(m.copy(conversationId = convId)))
                }
            }
            val contacts = f.contacts.mapIndexedNotNull { i, o -> LegacyState.contact(o, i) }
            if (contacts.isNotEmpty()) db.contacts().upsertIgnore(contacts)
        }
    }

    private fun sameSender(a: ConversationEntity, b: ConversationEntity): Boolean =
        if (a.phoneKey.isNotEmpty() || b.phoneKey.isNotEmpty()) a.phoneKey == b.phoneKey else a.address.equals(b.address, ignoreCase = true)

    companion object { const val BATCH = 500 }
}
