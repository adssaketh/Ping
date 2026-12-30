package com.ping.sms.data.sms

import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.LoadedYearEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.db.PictureEntity
import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.db.TrashEntity
import com.ping.sms.domain.Phone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Contacts of the phone: read, mirror into Room, keep their pictures. */
class ContactRepository(
    private val db: PingDatabase,
    private val source: ContactsSource,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private var lastSignature = ""

    /** phone key -> contact name (when one number has two names the later one wins, like before). */
    suspend fun nameMap(): Map<String, String> {
        val map = HashMap<String, String>()
        for (c in db.contacts().getAll()) if (c.phoneKey.isNotEmpty()) map[c.phoneKey] = c.name
        return map
    }

    /** Result: how many contacts were read, and whether the list changed since the last sync. */
    data class Outcome(val count: Int, val changed: Boolean)

    suspend fun sync(): Outcome {
        val list = withContext(io) { source.read() }
        // changes whenever a contact is added, renamed or removed (same idea as the old signature)
        var hash = 5381
        for (c in list) for (ch in "${c.id}|${c.name}|${c.phoneNumber}|${c.photoFileId.ifEmpty { if (c.hasPhoto) "1" else "" }};") hash = (hash shl 5) + hash + ch.code
        val signature = "${list.size}:$hash"
        if (signature == lastSignature) return Outcome(list.size, false)
        lastSignature = signature

        val seen = HashSet<String>()
        val entities = ArrayList<ContactEntity>()
        list.forEach { c ->
            val key = Phone.key(c.phoneNumber)
            val name = c.name.ifEmpty { c.phoneNumber }
            if (!seen.add("$key|${Phone.normalizeText(name)}")) return@forEach // same person and number saved twice
            entities.add(
                ContactEntity(
                    id = "contact-${c.id}-$key", name = name, phoneNumber = c.phoneNumber, phoneKey = key,
                    deviceContactId = c.id, photoFileId = c.photoFileId.ifEmpty { if (c.hasPhoto) "1" else "" },
                    position = entities.size,
                )
            )
        }
        db.contacts().replaceDeviceContacts(entities)
        refreshPhotos(list)
        return Outcome(list.size, true)
    }

    /** Adds a contact by hand (the old "contact-web-" ones). */
    suspend fun addManual(name: String, phone: String): ContactEntity {
        val c = ContactEntity(
            id = "contact-web-${System.currentTimeMillis()}", name = name.ifEmpty { phone }, phoneNumber = phone,
            phoneKey = Phone.key(phone), isManual = true, position = Int.MAX_VALUE,
        )
        db.contacts().upsert(listOf(c))
        return c
    }

    /** Fetches the pictures that are new or changed, 20 at a time (at most 600 per sync), and forgets the ones that are gone. */
    suspend fun refreshPhotos(list: List<RawContact>) {
        val wanted = LinkedHashMap<String, String>()
        for (c in list) if (c.id.isNotEmpty() && c.hasPhoto && !wanted.containsKey(c.id)) wanted[c.id] = c.photoFileId.ifEmpty { "1" }
        val have = db.pictures().contactFileIds().associate { it.key to it.fileId }
        val todo = wanted.filter { (id, fileId) -> have[id] == null || have[id] != fileId }.keys.toList()
        val stale = have.keys.filter { it !in wanted }
        if (stale.isNotEmpty()) stale.chunked(500).forEach { db.pictures().deleteContactPhotos(it) }
        for (batch in todo.take(600).chunked(20)) {
            val photos = withContext(io) { source.readPhotos(batch, 128) }
            db.pictures().putAll(photos.map { PictureEntity(PictureKind.CONTACT, it.contactId, wanted[it.contactId], "image/jpeg", it.jpeg) })
        }
    }
}

/** What a sync did, for the screens and the logs. */
data class SmsSyncOutcome(val read: Int, val stats: SyncStats, val olderAvailable: Boolean)

/**
 * Messages: the phone's SMS store mirrored into Room, plus the actions on it. Writes go through [SmsWriter], which is a
 * no-op in the read-only `dev` build.
 */
