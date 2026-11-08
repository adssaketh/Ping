package com.ping.sms.domain

/** Port of `calculateSmsCount` (src/utils/smsUtils.ts), golden-tested against it. */
data class SmsCountInfo(
    val charCount: Int,
    val segmentCount: Int,
    val remainingInSegment: Int,
    val isGsm: Boolean,
    val limitPerSegment: Int,
)

object SmsCount {
    // Same character class as GSM_7_REGEX in the old code (it is NOT the full GSM-7 alphabet: kept as is).
    private val GSM7 = JsRegex.compile(
        "^[@£\$¥èéùìòÇ\\nØø\\rÅåΔ_ΦΓΛΩΠΨΣΘΞ\\x1BÆæßÉ !\"#¤%&'()*+,\\-./0-9:;<=>?¡A-ZÄÖÑÜ§¿a-zäöñüà^{}\\\\[~\\]|€]*$",
    )

    fun calculate(text: String?): SmsCountInfo {
        if (text.isNullOrEmpty()) return SmsCountInfo(0, 1, 160, true, 160)
        val isGsm = GSM7.matcher(text).find()
        val n = text.length // UTF-16 units, like JS
        val (single, multi) = if (isGsm) 160 to 153 else 70 to 67
        if (n <= single) return SmsCountInfo(n, 1, single - n, isGsm, single)
        val segments = (n + multi - 1) / multi
        return SmsCountInfo(n, segments, segments * multi - n, isGsm, multi)
    }
}
