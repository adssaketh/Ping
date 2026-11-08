package com.ping.sms.domain

import java.net.IDN

/** Port of src/utils/linkify.ts (golden-tested against it): finds web links inside message text. */
data class TextPart(val text: String, val href: String? = null)

object Linkify {
    private const val ENDINGS =
        "com|in|net|org|io|me|ly|bank|app|link|to|gl|page|info|biz|xyz|online|site|co|gov|edu|ai|dev|store|shop|click|top|live"

    private val LINK = JsRegex.compile(
        "(?<![\\w@./-])" +
            "(?:" +
            "https?:\\/\\/[^\\s<>\"']+" +
            "|www\\.[^\\s<>\"']+" +
            "|(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:" + ENDINGS + ")(?![a-z0-9-])(?::\\d{1,5})?(?:[/?#][^\\s<>\"']*)?" +
            ")",
        ignoreCase = true,
    )

    private const val TRAIL = ".,;:!?'\"]}>*"

    /** Punctuation that belongs to the sentence, not to the link. */
    private fun trimTrail(raw: String): String {
        var s = raw
        while (true) {
            val last = s.lastOrNull() ?: return s
            s = if (last in TRAIL) {
                s.dropLast(1)
            } else if (last == ')' && s.count { it == ')' } > s.count { it == '(' }) {
                s.dropLast(1)
            } else {
                return s
            }
        }
    }

    fun toHref(link: String): String = if (Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(link)) link else "https://$link"

    private fun percentDecode(s: String): String {
        if (!s.contains('%')) return s
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length && Character.digit(s[i + 1], 16) >= 0 && Character.digit(s[i + 2], 16) >= 0) {
                bytes.write(Character.digit(s[i + 1], 16) * 16 + Character.digit(s[i + 2], 16))
                i += 3
            } else {
                bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
            }
        }
        return bytes.toString(Charsets.UTF_8)
    }

    private fun ipv4Number(s: String): Long? {
        if (s.isEmpty()) return null
        var t = s
        var radix = 10
        if (t.length >= 2 && (t.startsWith("0x") || t.startsWith("0X"))) { t = t.substring(2); radix = 16 }
        else if (t.length >= 2 && t[0] == '0') { t = t.substring(1); radix = 8 }
        if (t.isEmpty()) return 0
        if (!t.all { Character.digit(it, radix) >= 0 }) return null
        return t.toLongOrNull(radix)
    }

    private fun endsInNumber(host: String): Boolean {
        val parts = host.split('.').toMutableList()
        if (parts.last().isEmpty()) {
            if (parts.size == 1) return false
            parts.removeAt(parts.size - 1)
        }
        val last = parts.last()
        return (last.isNotEmpty() && last.all { it in '0'..'9' }) || ipv4Number(last) != null
    }

    /** URL-standard IPv4 parser: "1.2.3.4", "0x7f.1", "1" ... -> dotted form, or null when invalid. */
    private fun ipv4(host: String): String? {
        val parts = host.split('.').toMutableList()
        if (parts.last().isEmpty() && parts.size > 1) parts.removeAt(parts.size - 1)
        if (parts.size > 4) return null
        val nums = parts.map { ipv4Number(it) ?: return null }
        if (nums.dropLast(1).any { it > 255 }) return null
        var limit = 1L
        repeat(5 - nums.size) { limit *= 256 }
        if (nums.last() >= limit) return null
        var v = nums.last()
        nums.dropLast(1).forEachIndexed { i, n -> var m = n; repeat(3 - i) { m *= 256 }; v += m }
        return "${(v shr 24) and 255}.${(v shr 16) and 255}.${(v shr 8) and 255}.${v and 255}"
    }

    /**
     * What `new URL(href).hostname` gives for an http(s)/ftp/ws(s) address, or null when the browser would refuse it
     * (port out of range, forbidden host characters, malformed IPv4). Non-special schemes (javascript:, tel:) give null:
     * the old code would return "" there; Ping only ever asks for addresses it found as web links.
     */
    private fun hostname(href: String, httpOnly: Boolean = false): String? {
        val schemes = if (httpOnly) "https?" else "https?|ftp|wss?"
        val m = Regex("^($schemes):[/\\\\]{2,}", RegexOption.IGNORE_CASE).find(href) ?: return null
        val rest = href.substring(m.range.last + 1)
        var end = rest.indexOfFirst { it == '/' || it == '\\' || it == '?' || it == '#' }
        if (end < 0) end = rest.length
        var host = rest.substring(0, end)
        host.lastIndexOf('@').let { if (it >= 0) host = host.substring(it + 1) }
        if (host.startsWith("[")) return null // IPv6 literals never contain a dot: rejected by the caller anyway
        val colon = host.lastIndexOf(':')
        if (colon >= 0) {
            val port = host.substring(colon + 1)
            if (!port.all { it in '0'..'9' }) return null
            if (port.isNotEmpty() && (port.length > 5 || port.toInt() > 65535)) return null
            host = host.substring(0, colon)
        }
        if (host.isEmpty()) return null
        host = percentDecode(host)
        val ascii = if (host.all { it.code < 128 }) host.lowercase() else try {
            IDN.toASCII(host, IDN.ALLOW_UNASSIGNED).lowercase()
        } catch (_: Exception) {
            return null
        }
        if (ascii.isEmpty()) return null
        // forbidden domain code points of the URL standard
        if (ascii.any { it.code <= 0x20 || it.code == 0x7F || it in "#/:<>?@[\\]^|%" }) return null
        return if (endsInNumber(ascii)) ipv4(ascii) else ascii
    }

    /** Only ordinary web addresses may be opened. */
    fun isWebUrl(href: String): Boolean = hostname(href, httpOnly = true)?.contains('.') == true

    fun split(text: String): List<TextPart> {
        if (text.isEmpty() || !Regex("[./]").containsMatchIn(text)) return listOf(TextPart(text))
        val parts = ArrayList<TextPart>()
        var last = 0
        var pos = 0
        val m = LINK.matcher(text)
        while (pos <= text.length && m.find(pos)) {
            pos = m.end()
            val link = trimTrail(m.group())
            if (link.isEmpty()) continue
            val href = toHref(link)
            if (!isWebUrl(href)) continue
            if (m.start() > last) parts.add(TextPart(text.substring(last, m.start())))
            parts.add(TextPart(link, href))
            last = m.start() + link.length
            pos = last // the trimmed punctuation stays as normal text
        }
        if (last < text.length) parts.add(TextPart(text.substring(last)))
        return if (parts.isEmpty()) listOf(TextPart(text)) else parts
    }

    /** "1.hdfc.bank.in" for https://1.hdfc.bank.in/HDFCBK/s/abc */
    fun hostOf(href: String): String {
        hostname(href)?.let { return it.replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "") }
        // Valid URL with a scheme that has no host (javascript:, tel:, mailto:): the old code gave "" here.
        // Not reproduced: non-special schemes WITH "//" (opaque hosts); Ping never asks for those.
        val scheme = Regex("^([A-Za-z][A-Za-z0-9+.-]*):(.*)$", RegexOption.DOT_MATCHES_ALL).find(href)
        if (scheme != null && !Regex("^(https?|ftp|wss?|file)$", RegexOption.IGNORE_CASE).matches(scheme.groupValues[1]) && !scheme.groupValues[2].startsWith("//")) return ""
        return href
    }
}
