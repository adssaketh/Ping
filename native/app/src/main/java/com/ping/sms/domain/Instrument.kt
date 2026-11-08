package com.ping.sms.domain

/**
 * Port of src/utils/instrument.ts (golden-tested against it): works out which bank account, card or wallet a
 * transaction SMS is about, so the same money source always gets the same key ("icici:account:2090").
 * The same rules exist in Paddhu Pusthakam; change both together.
 */
enum class InstrumentKind(val wire: String) {
    Account("account"), CreditCard("credit_card"), DebitCard("debit_card"), Card("card"), Wallet("wallet"), Unknown("unknown")
}

data class InstrumentRef(val issuer: String, val kind: InstrumentKind, val last: String)

data class KnownAccount(val name: String, val closed: Boolean)

object Instrument {
    private fun re(src: String, ic: Boolean = false) = JsRegex.compile(src, ic)

    private val ISSUER_BY_SENDER: List<Pair<java.util.regex.Pattern, String>> = listOf(
        re("^(SBIUPI|SBIINB|SBIPSG|SBMSG|SBIBNK)$") to "sbi",
        re("^(SBICRD|SBICARD)$") to "sbi_card",
        re("^ICICI") to "icici",
        re("^AXIS") to "axis",
        re("^(FEDBNK|FEDERL|FEDRAL)$") to "federal",
        re("^HDFC") to "hdfc",
        re("^IDFCFB") to "idfcfb",
        re("^AUBANK$") to "au",
        re("^YESBNK$") to "yes",
        re("^(JIOPAY|JIOINF|JIOFIN)$") to "jiopay",
        re("^ZEPTON$") to "zepto",
        re("^(PAYTM|PYTM)") to "paytm",
        re("^(PHONEPE|PHONPE)$") to "phonepe",
    )

    private val ISSUER_BY_BODY: List<Pair<java.util.regex.Pattern, String>> = listOf(
        re("\\bICICI\\b", true) to "icici",
        re("\\bAxis\\b", true) to "axis",
        re("\\bFederal Bank\\b", true) to "federal",
        re("\\bHDFC\\b", true) to "hdfc",
        re("\\bAU Small|AU Bank\\b", true) to "au",
        re("\\bYes Bank\\b", true) to "yes",
        re("-\\s?SBI\\b|\\bSBI\\b") to "sbi",
    )

    private val WALLET = re(
        "(zepto cash|amazon pay(?: balance)?|paytm wallet|phonepe wallet|mobikwik|freecharge|jio ?pay wallet|airtel money|mi pay|simpl|lazypay|slice)",
        true,
    )
    private val ACCOUNT = re("(?:a\\/?c(?:count)?|acct)\\.?\\s*(?:no\\.?)?\\s*(?:ending|ending with)?\\s*[:\\-]?\\s*(?:[Xx*]+|\\.{2,})?\\s*(\\d{3,})", true)
    private val CARD = re("(?:card|\\bcc\\b)\\s*(?:no\\.?)?\\s*(?:ending(?: with)?|xx+|x+|\\*+)?\\s*[:\\-]?\\s*(?:[Xx*]+)?\\s*(\\d{4})\\b", true)
    private val MASK = re("[Xx*]{2,}(\\d{3,4})\\b")
    private val FEDSCP = re("^FEDSCP")
    private val SCAPIA = re("\\bscapia\\b", true)
    private val VISA = re("\\bvisa\\b", true)
    private val RUPAY = re("\\brupay\\b", true)
    private val IS_CREDIT = re("credit\\s*card|\\bcc\\b\\s*(?:no|ending|xx|x+|\\*+|\\d)|sbi card", true)
    private val IS_DEBIT = re("debit\\s*card", true)
    private val CARD_WORD = re("\\bcard\\b|credit\\s*card|debit\\s*card", true)
    private val WS_RUN = re("\\s+")
    private val TXN = re("debited|credited|spent|paid|payment|received|withdrawn|refund|transfer|balance", true)
    private val OTP = re("\\botp\\b|one.?time password|verification code", true)

    private fun java.util.regex.Pattern.has(s: String) = matcher(s).find()

