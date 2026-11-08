package com.ping.sms.domain

/**
 * Port of `extractOtpCode` (src/utils/smsUtils.ts), golden-tested against it.
 * The notification path (OtpExtractor.java) is a second copy in the old app; it is compared in Phase 4.
 */
object OtpExtractor {
    private val KEYWORD = JsRegex.compile(
        "otp|one[- ]?time|pass\\s?code|password|verification|verify|security code|auth|log\\s?in|\\bcode\\b|\\bpin\\b|\\bg-\\d",
        ignoreCase = true,
    )
    private val NOT_A_CODE_BEFORE = JsRegex.compile(
        "\\b(?:otp[-\\s]?id|id|uan|ref(?:erence)?|txn|transaction|a\\/c|acct|account|card|ending|no)[\\s:#.\\-]*$|x{2,}[\\s:#.\\-]*$|\\*{2,}[\\s:#.\\-]*$",
        ignoreCase = true,
    )
    private val CURRENCY_BEFORE = JsRegex.compile(
        "(?:\\brs\\.?|\\binr|\\busd|\u20B9|\\$|\\bamount|\\bamt|\\bbalance|\\bbal)\\s*[:.]?\\s*$",
        ignoreCase = true,
    )
    private val NUMBERS = JsRegex.compile("\\b\\d{4,8}\\b")

    private fun java.util.regex.Pattern.has(s: String) = matcher(s).find()
    private fun isDigit(c: Char?) = c != null && c in '0'..'9'

    fun extract(text: String?): String? {
        if (text.isNullOrEmpty() || !KEYWORD.has(text)) return null
        var best: String? = null
        var bestScore = -1
        val m = NUMBERS.matcher(text)
        while (m.find()) {
            val start = m.start()
            val end = m.end()
            val code = m.group()
            val before = text.substring(maxOf(0, start - 22), start)
            if (NOT_A_CODE_BEFORE.has(before) || CURRENCY_BEFORE.has(before)) continue
            // part of a decimal such as 351.69
            if (text.getOrNull(end) == '.' && isDigit(text.getOrNull(end + 1))) continue
            if (start > 1 && text[start - 1] == '.' && isDigit(text[start - 2])) continue

            var score = 1
            val around = text.substring(maxOf(0, start - 45), minOf(text.length, end + 30))
            if (KEYWORD.has(around)) score += 5
            if (code.length == 6) score += 2 else if (code.length == 4 || code.length == 8) score += 1
            if (score > bestScore) {
                best = code
                bestScore = score
            }
        }
        return best
    }
}
