package com.ping.sms.domain

enum class SmsCategory(val key: String) {
    PERSONAL("personal"), TRANSACTIONS("transactions"), SERVICES("services"), PROMOTIONS("promotions");

    companion object {
        fun fromKey(key: String?): SmsCategory? = entries.firstOrNull { it.key == key }
    }
}

/** Port of `categorizeSms` and `categorizeThread` (src/utils/smsUtils.ts). Golden-tested against the TypeScript. */
object Categorizer {
    private val PHONE_LIKE = JsRegex.compile("^\\+?[\\d\\s\\-()]{7,}$")
    private val HEADER = JsRegex.compile("^[a-z0-9]{2}-[a-z0-9]{2,12}-([a-z])$", ignoreCase = true)
    private val TRANSACTION_BODY = JsRegex.compile(
        "(?:otp|verification code|one time password|debited|credited|transferred|acct\\s*#?|account\\s*#?|balance|stmt|txn|withdrawn|deposited|charged|spent|atm|card\\s*ending|payment of)\\b",
        ignoreCase = true,
    )
    private val PROMO_BODY = JsRegex.compile(
        "(?:off\\b|discount|deal|promo|coupon|voucher|sale\\b|save\\s*\\d+%|limited time|free shipping|buy\\s*1\\s*get|cashback|cash\\s*back|offer\\s*expires|hurry|shop now|click here to claim|exclusive deal)\\b",
        ignoreCase = true,
    )
    private val HAS_LETTER = JsRegex.compile("[a-z]", ignoreCase = true)
    private val OTP_LIKE = JsRegex.compile("\\botp\\b|one.?time password|verification code|pass\\s?code|\\bcode\\b", ignoreCase = true)

    fun categorizeSms(address: String?, text: String?, isContact: Boolean = false): SmsCategory {
        val sender = JsText.trim(address ?: "")
        val body = (text ?: "").lowercase()

        // 1. People you know are always personal
        if (isContact) return SmsCategory.PERSONAL
        // 2. A phone number (with or without +91, spaces or dashes) is a person
        if (PHONE_LIKE.matcher(sender).find()) return SmsCategory.PERSONAL
        // 3. Registered business sender IDs end with a letter that says what the message is
        val header = HEADER.matcher(sender)
        if (header.find()) {
            when (header.group(1)!!.uppercase()) {
                "T" -> return SmsCategory.TRANSACTIONS
                "S", "G" -> return SmsCategory.SERVICES
                "P" -> return SmsCategory.PROMOTIONS
                else -> {} // unknown letter: judge by the message itself
            }
        }
        // 4. Short codes and business IDs without a letter at the end: judge by the message itself
        if (TRANSACTION_BODY.matcher(body).find()) return SmsCategory.TRANSACTIONS
        if (PROMO_BODY.matcher(body).find()) return SmsCategory.PROMOTIONS
        // 5. Anything else that is not a phone number or a contact is a business ID: a service message
        return if (HAS_LETTER.matcher(sender).find()) SmsCategory.SERVICES else SmsCategory.PERSONAL
    }

    /**
     * Category of a whole conversation, judged by what is in it and not only by the last message (see the long comment on
     * `categorizeThread` in smsUtils.ts). `bodies` are the messages received in the thread.
     */
    fun categorizeThread(address: String?, lastBody: String?, bodies: List<String>, isContact: Boolean = false): SmsCategory {
        val base = categorizeSms(address, lastBody, isContact)
        if (isContact || base == SmsCategory.PERSONAL || bodies.isEmpty()) return base

        val header = HEADER.matcher(JsText.trim(address ?: ""))
        val letter = if (header.find()) header.group(1)!!.uppercase() else ""
        if (letter == "P") return base

        var txn = 0
        var otp = false
        for (b in bodies) {
            if (TransactionDetector.isTransactionSms(b)) txn++
            else if (!otp && OTP_LIKE.matcher(b).find()) otp = true
        }
        if (txn >= 2 && txn.toDouble() / bodies.size >= 0.2) return SmsCategory.TRANSACTIONS
        if (base == SmsCategory.TRANSACTIONS && txn == 0 && bodies.size >= 3 && letter != "T" && !otp) return SmsCategory.SERVICES
        return base
    }
}
