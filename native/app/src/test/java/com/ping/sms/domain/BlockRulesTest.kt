package com.ping.sms.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockRulesTest {
    private fun rule(kind: BlockKind, raw: String, allow: Boolean = false) = BlockRule("r", kind, BlockRules.normalize(kind, raw), allow)

    @Test fun numbersMatchHoweverTheyAreWritten() {
        val r = rule(BlockKind.NUMBER, "+91 94942 02618")
        assertTrue(BlockRules.matches(r, "9494202618", "hi"))
        assertTrue(BlockRules.matches(r, "+919494202618", "hi"))
        assertTrue(!BlockRules.matches(r, "9494202619", "hi"))
    }

    @Test fun senderIdsIgnoreOperatorAndEnding() {
        val r = rule(BlockKind.SENDER_ID, "hdfcbk")
        assertTrue(BlockRules.matches(r, "VM-HDFCBK-T", "x")); assertTrue(BlockRules.matches(r, "AX-HDFCBK-S", "x")); assertTrue(BlockRules.matches(r, "HDFCBK", "x"))
        assertTrue(!BlockRules.matches(r, "AX-HDFCBL-S", "x"))
        assertEquals(BlockRules.normalize(BlockKind.SENDER_ID, "AX-HDFCBK-S"), r.value)
        assertTrue(!BlockRules.matches(rule(BlockKind.SENDER_ID, "ABCDEF"), "+919494202618", "x")) // a phone number has no header
        assertEquals("id:HDFCBK", SenderId.tabKey("VM-HDFCBK-T")); assertEquals("9494202618", SenderId.tabKey("+91 94942 02618"))
    }

    @Test fun wordsAreWholeWordsAndCaseBlind() {
        val r = rule(BlockKind.WORD, "Sale")
        assertTrue(BlockRules.matches(r, "X", "Big SALE today")); assertTrue(BlockRules.matches(r, "X", "sale!"))
        assertTrue(!BlockRules.matches(r, "X", "a wholesale price"))
        assertTrue(BlockRules.matches(rule(BlockKind.WORD, "free gift"), "X", "Get a FREE  gift now".replace("  ", " ")))
    }

    @Test fun patternsAndBadPatterns() {
        val r = rule(BlockKind.PATTERN, "win\\s+rs\\.?\\s*\\d+")
        assertTrue(BlockRules.matches(r, "X", "You WIN Rs. 5000"))
        assertEquals("That is not a valid pattern.", BlockRules.validate(BlockKind.PATTERN, "(unclosed"))
        assertTrue(!BlockRules.matches(BlockRule("b", BlockKind.PATTERN, "(unclosed"), "X", "anything")) // a stored bad rule never crashes
    }

    @Test fun allowAlwaysWins() {
        val rules = listOf(rule(BlockKind.WORD, "offer"), rule(BlockKind.SENDER_ID, "AMZNIN", allow = true))
        assertEquals(BlockRules.Verdict.BLOCK, BlockRules.verdict(rules, "+919000000009", "special offer"))
        assertEquals(BlockRules.Verdict.ALLOW, BlockRules.verdict(rules, "VM-AMZNIN-S", "special offer"))
        assertEquals(BlockRules.Verdict.NONE, BlockRules.verdict(rules, "+919000000009", "hello"))
        assertEquals("Word \u201Coffer\u201D", BlockRules.describe(BlockRules.deciding(rules, "+919000000009", "special offer")!!))
    }

    @Test fun validation() {
        assertNull(BlockRules.validate(BlockKind.NUMBER, "+91 94942 02618"))
        assertEquals("A number needs at least 7 digits.", BlockRules.validate(BlockKind.NUMBER, "123"))
        assertEquals("Type something first.", BlockRules.validate(BlockKind.WORD, "  "))
        assertEquals("Use at least 3 letters, so ordinary messages are not caught.", BlockRules.validate(BlockKind.WORD, "ab"))
        assertEquals("A sender ID has letters, like HDFCBK.", BlockRules.validate(BlockKind.SENDER_ID, "12345"))
    }
}
