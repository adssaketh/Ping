package com.ping.sms.domain

import java.util.regex.Pattern

/**
 * Compiles a JavaScript regular expression (the text between the slashes in the old TypeScript) into a Java [Pattern]
 * that behaves like JavaScript on EVERY engine. Needed because `\s`, `\d`, `\b` and `.` mean slightly different things on
 * the JVM (where our unit tests run) and on Android (ICU's engine, where the app runs), and the old TypeScript is the
 * reference. Translated: `\s \S \d \D \w \W \b \B`, `.` and `$` (outside classes), and `[`/`&` inside classes.
 * Not supported (not used by Ping): back-references, `\p{..}`, the `y`/`s`/`m` flags.
 */
object JsRegex {
    /** JavaScript's WhiteSpace + LineTerminator set (what `\s` and `String.trim()` use). */
    const val WS = "\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"
    private const val WORD = "A-Za-z0-9_"
    private const val WB = "(?:(?<![$WORD])(?=[$WORD])|(?<=[$WORD])(?![$WORD]))"
    private const val NWB = "(?:(?<![$WORD])(?![$WORD])|(?<=[$WORD])(?=[$WORD]))"

    fun compile(source: String, ignoreCase: Boolean = false): Pattern =
        Pattern.compile(translate(source), if (ignoreCase) Pattern.CASE_INSENSITIVE else 0)

    fun translate(src: String): String {
        val out = StringBuilder(src.length + 32)
        var inClass = false
        var i = 0
        while (i < src.length) {
            val c = src[i]
            if (c == '\\' && i + 1 < src.length) {
                val n = src[i + 1]
                i += 2
                if (inClass) {
                    when (n) {
                        's' -> out.append(WS)
                        'd' -> out.append("0-9")
                        'w' -> out.append(WORD)
                        'S', 'D', 'W' -> error("negated class escape inside [] is not supported: $src")
                        else -> out.append('\\').append(n)
                    }
                } else {
                    when (n) {
                        's' -> out.append("[$WS]")
                        'S' -> out.append("[^$WS]")
                        'd' -> out.append("[0-9]")
                        'D' -> out.append("[^0-9]")
                        'w' -> out.append("[$WORD]")
                        'W' -> out.append("[^$WORD]")
                        'b' -> out.append(WB)
                        'B' -> out.append(NWB)
                        else -> out.append('\\').append(n)
                    }
                }
                continue
            }
            if (inClass) {
                when (c) {
                    ']' -> { inClass = false; out.append(c) }
                    '[', '&' -> out.append('\\').append(c) // literal in JS, special in Java
                    else -> out.append(c)
                }
            } else {
                when (c) {
                    '[' -> {
                        inClass = true
                        out.append(c)
                        if (i + 1 < src.length && src[i + 1] == '^') { out.append('^'); i++ }
                    }
                    '.' -> out.append("[^\\n\\r\\u2028\\u2029]")
                    '$' -> out.append("\\z") // JS `$` is the very end; Java's `$` also matches before a final newline
                    else -> out.append(c)
                }
            }
            i++
        }
        return out.toString()
    }
}

/** JavaScript string behaviours that differ from Kotlin's defaults. */
object JsText {
    private fun isJsSpace(c: Char): Boolean =
        c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r' || c == ' ' || c == '\u00A0' ||
            c == '\u1680' || c in '\u2000'..'\u200A' || c == '\u2028' || c == '\u2029' || c == '\u202F' ||
            c == '\u205F' || c == '\u3000' || c == '\uFEFF'

    /** `String.prototype.trim()` */
    fun trim(s: String): String {
        var a = 0
        var b = s.length
        while (a < b && isJsSpace(s[a])) a++
        while (b > a && isJsSpace(s[b - 1])) b--
        return s.substring(a, b)
    }

    /** `str.split(/\s+/)` (keeps a leading empty piece when the text starts with a space, like JS). */
    fun splitWhitespace(s: String): List<String> = Regex("[${JsRegex.WS}]+").split(s)
}
