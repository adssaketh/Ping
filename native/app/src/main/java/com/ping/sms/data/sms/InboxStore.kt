package com.ping.sms.data.sms

import com.ping.sms.data.db.PingDatabase
import com.ping.sms.ui.inbox.Incoming
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxRules
import com.ping.sms.ui.inbox.unreadByTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Everything the inbox draws from, computed off the main thread whenever Room changes. */
data class InboxSnapshot(
    /** false until Room answered once: the screen shows skeleton rows instead of an empty state */
    val ready: Boolean = false,
    val conversations: List<InboxConv> = emptyList(),
    val incoming: Map<String, Incoming> = emptyMap(),
    /** conversations Ping thinks are spam. Spam scoring arrives in Phase 5: empty until then. */
    val spamIds: Set<String> = emptySet(),
    /** unread conversations per tab (All, Personal, Transactions, Services, Promotions) */
    val unreadByTab: List<Int> = List(5) { 0 },
)

class InboxStore(db: PingDatabase, scope: CoroutineScope) {
    val snapshot: StateFlow<InboxSnapshot> = combine(
        db.conversations().observeAll(),
        db.messages().observeLatestIncoming(),
    ) { convs, latest ->
        val list = convs.map {
            InboxConv(
                id = it.id, name = it.displayName, phone = it.address, category = it.category,
                isPinned = it.isPinned, isArchived = it.isArchived, isBlocked = it.isBlocked,
                unread = it.unreadCount, lastText = it.lastMessageText, lastTimestamp = it.lastMessageTimestamp,
            )
        }
        val incoming = HashMap<String, Incoming>(latest.size * 2)
        for (m in latest) incoming.putIfAbsent(m.conversationId, Incoming(m.conversationId, m.timestamp, m.text))
        val spam = emptySet<String>()
        InboxSnapshot(true, list, incoming, spam, InboxRules.unreadByTab(list, spam))
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, InboxSnapshot())
}
