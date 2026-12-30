package com.ping.sms.domain

/**
 * Who counts as spam, as pure functions: the conversation-level rule (`spamConversationIds` in SMSContext.tsx) and the
 * brand-new-message rule used to keep a notification quiet (`isIncomingSpam`). Golden-free on purpose: the scoring they call is
 * golden-tested ([SpamScorer]); these only decide which shortcuts come first.
 */
object SpamRules {
    class Conv(val id: String, val address: String)

    /** Everything a decision depends on besides the text. Sender keys are [SpamScorer.senderKey] values. */
    class Inputs(
        val enabled: Boolean,
        val sensitivity: String,
        val allow: Set<String>,
        val block: Set<String>,
        val contactKeys: Set<String>,
        val learned: Map<String, Double>,
        /** the user's own block / allow rules ([BlockRules]) */
        val rules: List<BlockRule> = emptyList(),
    )

    /**
     * The conversations that look like spam. Order of the old rules: protection off or no model -> nobody; a blocked sender -> spam;
     * a sender you cleared, someone you wrote to, or a contact -> never; then your own rules (allow wins, then block); otherwise the newest incoming text is scored.
     * [score] is given the conversation id and its newest incoming text (the caller caches it).
     */
    fun conversations(
        model: SpamModel?,
        inputs: Inputs,
        convs: List<Conv>,
        replied: Set<String>,
        latestText: (convId: String) -> String?,
        score: (convId: String, text: String) -> SpamResult,
    ): Set<String> {
        if (!inputs.enabled) return emptySet()
        val out = HashSet<String>()
        for (conv in convs) {
            val key = SpamScorer.senderKey(conv.address)
            if (key in inputs.block) { out.add(conv.id); continue }
            if (key in inputs.allow || conv.id in replied || key in inputs.contactKeys) continue
            val text = latestText(conv.id) ?: continue
            when (BlockRules.verdict(inputs.rules, conv.address, text)) {
                BlockRules.Verdict.ALLOW -> continue
                BlockRules.Verdict.BLOCK -> { out.add(conv.id); continue }
                BlockRules.Verdict.NONE -> {}
            }
            if (model == null) continue // without the model only your own rules apply
            if (ScamSigns.isScam(conv.address, text) || SpamScorer.isSpam(score(conv.id, text), conv.address, inputs.sensitivity)) out.add(conv.id)
        }
        return out
    }

    /** Would this brand-new text be spam? [existingReplied]: you already wrote in this sender's chat. */
    fun incoming(model: SpamModel?, inputs: Inputs, sender: String, body: String, existingReplied: Boolean): Boolean {
        if (!inputs.enabled) return false
        val key = SpamScorer.senderKey(sender)
        if (key in inputs.block) return true
        if (key in inputs.allow) return false
        if (key in inputs.contactKeys) return false
        if (existingReplied) return false
        when (BlockRules.verdict(inputs.rules, sender, body)) {
            BlockRules.Verdict.ALLOW -> return false
            BlockRules.Verdict.BLOCK -> return true
            BlockRules.Verdict.NONE -> {}
        }
        if (model == null) return false
        return ScamSigns.isScam(sender, body) || SpamScorer.isSpam(SpamScorer.score(model, body, inputs.learned), sender, inputs.sensitivity)
    }
}
