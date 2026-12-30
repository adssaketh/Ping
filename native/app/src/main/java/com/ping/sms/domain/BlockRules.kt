package com.ping.sms.domain

enum class BlockKind(val label: String) { NUMBER("Number"), SENDER_ID("Sender ID"), WORD("Word"), PATTERN("Pattern") }

/** One rule of the user's. [allow] = true puts it on the allow list, which always wins over a block. [value] is already [BlockRules.normalize]d. */
data class BlockRule(val id: String, val kind: BlockKind, val value: String, val allow: Boolean = false)

/** Sender IDs such as "VM-HDFCBK-T": the header is what names the company; the two letters before it and the ending after it change. */
object SenderId {
    private val INDIAN = Regex("^[A-Z][A-Z0-9]\\s?-\\s?([A-Z0-9 ]{3,14})(?:\\s?-\\s?[PSTG])?$")

    /** "HDFCBK" for "VM-HDFCBK-T" and for "hdfcbk"; null for a phone number. */
    fun header(sender: String): String? {
        val s = sender.trim().uppercase()
        if (s.isEmpty() || s.count { it.isDigit() } >= 7 && s.none { it.isLetter() }) return null
        return (INDIAN.find(s)?.groupValues?.get(1) ?: s).replace(" ", "")
    }

    /** What "remember this tab for this sender" is stored under: the last 10 digits of a number, or "id:HEADER" so VM- and AX- versions of one company are one sender. */
    fun tabKey(address: String): String = header(address)?.let { "id:$it" } ?: SpamScorer.senderKey(address)
}

/**
 * The user's own block and allow rules. They decide before the spam model does: an allow rule always wins, then a block rule marks
 * the chat as spam (it goes to the Spam folder and its notification stays quiet). Contacts and chats you replied to are never
 * blocked by a rule, like with the model ([SpamRules]).
 *
 * shortcut: a pattern is a plain Java regex on the message text, tried as written; a very slow one could stall the inbox, so
 * patterns are limited to [MAX_PATTERN] characters. Add a time limit if anyone writes such patterns for real.
 */
object BlockRules {
    const val MAX_PATTERN = 120
    const val MAX_RULES = 200

    enum class Verdict { ALLOW, BLOCK, NONE }

    fun normalize(kind: BlockKind, raw: String): String = when (kind) {
        BlockKind.NUMBER -> SpamScorer.senderKey(raw.trim())
        BlockKind.SENDER_ID -> SenderId.header(raw) ?: raw.trim().uppercase()
        BlockKind.WORD -> raw.trim().replace(Regex("\\s+"), " ").lowercase()
        BlockKind.PATTERN -> raw.trim()
    }

    /** null = fine; otherwise the sentence to show the user. */
    fun validate(kind: BlockKind, raw: String): String? {
        val v = raw.trim()
        if (v.isEmpty()) return "Type something first."
        return when (kind) {
            BlockKind.NUMBER -> if (v.count { it.isDigit() } < 7) "A number needs at least 7 digits." else null
            BlockKind.SENDER_ID -> if (v.none { it.isLetter() }) "A sender ID has letters, like HDFCBK." else null
            BlockKind.WORD -> if (v.length < 3) "Use at least 3 letters, so ordinary messages are not caught." else null
            BlockKind.PATTERN -> when {
                v.length > MAX_PATTERN -> "Keep the pattern under $MAX_PATTERN characters."
                runCatching { Regex(v) }.isFailure -> "That is not a valid pattern."
                else -> null
            }
        }
    }

    fun matches(rule: BlockRule, sender: String, body: String): Boolean = runCatching {
        when (rule.kind) {
            BlockKind.NUMBER -> SenderId.header(sender) == null && SpamScorer.senderKey(sender) == rule.value
            BlockKind.SENDER_ID -> SenderId.header(sender) == rule.value
            BlockKind.WORD -> Regex("(?<![\\p{L}\\p{M}\\p{N}])" + Regex.escape(rule.value) + "(?![\\p{L}\\p{M}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(body)
            BlockKind.PATTERN -> Regex(rule.value, RegexOption.IGNORE_CASE).containsMatchIn(body)
        }
    }.getOrDefault(false)

    /** The rule that decides: the first allow rule that matches, else the first block rule that matches. */
    fun deciding(rules: List<BlockRule>, sender: String, body: String): BlockRule? =
        rules.firstOrNull { it.allow && matches(it, sender, body) } ?: rules.firstOrNull { !it.allow && matches(it, sender, body) }

    fun verdict(rules: List<BlockRule>, sender: String, body: String): Verdict =
        when (deciding(rules, sender, body)?.allow) { true -> Verdict.ALLOW; false -> Verdict.BLOCK; null -> Verdict.NONE }

    /** "Word \u201Coffer\u201D" for the reasons list and the rule list. */
    fun describe(rule: BlockRule): String = when (rule.kind) {
        BlockKind.NUMBER -> "Number ${rule.value}"
        BlockKind.SENDER_ID -> "Sender ID ${rule.value}"
        BlockKind.WORD -> "Word \u201C${rule.value}\u201D"
        BlockKind.PATTERN -> "Pattern ${rule.value}"
    }
}
