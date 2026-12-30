package com.ping.sms.domain

/**
 * Scam signs that need the sender as well as the text, which the model's regex rules never see. A small subset of the ideas in
 * Taar's ScamReader (github.com/DhananjayBhosale/taar, GPL-3.0). Apart from an .apk link, one sign alone is never enough.
 * Contacts, cleared senders and chats you replied to are skipped before this is asked ([SpamRules]).
 *
 * shortcut: English/Hinglish words only; add other languages when real scams in them get through.
 */
object ScamSigns {
    /** [text] is what "Why was this flagged?" shows. */
    enum class Reason(val text: String) {
        APK_LINK("Links to an app file (.apk). Installing it can give a stranger access to your phone and bank."),
        HIDDEN_LETTERS("Hides invisible characters inside words so filters do not recognise them."),
        REMOTE_APP("Asks you to install a remote-control app. Scammers use these to see your screen and use your banking apps."),
        NOT_YOU_NUMBER("Says a payment was not you and gives a private mobile number to call. Banks give their own helpline."),
        SHORT_LINK("Uses a short link that hides where it leads, beside a bank or KYC claim."),
        THREAT_WITH_CONTACT("A private number claims to be a bank or company, warns that something will be blocked or closed, and wants a click or a call."),
        ASKS_CODE("A private number claims to be a bank or company and asks you to share an OTP, PIN or CVV."),
    }

    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val APK = rx("""(?:https?://|www\.)\S+\.apk\b""")
    private val LINK = rx("""(?:https?://|www\.)\S+|\b[a-z0-9-]{2,}\.(?:com|in|co|ly|link|xyz|top|info|me|net|org|app)/\S+""")
    private val SHORT_LINK = rx("""\b(?:bit\.ly|tinyurl\.com|cutt\.ly|rb\.gy|is\.gd|t\.co|ow\.ly|shorturl\.at|wa\.me|t\.me)/\S+""")
    private val REMOTE_APP = rx("""\b(?:any ?desk|team ?viewer|quick ?support|rust ?desk|airdroid)\b""")
    // Zero-width characters between Latin letters ("K\u200BYC"). Indic scripts and emoji use joiners legitimately.
    private val HIDDEN = rx("""[a-z][\u00AD\u200B-\u200D\u2060\uFEFF]+[a-z]""")
    private val CLAIM = rx(
        """\bkyc\b|\b(?:your|ur|aapka|apka) (?:[a-z]+ )?(?:account|a/c|card|sim|wallet|parcel|electricity)\b|\bcustomer care\b|""" +
            """\b(?:sbi|hdfc|icici|axis bank|kotak|paytm|phonepe|india ?post|income ?tax|fastag|e-?challan|aadhaa?r|pan card)\b""",
    )
    private val THREAT = rx("""\b(?:block(?:ed)?|suspend(?:ed)?|deactivat(?:ed|ion)|disconnect(?:ed)?|expir(?:e|es|ed|y)|arrest|penalty|band ho)\b""")
    private val MOBILE = rx("""(?<!\d)(?:\+?91[ -]?)?[6-9]\d{4}[ -]?\d{5}(?!\d)""")
    private val NOT_YOU = rx("""\bnot (?:done by )?(?:you|u)\b|\bif not (?:done|initiated|authori[sz]ed)\b""")
    // "SMS BLOCK 2211 to 98..." is how some banks take a stolen card back.
    private val TEXT_TO = rx("""\b(?:sms|send|text|type)\b[^.]{0,30}\bto\s*$""")
    private val DEBIT = rx("""\bdebited\b|\bwithdrawn\b|\bspent\b""")
    private val ASKS_CODE = rx("""\b(?:share|tell|send|give|read|forward|batao|bataye|bhejo|bheje)\b[^.!?\n]{0,30}\b(?:otp|cvv|pin)\b|\b(?:otp|cvv|pin)\b[^.!?\n]{0,30}\b(?:batao|bataye|bataiye|bhejo|bheje|share kar\w*)""")
    private val NEGATED = rx("""\b(?:never|do not|don'?t|not to|mat|na)\b""")

    private fun isPhoneNumber(sender: String) = sender.count { it.isDigit() } >= 10 && sender.all { it.isDigit() || it in "+ -()" }

    /** Every sign that applies, in a fixed order. Empty = nothing found. */
    fun reasons(sender: String, body: String): List<Reason> {
        val out = LinkedHashSet<Reason>()
        if (APK.containsMatchIn(body)) out += Reason.APK_LINK
        val phone = isPhoneNumber(sender.trim())
        val link = LINK.containsMatchIn(body) || SHORT_LINK.containsMatchIn(body)
        if (HIDDEN.containsMatchIn(body) && (phone || link)) out += Reason.HIDDEN_LETTERS
        // Everything below is a private number posing as a company.
        if (!phone) return out.toList()
        if (REMOTE_APP.containsMatchIn(body)) out += Reason.REMOTE_APP
        val helpLine = MOBILE.findAll(body).any { !TEXT_TO.containsMatchIn(body.substring(0, it.range.first)) }
        if (DEBIT.containsMatchIn(body) && NOT_YOU.containsMatchIn(body) && helpLine) out += Reason.NOT_YOU_NUMBER
        if (!CLAIM.containsMatchIn(body)) return out.toList()
        if (SHORT_LINK.containsMatchIn(body)) out += Reason.SHORT_LINK
        if (THREAT.containsMatchIn(body) && (link || helpLine)) out += Reason.THREAT_WITH_CONTACT
        // Checked per sentence, so "Do not ignore. Share OTP" is not excused by the first one.
        if (body.split('.', '!', '?', '\n').any { ASKS_CODE.containsMatchIn(it) && !NEGATED.containsMatchIn(it) }) out += Reason.ASKS_CODE
        return out.toList()
    }

    fun isScam(sender: String, body: String): Boolean = reasons(sender, body).isNotEmpty()
}
