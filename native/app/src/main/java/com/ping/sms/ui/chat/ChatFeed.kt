package com.ping.sms.ui.chat

import com.ping.sms.data.db.MessageEntity
import com.ping.sms.domain.DateText
import com.ping.sms.domain.OtpExtractor

/**
 * The chat as a flat list of things to draw, built from the newest messages of a conversation (Appendix E3). Pure Kotlin, no
 * Android types, so grouping, day chips and windowing are unit-tested. Every item has a stable [key] and a [type] (LazyColumn
 * `key` and `contentType`).
 */
sealed interface FeedItem {
    val key: String
    val type: String
}

data object SpamItem : FeedItem { override val key = "spam"; override val type = "spam" }
data class ShowEarlierItem(val count: Int) : FeedItem { override val key = "earlier"; override val type = "earlier" }
data class ThreadStartItem(val summary: String) : FeedItem { override val key = "start"; override val type = "start" }
data class DayItem(val text: String, val atMs: Long) : FeedItem { override val key = "day-$atMs"; override val type = "day" }

/** A sent or received bubble. [entityId] is the message id in Room; [raw] keeps the original text for copy and links. */
data class BubbleItem(val ui: ChatMsgUi, val raw: String) : FeedItem { override val key get() = "m-${ui.id}"; override val type get() = if (ui.sent) "sent" else "received" }
data class ScheduledItem(val id: String, val whenText: String, val text: String) : FeedItem { override val key = "s-$id"; override val type = "scheduled" }

/** The account chip of a bank message ("SBI ••6919", closed marker). */
data class AccountChip(val label: String, val closed: Boolean)

object ChatFeed {
    /** Messages of one side that come within this time of each other form one group (Appendix E3). */
    const val GROUP_GAP_MS = 5 * 60 * 1000L

    /** Opening a chat: the first paint draws only the newest few messages, a moment later the newest 80, "Show earlier" adds 100 (ChatView.tsx 52-54, 130). */
    const val FIRST_PAINT = 16
    const val FULL = 80
    const val EARLIER_STEP = 100
    const val FILL_IN_DELAY_MS = 380L

    fun status(raw: String): MsgStatus = when (raw) {
        "delivered" -> MsgStatus.Delivered
        "sent" -> MsgStatus.Sent
        "failed" -> MsgStatus.Failed
        else -> MsgStatus.Sending
    }

    /**
     * @param messages the newest messages loaded, oldest first
     * @param totalCount how many messages the conversation has in all
     * @param firstTimestamp timestamp of the very first message (thread start summary)
     */
    fun build(
        messages: List<MessageEntity>,
        totalCount: Int,
        firstTimestamp: Long,
        showSpamBanner: Boolean,
        dates: DateText,
        chipOf: (String) -> AccountChip?,
    ): List<FeedItem> {
        val out = ArrayList<FeedItem>(messages.size * 2 + 4)
        if (showSpamBanner) out.add(SpamItem)
        val hidden = totalCount - messages.size
        if (hidden > 0) out.add(ShowEarlierItem(hidden))
        else if (messages.isNotEmpty() || totalCount > 0) {
            val since = if (firstTimestamp > 0) " · since ${dates.formatDate(firstTimestamp)}" else ""
            out.add(ThreadStartItem("$totalCount ${if (totalCount == 1) "message" else "messages"}$since"))
        }

        // indexes (in `out`) of the bubbles of the group being built, to set `last` when the group ends
        var prevTs = 0L
        var prevSent: Boolean? = null
        var lastBubbleIndex = -1
        var lastDayTs = 0L
        for (m in messages) {
            if (m.isScheduled) {
                out.add(ScheduledItem(m.id, dates.formatFullDateTime(m.scheduledFor ?: m.timestamp), m.text))
                prevSent = null // a scheduled card ends the group
                lastBubbleIndex = -1
                continue
            }
            val newDay = lastDayTs == 0L || !dates.sameDay(lastDayTs, m.timestamp)
            if (newDay) {
                out.add(DayItem(dates.dayChip(m.timestamp), m.timestamp))
                prevSent = null
                lastBubbleIndex = -1
            }
            lastDayTs = m.timestamp
            val sent = m.isMine
            val continues = prevSent == sent && m.timestamp - prevTs <= GROUP_GAP_MS
            if (!continues && lastBubbleIndex >= 0) {
                val prev = out[lastBubbleIndex] as BubbleItem
                out[lastBubbleIndex] = prev.copy(ui = prev.ui.copy(last = true))
            }
            if (continues && lastBubbleIndex >= 0) {
                val prev = out[lastBubbleIndex] as BubbleItem
                out[lastBubbleIndex] = prev.copy(ui = prev.ui.copy(last = false))
            }
            val chip = if (!sent) chipOf(m.id) else null
            val ui = ChatMsgUi(
                id = m.id, text = m.text, sent = sent, timeText = dates.formatMessageDetailTime(m.timestamp),
                status = if (sent) status(m.status) else MsgStatus.Delivered,
                starred = m.isStarred, otp = if (sent) null else OtpExtractor.extract(m.text),
                accountChip = chip?.label, accountClosed = chip?.closed == true,
                first = !continues, last = true,
            )
            out.add(BubbleItem(ui, m.text))
            lastBubbleIndex = out.size - 1
            prevTs = m.timestamp
            prevSent = sent
        }
        return out
    }

    /** The limit that makes message [fromEnd] (1 = newest) visible, with some room above it (`fromEnd + 20`, ChatView.tsx 140). */
    fun limitToShow(fromEnd: Int, current: Int): Int = if (fromEnd > current) fromEnd + 20 else current
}
