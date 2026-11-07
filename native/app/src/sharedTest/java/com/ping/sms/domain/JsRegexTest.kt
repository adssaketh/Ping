package com.ping.sms.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** JavaScript semantics on every engine (JVM and Android's ICU engine differ on all of these). */
class JsRegexTest {
    private fun find(src: String, text: String, ci: Boolean = false) = JsRegex.compile(src, ci).matcher(text).find()

    @Test fun whitespaceIsTheJavaScriptSet() {
        assertTrue(find("a\\sb", "a\u00A0b"))      // no-break space: JS yes (JVM \s: no)
        assertTrue(find("a\\sb", "a\uFEFFb"))      // BOM: JS yes
        assertTrue(find("a\\sb", "a\u000Bb"))      // vertical tab: JS yes
        assertFalse(find("a\\sb", "a\u0085b"))     // NEL: JS no (ICU: no, Java: no)
        assertTrue(find("[\\s:]x", "\u00A0x"))     // inside a class too
    }

    @Test fun digitsAreAsciiOnly() {
        assertTrue(find("^\\d+$", "0123456789"))
        assertFalse(find("\\d", "\u0663\u0664"))   // Arabic-Indic digits: JS no (ICU \d: yes)
        assertTrue(find("\\D", "\u0663"))
    }

    @Test fun wordBoundaryIsAscii() {
        assertTrue(find("\\bpaid\\b", "you paid now"))
        assertFalse(find("\\bpaid\\b", "unpaid"))
        assertTrue(find("\\bpaid\\b", "\u00E9paid\u00E9")) // JS: accented letters are NOT word characters
        assertTrue(find("\\bF\\.?D\\b", "F.D. x"))
        assertTrue(find("\\B", "ab"))
    }

    @Test fun dotAndDollar() {
        assertFalse(find("a.b", "a\nb"))
        assertFalse(find("a.b", "a\u2028b"))
        assertTrue(find("a.b", "a\u0085b"))        // JS: NEL is an ordinary character
        assertFalse(find("^abc$", "abc\n"))        // JS `$` is the very end
        assertTrue(find("^abc$", "abc"))
    }

    @Test fun bracketAndAmpersandInsideClassAreLiterals() {
        assertTrue(find("[a[&]", "["))
        assertTrue(find("[a[&]", "&"))
        assertFalse(find("^[a&&b]$", "b".repeat(1) + "c"))
        assertTrue(find("[^\\n]x", "yx"))
    }

    @Test fun trimIsTheJavaScriptSet() {
        assertEquals("a", JsText.trim("\u00A0\uFEFF a \u2028"))
        assertEquals("a\u0085", JsText.trim(" a\u0085 "))
    }
}
