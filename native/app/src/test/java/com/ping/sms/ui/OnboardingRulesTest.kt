package com.ping.sms.ui

import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.platform.PermGroup
import com.ping.sms.platform.SetupStatus
import com.ping.sms.ui.onboarding.OnboardingRules
import com.ping.sms.ui.onboarding.StepId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules of OnboardingFlow.tsx, READ from the code (it was React, so there are no golden vectors). */
class OnboardingRulesTest {
    @Test fun stepsWithAndWithoutRestrictedSettings() {
        assertEquals(listOf(StepId.Welcome, StepId.Privacy, StepId.Theme, StepId.Restricted, StepId.Sms, StepId.Notifications, StepId.Contacts, StepId.Summary), OnboardingRules.steps(true))
        assertEquals(7, OnboardingRules.steps(false).size)
        assertFalse(StepId.Restricted in OnboardingRules.steps(false))
        assertTrue(OnboardingRules.showRestricted(33)); assertTrue(OnboardingRules.showRestricted(37)); assertFalse(OnboardingRules.showRestricted(32)); assertFalse(OnboardingRules.showRestricted(0))
    }

    @Test fun skipRules() {
        assertFalse(OnboardingRules.canSkip(StepId.Welcome, true))
        assertFalse(OnboardingRules.canSkip(StepId.Summary, true))
        assertFalse("privacy cannot be skipped before it is accepted", OnboardingRules.canSkip(StepId.Privacy, false))
        assertTrue(OnboardingRules.canSkip(StepId.Privacy, true))
        for (s in listOf(StepId.Theme, StepId.Restricted, StepId.Sms, StepId.Notifications, StepId.Contacts)) assertTrue(OnboardingRules.canSkip(s, false))
    }

    @Test fun backButtonHiddenOnFirstAndLastStep() {
        assertFalse(OnboardingRules.showBack(0, StepId.Welcome))
        assertTrue(OnboardingRules.showBack(1, StepId.Privacy))
        assertFalse(OnboardingRules.showBack(7, StepId.Summary))
    }

    @Test fun nextPrevAndDirection() {
        val steps = OnboardingRules.steps(true)
        assertEquals(StepId.Privacy, OnboardingRules.next(steps, StepId.Welcome))
        assertNull(OnboardingRules.next(steps, StepId.Summary))
        assertNull(OnboardingRules.prev(steps, StepId.Welcome))
        assertEquals(StepId.Theme, OnboardingRules.prev(steps, StepId.Restricted))
        assertEquals(1, OnboardingRules.direction(steps, StepId.Theme, StepId.Restricted))
        assertEquals(-1, OnboardingRules.direction(steps, StepId.Summary, StepId.Sms))
        assertEquals(1, OnboardingRules.direction(steps, StepId.Sms, StepId.Sms))
    }

    @Test fun permissionPromptRules() {
        assertFalse("notifications cannot be asked below Android 13", OnboardingRules.canAsk(PermGroup.Notifications, 32))
        assertTrue(OnboardingRules.canAsk(PermGroup.Notifications, 33))
        assertTrue("unknown SDK (status not read yet) does not block asking", OnboardingRules.canAsk(PermGroup.Notifications, 0))
        assertTrue(OnboardingRules.canAsk(PermGroup.Sms, 30))
        assertTrue(OnboardingRules.needsSettings(ok = false, blocked = true, canAsk = true))
        assertTrue(OnboardingRules.needsSettings(ok = false, blocked = false, canAsk = false))
        assertFalse(OnboardingRules.needsSettings(ok = false, blocked = false, canAsk = true))
        assertFalse(OnboardingRules.needsSettings(ok = true, blocked = true, canAsk = false))
    }

    @Test fun summaryRowsAndTexts() {
        val none = SetupStatus(sdkInt = 35)
        val rows = OnboardingRules.summaryRows(ThemeMode.DARK, true, false, none)
        assertEquals(listOf("theme", "restricted", "sms", "notifications", "contacts"), rows.map { it.key })
        assertEquals("Theme: Dark", rows[0].label)
        assertEquals(4, OnboardingRules.missing(rows).let { it }.let { rows.count { r -> !r.ok } }.let { OnboardingRules.missing(rows) })
        val all = SetupStatus(sms = true, notifications = true, contacts = true, sdkInt = 35)
        val done = OnboardingRules.summaryRows(ThemeMode.SYSTEM, true, true, all)
        assertEquals(0, OnboardingRules.missing(done))
        assertEquals("You\u2019re all set", OnboardingRules.summaryTitle(0)); assertEquals("Almost there", OnboardingRules.summaryTitle(2))
        assertTrue(OnboardingRules.summaryBody(1).startsWith("1 item is still missing"))
        assertTrue(OnboardingRules.summaryBody(3).startsWith("3 items are still missing"))
        assertEquals("Theme: System default", OnboardingRules.summaryRows(ThemeMode.SYSTEM, false, false, null)[0].label)
        assertEquals(4, OnboardingRules.summaryRows(ThemeMode.LIGHT, false, false, null).size)
        assertEquals(StepId.Restricted, rows[1].fix); assertNull(rows[0].fix)
    }

    @Test fun smsNeedsRestrictedHintOnlyOnSmsStep() {
        assertTrue(OnboardingRules.needsSettingsText(PermGroup.Sms, true).endsWith("use the \u201cAllow restricted settings\u201d step first."))
        assertFalse(OnboardingRules.needsSettingsText(PermGroup.Sms, false).contains("restricted"))
        assertFalse(OnboardingRules.needsSettingsText(PermGroup.Contacts, true).contains("restricted"))
        assertTrue(OnboardingRules.needsSettingsText(PermGroup.Notifications, true).startsWith("Android won\u2019t show a prompt for this."))
        assertEquals("Open notification settings", OnboardingRules.settingsButton(PermGroup.Notifications))
        assertEquals("Open app settings", OnboardingRules.settingsButton(PermGroup.Contacts))
    }

    @Test fun launchAndFinishDecisions() {
        assertFalse("not before the stores are read", OnboardingRules.showOnLaunch(false, true, false))
        assertFalse("not before the old data was imported", OnboardingRules.showOnLaunch(true, false, false))
        assertFalse("not once finished", OnboardingRules.showOnLaunch(true, true, true))
        assertTrue(OnboardingRules.showOnLaunch(true, true, false))
        val before = SetupStatus(sms = false, contacts = false)
        assertTrue(OnboardingRules.shouldSyncAfterFinish(before, SetupStatus(sms = true)))
        assertTrue(OnboardingRules.shouldSyncAfterFinish(before, SetupStatus(contacts = true)))
        assertFalse("notifications alone load nothing", OnboardingRules.shouldSyncAfterFinish(before, SetupStatus(notifications = true)))
        assertFalse(OnboardingRules.shouldSyncAfterFinish(SetupStatus(sms = true), SetupStatus(sms = true)))
        assertFalse(OnboardingRules.shouldSyncAfterFinish(null, SetupStatus(sms = true)))
    }

    @Test fun privacyTexts() {
        assertEquals(4, OnboardingRules.PrivacyBullets.size)
        assertEquals("You accepted the privacy policy dated 25 October 2026.", OnboardingRules.acceptedLine(true, "25 October 2026"))
        assertEquals("By tapping Accept you agree to Ping\u2019s privacy policy (25 October 2026).", OnboardingRules.acceptedLine(false, "25 October 2026"))
        assertTrue(OnboardingRules.linksText(true).startsWith("On:")); assertTrue(OnboardingRules.linksText(false).startsWith("Off:"))
    }
}
