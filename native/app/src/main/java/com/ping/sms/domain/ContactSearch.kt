package com.ping.sms.domain

/** A contact as the search and the inbox see it. */
data class ContactRecord(
    val id: String,
    val name: String,
    val phoneNumber: String,
    /** id of this contact on the phone (used to fetch its picture); null for contacts added by hand */
    val deviceContactId: String? = null,
    /** changes whenever the contact's picture changes */
    val photoFileId: String? = null,
)

/**
 * Port of src/utils/contactSearch.ts. [collator] stands in for JavaScript's `localeCompare` (ICU collation of the phone's
 * locale: [com.ping.sms.platform.androidCollator]); it only decides the order of otherwise equal entries.
 */
class ContactSearch(private val collator: Comparator<String>) {
    private fun byName(a: ContactRecord, b: ContactRecord) =
        collator.compare(Phone.normalizeText(a.name), Phone.normalizeText(b.name))

    /** Removes repeated entries (same person and number saved twice) and sorts by name. */
    fun dedupe(contacts: List<ContactRecord>): List<ContactRecord> {
        val seen = HashSet<String>()
        val out = ArrayList<ContactRecord>()
        for (c in contacts) {
            val key = "${Phone.key(c.phoneNumber)}|${Phone.normalizeText(c.name)}"
            if (!seen.add(key)) continue
            out.add(c)
        }
        return out.sortedWith(::byName) // stable, like Array.prototype.sort
    }

    /** Finds contacts by name (any word, start of word first) or by number (any way it is written). */
    fun search(contacts: List<ContactRecord>, rawQuery: String): List<ContactRecord> {
        val query = JsText.trim(rawQuery)
        val all = dedupe(contacts)
        if (query.isEmpty()) return all

        val typedNumber = Phone.isPhoneNumber(query) || TYPED_NUMBER.matcher(query).find()
        val queryDigits = Phone.digits(query)
        val tokens = JsText.splitWhitespace(Phone.normalizeText(query)).filter { it.isNotEmpty() }

        class Scored(val contact: ContactRecord, val score: Int)
        val scored = ArrayList<Scored>()
        for (contact in all) {
            val name = Phone.normalizeText(contact.name)
            val digits = Phone.digits(contact.phoneNumber)
            var score = 0

            if (typedNumber && queryDigits.length >= 3) {
                score = when {
                    queryDigits.length >= 10 && Phone.key(contact.phoneNumber) == Phone.key(query) -> 5 // same number, any format
                    digits.endsWith(queryDigits) || Phone.key(contact.phoneNumber).endsWith(queryDigits) -> 4
                    digits.contains(queryDigits) -> 2
                    else -> 0
                }
            } else {
                val words = JsText.splitWhitespace(name)
                var total = 0
                var allMatch = true
                for (token in tokens) {
                    if (words.any { it.startsWith(token) }) total += 3
                    else if (name.contains(token)) total += 1
                    else if (ALL_DIGITS.matcher(token).find() && digits.contains(token)) total += 1
                    else { allMatch = false; break }
                }
                if (allMatch) score = total
            }
            if (score > 0) scored.add(Scored(contact, score))
        }
        return scored
            .sortedWith { a, b -> if (a.score != b.score) b.score.compareTo(a.score) else byName(a.contact, b.contact) }
            .map { it.contact }
    }

    private companion object {
        val TYPED_NUMBER = JsRegex.compile("^[\\d\\s+\\-().]{3,}$")
        val ALL_DIGITS = JsRegex.compile("^\\d+$")
    }
}
