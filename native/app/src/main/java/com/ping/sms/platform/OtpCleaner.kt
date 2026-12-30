package com.ping.sms.platform

import com.ping.sms.AppGraph
import com.ping.sms.data.sms.WriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** `cleanExpiredOtps` (SMSContext.tsx): delete messages with a one-time code that are older than 24 hours, from the phone and from Ping. */
class OtpCleaner(private val graph: AppGraph) {
    /** Returns how many were deleted. In the read-only build nothing is deleted (the phone would bring them back). */
    suspend fun clean(nowMs: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val expired = graph.db.messages().olderThan(nowMs - ReceiveRules.OTP_MAX_AGE_MS).filter { ReceiveRules.isExpiredOtp(it.text, it.timestamp, nowMs) }
        var deleted = 0
        for (m in expired) {
            val r = graph.sms.deleteMessage(m.id, toBin = false)
            if (r is WriteResult.NotAvailableInTestBuild) break
            if (r !is WriteResult.Failed) deleted++
        }
        deleted
    }
}
