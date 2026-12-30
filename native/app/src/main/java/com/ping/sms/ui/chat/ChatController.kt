package com.ping.sms.ui.chat

import com.ping.sms.AppGraph
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.ThreadStats
import com.ping.sms.data.sms.InstrumentStore
import com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
import com.ping.sms.data.sms.WriteResult
import com.ping.sms.domain.DateText
import com.ping.sms.domain.Phone
import com.ping.sms.ui.inbox.categoryLabel
import com.ping.sms.util.AvatarColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The state and actions of one open chat (the logic part of ChatView.tsx). Lives while the chat is on screen; its own scope is
 * cancelled by [close]. The text typed but not sent is saved as a draft on the application scope, so leaving the chat never loses it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatController(
    private val graph: AppGraph,
    val conversationId: String,
    val dates: DateText,
    jumpTo: String? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val db get() = graph.db

    /** How many of the newest messages are drawn (16 first, 80 a moment later, +100 per "Show earlier"). */
    val limit = MutableStateFlow(ChatFeed.FIRST_PAINT)

    val conversation: StateFlow<ConversationEntity?> = db.conversations().observe(conversationId).stateIn(scope, SharingStarted.Eagerly, null)
    val stats: StateFlow<ThreadStats> = db.messages().observeStats(conversationId).stateIn(scope, SharingStarted.Eagerly, ThreadStats(0, 0, 0, 0, 0))

    /** This chat looks like spam: the banner at the top, the link warning, and "Not spam" instead of "Report spam" in the menus. */
    val isSpam: StateFlow<Boolean> = graph.inbox.snapshot.map { conversationId in it.spamIds }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, false)

    /** null until the first read answered (the screen shows skeleton bubbles). */
    val feed: StateFlow<List<FeedItem>?> = combine(
        limit.flatMapLatest { db.messages().observeNewest(conversationId, it) },
        db.messages().observeCount(conversationId),
        stats,
        graph.instruments.index,
        isSpam,
    ) { msgs, total, st, idx, spam ->
        ChatFeed.build(msgs, total, st.firstTs, showSpamBanner = spam, dates = dates) { id -> InstrumentStore.chipFor(idx[id]) }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast
    private var toastJob: Job? = null

    /** `showToast`: a pill for 2.5 s. */
    fun showToast(text: String) {
        toastJob?.cancel()
        _toast.value = text
        toastJob = scope.launch { delay(2500); _toast.value = null }
    }

    init {
        // opening a chat clears its unread badge (`selectConversation`)
        graph.scope.launch { graph.sms.markConversationRead(conversationId) }
        // after the slide: add the rest of the newest 80 (not when a search result asked for a message)
        if (jumpTo == null) scope.launch {
            delay(ChatFeed.FILL_IN_DELAY_MS)
            val total = db.messages().observeCount(conversationId).first()
            if (limit.value < ChatFeed.FULL && total > limit.value) limit.value = ChatFeed.FULL
        }
    }

    fun showEarlier() { limit.value = limit.value + ChatFeed.EARLIER_STEP }

    /** The message to jump to must be among the loaded ones. */
    suspend fun prepareJump(messageId: String) {
        val fromEnd = db.messages().countFromMessage(messageId)
        limit.value = ChatFeed.limitToShow(fromEnd, limit.value)
    }

    // ---- draft ----
    private var draftJob: Job? = null
    suspend fun loadDraft(): String = db.conversations().get(conversationId)?.draftText ?: ""
    fun saveDraft(text: String) {
        draftJob?.cancel()
        draftJob = graph.scope.launch { delay(400); graph.actions.setDraft(conversationId, text) }
    }

    // ---- sending ----
    /** @return true when the text was sent and the box can be cleared */
    suspend fun send(text: String): Boolean {
        if (text.isBlank()) return false
        return when (val r = graph.sender.send(conversationId, text)) {
            is WriteResult.Done -> true
            WriteResult.NotAvailableInTestBuild -> { showToast(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE); false }
            WriteResult.NotDefaultSmsApp -> { showToast("Ping is not your default SMS app"); false }
            is WriteResult.Failed -> { showToast(r.reason); false }
        }
    }

    suspend fun schedule(text: String, at: Long) {
        if (text.isBlank()) { showToast("Type an SMS text first to schedule it"); return }
        graph.actions.schedule(conversationId, text, at)
        saveDraft("")
        showToast("Scheduled SMS for ${dates.formatFullDateTime(at)}")
    }

    fun cancelScheduled(id: String) { scope.launch { graph.actions.cancelScheduled(id) } }

    fun sendScheduledNow(id: String) {
        scope.launch { if (graph.sender.sendScheduledNow(id) is WriteResult.NotAvailableInTestBuild) showToast(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE) }
    }

    // ---- menu actions (labels and toasts as in ChatView.tsx) ----
    fun togglePin() { scope.launch { showToast(if (graph.actions.togglePin(conversationId)) "Conversation pinned" else "Conversation unpinned") } }
    fun toggleArchive() { scope.launch { showToast(if (graph.actions.toggleArchive(conversationId)) "Conversation archived" else "Conversation unarchived") } }
    fun toggleBlock() { scope.launch { showToast(if (graph.actions.toggleBlock(conversationId)) "Number blocked" else "Number unblocked") } }
    /** The chat menu row: reports the sender as spam, or clears it when Ping already thinks it is spam (old ChatView toasts). */
    fun toggleSpam() { if (isSpam.value) notSpam() else reportSpam() }
    fun notSpam() { scope.launch { graph.spam.markNotSpam(conversationId); showToast("Marked as not spam") } }
    fun reportSpam() { scope.launch { graph.spam.reportSpam(conversationId); showToast("Reported as spam. Moved to the Spam folder") } }
    fun toggleStar(messageId: String) { scope.launch { graph.actions.toggleStar(messageId) } }

    fun deleteMessage(messageId: String) {
        scope.launch {
            when (graph.sms.deleteMessage(messageId)) {
                is WriteResult.NotAvailableInTestBuild -> showToast(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE)
                is WriteResult.Done -> graph.undo.offer("Message deleted", listOf(messageId))
                else -> {}
            }
        }
    }

    /** @param onDeleted called when the whole conversation is gone and the chat should close */
    fun deleteConversation(onDeleted: () -> Unit) {
        scope.launch {
            val ids = graph.db.messages().getForConversation(conversationId).map { it.id }
            when (val r = graph.sms.deleteConversation(conversationId)) {
                WriteResult.NotAvailableInTestBuild -> showToast(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE)
                is WriteResult.Failed -> showToast(r.reason)
                else -> {
                    graph.undo.offer("Conversation deleted", ids)
                    kotlinx.coroutines.withContext(Dispatchers.Main) { onDeleted() }
                }
            }
        }
    }

    fun removeBusinessPicture() { val key = Phone.businessKey(conversation.value?.address) ?: return; scope.launch { graph.actions.removeBusinessPicture(key) } }

    fun close() { scope.cancel() }

    companion object {
        /** What the header shows under the name (Appendix E3): the number for people, "Bank / Alert · AXISBK" for business senders. */
        fun subtitle(c: ConversationEntity): String {
            if (Phone.isPhoneNumber(c.address)) return c.address
            val label = categoryLabel(c.category)
            val key = Phone.businessKey(c.address) ?: c.address
            return if (label != null) "$label · $key" else key
        }

        /** The details sheet (Appendix E5). The SIM is a capsule next to Pinned (user decision), not a row. */
        fun details(c: ConversationEntity, st: ThreadStats, dates: DateText, spam: Boolean, simLabel: String? = null): DetailsUi {
            val phoneThread = Phone.isPhoneNumber(c.address)
            val flags = buildList {
                if (spam) add("Spam"); if (c.isBlocked) add("Blocked"); if (c.isPinned) add("Pinned"); if (c.isArchived) add("Archived")
                if (simLabel != null) add(simLabel) // "SIM 1" / "SIM 2" capsule after the others
            }
            return DetailsUi(
                title = c.displayName, address = if (phoneThread) c.address else (Phone.businessKey(c.address) ?: c.address),
                initials = AvatarColors.initials(c.displayName, c.address), seed = c.displayName.ifEmpty { c.address },
                categoryLabel = categoryLabel(c.category), categoryKind = c.category, flags = flags,
                total = st.total.toString(), receivedSent = "${st.received} received · ${st.sent} sent",
                first = if (st.firstTs > 0) "${dates.formatDate(st.firstTs)}, ${dates.formatMessageDetailTime(st.firstTs)}" else "—",
                last = if (st.lastTs > 0) "${dates.formatDate(st.lastTs)}, ${dates.formatMessageDetailTime(st.lastTs)}" else "—",
                sim = null, showCall = phoneThread, pinned = c.isPinned, archived = c.isArchived, blocked = c.isBlocked,
            )
        }

        /** Quick replies: only in phone-number threads, only while the composer is empty (Appendix E3). */
        val QuickReplyTexts = listOf("On my way!", "Sounds good!", "Can you call me?", "Thanks!")
    }
}
