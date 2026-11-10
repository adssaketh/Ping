package com.ping.sms.platform

/** Spam decision for the receive path. Phase 5 replaces [NoSpamCheck] with the model (SpamFilter.java / src/spam). */
fun interface SpamCheck {
    fun isSpam(sender: String, body: String): Boolean
}

object NoSpamCheck : SpamCheck {
    override fun isSpam(sender: String, body: String) = false
}
