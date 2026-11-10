package com.ping.sms.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ping.sms.ui.inbox.InboxFilter

/**
 * What App.tsx / SMSContext.tsx kept as React state: which chat is open, which tab or folder is showing, the search text, and
 * the message a search result or Paddhu asked to jump to. Plain Kotlin + Compose state, no Android types, so it is unit-tested.
 */
class NavState {
    var activeConversationId by mutableStateOf<String?>(null)
        private set
    var filter by mutableStateOf(InboxFilter.All)
        private set

    /** The tab the bottom bar should already show while a swipe is finishing (`tabHint`). */
    var tabHint by mutableStateOf<InboxFilter?>(null)
    var searchQuery by mutableStateOf("")
    var jumpToMessageId by mutableStateOf<String?>(null)

    /** The "Search" shortcut asks the inbox to focus its search field and show the keyboard (counts up; 0 = never asked). */
    var searchFocusTick by mutableStateOf(0)
        private set

    fun requestSearchFocus() { searchFocusTick++ }

    /** What `applyShortcut` does first: leave the open chat, clear the search. The caller closes the sheets and settings. */
    fun resetForShortcut() { leaveChat(); searchQuery = "" }

    /** `selectConversation(id)`: the caller marks the chat read. */
    fun openConversation(id: String, jumpTo: String? = null) {
        activeConversationId = id
        jumpToMessageId = jumpTo
    }

    fun leaveChat() {
        activeConversationId = null
        jumpToMessageId = null
    }

    /** `setFilter(f)` (named selectTab here: a Kotlin property setter already has that JVM name). Going to another tab clears the hint. */
    fun selectTab(f: InboxFilter) {
        filter = f
        tabHint = null
    }

    /** What the bottom bar highlights: the hint wins while a swipe finishes (`tabHint ?? filter`). */
    val shownTab: InboxFilter get() = tabHint ?: filter
}
