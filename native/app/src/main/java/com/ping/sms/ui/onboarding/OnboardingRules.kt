package com.ping.sms.ui.onboarding

import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.platform.PermGroup
import com.ping.sms.platform.SetupStatus

/** `StepId` of OnboardingFlow.tsx. */
enum class StepId { Welcome, Privacy, Theme, Restricted, Sms, Notifications, Contacts, Summary }

/** One row of the last step. [fix] = the step the "Fix" button jumps back to. */
data class SummaryRow(val key: String, val label: String, val group: PermGroup?, val ok: Boolean, val okLabel: String?, val noLabel: String?, val fix: StepId?)

/** Everything the setup flow decides, copied from OnboardingFlow.tsx so it can be tested without a screen. */
object OnboardingRules {
    const val PrivacyLines = 4
    val PrivacyBullets = listOf(
        "Your messages and contacts stay on your phone. Ping never uploads them.",
        "No account, no ads, no analytics, no tracking.",
        "Spam protection runs on your phone.",
        "You can erase Ping\u2019s data at any time.",
    )

    /** `showRestricted = native && sdkInt >= 33` (restricted settings exist from Android 13). */
    fun showRestricted(sdkInt: Int) = sdkInt >= 33

    fun steps(showRestricted: Boolean): List<StepId> =
        listOf(StepId.Welcome, StepId.Privacy, StepId.Theme) + (if (showRestricted) listOf(StepId.Restricted) else emptyList()) +
            listOf(StepId.Sms, StepId.Notifications, StepId.Contacts, StepId.Summary)

    /** "Skip" (top right) skips only the step you are on: not on welcome (own button), not on the last step, not on privacy until accepted. */
    fun canSkip(step: StepId, accepted: Boolean) = step != StepId.Welcome && step != StepId.Summary && (step != StepId.Privacy || accepted)

    fun showBack(index: Int, step: StepId) = index > 0 && step != StepId.Summary

    fun next(steps: List<StepId>, current: StepId): StepId? = steps.indexOf(current).let { if (it in 0 until steps.lastIndex) steps[it + 1] else null }
    fun prev(steps: List<StepId>, current: StepId): StepId? = steps.indexOf(current).let { if (it > 0) steps[it - 1] else null }

    /** +1 when moving forward (or staying), -1 when moving back: the step slides in from that side. */
    fun direction(steps: List<StepId>, from: StepId, to: StepId) = if (steps.indexOf(to) >= steps.indexOf(from)) 1 else -1

    /** Below Android 13 nothing can be asked for notifications: the app can only open settings. */
    fun canAsk(group: PermGroup, sdkInt: Int) = !(group == PermGroup.Notifications && sdkInt in 1..32)
    fun needsSettings(ok: Boolean, blocked: Boolean, canAsk: Boolean) = !ok && (blocked || !canAsk)

    fun groupOf(step: StepId): PermGroup? = when (step) { StepId.Sms -> PermGroup.Sms; StepId.Notifications -> PermGroup.Notifications; StepId.Contacts -> PermGroup.Contacts; else -> null }
    fun stepOf(group: PermGroup): StepId = when (group) { PermGroup.Sms -> StepId.Sms; PermGroup.Notifications -> StepId.Notifications; PermGroup.Contacts -> StepId.Contacts }

    fun permTitle(g: PermGroup) = when (g) { PermGroup.Sms -> "Read and send SMS"; PermGroup.Notifications -> "Notifications"; PermGroup.Contacts -> "Contacts" }
    fun permLabel(g: PermGroup) = when (g) { PermGroup.Sms -> "SMS"; PermGroup.Notifications -> "Notifications"; PermGroup.Contacts -> "Contacts" }
    fun permReason(g: PermGroup) = when (g) {
        PermGroup.Sms -> "Ping shows your conversations, receives new texts and sends the ones you write. Messages stay on your phone; sending uses your normal carrier SMS."
        PermGroup.Notifications -> "Get an alert when a message arrives, with a Copy OTP button for one-time codes."
        PermGroup.Contacts -> "Show names and photos instead of bare phone numbers. Ping only reads your contacts and never changes them."
    }

    fun needsSettingsText(g: PermGroup, showRestricted: Boolean): String =
        (if (g == PermGroup.Notifications) "Android won\u2019t show a prompt for this. Open Ping\u2019s notification settings and switch notifications on."
        else "Android won\u2019t show the permission prompt any more. Open Ping\u2019s settings, choose Permissions and allow ${permLabel(g)}.") +
            (if (g == PermGroup.Sms && showRestricted) " If SMS still can\u2019t be allowed, use the \u201cAllow restricted settings\u201d step first." else "")

    fun settingsButton(g: PermGroup) = if (g == PermGroup.Notifications) "Open notification settings" else "Open app settings"

    fun themeLabel(mode: ThemeMode) = when (mode) { ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"; else -> "System default" }

    fun linksText(on: Boolean) =
        if (on) "On: web links in messages can be tapped. Ping always asks before opening one in your browser." else "Off: links stay plain text and cannot be tapped."

    fun acceptedLine(accepted: Boolean, date: String) =
        if (accepted) "You accepted the privacy policy dated $date." else "By tapping Accept you agree to Ping\u2019s privacy policy ($date)."

    val RestrictedSteps = listOf(
        "Tap \u201cOpen App Info\u201d below.",
        "Tap the \u22EE three-dot menu at the top right.",
        "Choose \u201cAllow restricted settings\u201d and confirm.",
        "Come back to Ping.",
    )

    fun summaryRows(themeMode: ThemeMode, showRestricted: Boolean, restrictedAck: Boolean, status: SetupStatus?): List<SummaryRow> = buildList {
        add(SummaryRow("theme", "Theme: ${themeLabel(themeMode)}", null, true, "Set", null, null))
        if (showRestricted) add(SummaryRow("restricted", "Restricted settings", null, restrictedAck, "Marked as done", "Not confirmed", StepId.Restricted))
        for (g in listOf(PermGroup.Sms, PermGroup.Notifications, PermGroup.Contacts)) {
            add(SummaryRow(g.key, permTitle(g), g, status?.granted(g) == true, null, null, stepOf(g)))
        }
    }

    fun missing(rows: List<SummaryRow>) = rows.count { !it.ok }

    fun summaryTitle(missing: Int) = if (missing == 0) "You\u2019re all set" else "Almost there"
    fun summaryBody(missing: Int) =
        if (missing == 0) "Everything is ready."
        else "$missing item${if (missing == 1) " is" else "s are"} still missing. Ping works without them, but some features won\u2019t. You can finish setup any time from Settings."

    /** Permissions that were just granted: load the inbox / contacts now instead of at the next app start. */
    fun shouldSyncAfterFinish(initial: SetupStatus?, latest: SetupStatus?) =
        latest != null && initial != null && ((latest.sms && !initial.sms) || (latest.contacts && !initial.contacts))

    /** The first-launch setup opens until it has been finished once (flag `ping_setup_done_v1`); never before the old data was imported. */
    fun showOnLaunch(flagsLoaded: Boolean, migrationChecked: Boolean, setupDone: Boolean) = flagsLoaded && migrationChecked && !setupDone

    /** Auto-advance after a grant: 900 ms, only if the user is still on the step that was granted. */
    const val AutoAdvanceMs = 900L
}