    /** "AX-AXISBK-S" -> "AXISBK"; also "JAJIOPAY" (prefix without a dash) -> "JIOPAY" when the rest is a known sender. */
    private fun senderName(sender: String?): String {
        val raw = JsText.trim(sender ?: "").uppercase()
        val dashed = (Phone.businessKey(raw) ?: raw).uppercase()
        if (dashed != raw || raw.contains('-')) return dashed
        val known = { n: String -> ISSUER_BY_SENDER.any { it.first.has(n) } }
        if (!known(raw) && raw.length > 5 && known(raw.substring(2))) return raw.substring(2)
        return raw
    }

    private fun issuerOf(sender: String?, body: String): String {
        val biz = senderName(sender)
        for ((p, name) in ISSUER_BY_SENDER) if (p.has(biz)) return name
        for ((p, name) in ISSUER_BY_BODY) if (p.has(body)) return name
        return biz.lowercase()
    }

    private fun tail(d: String) = if (d.length > 4) d.takeLast(4) else d

    fun parse(sender: String?, body: String?): InstrumentRef {
        val issuer = issuerOf(sender, body ?: "")
        val text = body ?: ""
        if (FEDSCP.has(senderName(sender)) || SCAPIA.has(text)) {
            return InstrumentRef("scapia", InstrumentKind.CreditCard, if (VISA.has(text)) "visa" else if (RUPAY.has(text)) "rupay" else "")
        }
        val isCredit = IS_CREDIT.has(text) || issuer == "sbi_card"
        val isDebit = IS_DEBIT.has(text)
        val wallet = WALLET.matcher(text).let { if (it.find()) it.group(1)!! else null }
        val acct = ACCOUNT.matcher(text).let { if (it.find()) it.start() to it.group(1)!! else null }
        val cardWord = CARD_WORD.matcher(text).let { if (it.find()) it.start() else null }
        // "Axis Bank A/c XX6372 ... CreditCard Payment": the money left the account, so whichever comes first wins
        val accountFirst = acct != null && (cardWord == null || acct.first < cardWord)
        if (!accountFirst && (isCredit || isDebit || cardWord != null)) {
            val m = CARD.matcher(text).let { if (it.find()) it.group(1) else null }
                ?: if (isCredit || isDebit) MASK.matcher(text).let { if (it.find()) it.group(1) else null } else null
            if (m != null) {
                val kind = if (isCredit) InstrumentKind.CreditCard else if (isDebit) InstrumentKind.DebitCard else InstrumentKind.Card
                return InstrumentRef(issuer, kind, tail(m))
            }
        }
        if (wallet != null && !ACCOUNT.has(text)) {
            return InstrumentRef(WS_RUN.matcher(wallet.lowercase()).replaceAll("_"), InstrumentKind.Wallet, "")
        }
        val a = acct?.second ?: MASK.matcher(text).let { if (it.find()) it.group(1) else null }
        if (a != null) return InstrumentRef(issuer, InstrumentKind.Account, tail(a))
        if (isCredit) return InstrumentRef(issuer, InstrumentKind.CreditCard, "")
        return InstrumentRef(issuer, InstrumentKind.Unknown, "")
    }

    fun key(r: InstrumentRef) = "${r.issuer}:${r.kind.wire}:${r.last}"

    private val BANKS = setOf("sbi", "icici", "axis", "federal", "au", "yes", "hdfc", "idfc", "idfcfb")

