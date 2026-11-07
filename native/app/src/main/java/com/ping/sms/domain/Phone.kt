package com.ping.sms.domain

import java.text.Normalizer

/** Port of src/utils/phone.ts (golden-tested against it). */
object Phone {
    private val PHONE = JsRegex.compile("^\\+?[\\d\\s\\-()]{7,}$")
    private val BUSINESS = JsRegex.compile("^[a-z0-9]{2}-([a-z0-9]{2,12})(?:-[a-z])?$", ignoreCase = true)

    /** Digits only (ASCII 0-9, like `/\D/g`). */
    fun digits(number: String?): String = (number ?: "").filter { it in '0'..'9' }

    /** Same for every way a number can be written: the last 10 digits (shorter numbers keep all digits). */
    fun key(number: String?): String {
        val d = digits(number)
        return if (d.length >= 10) d.takeLast(10) else d
    }

    /** True for phone numbers, false for sender IDs like "AX-HDFCBK-S". */
    fun isPhoneNumber(value: String?): Boolean = PHONE.matcher(JsText.trim(value ?: "")).find()

    /** Lower-case, without accents. */
    fun normalizeText(value: String?): String =
        Normalizer.normalize(value ?: "", Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .lowercase()

    /** "AX-AXISBK-S", "VM-AXISBK-S", "JD-AXISBK-T" are all "AXISBK"; phone numbers have none. */
    fun businessKey(sender: String?): String? {
        val raw = JsText.trim(sender ?: "")
        if (raw.isEmpty() || isPhoneNumber(raw)) return null
        val m = BUSINESS.matcher(raw)
        return (if (m.find()) m.group(1)!! else raw).uppercase()
    }
}
