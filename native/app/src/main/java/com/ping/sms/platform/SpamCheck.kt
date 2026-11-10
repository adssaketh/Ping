package com.ping.sms.platform

/** Spam decision for the receive path (keeps a notification quiet). The real one is [com.ping.sms.data.spam.SpamEngine]. */
fun interface SpamCheck {
    suspend fun isSpam(sender: String, body: String): Boolean
}

object NoSpamCheck : SpamCheck {
    override suspend fun isSpam(sender: String, body: String) = false
}