class SmsRepository(
    private val db: PingDatabase,
    private val source: SmsSource,
    private val writer: SmsWriter,
    private val contacts: ContactRepository,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val syncer = SmsSyncer(db)

    /** The inbox opens with the newest 200 messages; older years come one at a time with "Show more". */
    suspend fun syncLatest(limit: Int = FIRST_READ): SmsSyncOutcome = syncRange(limit, 0L, 0L)

    private suspend fun syncRange(limit: Int, after: Long, before: Long): SmsSyncOutcome {
        val raw = withContext(io) { source.read(limit, after, before) }
        val window = SyncWindow.of(raw, limit, after, before)
        val stats = syncer.apply(raw, window, contacts.nameMap())
        return SmsSyncOutcome(raw.size, stats, olderAvailable = raw.size >= limit)
    }

    /** Names and categories follow the contacts: call after [ContactRepository.sync] reported a change. */
    suspend fun refreshAfterContactsChanged(): Int = syncer.recomputeAll(contacts.nameMap())

    /** How many messages the phone holds per year ("Show more"). */
    suspend fun years(): List<YearCount> = withContext(io) { source.years() }

    /** Loads one year of older messages and remembers it, so it comes back after every launch. */
    suspend fun loadYear(year: Int, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): SmsSyncOutcome {
        val start = java.time.LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = java.time.LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val outcome = syncRange(100_000, start, end)
        db.loadedYears().add(LoadedYearEntity(year))
        return outcome
    }

    /** The years loaded earlier come back a few seconds after the inbox is up. */
    suspend fun reloadSavedYears(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) {
        for (y in db.loadedYears().years()) loadYear(y, zone)
    }

    /** Emits (after a short pause) whenever the phone's SMS store changes, so the caller can [syncLatest] again. */
    @OptIn(FlowPreview::class)
    fun liveChanges(): Flow<Unit> = source.changes().debounce(400).map { }

    /** Opening a chat or "Mark as read": Ping's unread badge clears at once; the phone's own flags change only as the default SMS app. */
    suspend fun markConversationRead(conversationId: String): WriteResult {
        val conv = db.conversations().get(conversationId) ?: return WriteResult.Failed("conversation not found")
        db.messages().markConversationRead(conversationId)
        db.conversations().setUnread(conversationId, 0)
        return withContext(io) { writer.markThreadRead(conv.address) }
    }

    suspend fun markAllRead(): Int = db.conversations().markAllRead()

    /**
     * Delete one message. In the read-only build nothing changes (the phone would bring it back at the next sync).
     * A message that really left the phone's store goes to the recycle bin unless [toBin] is false (the OTP cleaner does not fill the bin).
     */
    suspend fun deleteMessage(messageId: String, toBin: Boolean = true, now: Long = System.currentTimeMillis()): WriteResult {
        val m = db.messages().get(messageId) ?: return WriteResult.Failed("message not found")
        var result: WriteResult = WriteResult.Done(0)
        if (m.smsId != null) {
            result = withContext(io) { writer.delete(m.smsId) }
            if (result is WriteResult.NotAvailableInTestBuild) return result
            if (toBin && result is WriteResult.Done) {
                val address = m.address ?: db.conversations().get(m.conversationId)?.address
                if (address != null) db.trash().insertAll(listOf(binned(m, address, now)))
            }
        }
        db.messages().delete(messageId)
        return result
    }

    suspend fun deleteConversation(conversationId: String, now: Long = System.currentTimeMillis()): WriteResult {
        val msgs = db.messages().getForConversation(conversationId)
        val address = db.conversations().get(conversationId)?.address
        var last: WriteResult = WriteResult.Done(0)
        val binned = ArrayList<TrashEntity>()
        for (m in msgs) if (m.smsId != null) {
            last = withContext(io) { writer.delete(m.smsId) }
            if (last is WriteResult.NotAvailableInTestBuild) return last
            val a = m.address ?: address
            if (last is WriteResult.Done && a != null) binned.add(binned(m, a, now))
        }
        if (binned.isNotEmpty()) db.trash().insertAll(binned)
        db.conversations().delete(conversationId) // messages go with it (cascade)
        return last
    }

    private fun binned(m: MessageEntity, address: String, now: Long) = TrashEntity(m.id, address, m.text, m.timestamp, m.isMine, now)

    /**
     * Puts binned messages back into the phone's store (Ping must be the default SMS app) and drops them from the bin when that worked.
     * shortcut: a message older than the newest 200 only shows after its year is loaded with "Show more"; load the year here if that bothers anyone.
     */
    suspend fun restoreFromBin(ids: List<String>): WriteResult {
        val items = db.trash().get(ids)
        if (items.isEmpty()) return WriteResult.Done(0)
        val r = restore(items.map { RestoreSms(it.address, it.body, it.date, it.isSent) })
        if (r.outcome is WriteResult.Done) db.trash().delete(items.map { it.id })
        return r.outcome
    }

    /** Messages deleted more than [BIN_DAYS] days ago are gone for good. */
    suspend fun emptyExpiredBin(now: Long = System.currentTimeMillis()): Int = db.trash().purgeBefore(now - BIN_DAYS * 86_400_000L)

    /** Put backed-up messages back into the phone's store (default SMS app only), then read them in. */
    suspend fun restore(messages: List<RestoreSms>): RestoreResult {
        val result = withContext(io) { writer.restore(messages) }
        if (result.outcome is WriteResult.Done && result.inserted > 0) syncLatest()
        return result
    }

    companion object {
        const val FIRST_READ = 200
        const val BIN_DAYS = 30L
    }
}
