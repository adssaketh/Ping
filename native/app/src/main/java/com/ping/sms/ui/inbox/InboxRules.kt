package com.ping.sms.ui.inbox

/**
 * The inbox rules of the old ConversationList.tsx (`matchesFilter`, the "featured" pick and the pinned split), as pure
 * functions with no Android types, so they are unit-tested. They were React code (no original function to run), so the tests
 * encode the rules as read from the code, not golden vectors.
 */
enum class InboxFilter { All, Personal, Transactions, Services, Promotions, Unread, Starred, Archived, Spam, Blocked }

/** The tabs the swipe pager moves between, in order. Promotions is a folder in the profile menu now; Reminders is the last bottom tab but not a pager page. */
val PagerFilters = listOf(InboxFilter.All, InboxFilter.Personal, InboxFilter.Transactions, InboxFilter.Services)

data class InboxConv(
    val id: String,
    val name: String,
    val phone: String,
    /** personal | transactions | services | promotions */
    val category: String,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isBlocked: Boolean = false,
    val unread: Int = 0,
    val lastText: String? = null,
    val lastTimestamp: Long = 0L,
)

/** The newest message from someone else (not mine, not scheduled) of one conversation. */
data class Incoming(val conversationId: String, val timestamp: Long, val text: String)

object InboxRules {
    /** `matchesFilter(conv, f)`; `query` is the search box text (the old list filtered by it too). */
    fun matches(conv: InboxConv, f: InboxFilter, query: String, isSpam: Boolean): Boolean {
        val q = query.trim()
        if (q.isNotEmpty()) {
            val lq = q.lowercase()
            val hit = conv.name.lowercase().contains(lq) || conv.phone.lowercase().contains(lq) || (conv.lastText?.lowercase()?.contains(lq) == true)
            if (!hit) return false
        }
        // Suspected spam only shows in the Spam view (and Archived / Blocked)
        if (f == InboxFilter.Spam) return isSpam && !conv.isArchived && !conv.isBlocked
        if (isSpam && f != InboxFilter.Archived && f != InboxFilter.Blocked) return false
        val visible = !conv.isArchived && !conv.isBlocked
        return when (f) {
            InboxFilter.Unread -> conv.unread > 0 && visible
            InboxFilter.Archived -> conv.isArchived
            InboxFilter.Blocked -> conv.isBlocked
            InboxFilter.Starred -> visible
            InboxFilter.Personal -> conv.category == "personal" && visible
            InboxFilter.Transactions -> conv.category == "transactions" && visible
            InboxFilter.Services -> conv.category == "services" && visible
            InboxFilter.Promotions -> conv.category == "promotions" && visible
            else -> visible
        }
    }

    /**
     * The conversation shown as the big "Latest" card of a tab: among the tab's conversations whose newest message is an
     * incoming one, the one with the newest incoming message (first wins a tie). None in the Starred view or while searching.
     */
    fun featured(list: List<InboxConv>, latestIncoming: Map<String, Incoming>, f: InboxFilter, query: String): Pair<InboxConv, Incoming>? {
        if (f == InboxFilter.Starred || query.trim().isNotEmpty()) return null
        var best: Pair<InboxConv, Incoming>? = null
        for (c in list) {
            val m = latestIncoming[c.id] ?: continue
            if (m.timestamp < c.lastTimestamp) continue // their last message must be the newest
            if (best == null || m.timestamp > best.second.timestamp) best = c to m
        }
        return best
    }

    class Sections(val featured: Pair<InboxConv, Incoming>?, val pinned: List<InboxConv>, val others: List<InboxConv>)

    /** Featured card, then Pinned, then the rest. The featured conversation is left out of both lists, in every tab. */
    fun sections(list: List<InboxConv>, latestIncoming: Map<String, Incoming>, f: InboxFilter, query: String): Sections {
        val feat = featured(list, latestIncoming, f, query)
        val id = feat?.first?.id
        return Sections(feat, list.filter { it.isPinned && it.id != id }, list.filter { !it.isPinned && it.id != id })
    }

    /** What the row shows as its preview: `conv.lastMessageText || 'No messages yet'`. */
    fun preview(text: String?): String = if (text.isNullOrEmpty()) "No messages yet" else text

    /** The title and message of the empty state of a tab (ConversationList.tsx lines ~560-600). */
    fun emptyTitle(f: InboxFilter, searching: Boolean): String = when {
        searching -> "No matching SMS conversations"
        f == InboxFilter.Personal -> "No personal text messages"
        f == InboxFilter.Transactions -> "No transaction or bank alerts"
        f == InboxFilter.Services -> "No service messages"
        f == InboxFilter.Promotions -> "No promotional deals"
        f == InboxFilter.Archived -> "No archived conversations"
        f == InboxFilter.Spam -> "No spam detected"
        f == InboxFilter.Blocked -> "No blocked numbers"
        else -> "No conversations"
    }

    fun emptyBody(f: InboxFilter, searching: Boolean): String = when {
        searching -> "Try searching with another name, phone number, or text phrase."
        f == InboxFilter.Personal -> "Messages from family and friends will appear here."
        f == InboxFilter.Transactions -> "Bank OTPs, verification codes, and flight updates will appear here."
        f == InboxFilter.Services -> "Account updates, bill reminders, deliveries and government notices will appear here."
        f == InboxFilter.Promotions -> "Deals, coupons, and carrier promotions will appear here."
        f == InboxFilter.Spam -> "Scams and unwanted texts from unknown senders are collected here, never deleted."
        else -> "Tap the chat button below to send a standard SMS message."
    }
}

/** The little badges on the bottom tabs (`unreadCounts` in SMSContext.tsx 859-870): unread conversations per tab, in [PagerFilters] order, then Promotions (no tab any more; the profile menu shows it). */
fun InboxRules.unreadByTab(list: List<InboxConv>, spamIds: Set<String>): List<Int> {
    val active = list.filter { !it.isArchived && !it.isBlocked && it.id !in spamIds && it.unread > 0 }
    return listOf(
        active.size,
        active.count { it.category == "personal" },
        active.count { it.category == "transactions" },
        active.count { it.category == "services" },
        active.count { it.category == "promotions" },
    )
}
