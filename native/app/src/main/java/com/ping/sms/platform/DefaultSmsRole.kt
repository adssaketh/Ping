package com.ping.sms.platform

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/** The default-SMS role (port of `isPingDefaultSms` / `requestDefaultSmsApp` in `PingSmsPlugin.java`). */
object DefaultSmsRole {
    fun isDefault(context: Context): Boolean {
        if (context.packageName == Telephony.Sms.getDefaultSmsPackage(context)) return true
        val rm = context.getSystemService(RoleManager::class.java)
        return rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS) && rm.isRoleHeld(RoleManager.ROLE_SMS)
    }

    /** The system screen that asks the person to make Ping the default SMS app, or null when Ping already is. */
    fun requestIntent(context: Context): Intent? {
        val rm = context.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS)) {
            return if (rm.isRoleHeld(RoleManager.ROLE_SMS)) null else rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
        }
        return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
    }
}
