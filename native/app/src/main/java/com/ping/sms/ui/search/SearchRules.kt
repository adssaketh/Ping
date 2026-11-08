package com.ping.sms.ui.search

import com.ping.sms.domain.DateSearch
import com.ping.sms.domain.JsRegex
import com.ping.sms.domain.ParsedSearch
import com.ping.sms.domain.Phone
import com.ping.sms.ui.inbox.InboxConv
import java.time.ZoneId

/** A message as the search sees it (scheduled ones are never searched). */
data class SearchMsg(val id: String, val conversationId: String, val timestamp: Long, val mine: Boolean, val text: String)

data class SearchOutcome(val parsed: ParsedSearch, val chats: List<InboxConv>, val hits: List<SearchMsg>)

/** The text of a hit with the matched words marked: `…before[match]after` (SearchResults.tsx `snippet`). */
data class Snippet(val ellipsis: Boolean, val before: String, val match: String, val after: String)

/**
 * The search of SearchResults.tsx as pure functions (no Android types), so it is unit-tested. It was React code, so the tests encode
 * the rules as read from the code, not golden vectors; the date part (`DateSearch`) IS golden-tested against the old TypeScript.
 */
object SearchRules {
    const val FIRST_PAGE = 80
    const val MORE_STEP = 100
    const val CHAT_CAP = 15

    private val numericNeedle = Regex("^[\\d\\s+\\-()]{3,}$")
    private val spaces = Regex("[${JsRegex.WS}]+")

    /**
     * Words, numbers and dates: "refund", "9494", "2025", "june", "22 oct", "22/10/2026", "hdfc june".
     * Chats whose name or number matches (not for a pure date search, and never blocked ones); every message with the words from
     * the dates asked for, newest first.
     */
    fun search(conversations: List<InboxConv>, messages: List<SearchMsg>, query: String, zone: ZoneId): SearchOutcome {
        val parsed = DateSearch.parseSearchQuery(query)
        val needle = parsed.text // already lower-case
        val digitsNeedle = if (numericNeedle.matches(needle)) Phone.digits(needle) else ""

        val chats = if (needle.isEmpty()) emptyList() else conversations.filter { c ->
            !c.isBlocked && (
                c.name.lowercase().contains(needle) || c.phone.lowercase().contains(needle) ||
                    (digitsNeedle.isNotEmpty() && Phone.digits(c.phone).contains(digitsNeedle))
                )
        }

        val known = HashSet<String>(conversations.size * 2).also { s -> conversations.forEach { s.add(it.id) } }
        val hits = ArrayList<SearchMsg>()
        for (m in messages) {
            if (m.conversationId !in known) continue
            if (parsed.date != null && !DateSearch.matchesDate(m.timestamp, parsed.date!!, zone)) continue
            if (needle.isNotEmpty() && !m.text.lowercase().contains(needle)) continue
            hits.add(m)
        }
        hits.sortWith(compareByDescending<SearchMsg> { it.timestamp }.thenBy { it.id })
        return SearchOutcome(parsed, chats, hits)
    }

    fun snippet(text: String, needle: String): Snippet {
        val flat = text.replace(spaces, " ")
        if (needle.isEmpty()) return Snippet(false, flat.take(160), "", "")
        val index = flat.lowercase().indexOf(needle)
        if (index < 0) return Snippet(false, flat.take(160), "", "")
        val start = maxOf(0, index - 40)
        val before = flat.substring(start, index)
        val matchEnd = minOf(flat.length, index + needle.length)
        val match = flat.substring(index, matchEnd)
        val afterEnd = minOf(flat.length, start + 160)
        val after = if (matchEnd < afterEnd) flat.substring(matchEnd, afterEnd) else ""
        return Snippet(start > 0, before, match, after)
    }

    /** "Show N more": the next page is at most [MORE_STEP]. */
    fun showMoreCount(total: Int, shown: Int): Int = minOf(MORE_STEP, total - shown)

    /** The hint "Search covers the messages Ping has loaded" shows while older years are not loaded (`moreToLoad`). */
    fun moreToLoad(olderAvailable: Boolean, yearsNotLoaded: Boolean?): Boolean = olderAvailable && (yearsNotLoaded ?: true)

    fun hitsHeading(count: Int, text: String): String = "$count ${if (count == 1) "message" else "messages"}" + if (text.isNotEmpty()) " containing “$text”" else ""
}
