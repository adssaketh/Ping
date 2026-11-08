package com.ping.sms.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.ping.sms.AppGraph
import com.ping.sms.ui.inbox.InboxConv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** What the inbox needs to draw search results. [outcome] is null only until the FIRST answer of a search (the list shows skeleton rows). */
class SearchUi(val outcome: SearchOutcome?, val conversations: Map<String, InboxConv>, val moreToLoad: Boolean)

/**
 * Runs the search off the main thread whenever the words or the conversations change. While a new answer is computed the previous
 * results stay on screen (the old app's `useDeferredValue` showed skeleton rows only for a moment; keeping the last results is calmer).
 */
@Composable
fun rememberSearchUi(graph: AppGraph, query: String, conversations: List<InboxConv>, moreToLoad: Boolean, zone: ZoneId): SearchUi {
    val q = query.trim()
    val byId = remember(conversations) { conversations.associateBy { it.id } }
    val outcome by produceState<SearchOutcome?>(null, q, conversations) {
        if (q.isEmpty()) { value = null; return@produceState }
        value = withContext(Dispatchers.Default) {
            val rows = graph.db.messages().searchRows()
            SearchRules.search(conversations, rows.map { SearchMsg(it.id, it.conversationId, it.timestamp, it.isMine, it.text) }, q, zone)
        }
    }
    return SearchUi(if (q.isEmpty()) null else outcome, byId, moreToLoad)
}