    /**
     * Looks at every parsed SMS together and tidies the result: "XX090" and "XX2090" are the same account; "Card 1000" and
     * "Credit Card 1000" from one bank are the same credit card; a UPI debit with no digits goes to that bank's only account.
     */
    fun resolver(refs: List<InstrumentRef>): (InstrumentRef) -> String {
        val withDigits = refs.filter { it.last.isNotEmpty() }
        fun canon(r: InstrumentRef): InstrumentRef {
            if (r.last.isEmpty()) return r
            var out = r
            if (r.kind == InstrumentKind.Card) {
                val cc = withDigits.firstOrNull { it.issuer == r.issuer && it.kind == InstrumentKind.CreditCard && it.last.endsWith(r.last.takeLast(3)) }
                if (cc != null) out = out.copy(kind = InstrumentKind.CreditCard, last = if (cc.last.length >= out.last.length) cc.last else out.last)
            }
            // third-party senders (EPFO, a shop refund...) that name one of your accounts by its last digits belong to that bank
            if (out.kind == InstrumentKind.Account && out.issuer !in BANKS) {
                val owner = withDigits.filter { it.kind == InstrumentKind.Account && it.issuer in BANKS && it.last == out.last }.map { it.issuer }.distinct()
                if (owner.size == 1) out = out.copy(issuer = owner[0])
            }
            val longer = withDigits.firstOrNull { it.issuer == out.issuer && it.kind == out.kind && it.last.length > out.last.length && it.last.endsWith(out.last) }
            return if (longer != null) out.copy(last = longer.last) else out
        }
        val known = LinkedHashMap<String, InstrumentRef>()
        for (r in withDigits) {
            val c = canon(r)
            known["${c.issuer}:${c.kind.wire}:${c.last}"] = c
        }
        fun accountsOf(issuer: String) = known.values.filter { it.issuer == issuer && it.kind == InstrumentKind.Account }
        return { r ->
            if (r.last.isNotEmpty()) {
                key(canon(r))
            } else {
                val only = if (r.kind == InstrumentKind.Unknown) accountsOf(r.issuer) else emptyList()
                if (only.size == 1) key(only[0]) else key(r)
            }
        }
    }

    private val ISSUER_LABEL = mapOf(
        "sbi" to "SBI", "sbi_card" to "SBI Card", "icici" to "ICICI", "axis" to "Axis", "federal" to "Federal", "hdfc" to "HDFC", "au" to "AU",
        "yes" to "Yes Bank", "idfc" to "IDFC First", "idfcfb" to "IDFC First", "scapia" to "Scapia", "jiopay" to "Jio Pay", "zepto" to "Zepto",
        "zepto_cash" to "Zepto Cash", "phonepe" to "PhonePe", "phonepe_wallet" to "PhonePe wallet", "mi_pay" to "Mi Pay",
        "amazon_pay_balance" to "Amazon Pay", "paytm" to "Paytm",
    )

    /** Short name shown on a message: "SBI ••6919", "ICICI card ••1000", "Zepto Cash". null when the SMS does not say. */
    fun label(key: String): String? {
        val p = key.split(':')
        val issuer = p[0]
        val kind = p.getOrNull(1)
        val last = p.getOrNull(2) ?: ""
        val name = ISSUER_LABEL[issuer] ?: issuer.uppercase()
        if (kind == "wallet") return name
        if (last.isEmpty()) return null
        val tag = if (kind == "credit_card" || kind == "card") " card" else if (kind == "debit_card") " debit" else ""
        return "$name$tag \u2022\u2022$last"
    }

    /** Accounts that no longer exist. Their old messages stay, marked "closed". */
    fun isClosed(key: String) = key.startsWith("federal:account:") || key == "federal:unknown:"

    /** Message id -> instrument key for every transaction-looking message in the list. */
    fun index(msgs: List<Pair<String, String>>, senderOf: (String) -> String): Map<String, String> {
        val parsed = ArrayList<Pair<String, InstrumentRef>>()
        for ((id, text) in msgs) {
            if (OTP.has(text) || !TXN.has(text)) continue
            parsed.add(id to parse(senderOf(id), text))
        }
        val resolve = resolver(parsed.map { it.second })
        val out = LinkedHashMap<String, String>()
        for ((id, ref) in parsed) out[id] = resolve(ref)
        return out
    }

    /** Exact key first, then the same ending digits with the same issuer (a longer sender such as "cpptnnps" counts as "ptnnps"). */
    fun known(key: String, table: List<Pair<String, KnownAccount>> = KnownAccountsData.table): KnownAccount? {
        table.firstOrNull { it.first == key }?.let { return it.second }
        val p = key.split(':')
        if (p.size != 3 || p[2].length < 3) return null
        for ((k, v) in table) {
            val q = k.split(':')
            if (q.size != 3 || q[2].isEmpty() || !q[2].endsWith(p[2])) continue
            if (q[0] == p[0] || (q[0].length >= 5 && p[0].contains(q[0]))) return v
        }
        return null
    }
}
