package com.ping.sms.ui

import com.ping.sms.ui.newchat.NewChatRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewChatRulesTest {
    @Test fun numericQueryNeedsThreeCharactersOfDigitsAndPhoneSigns() {
        assertTrue(NewChatRules.isNumericQuery("90000"))
        assertTrue(NewChatRules.isNumericQuery(" +91 (900) 00-000.1 "))
        assertTrue(NewChatRules.isNumericQuery("123"))
        assertFalse(NewChatRules.isNumericQuery("12"))
        assertFalse(NewChatRules.isNumericQuery("ravi 900"))
        assertFalse(NewChatRules.isNumericQuery(""))
        assertFalse(NewChatRules.isNumericQuery("+*#"))
    }

    @Test fun existingChatByPhoneKeyOrByTextIgnoringCase() {
        val list = listOf("a" to "+91 90000 00001", "b" to "AX-TESTBK-S", "c" to "+91 90000 00001")
        assertEquals("a", NewChatRules.findExisting(list, "090000 00001".replace(" ", "")))
        assertEquals("b", NewChatRules.findExisting(list, "ax-testbk-s"))
        assertNull(NewChatRules.findExisting(list, "+91 90000 99999"))
        assertNull(NewChatRules.findExisting(list, "AX-OTHER"))
    }

    @Test fun showMoreLabelIsCappedAtOneHundred() {
        assertEquals("Show 100 more contacts", NewChatRules.showMoreLabel(500, 40))
        assertEquals("Show 12 more contacts", NewChatRules.showMoreLabel(52, 40))
    }
}
