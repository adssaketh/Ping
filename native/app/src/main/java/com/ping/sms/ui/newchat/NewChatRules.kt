package com.ping.sms.ui.newchat

import com.ping.sms.domain.Phone

/** The rules of NewChatModal.tsx and `startNewConversation` (SMSContext.tsx 1185-1226) as pure functions. */
object NewChatRules {
    const val FIRST_PAGE = 40
    const val MORE_STEP = 100

    private val numeric = Regex("^[\\d\\s+\\-().]+$")

    /** `/^[\d\s+\-().]+$/.test(query.trim()) && query.trim().length >= 3`: offers "Send to <number>". */
    fun isNumericQuery(query: String): Boolean {
        val q = query.trim()
        return numeric.matches(q) && q.length >= 3
    }

    /**
     * The chat that already exists for this address: the same phone number in any writing (by phone key), otherwise the same text
     * ignoring case (sender names). [existing] is (id, address) newest first, the first match wins like `conversations.find`.
     */
    fun findExisting(existing: List<Pair<String, String>>, address: String): String? {
        val clean = address.trim()
        return existing.firstOrNull { (_, a) ->
            if (Phone.isPhoneNumber(clean) && Phone.isPhoneNumber(a)) Phone.key(a) == Phone.key(clean) else a.lowercase() == clean.lowercase()
        }?.first
    }

    fun showMoreLabel(total: Int, shown: Int): String = "Show ${minOf(MORE_STEP, total - shown)} more contacts"
}
