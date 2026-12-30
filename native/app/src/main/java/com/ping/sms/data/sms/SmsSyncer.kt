package com.ping.sms.data.sms

import androidx.room.withTransaction
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.db.ProviderRow
import com.ping.sms.domain.Categorizer
import com.ping.sms.domain.Phone
import com.ping.sms.domain.SenderId
import com.ping.sms.domain.SmsCategory

const val PROVIDER_MESSAGE_PREFIX = "m-dev-"
const val PROVIDER_CONVERSATION_PREFIX = "conv-dev-"

/** Time window `from <= date < to` that a read of the phone's store covered. */
data class SyncWindow(val from: Long, val to: Long, val limited: Boolean = false) {
    companion object {
        /**
         * Which part of the store a read covered: a year (after/before), or "the newest [limit]" (everything from the oldest message
         * read on, or everything when fewer than [limit] came back). When limited, messages stamped exactly `from` may have more
         * siblings beyond the limit that were not read: they are compared (so the oldest read message is not "new" every time)
         * but never taken for deleted.
         */
        fun of(raw: List<RawSms>, limit: Int, after: Long, before: Long): SyncWindow {
            val to = if (before > 0) before else Long.MAX_VALUE
            if (raw.size < limit) return SyncWindow(if (after > 0) after else 0L, to)
            val oldest = raw.minOf { it.date }
            return SyncWindow(maxOf(after, oldest), to, limited = true)
        }
    }
}

data class SyncStats(val inserted: Int, val updated: Int, val deleted: Int, val conversationsRecomputed: Int)

/**
 * Brings Ping's mirror of the phone's SMS store up to date (the port of `syncDeviceSmsAndContacts` steps 3-4 of SMSContext.tsx).
 * Differences from the old "replace everything" sync, all deliberate:
 *  - incremental: only new / changed / vanished messages are written, so an unchanged inbox costs a read and nothing else;
 *  - pins, archives, blocks, stars, drafts and the SIM survive by CONVERSATION ID (the old code only carried them over
 *    for conversations whose address is a phone number, see handoff finding), and by phone number for chats started in Ping;
 *  - derived fields (last message, unread, category, name) are recomputed from the database for the conversations that changed,
 *    so loading a year of older messages can never move a conversation's "last message" back in time.
 */
class SmsSyncer(private val db: PingDatabase) {

    private fun threadKey(m: RawSms): String =
        m.threadId.ifEmpty { Phone.digits(m.address).ifEmpty { m.address } }

    private fun conversationId(m: RawSms) = PROVIDER_CONVERSATION_PREFIX + threadKey(m)

