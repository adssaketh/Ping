package com.ping.sms.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `isPermissionBlocked` and the notification rule of PingSmsPlugin.buildSetupStatus. */
class SetupRulesTest {
    @Test fun grantedIsNeverBlocked() = assertFalse(SetupRules.blocked(allGranted = true, hasActivity = true, asked = true, rationaleForAnyMissing = false))
    @Test fun neverAskedIsNotBlocked() = assertFalse(SetupRules.blocked(false, true, asked = false, rationaleForAnyMissing = false))
    @Test fun noActivityIsNotBlocked() = assertFalse(SetupRules.blocked(false, false, true, false))
    @Test fun askedAndNoRationaleIsBlocked() = assertTrue(SetupRules.blocked(false, true, true, false))
    @Test fun rationaleMeansWeCanStillAsk() = assertFalse(SetupRules.blocked(false, true, true, true))

    @Test fun notifications() {
        assertFalse(SetupRules.notificationsBlocked(true, 35, true, true))
        assertTrue("below Android 13 'off' always means open settings", SetupRules.notificationsBlocked(false, 32, false, false))
        assertTrue("permission granted but notifications switched off", SetupRules.notificationsBlocked(false, 35, true, false))
        assertTrue(SetupRules.notificationsBlocked(false, 35, false, true))
        assertFalse(SetupRules.notificationsBlocked(false, 35, false, false))
    }

    @Test fun statusLookup() {
        val s = SetupStatus(sms = true, contactsBlocked = true, notifications = false)
        assertTrue(s.granted(PermGroup.Sms)); assertFalse(s.granted(PermGroup.Notifications))
        assertTrue(s.blocked(PermGroup.Contacts)); assertFalse(s.blocked(PermGroup.Sms))
    }
}
