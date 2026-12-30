package com.ping.sms.data.spam

import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.db.SpamLearnedEntity
import com.ping.sms.data.db.SpamSenderEntity
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.SettingsStore
import com.ping.sms.data.db.BlockRuleEntity
import com.ping.sms.domain.BlockKind
import com.ping.sms.domain.BlockRule
import com.ping.sms.domain.BlockRules
import com.ping.sms.domain.Phone
import com.ping.sms.domain.SpamModel
import com.ping.sms.domain.SpamResult
import com.ping.sms.domain.SpamRules
import com.ping.sms.domain.SpamScorer
import com.ping.sms.domain.SpamWhy
import com.ping.sms.platform.SpamCheck
import com.ping.sms.ui.inbox.Incoming
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the inbox needs to know about spam each time Room or the settings change. */
class SpamInputs(val rules: SpamRules.Inputs, val replied: Set<String>)

/**
 * On-device spam protection: the model, the user's verdicts (Not spam / Report spam) and the words learned from them.
 * Everything stays on the phone. Used by the inbox (which conversations are spam), the chat (banner, link warning), the
 * long-press sheet (Not spam / Report spam) and the receive path (a spam text arrives quietly).
 */
class SpamEngine(
    private val db: PingDatabase,
    private val settings: SettingsStore,
    private val source: SpamModelSource,
) : SpamCheck {
    private val loadLock = Mutex()
    @Volatile private var model: SpamModel? = null

    /** The model, loaded once off the main thread. null = none available (protection off). A failed load is retried next time. */
    suspend fun model(): SpamModel? {
        model?.let { return it }
        return loadLock.withLock { model ?: source.load().also { model = it } }
    }

    /** Replaces the model in use (after a verified download). */
    fun useModel(m: SpamModel) { model = m; cache.clear() }

    private fun rules(s: PingSettings, senders: List<SpamSenderEntity>, learned: List<SpamLearnedEntity>, contacts: List<String>, blocks: List<BlockRuleEntity>) = SpamRules.Inputs(
        enabled = s.spamProtectionEnabled,
        sensitivity = s.spamSensitivity.key,
        allow = senders.filter { it.verdict == ALLOW }.mapTo(HashSet()) { it.senderKey },
        block = senders.filter { it.verdict == BLOCK }.mapTo(HashSet()) { it.senderKey },
        contactKeys = contacts.mapTo(HashSet()) { SpamScorer.senderKey(it) },
        learned = learned.associate { it.word to it.weight },
        rules = blocks.mapNotNull { e -> BlockKind.entries.firstOrNull { it.name == e.kind }?.let { BlockRule(e.id, it, e.value, e.allow) } },
    )

    /** One value whenever the settings, verdicts, learned words, contacts or replies change. */
    val inputs: Flow<SpamInputs> = combine(
        settings.settings, combine(db.spam().observeSenders(), db.blocks().observeAll()) { a, b -> a to b }, db.spam().observeLearned(),
        db.contacts().observePhoneNumbers(), db.messages().observeRepliedConversationIds(),
    ) { s, sendersAndRules, learned, contacts, replied -> SpamInputs(rules(s, sendersAndRules.first, learned, contacts, sendersAndRules.second), replied.toHashSet()) }

    // Scores never change for a given text, so they are remembered until the learned words or the model change.
    private val cache = HashMap<String, SpamResult>()
    private var cacheOwner: Map<String, Double>? = null

    /** The conversations that look like spam (runs off the main thread; see InboxStore). */
    @Synchronized
    fun spamConversations(m: SpamModel?, i: SpamInputs, convs: List<SpamRules.Conv>, incoming: Map<String, Incoming>): Set<String> {
        if (cacheOwner != i.rules.learned) { cache.clear(); cacheOwner = i.rules.learned }
        return SpamRules.conversations(m, i.rules, convs, i.replied, { incoming[it]?.text }) { convId, text ->
            val inc = incoming[convId]
            val key = "$convId|${inc?.timestamp}|${text.length}|${text.hashCode()}"
            cache.getOrPut(key) { SpamScorer.score(m!!, text, i.rules.learned) }
        }
    }

    /** Receive path: would this brand-new text be spam? Never throws (a failure means "not spam"). */
    override suspend fun isSpam(sender: String, body: String): Boolean = runCatching {
        val m = model() ?: return false
        val i = rules(settings.current(), db.spam().senders(), db.spam().learned(), db.contacts().phoneNumbers(), db.blocks().all())
        val conv = db.conversations().findForSender(Phone.key(sender), sender)
        SpamRules.incoming(m, i, sender, body, existingReplied = conv != null && db.messages().hasReply(conv.id))
    }.getOrDefault(false)

    /** "Not spam": the sender is cleared for good and the model learns from its newest three texts. */
    suspend fun markNotSpam(conversationId: String) = verdict(conversationId, spam = false)

    /** "Report spam": the sender counts as spam from now on and the model learns from its newest three texts. */
    suspend fun reportSpam(conversationId: String) = verdict(conversationId, spam = true)

    private suspend fun verdict(conversationId: String, spam: Boolean) {
        val conv = db.conversations().get(conversationId) ?: return
        val key = SpamScorer.senderKey(conv.address)
        db.spam().putSender(SpamSenderEntity(key, if (spam) BLOCK else ALLOW))
        val m = model() ?: return
        var learned: Map<String, Double> = db.spam().learned().associate { it.word to it.weight }
        for (msg in db.messages().recentIncoming(conv.id, 3)) learned = SpamScorer.learnStep(m, learned, msg.text, spam)
        db.spam().replaceLearned(learned.map { SpamLearnedEntity(it.key, it.value) })
    }

    suspend fun resetLearned() = db.spam().resetLearned()

    /** "Why was this flagged?": the reasons for the newest message someone else sent in this chat. Empty when there is nothing to explain. */
    suspend fun why(conversationId: String): List<String> = runCatching {
        val conv = db.conversations().get(conversationId) ?: return emptyList()
        val text = db.messages().recentIncoming(conversationId, 1).firstOrNull()?.text ?: return emptyList()
        val reported = db.spam().senders().any { it.senderKey == SpamScorer.senderKey(conv.address) && it.verdict == BLOCK }
        val mine = rules(settings.current(), emptyList(), emptyList(), emptyList(), db.blocks().all()).rules
        SpamWhy.reasons(model(), conv.address, text, db.spam().learned().associate { it.word to it.weight }, reported, BlockRules.deciding(mine, conv.address, text)?.takeUnless { it.allow })
    }.getOrDefault(emptyList())

    companion object {
        const val ALLOW = "ALLOW"
        const val BLOCK = "BLOCK"
    }
}
