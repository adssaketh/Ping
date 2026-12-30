package com.ping.sms.domain

/**
 * The plain-words answer to "Why was this flagged?". It runs the same checks as the filter and reports what it found, so it can
 * never disagree with the filter about the signs, only word them: [ScamSigns], the model's scam patterns (shown with the words
 * they matched), the words that weigh most toward spam, and whether the user reported the sender.
 */
object SpamWhy {
    private const val MAX_RULE_LINES = 2
    private const val MAX_WORDS = 4
    private const val WORD_MIN_WEIGHT = 0.8
    private const val RULE_MIN_WEIGHT = 1.5

    fun reasons(model: SpamModel?, sender: String, body: String, learned: Map<String, Double>, reportedByYou: Boolean, rule: BlockRule? = null): List<String> {
        val out = ArrayList<String>()
        if (rule != null) out += "Matches your block rule: ${BlockRules.describe(rule)}."
        if (reportedByYou) out += "You reported this sender as spam."
        ScamSigns.reasons(sender, body).forEach { out += it.text }
        if (model != null) {
            model.rules.filter { it.strong || it.w >= RULE_MIN_WEIGHT }
                .mapNotNull { r -> r.re.matcher(body).let { m -> if (m.find()) snippet(m.group()) else null } }
                .distinct().take(MAX_RULE_LINES)
                .forEach { out += "Matches a known scam pattern: \u201C$it\u201D." }
            val words = SpamScorer.tokenize(body).mapNotNull { t ->
                if (t.startsWith("__")) return@mapNotNull null
                val w = (model.weights[t] ?: 0.0) + (learned[t] ?: 0.0)
                if (w >= WORD_MIN_WEIGHT) t to w else null
            }.sortedByDescending { it.second }.take(MAX_WORDS).map { it.first }
            if (words.isNotEmpty()) out += "Uses words that are common in spam: ${words.joinToString(", ")}."
        }
        if (out.isEmpty() || out.all { it.startsWith("You reported") || it.startsWith("Matches your block rule") }) {
            if (sender.count { it.isDigit() } >= 10) out += "Sent from a personal mobile number, not a registered business sender."
            out += "The overall wording is close to spam messages seen before."
        }
        return out
    }

    private fun snippet(s: String): String {
        val t = s.replace(Regex("\\s+"), " ").trim()
        return if (t.length <= 60) t else t.take(57) + "\u2026"
    }
}
