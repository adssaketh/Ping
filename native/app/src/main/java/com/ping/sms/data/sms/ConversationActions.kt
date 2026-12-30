package com.ping.sms.data.sms

import com.ping.sms.data.db.BlockRuleEntity
import com.ping.sms.data.db.CategoryOverrideEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.domain.BlockKind
import com.ping.sms.domain.BlockRules
import com.ping.sms.domain.Phone
import com.ping.sms.domain.SenderId
import com.ping.sms.domain.SmsCategory
import com.ping.sms.ui.newchat.NewChatRules

/**
 * The small actions on a conversation or a message that only touch Ping's own storage (pin, archive, block, star, draft, scheduled
 * messages, business picture), so they work the same in the `dev` and `prod` builds. Actions that change the phone's SMS store go
 * through [SmsRepository] (and its writer, which is a no-op in `dev`).
 */
class ConversationActions(private val db: PingDatabase, private val photos: PhotoRepository) {
    /** Each returns the NEW value, for the confirmation toast ("Conversation pinned"). */
    suspend fun togglePin(id: String): Boolean { val v = !(db.conversations().get(id)?.isPinned ?: false); db.conversations().setPinned(id, v); return v }
    suspend fun toggleArchive(id: String): Boolean { val v = !(db.conversations().get(id)?.isArchived ?: false); db.conversations().setArchived(id, v); return v }
    suspend fun toggleBlock(id: String): Boolean { val v = !(db.conversations().get(id)?.isBlocked ?: false); db.conversations().setBlocked(id, v); return v }
    suspend fun toggleStar(messageId: String): Boolean { val v = !(db.messages().get(messageId)?.isStarred ?: false); db.messages().setStarred(messageId, v); return v }

    /**
     * "Move to tab": puts this sender's chats in [category] now and remembers it, so later messages from the same sender land there too.
     * `null` forgets the choice; the caller then recomputes the tabs ([SmsRepository.refreshAfterContactsChanged]).
     */
    suspend fun moveToTab(id: String, category: SmsCategory?) {
        val conv = db.conversations().get(id) ?: return
        val key = SenderId.tabKey(conv.address)
        if (category == null) { db.categoryOverrides().delete(key); return }
        db.categoryOverrides().put(CategoryOverrideEntity(key, category.key))
        for (c in db.conversations().getAll()) if (SenderId.tabKey(c.address) == key) db.conversations().setCategory(c.id, category.key)
    }

    /** Adds a block / allow rule. Returns null when added, or the sentence to show (invalid, a duplicate, or too many rules). */
    suspend fun addBlockRule(kind: BlockKind, raw: String, allow: Boolean, now: Long = System.currentTimeMillis()): String? {
        BlockRules.validate(kind, raw)?.let { return it }
        if (db.blocks().count() >= BlockRules.MAX_RULES) return "That is the most rules Ping keeps (${BlockRules.MAX_RULES}). Remove one first."
        val inserted = db.blocks().insert(BlockRuleEntity("rule-$now-${kind.name.lowercase()}", kind.name, BlockRules.normalize(kind, raw), allow, now))
        return if (inserted == -1L) "You already have that rule." else null
    }

    suspend fun removeBlockRule(id: String) = db.blocks().delete(id)

    /** The text typed but not sent, per conversation. */
    suspend fun setDraft(id: String, text: String) = db.conversations().setDraft(id, text.ifEmpty { null })

    /** `markAsUnread`: the old app set the count to 1 (and the next sync overwrites it, see the Phase 2 handoff). */
    suspend fun markUnread(id: String) = db.conversations().setUnread(id, 1)

    /**
     * `startNewConversation`: opens the chat that already exists for this number (bringing it back from the archive), or creates an
     * empty "Draft conversation" that only lives in Ping until its first message exists on the phone (the syncer then merges it).
     * Returns the conversation id.
     */
    suspend fun startNew(name: String?, phoneNumber: String, now: Long = System.currentTimeMillis()): String {
        val clean = phoneNumber.trim()
        val all = db.conversations().getAll()
        NewChatRules.findExisting(all.map { it.id to it.address }, clean)?.let { id ->
            if (all.first { it.id == id }.isArchived) db.conversations().setArchived(id, false)
            return id
        }
        val isNumber = Phone.isPhoneNumber(clean)
        val key = if (isNumber) Phone.key(clean) else ""
        val title = name?.trim().takeUnless { it.isNullOrEmpty() }
            ?: (if (isNumber) db.contacts().byPhoneKey(key)?.name else null) ?: clean
        val id = "conv-$now"
        db.conversations().insertIgnore(
            listOf(
                ConversationEntity(
                    id = id, threadId = null, address = clean, displayName = title, phoneKey = key, category = "personal",
                    lastMessageText = "Draft conversation", lastMessageTimestamp = now,
                )
            )
        )
        return id
    }

    /** `scheduleMessage`: kept in Ping until its time (the sender releases it when due). */
    suspend fun schedule(conversationId: String, text: String, scheduledFor: Long, now: Long = System.currentTimeMillis()): String {
        val id = "m-sched-$now"
        db.messages().insertOrReplace(
            MessageEntity(id = id, conversationId = conversationId, smsId = null, isMine = true, text = text.trim(), timestamp = now, status = "sending", isScheduled = true, scheduledFor = scheduledFor)
        )
        return id
    }

    suspend fun cancelScheduled(messageId: String) = db.messages().delete(messageId)

    /** Removes the picture the user chose for a business sender; the avatar falls back to initials (logos come in Phase 6). */
    suspend fun removeBusinessPicture(businessKey: String) {
        db.pictures().delete(PictureKind.BUSINESS, businessKey)
        photos.invalidate()
    }
}

/**
 * Sends texts and releases scheduled ones. `prod` hands them to the radio ([com.ping.sms.platform.PlatformMessageSender]); `dev` is
 * read-only (master prompt A1b) and answers every call with [WriteResult.NotAvailableInTestBuild], so the text stays in the box.
 */
interface MessageSender {
    suspend fun send(conversationId: String, text: String): WriteResult
    /** Hands the scheduled texts that are due to the radio; returns how many. */
    suspend fun releaseDue(now: Long): Int
    /** "Send now" on a scheduled text. */
    suspend fun sendScheduledNow(messageId: String): WriteResult
}

class ReadOnlySender : MessageSender {
    override suspend fun send(conversationId: String, text: String): WriteResult = WriteResult.NotAvailableInTestBuild
    override suspend fun releaseDue(now: Long): Int = 0
    override suspend fun sendScheduledNow(messageId: String): WriteResult = WriteResult.NotAvailableInTestBuild
}