    /** [contactNames]: phone key -> contact name. */
    suspend fun apply(raw: List<RawSms>, window: SyncWindow, contactNames: Map<String, String>): SyncStats = db.withTransaction {
        val convDao = db.conversations()
        val msgDao = db.messages()

        // 1. conversations that do not exist yet
        val existing = convDao.getAll()
        val byId = existing.associateBy { it.id }.toMutableMap()
        val byKey = HashMap<String, ConversationEntity>()
        for (c in existing) if (c.phoneKey.length >= 7) byKey[c.phoneKey] = c

        val groups = raw.groupBy { conversationId(it) }
        val touched = LinkedHashSet<String>()
        for ((convId, msgs) in groups) {
            if (byId.containsKey(convId)) continue
            touched.add(convId)
            val first = msgs.minByOrNull { it.date }!!
            val isPhone = Phone.isPhoneNumber(first.address)
            val key = if (isPhone) Phone.key(first.address) else ""
            val carry = if (key.length >= 7) byKey[key] else null
            val row = ConversationEntity(
                id = convId, threadId = threadKey(first).takeIf { first.threadId.isNotEmpty() }, address = first.address,
                displayName = first.address, phoneKey = key, category = "services",
                isPinned = carry?.isPinned ?: false, isArchived = carry?.isArchived ?: false, isBlocked = carry?.isBlocked ?: false,
                draftText = carry?.draftText, subscriptionId = carry?.subscriptionId,
                lastMessageTimestamp = first.date,
            )
            convDao.insertIgnore(listOf(row))
            byId[convId] = row
            // a chat started in Ping (no thread yet) becomes this thread: its own messages move over
            if (carry != null && carry.threadId == null && carry.id != convId) {
                msgDao.reassign(carry.id, convId)
                convDao.delete(carry.id)
                byId.remove(carry.id)
                byKey.remove(key)
            }
        }

        // 2. messages: what is new, changed, gone inside the window that was read
        val known: Map<String, ProviderRow> = msgDao.providerRowsIn(window.from, window.to).associateBy { it.id }
        val seen = HashSet<String>(raw.size * 2)
        val inserts = ArrayList<MessageEntity>()
        val updates = ArrayList<MessageEntity>()
        for (m in raw) {
            val id = PROVIDER_MESSAGE_PREFIX + m.id
            seen.add(id)
            val convId = conversationId(m)
            val entity = MessageEntity(
                id = id, conversationId = convId, smsId = m.id, address = m.address, isMine = m.isSent, text = m.body,
                timestamp = m.date, status = "delivered", isRead = m.isRead || m.isSent, subscriptionId = m.subscriptionId,
            )
            val old = known[id]
            when {
                old == null -> { inserts.add(entity); touched.add(convId) }
                old.conversationId != convId || old.address != m.address || old.text != m.body || old.timestamp != m.date ||
                    old.isMine != m.isSent || old.isRead != entity.isRead || old.subscriptionId != m.subscriptionId -> {
                    touched.add(old.conversationId); touched.add(convId)
                    updates.add(entity)
                }
            }
        }
        var inserted = 0
        var updated = 0
        if (inserts.isNotEmpty()) {
            val results = msgDao.insertIgnore(inserts)
            inserts.forEachIndexed { i, e ->
                if (results[i] == -1L) { updates.add(e) } else inserted++ // already stored (outside the window): treat as changed
            }
        }
        for (e in updates) {
            msgDao.updateFromProvider(e.id, e.conversationId, e.address, e.text, e.timestamp, e.isMine, e.isRead, e.subscriptionId)
            updated++
        }
        val gone = known.values.filter { it.id !in seen && !(window.limited && it.timestamp == window.from) }
        if (gone.isNotEmpty()) {
            gone.forEach { touched.add(it.conversationId) }
            gone.map { it.id }.chunked(500).forEach { msgDao.deleteByIds(it) }
        }

        // 3. derived fields, only where something changed
        for (id in touched) recompute(id, contactNames)
        convDao.deleteEmptyUnmarked()
        SyncStats(inserted, updated, gone.size, touched.size)
    }

    /** Names and categories depend on the contacts: recompute every conversation that has messages from the phone. */
    suspend fun recomputeAll(contactNames: Map<String, String>): Int = db.withTransaction {
        val ids = db.messages().conversationIdsWithProviderMessages()
        for (id in ids) recompute(id, contactNames)
        ids.size
    }

    /** The old "keepLocal" rule: while Ping is the default SMS app the phone's store holds what Ping sent, so Ping's own copies go. */
    suspend fun pruneSentCopies(isDefaultSmsApp: Boolean): Int = if (isDefaultSmsApp) db.messages().pruneSentCopies() else 0

    private suspend fun recompute(convId: String, contactNames: Map<String, String>) {
        val convDao = db.conversations()
        val msgDao = db.messages()
        val conv = convDao.get(convId) ?: return
        val address = msgDao.firstProviderAddress(convId)
        val last = msgDao.lastOf(convId)
        if (address == null) {
            // only Ping's own messages left: keep what the user set, refresh just the last message
            if (last != null) convDao.updateDerived(convId, conv.threadId, conv.address, conv.displayName, conv.phoneKey, conv.category, conv.unreadCount, last.text, last.timestamp)
            return
        }
        val key = if (Phone.isPhoneNumber(address)) Phone.key(address) else ""
        val contactName = if (key.isNotEmpty()) contactNames[key] else null
        val name = if (!contactName.isNullOrEmpty()) contactName else address
        val category = Categorizer.categorizeThread(
            address = address,
            lastBody = msgDao.lastProviderText(convId) ?: "",
            bodies = msgDao.receivedBodies(convId),
            isContact = key.isNotEmpty() && contactNames.containsKey(key),
        )
        // a tab the user chose for this sender wins over the automatic one
        val chosen = SmsCategory.fromKey(db.categoryOverrides().get(SenderId.tabKey(address)))
        convDao.updateDerived(
            id = convId, threadId = conv.threadId, address = address, displayName = name, phoneKey = key, category = (chosen ?: category).key,
            unreadCount = msgDao.unreadProviderCount(convId), lastText = last?.text, lastTs = last?.timestamp ?: conv.lastMessageTimestamp,
        )
        msgDao.lastIncomingSubscription(convId)?.let { convDao.setSubscription(convId, it) }
    }
}
