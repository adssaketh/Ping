package com.ping.sms.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** A row of the "years" screen: how many messages Ping has loaded per year (the phone's own count comes from the provider). */
data class CategoryCount(val category: String, val total: Int, val unread: Int)

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation ORDER BY lastMessageTimestamp DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversation ORDER BY lastMessageTimestamp DESC")
    suspend fun getAll(): List<ConversationEntity>

    @Query("SELECT * FROM conversation WHERE id = :id")
    suspend fun get(id: String): ConversationEntity?

    /** The conversation an incoming sender belongs to (old `handleIncomingDeviceSms`): same phone key, or same address / name ignoring case. Newest first. */
    @Query(
        """SELECT * FROM conversation WHERE (phoneKey != '' AND phoneKey = :phoneKey) OR lower(address) = lower(:sender) OR lower(displayName) = lower(:sender)
           ORDER BY lastMessageTimestamp DESC LIMIT 1"""
    )
    suspend fun findForSender(phoneKey: String, sender: String): ConversationEntity?

    @Query("SELECT * FROM conversation WHERE id = :id")
    fun observe(id: String): Flow<ConversationEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<ConversationEntity>): List<Long>

    /** Provider-derived fields only: pins, archives, blocks, drafts and the SIM stay as the user left them. */
    @Query(
        """UPDATE conversation SET threadId = :threadId, address = :address, displayName = :displayName, phoneKey = :phoneKey,
           category = :category, unreadCount = :unreadCount, lastMessageText = :lastText, lastMessageTimestamp = :lastTs
           WHERE id = :id"""
    )
    suspend fun updateDerived(
        id: String, threadId: String?, address: String, displayName: String, phoneKey: String, category: String,
        unreadCount: Int, lastText: String?, lastTs: Long,
    )

    @Query("UPDATE conversation SET subscriptionId = :subscriptionId WHERE id = :id AND :subscriptionId IS NOT NULL")
    suspend fun setSubscription(id: String, subscriptionId: Int?)

    @Query("UPDATE conversation SET isPinned = :value WHERE id = :id") suspend fun setPinned(id: String, value: Boolean)
    @Query("UPDATE conversation SET isArchived = :value WHERE id = :id") suspend fun setArchived(id: String, value: Boolean)
    @Query("UPDATE conversation SET isBlocked = :value WHERE id = :id") suspend fun setBlocked(id: String, value: Boolean)
    @Query("UPDATE conversation SET category = :category WHERE id = :id") suspend fun setCategory(id: String, category: String)
    @Query("UPDATE conversation SET unreadCount = :value WHERE id = :id") suspend fun setUnread(id: String, value: Int)
    @Query("UPDATE conversation SET draftText = :text WHERE id = :id") suspend fun setDraft(id: String, text: String?)
    @Query("UPDATE conversation SET unreadCount = 0 WHERE unreadCount > 0") suspend fun markAllRead(): Int

    @Query("DELETE FROM conversation WHERE id = :id") suspend fun delete(id: String)

    /** Conversations whose messages are all gone (deleted elsewhere) and that the user did not pin / archive / block. */
    @Query(
        """DELETE FROM conversation WHERE threadId IS NOT NULL AND isPinned = 0 AND isArchived = 0 AND isBlocked = 0
           AND NOT EXISTS (SELECT 1 FROM message m WHERE m.conversationId = conversation.id)"""
    )
    suspend fun deleteEmptyUnmarked(): Int

    @Query(
        """SELECT category, COUNT(*) AS total, SUM(CASE WHEN unreadCount > 0 THEN 1 ELSE 0 END) AS unread
           FROM conversation WHERE isArchived = 0 AND isBlocked = 0 GROUP BY category"""
    )
    fun observeCategoryCounts(): Flow<List<CategoryCount>>
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM message WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeForConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM message WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getForConversation(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM message WHERE id = :id")
    suspend fun get(id: String): MessageEntity?

    /** Candidates for "auto-delete OTPs after 24 hours": everything older than the cut-off (the code test runs in Kotlin so it equals the old one). */
    @Query("SELECT id, text, timestamp FROM message WHERE timestamp < :cutoff AND isScheduled = 0")
    suspend fun olderThan(cutoff: Long): List<AgedMessage>

    /** Everything the search looks through: real (not scheduled) messages, with only the columns it needs. The words are matched in Kotlin so the case rules equal JavaScript's. */
    @Query("SELECT id, conversationId, timestamp, isMine, text FROM message WHERE isScheduled = 0")
    suspend fun searchRows(): List<SearchRow>

    /** The newest real message of a conversation (not a scheduled one): what the long-press sheet quotes and "Copy last message" copies. */
    @Query("SELECT * FROM message WHERE conversationId = :conversationId AND isScheduled = 0 ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun latestNonScheduled(conversationId: String): MessageEntity?

    @Query("SELECT * FROM message WHERE isStarred = 1 ORDER BY timestamp DESC")
    fun observeStarred(): Flow<List<MessageEntity>>
    @Query("SELECT isStarred FROM message WHERE id = :id") fun observeIsStarred(id: String): Flow<Boolean?>

    @Query("SELECT * FROM message WHERE isScheduled = 1 ORDER BY scheduledFor ASC")
    suspend fun scheduled(): List<MessageEntity>

    /** The times of the waiting scheduled texts (the background alarm wakes at the earliest). */
    @Query("SELECT scheduledFor FROM message WHERE isScheduled = 1 AND scheduledFor IS NOT NULL")
    fun observeScheduledTimes(): Flow<List<Long>>

    @Query("SELECT * FROM message")
    suspend fun getAll(): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM message")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM message WHERE smsId IS NOT NULL")
    suspend fun countProvider(): Int

    @Query("SELECT COUNT(*) FROM message WHERE isMine = 0 AND isRead = 0 AND conversationId = :conversationId")
    suspend fun unreadIn(conversationId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<MessageEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(item: MessageEntity)

    /** What the provider decides: text, time, direction, conversation, read flag. Star, status of app-sent ones, etc. stay. */
    @Query("UPDATE message SET conversationId = :conversationId, address = :address, text = :text, timestamp = :timestamp, isMine = :isMine, isRead = :isRead, subscriptionId = :subscriptionId WHERE id = :id")
    suspend fun updateFromProvider(id: String, conversationId: String, address: String?, text: String, timestamp: Long, isMine: Boolean, isRead: Boolean, subscriptionId: Int?)

    @Query("UPDATE message SET isStarred = :value WHERE id = :id") suspend fun setStarred(id: String, value: Boolean)
    @Query("UPDATE message SET status = :status WHERE id = :id") suspend fun setStatus(id: String, status: String)

    /** Never downgrades: a late "sent" must not overwrite "delivered", and failure is final (as in the old app). */
    @Query("UPDATE message SET status = :status WHERE id = :id AND status NOT IN ('failed', 'delivered')")
    suspend fun advanceStatus(id: String, status: String)

    @Query("UPDATE message SET isScheduled = 0, scheduledFor = NULL, timestamp = :now, status = 'sending' WHERE id = :id AND isScheduled = 1")
    suspend fun releaseScheduled(id: String, now: Long): Int

    @Query("UPDATE message SET isRead = 1 WHERE conversationId = :conversationId AND isMine = 0 AND isRead = 0")
    suspend fun markConversationRead(conversationId: String): Int

    @Query("DELETE FROM message WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM message WHERE conversationId = :conversationId") suspend fun deleteForConversation(conversationId: String)

    /** What Ping mirrored of the phone's messages inside a time window (to find what is new, changed or gone). */
    @Query("SELECT id, conversationId, address, text, timestamp, isMine, isRead, subscriptionId FROM message WHERE smsId IS NOT NULL AND timestamp >= :from AND timestamp < :to")
    suspend fun providerRowsIn(from: Long, to: Long): List<ProviderRow>

    /**
     * Candidates of the date-range hand-over to Paddhu Pusthakam (`paddhuExportRows` in SMSContext.tsx): received messages that exist in the
     * phone's store, inside [from, to] (both included), from conversations that are not `personal`. The phone-number and transaction tests follow in Kotlin.
     */
    @Query(
        """SELECT m.text AS text, m.timestamp AS timestamp, c.address AS address FROM message m
           JOIN conversation c ON c.id = m.conversationId
           WHERE m.isMine = 0 AND m.smsId IS NOT NULL AND m.timestamp >= :from AND m.timestamp <= :to AND c.category != 'personal'""",
    )
    suspend fun paddhuCandidates(from: Long, to: Long): List<PaddhuCandidate>

    /** Same rows as [paddhuCandidates] but with the phone's SMS `_id` and the category: what the date-range export sends (id = system `_id`, A5.1). */
    @Query(
        """SELECT m.smsId AS smsId, m.text AS text, m.timestamp AS timestamp, c.address AS address, c.category AS category FROM message m
           JOIN conversation c ON c.id = m.conversationId
           WHERE m.isMine = 0 AND m.smsId IS NOT NULL AND m.timestamp >= :from AND m.timestamp <= :to AND c.category != 'personal'""",
    )
    suspend fun paddhuRangeRows(from: Long, to: Long): List<PaddhuRangeRow>

    /** "View SMS in Ping" (A5.2 item 6): the message with this phone SMS `_id`. */
    @Query("SELECT * FROM message WHERE smsId = :smsId LIMIT 1")
    suspend fun bySmsId(smsId: String): MessageEntity?

    /** "View SMS in Ping" fallback: a received message of the conversation with this raw address and this exact date. */
    @Query(
        """SELECT m.* FROM message m JOIN conversation c ON c.id = m.conversationId
           WHERE c.address = :address AND m.timestamp = :date AND m.isScheduled = 0 ORDER BY m.id LIMIT 1""",
    )
    suspend fun byAddressAndDate(address: String, date: Long): MessageEntity?

    @Query("UPDATE message SET conversationId = :to WHERE conversationId = :from")
    suspend fun reassign(from: String, to: String)

    @Query("SELECT text AS text, timestamp AS timestamp FROM message WHERE conversationId = :conversationId AND isScheduled = 0 ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun lastOf(conversationId: String): LastMessage?

    @Query("SELECT text FROM message WHERE conversationId = :conversationId AND smsId IS NOT NULL ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun lastProviderText(conversationId: String): String?

    /** Copies Ping made of messages it sent (id "m-...") become duplicates once the phone's store has the real one: the old sync dropped them while Ping was the default SMS app. */
    @Query("DELETE FROM message WHERE smsId IS NULL AND isMine = 1 AND isScheduled = 0 AND status IN ('sent', 'delivered')")
    suspend fun pruneSentCopies(): Int

    @Query("SELECT text FROM message WHERE conversationId = :conversationId AND isMine = 0 AND smsId IS NOT NULL ORDER BY timestamp ASC")
    suspend fun receivedBodies(conversationId: String): List<String>

    @Query("SELECT address FROM message WHERE conversationId = :conversationId AND smsId IS NOT NULL AND address IS NOT NULL ORDER BY timestamp ASC, id ASC LIMIT 1")
    suspend fun firstProviderAddress(conversationId: String): String?

    @Query("SELECT COUNT(*) FROM message WHERE conversationId = :conversationId AND isMine = 0 AND isRead = 0 AND smsId IS NOT NULL")
    suspend fun unreadProviderCount(conversationId: String): Int

    @Query("SELECT subscriptionId FROM message WHERE conversationId = :conversationId AND isMine = 0 AND subscriptionId IS NOT NULL ORDER BY timestamp DESC LIMIT 1")
    suspend fun lastIncomingSubscription(conversationId: String): Int?

    @Query("SELECT DISTINCT conversationId FROM message WHERE smsId IS NOT NULL")
    suspend fun conversationIdsWithProviderMessages(): List<String>

    @Query("DELETE FROM message WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("SELECT timestamp FROM message WHERE smsId IS NOT NULL ORDER BY timestamp DESC LIMIT 1")
    suspend fun newestProviderTimestamp(): Long?

    /**
     * Per conversation, the newest message that is not mine and not scheduled (`latestIncoming` in ConversationList.tsx). When two
     * share the newest timestamp both come back; the caller keeps the first, like the old `m.timestamp > prev.timestamp` loop.
     */
    @Query(
        """SELECT m.conversationId AS conversationId, m.timestamp AS timestamp, m.text AS text FROM message m
           JOIN (SELECT conversationId AS cid, MAX(timestamp) AS ts FROM message WHERE isMine = 0 AND isScheduled = 0 GROUP BY conversationId) x
             ON x.cid = m.conversationId AND x.ts = m.timestamp
           WHERE m.isMine = 0 AND m.isScheduled = 0 ORDER BY m.conversationId, m.id"""
    )
    fun observeLatestIncoming(): Flow<List<LatestIncomingRow>>

    /** Conversations the user has written in (the old `repliedTo`): their senders are never treated as spam. */
    @Query("SELECT DISTINCT conversationId FROM message WHERE isMine = 1 AND isScheduled = 0")
    fun observeRepliedConversationIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM message WHERE conversationId = :conversationId AND isMine = 1 AND isScheduled = 0)")
    suspend fun hasReply(conversationId: String): Boolean

    /** The newest [limit] messages someone else sent in this chat, newest first (what Not spam and Report spam learn from). */
    @Query("SELECT * FROM message WHERE conversationId = :conversationId AND isMine = 0 AND isScheduled = 0 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun recentIncoming(conversationId: String, limit: Int): List<MessageEntity>

    /** The newest [limit] messages of a chat, oldest first (the chat draws only the newest few and adds older ones on request). */
    @Query(
        """SELECT * FROM (SELECT * FROM message WHERE conversationId = :conversationId ORDER BY timestamp DESC, id DESC LIMIT :limit)
           ORDER BY timestamp ASC, id ASC"""
    )
    fun observeNewest(conversationId: String, limit: Int): Flow<List<MessageEntity>>

    /** Every received message of the transaction conversations, for the account chips ("SBI ••6919") in a chat (`instrumentIndex`). */
    @Query(
        """SELECT m.id AS id, m.text AS text, c.address AS address FROM message m JOIN conversation c ON c.id = m.conversationId
           WHERE c.category = 'transactions' AND m.isMine = 0 ORDER BY m.timestamp, m.id"""
    )
    fun observeTransactionTexts(): Flow<List<TxnTextRow>>

    @Query("SELECT COUNT(*) FROM message WHERE conversationId = :conversationId")
    fun observeCount(conversationId: String): Flow<Int>

    /** How many messages of the chat are the target or newer: the "limit" that makes the target visible (jump to message). */
    @Query(
        """SELECT COUNT(*) FROM message WHERE conversationId = (SELECT conversationId FROM message WHERE id = :messageId)
           AND (timestamp > (SELECT timestamp FROM message WHERE id = :messageId)
                OR (timestamp = (SELECT timestamp FROM message WHERE id = :messageId) AND id >= :messageId))"""
    )
    suspend fun countFromMessage(messageId: String): Int

    @Query(
        """SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN isMine = 0 THEN 1 ELSE 0 END), 0) AS received,
                  COALESCE(SUM(CASE WHEN isMine = 1 THEN 1 ELSE 0 END), 0) AS sent,
                  COALESCE(MIN(timestamp), 0) AS firstTs, COALESCE(MAX(timestamp), 0) AS lastTs
           FROM message WHERE conversationId = :conversationId AND isScheduled = 0"""
    )
    fun observeStats(conversationId: String): Flow<ThreadStats>
}

data class ProviderRow(
    val id: String, val conversationId: String, val address: String?, val text: String, val timestamp: Long,
    val isMine: Boolean, val isRead: Boolean, val subscriptionId: Int?,
)

data class LastMessage(val text: String, val timestamp: Long)

/** The newest message from someone else of one conversation (what the "Latest" card of the inbox shows). */
data class LatestIncomingRow(val conversationId: String, val timestamp: Long, val text: String)

/** A received message of a bank/transaction conversation with the sender it came from (input of the account-chip index). */
data class PaddhuCandidate(val text: String, val timestamp: Long, val address: String)
data class PaddhuRangeRow(val smsId: String, val text: String, val timestamp: Long, val address: String, val category: String)
data class TxnTextRow(val id: String, val text: String, val address: String)

/** Numbers for the conversation details sheet (scheduled messages are not counted: they are not in the thread yet). */
data class ThreadStats(val total: Int, val received: Int, val sent: Int, val firstTs: Long, val lastTs: Long)

@Dao
interface ContactDao {
    @Query("SELECT * FROM contact ORDER BY position ASC, id ASC") fun observeAll(): Flow<List<ContactEntity>>
    @Query("SELECT * FROM contact ORDER BY position ASC, id ASC") suspend fun getAll(): List<ContactEntity>
    @Query("SELECT COUNT(*) FROM contact") suspend fun count(): Int
    @Query("SELECT phoneNumber FROM contact") fun observePhoneNumbers(): Flow<List<String>>
    @Query("SELECT phoneNumber FROM contact") suspend fun phoneNumbers(): List<String>
    @Query("SELECT * FROM contact WHERE phoneKey = :key LIMIT 1") suspend fun byPhoneKey(key: String): ContactEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(items: List<ContactEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun upsertIgnore(items: List<ContactEntity>)
    @Query("DELETE FROM contact WHERE id IN (:ids)") suspend fun deleteByIds(ids: List<String>)
    @Query("DELETE FROM contact WHERE isManual = 0") suspend fun deleteDeviceContacts()

    /** The phone's contacts replace the old list (no leftovers); contacts added by hand stay unless the phone now has that number. */
    @Transaction
    suspend fun replaceDeviceContacts(fromDevice: List<ContactEntity>) {
        deleteDeviceContacts()
        val deviceKeys = fromDevice.map { it.phoneKey }.toSet()
        val manualToDrop = getAll().filter { it.isManual && it.phoneKey in deviceKeys }.map { it.id }
        if (manualToDrop.isNotEmpty()) deleteByIds(manualToDrop)
        upsert(fromDevice)
    }
}

@Dao
interface PictureDao {
    @Query("SELECT * FROM picture WHERE kind = :kind AND `key` = :key") suspend fun get(kind: String, key: String): PictureEntity?
    @Query("SELECT `key` FROM picture WHERE kind = :kind") suspend fun keys(kind: String): List<String>
    @Query("SELECT `key`, fileId FROM picture WHERE kind = 'CONTACT'") suspend fun contactFileIds(): List<ContactPhotoRef>
    @Query("SELECT COUNT(*) FROM picture WHERE kind = :kind") suspend fun count(kind: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(item: PictureEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putAll(items: List<PictureEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putAllIgnore(items: List<PictureEntity>)
    @Query("DELETE FROM picture WHERE kind = :kind AND `key` = :key") suspend fun delete(kind: String, key: String)
    @Query("DELETE FROM picture WHERE kind = 'CONTACT' AND `key` IN (:keys)") suspend fun deleteContactPhotos(keys: List<String>)
}

data class ContactPhotoRef(val key: String, val fileId: String?)

@Dao
interface SpamDao {
    @Query("SELECT * FROM spam_sender") suspend fun senders(): List<SpamSenderEntity>
    @Query("SELECT * FROM spam_sender") fun observeSenders(): Flow<List<SpamSenderEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSender(item: SpamSenderEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putSenders(items: List<SpamSenderEntity>)
    @Query("DELETE FROM spam_sender WHERE senderKey = :key") suspend fun deleteSender(key: String)

    @Query("SELECT * FROM spam_learned") suspend fun learned(): List<SpamLearnedEntity>
    @Query("SELECT * FROM spam_learned ORDER BY word") fun observeLearned(): Flow<List<SpamLearnedEntity>>

    /** Replaces the whole learned list at once (the cap may have dropped words). */
    @Transaction
    suspend fun replaceLearned(items: List<SpamLearnedEntity>) {
        resetLearned()
        putLearned(items)
    }
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLearned(items: List<SpamLearnedEntity>)
    @Query("DELETE FROM spam_learned") suspend fun resetLearned()
    @Query("SELECT COUNT(*) FROM spam_learned") fun observeLearnedCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM spam_learned") suspend fun learnedCount(): Int
}

@Dao
interface LoadedYearDao {
    @Query("SELECT year FROM loaded_year ORDER BY year DESC") suspend fun years(): List<Int>
    @Query("SELECT year FROM loaded_year ORDER BY year DESC") fun observeYears(): Flow<List<Int>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(item: LoadedYearEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addAll(items: List<LoadedYearEntity>)
}

@Dao
interface OutboxDao {
    /** Stores a message BEFORE its first delivery attempt. Returns false when the same id is already queued or delivered (de-duplicated). */
    @Transaction
    suspend fun enqueue(item: OutboxEntity): Boolean = insertIgnore(item) != -1L

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIgnore(item: OutboxEntity): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAllIgnore(items: List<OutboxEntity>): List<Long>

    @Query("SELECT * FROM paddhu_outbox WHERE state = 'PENDING' ORDER BY date ASC, smsId ASC") suspend fun pending(): List<OutboxEntity>
    @Query("SELECT COUNT(*) FROM paddhu_outbox WHERE state = 'PENDING'") fun observePendingCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM paddhu_outbox WHERE state = 'PENDING'") suspend fun pendingCount(): Int
    @Query("SELECT COUNT(*) FROM paddhu_outbox") suspend fun count(): Int
    @Query("SELECT * FROM paddhu_outbox WHERE smsId = :smsId") suspend fun get(smsId: String): OutboxEntity?

    @Query("UPDATE paddhu_outbox SET state = 'DELIVERED', deliveredAt = :at, lastAttemptAt = :at, lastError = NULL, attempts = attempts + 1 WHERE smsId = :smsId")
    suspend fun markDelivered(smsId: String, at: Long)

    @Query("UPDATE paddhu_outbox SET attempts = attempts + 1, lastAttemptAt = :at, lastError = :error WHERE smsId = :smsId")
    suspend fun markFailedAttempt(smsId: String, at: Long, error: String?)

    /** Housekeeping only for rows Paddhu confirmed; a PENDING row is never deleted by this. */
    @Query("DELETE FROM paddhu_outbox WHERE state = 'DELIVERED' AND deliveredAt < :before")
    suspend fun purgeDeliveredBefore(before: Long): Int
}

/** A message as the OTP cleaner reads it. */
data class AgedMessage(val id: String, val text: String, val timestamp: Long)

/** One message as the search reads it. */
data class SearchRow(val id: String, val conversationId: String, val timestamp: Long, val isMine: Boolean, val text: String)

@Dao
interface TrashDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<TrashEntity>)
    @Query("SELECT * FROM trash_message ORDER BY deletedAt DESC, id DESC") fun observeAll(): Flow<List<TrashEntity>>
    @Query("SELECT * FROM trash_message WHERE id IN (:ids)") suspend fun get(ids: List<String>): List<TrashEntity>
    @Query("DELETE FROM trash_message WHERE id IN (:ids)") suspend fun delete(ids: List<String>)
    @Query("DELETE FROM trash_message") suspend fun deleteAll()
    /** Called when the app opens and when the bin opens. */
    @Query("DELETE FROM trash_message WHERE deletedAt < :cutoff") suspend fun purgeBefore(cutoff: Long): Int
}

/** One incoming message of a business chat, with what a reminder needs. */
data class ReminderSource(val id: String, val conversationId: String, val address: String, val name: String, val text: String, val timestamp: Long)

@Dao
interface ReminderDao {
    /** Received messages since [after] in chats that are not personal (the reader decides which of them are reminders). */
    @Query(
        """SELECT m.id AS id, m.conversationId AS conversationId, c.address AS address, c.displayName AS name, m.text AS text, m.timestamp AS timestamp
           FROM message m JOIN conversation c ON c.id = m.conversationId
           WHERE m.isMine = 0 AND m.isScheduled = 0 AND m.timestamp >= :after AND c.category != 'personal' ORDER BY m.timestamp DESC"""
    )
    fun observeSources(after: Long): Flow<List<ReminderSource>>

    @Query("SELECT `key` FROM reminder_hidden") fun observeHidden(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun hide(item: ReminderHiddenEntity)
    @Query("DELETE FROM reminder_hidden WHERE `key` = :key") suspend fun unhide(key: String)
}

@Dao
interface BlockRuleDao {
    @Query("SELECT * FROM block_rule ORDER BY createdAt DESC, id DESC") fun observeAll(): Flow<List<BlockRuleEntity>>
    @Query("SELECT * FROM block_rule ORDER BY createdAt DESC, id DESC") suspend fun all(): List<BlockRuleEntity>
    @Query("SELECT COUNT(*) FROM block_rule") suspend fun count(): Int
    /** IGNORE: the same rule typed twice is one rule. Returns -1 when it already existed. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(item: BlockRuleEntity): Long
    @Query("DELETE FROM block_rule WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface CategoryOverrideDao {
    @Query("SELECT category FROM category_override WHERE senderKey = :key") suspend fun get(key: String): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(item: CategoryOverrideEntity)
    @Query("DELETE FROM category_override WHERE senderKey = :key") suspend fun delete(key: String)
    @Query("SELECT COUNT(*) FROM category_override") suspend fun count(): Int
}
