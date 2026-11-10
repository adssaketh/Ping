package com.ping.sms.ui

import com.ping.sms.ui.tablet.TabletRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Breakpoints read from App.tsx (`md:` 768, `lg:` 1024, `xl:` 1280, `2xl:` 1536 dp). */
class TabletRulesTest {
    @Test fun sideBySideFrom768() { assertFalse(TabletRules.sideBySide(767)); assertTrue(TabletRules.sideBySide(768)) }

    @Test fun listColumnWidths() {
        assertEquals(360, TabletRules.listWidthDp(768)); assertEquals(360, TabletRules.listWidthDp(1023))
        assertEquals(400, TabletRules.listWidthDp(1024)); assertEquals(420, TabletRules.listWidthDp(1280)); assertEquals(460, TabletRules.listWidthDp(1536))
    }
}
