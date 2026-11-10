package com.ping.sms.platform

import org.junit.Assert.*
import org.junit.Test

/** Rules read from MainActivity.java (handleShortcutIntent) and App.tsx (applyShortcut). */
class ShortcutRulesTest {
    @Test fun actionsMapToTheFourTargets() {
        assertEquals(ShortcutTarget.NewMessage, ShortcutRules.targetFor("com.ping.sms.action.NEW_MESSAGE"))
        assertEquals(ShortcutTarget.Search, ShortcutRules.targetFor("com.ping.sms.action.SEARCH"))
        assertEquals(ShortcutTarget.Personal, ShortcutRules.targetFor("com.ping.sms.action.PERSONAL"))
        assertEquals(ShortcutTarget.Transactions, ShortcutRules.targetFor("com.ping.sms.action.TRANSACTIONS"))
    }

    @Test fun otherActionsAreNotShortcuts() {
        assertNull(ShortcutRules.targetFor(null))
        assertNull(ShortcutRules.targetFor("android.intent.action.MAIN"))
        assertNull(ShortcutRules.targetFor("com.ping.sms.action.new_message")) // case matters, as in the old switch
    }

    @Test fun oldDelaysKept() {
        assertEquals(120L, ShortcutRules.NEW_MESSAGE_DELAY_MS)
        assertEquals(350L, ShortcutRules.SEARCH_FOCUS_DELAY_MS)
    }
}
