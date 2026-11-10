package com.ping.sms.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ping.sms.BuildConfig

/** The three permission groups of the setup screens (`PermGroup` in OnboardingFlow.tsx). */
enum class PermGroup(val key: String) { Sms("sms"), Notifications("notifications"), Contacts("contacts") }

/** `SetupStatus` of smsBridge.ts: what is granted and what Android will no longer ask for. */
data class SetupStatus(
    val sms: Boolean = false,
    val smsBlocked: Boolean = false,
    val contacts: Boolean = false,
    val contactsBlocked: Boolean = false,
    val notifications: Boolean = false,
    val notificationsBlocked: Boolean = false,
    /** Android version (API level); 0 = not known yet */
    val sdkInt: Int = 0,
) {
    fun granted(g: PermGroup) = when (g) { PermGroup.Sms -> sms; PermGroup.Notifications -> notifications; PermGroup.Contacts -> contacts }
    fun blocked(g: PermGroup) = when (g) { PermGroup.Sms -> smsBlocked; PermGroup.Notifications -> notificationsBlocked; PermGroup.Contacts -> contactsBlocked }
}

/** The two decisions of `PingSmsPlugin.buildSetupStatus`, as pure functions so they can be tested. */
object SetupRules {
    /**
     * `isPermissionBlocked`: Android will no longer show the dialog when the group was asked before, is still not granted,
     * and no missing permission shows a rationale (the documented sign of "don't ask again"; it also covers restricted settings).
     */
    fun blocked(allGranted: Boolean, hasActivity: Boolean, asked: Boolean, rationaleForAnyMissing: Boolean): Boolean {
        if (allGranted) return false
        if (!hasActivity) return false
        if (!asked) return false
        return !rationaleForAnyMissing
    }

    /**
     * Notifications: below Android 13 there is no dialog, so "off" always means "turn it on in settings". On Android 13+ it is the same
     * when the permission is granted but the app's notifications were switched off; otherwise it is the normal "blocked" rule.
     */
    fun notificationsBlocked(notificationsOn: Boolean, sdkInt: Int, permissionGranted: Boolean, blockedByAsk: Boolean): Boolean {
        if (notificationsOn) return false
        return if (sdkInt < 33 || permissionGranted) true else blockedByAsk
    }
}

/** Reads the permission state and opens Android's settings. Which groups were asked before comes from `PingFlags.askedGroups`. */
class SetupPermissions(private val context: Context) {
    /** `dev` has no SEND/RECEIVE SMS (A1b): its "SMS" group is read access only. */
    fun smsPermissions(): Array<String> =
        if (BuildConfig.READ_ONLY) arrayOf(Manifest.permission.READ_SMS)
        else arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS)

    fun permissionsOf(group: PermGroup): Array<String> = when (group) {
        PermGroup.Sms -> smsPermissions()
        PermGroup.Contacts -> arrayOf(Manifest.permission.READ_CONTACTS)
        PermGroup.Notifications -> if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    private fun allGranted(ps: Array<String>) = ps.all(::granted)

    private fun blocked(activity: Activity?, group: PermGroup, asked: Set<String>): Boolean {
        val ps = permissionsOf(group)
        return SetupRules.blocked(
            allGranted = allGranted(ps),
            hasActivity = activity != null,
            asked = group.key in asked,
            rationaleForAnyMissing = activity != null && ps.any { !granted(it) && ActivityCompat.shouldShowRequestPermissionRationale(activity, it) },
        )
    }

    fun status(activity: Activity?, asked: Set<String>): SetupStatus {
        val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val sdk = Build.VERSION.SDK_INT
        return SetupStatus(
            sms = allGranted(smsPermissions()),
            smsBlocked = blocked(activity, PermGroup.Sms, asked),
            contacts = allGranted(permissionsOf(PermGroup.Contacts)),
            contactsBlocked = blocked(activity, PermGroup.Contacts, asked),
            notifications = notificationsOn,
            notificationsBlocked = SetupRules.notificationsBlocked(
                notificationsOn, sdk,
                permissionGranted = sdk >= 33 && granted(Manifest.permission.POST_NOTIFICATIONS),
                blockedByAsk = blocked(activity, PermGroup.Notifications, asked),
            ),
            sdkInt = sdk,
        )
    }

    /** App Info (permissions and, on Android 13+, "Allow restricted settings") or Ping's own notification settings. Falls back to App Info. */
    fun openSettings(notifications: Boolean) {
        fun appInfo() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val first = if (notifications) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else appInfo()
        runCatching { context.startActivity(first) }.onFailure { runCatching { context.startActivity(appInfo()) } }
    }
}
