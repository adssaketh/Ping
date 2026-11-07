package com.ping.sms.domain

/**
 * "Is this a real bank / payment message?" in ONE place. Before, the rules existed twice: `isTransactionSms` in
 * src/utils/smsUtils.ts (drives the inbox and the date-range export) and PaddhuShare.java (drives the notification
 * button and automatic hand-over). Same patterns, ported here with JavaScript semantics (see [JsRegex]).
 * `isFixedDepositSms` exists only in the Java; it is ported from there.
 */
object TransactionDetector {
    private val NOT_TXN = JsRegex.compile(
        "requested money|will be debited|is due|due on|not completed|if debited|passbook|has been initiated|e-mandate|mandate|\\botp\\b|one.?time password|verification code|balance enquiry|statement|total amt due|min amt due",
        ignoreCase = true,
    )
    private val TXN_AMOUNT = JsRegex.compile("(?:rs\\.?|inr|\\u20b9)\\s*\\d|(?:debited|credited)\\s+(?:by|for|with)\\s+\\d", ignoreCase = true)
    private val TXN_MOVED = JsRegex.compile(
        "\\bdebit(?:ed)?\\b(?! card)|credited|spent|\\bpaid\\b|withdrawn|\\bsent\\b|purchase|payment of|\\btxn of\\b|transaction number \\d+ for|received|refund|deposited",
        ignoreCase = true,
    )
    private val CARD_BILL = JsRegex.compile(
        "payment of .{0,24}(?:has been|is) received (?:on|towards) your .{0,60}credit card|credit ?card payment|payment .{0,30}towards your .{0,40}credit card|thank you for payment .{0,40}credit card",
        ignoreCase = true,
    )

    /** A real, completed money movement (not an OTP, reminder, request or promotion). */
    fun isTransactionSms(body: String?): Boolean {
        if (body.isNullOrEmpty()) return false
        if (CARD_BILL.matcher(body).find()) return true
        if (NOT_TXN.matcher(body).find()) return false
        return TXN_AMOUNT.matcher(body).find() && TXN_MOVED.matcher(body).find()
    }

    private val FD_WORD = JsRegex.compile("fixed\\s*deposit|term\\s*deposit|\\bF\\.?D\\.?R?\\b|\\bT\\.?D\\.?R?\\b", ignoreCase = true)
    private val FD_BOOKED = JsRegex.compile("\\b(book(?:ed|ing)?|open(?:ed)?|creat(?:ed|ion)|renew(?:ed|al)?|placed|constitut(?:ed)?|established|set up)\\b", ignoreCase = true)
    private val FD_NOT = JsRegex.compile(
        "\\b(matured|closed|closure|premature|broken|liquidat|interest (?:has been )?credited|proceeds)\\b|\\botp\\b|will mature|is maturing|due for",
        ignoreCase = true,
    )

    /** A fixed deposit being booked or renewed. */
    fun isFixedDepositSms(body: String?): Boolean {
        if (body.isNullOrEmpty()) return false
        return FD_WORD.matcher(body).find() && FD_BOOKED.matcher(body).find() && !FD_NOT.matcher(body).find()
    }

    /** Messages from people (phone numbers) are never handed to Paddhu. (PaddhuShare.looksLikePhoneNumber) */
    fun looksLikePhoneNumber(sender: String?): Boolean = sender == null || Phone.isPhoneNumber(sender)
}
