package com.ping.sms.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.platform.PermGroup
import com.ping.sms.platform.SetupStatus
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.info.PolicyInfo
import com.ping.sms.ui.settings.PingSwitch
import com.ping.sms.ui.settings.SettingsColors
import com.ping.sms.ui.settings.ThemePicker

/** What the steps show. Built by [OnboardingHost] from the stores and the permission state; the tests and renders build it by hand. */
class OnboardingUi(
    val settings: PingSettings,
    val status: SetupStatus?,
    val restrictedAck: Boolean,
    val busy: Boolean = false,
    val reduceMotion: Boolean = false,
)

class OnboardingCallbacks(
    val onNext: () -> Unit = {},
    val onPrev: () -> Unit = {},
    val onGoTo: (StepId) -> Unit = {},
    val onGrant: (PermGroup) -> Unit = {},
    val onOpenSettings: (notifications: Boolean) -> Unit = {},
    val onAcceptPrivacy: () -> Unit = {},
    val onToggleLinks: (Boolean) -> Unit = {},
    val onSelectTheme: (ThemeMode) -> Unit = {},
    val onReadPolicy: () -> Unit = {},
    val onDecline: () -> Unit = {},
    val onRestrictedDone: () -> Unit = {},
    val onFinish: () -> Unit = {},
)

private fun groupIcon(g: PermGroup): LucideIcon = when (g) { PermGroup.Sms -> Lucide.MessageSquare; PermGroup.Notifications -> Lucide.Bell; PermGroup.Contacts -> Lucide.Users }

/** The whole full-screen setup (`OnboardingScreen`): drifting blobs, the back / progress / skip row, and the current step sliding in. */
@Composable
fun OnboardingContent(stepId: StepId, dir: Int, ui: OnboardingUi, cb: OnboardingCallbacks, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val showRestricted = OnboardingRules.showRestricted(ui.status?.sdkInt ?: 0)
    val steps = remember(showRestricted) { OnboardingRules.steps(showRestricted) }
    val index = steps.indexOf(stepId).coerceAtLeast(0)
    val accepted = ui.settings.privacyAcceptedVersion == PolicyInfo.Version
    val density = LocalDensity.current
    val slidePx = with(density) { 56.dp.roundToPx() }

    Box(modifier.fillMaxSize().background(c.screen)) {
        OnboardingBlobs(ui.reduceMotion)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))) {
            // top row: back, progress dots, skip
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.width(96.dp)) {
                    if (OnboardingRules.showBack(index, stepId)) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = cb.onPrev),
                            contentAlignment = Alignment.Center,
                        ) { PingIcon(Lucide.ChevronLeft, c.variant, 24.dp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    steps.forEachIndexed { i, _ ->
                        // spring {stiffness 500, damping 34}: damping ratio 34 / (2 sqrt(500)) = 0.76
                        val w by animateDpAsState(if (i == index) 22.dp else 8.dp, spring(dampingRatio = 0.76f, stiffness = 500f), label = "dot")
                        val color = when { i == index -> c.accent; i < index -> c.accent.copy(alpha = 0.5f); else -> c.outline.copy(alpha = 0.3f) }
                        Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(color))
                    }
                }
                Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
                    if (OnboardingRules.canSkip(stepId, accepted)) {
                        Box(
                            Modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = cb.onNext).padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { PingText("Skip", 14f, c.variant, weight = FontWeight.SemiBold) }
                    }
                }
            }

            // the step: leaves first, then the next one slides in (AnimatePresence mode="wait", 0.26 s, ease (0.2, 0, 0, 1))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = stepId,
                    transitionSpec = {
                        val d = dir
                        (fadeIn(tween(260, delayMillis = 260, easing = PingMotion.Emphasized)) + slideInHorizontally(tween(260, delayMillis = 260, easing = PingMotion.Emphasized)) { d * slidePx }) togetherWith
                            (fadeOut(tween(260, easing = PingMotion.Emphasized)) + slideOutHorizontally(tween(260, easing = PingMotion.Emphasized)) { -d * slidePx })
                    },
                    modifier = Modifier.fillMaxSize(), label = "obStep",
                ) { step ->
                    Box(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) { StepView(step, ui, cb, showRestricted, accepted) }
                }
            }
        }
    }
}

@Composable
private fun StepView(step: StepId, ui: OnboardingUi, cb: OnboardingCallbacks, showRestricted: Boolean, accepted: Boolean) {
    val c = PingTheme.colors
    val status = ui.status
    val sdk = status?.sdkInt ?: 0
    when (step) {
        StepId.Welcome -> StepLayout(
            body = {
                IconBubble(reduceMotion = ui.reduceMotion) { AppLogo() }
                StepTitle("Welcome to Ping")
                StepBody("A quick setup gets Ping ready: a short privacy summary, your theme and a few permissions. Apart from accepting the privacy policy, everything is optional, and your messages stay on your phone.")
            },
            actions = { PrimaryButton("Start setup", onClick = cb.onNext) },
        )

        StepId.Privacy -> StepLayout(
            body = {
                IconBubble(ok = accepted, reduceMotion = ui.reduceMotion) { AppLogo() }
                StepTitle("Your privacy")
                StepBody("The short version of Ping\u2019s privacy policy. Please read it and accept to continue.")
                Column(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OnboardingRules.PrivacyBullets.forEach { line ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    PingIcon(Lucide.Check, if (c.isDark) androidx.compose.ui.graphics.Color(0xFF34D399) else androidx.compose.ui.graphics.Color(0xFF059669), 16.dp, Modifier.padding(top = 2.dp), strokeWidth = 3f)
                                    PingText(line, 14f, c.onSurface, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    val linksOn = ui.settings.tappableLinks
                    StepCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(c.pill), contentAlignment = Alignment.Center) { PingIcon(Lucide.ExternalLink, c.accent, 20.dp) }
                            Column(Modifier.weight(1f)) {
                                PingText("Tappable links in messages", 14f, c.onSurface, weight = FontWeight.SemiBold)
                                PingText(OnboardingRules.linksText(linksOn), 12f, c.variant, lineHeightSp = 19.5f, modifier = Modifier.padding(top = 2.dp))
                            }
                            PingSwitch(linksOn, cb.onToggleLinks, Modifier.padding(top = 4.dp))
                        }
                        PingText("You can change this any time in Settings, under SMS & Messaging.", 11f, c.variant, lineHeightSp = 17.875f, modifier = Modifier.padding(top = 12.dp))
                    }
                    PingText(OnboardingRules.acceptedLine(accepted, PolicyInfo.Date), 11f, c.outline, lineHeightSp = 17.875f, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), textAlign = TextAlign.Center)
                }
            },
            actions = {
                PrimaryButton(if (accepted) "Continue" else "Accept and continue", onClick = { if (!accepted) cb.onAcceptPrivacy(); cb.onNext() })
                TonalButton("Read the full privacy policy", cb.onReadPolicy)
                if (!accepted) TextActionButton("Decline and leave Ping", cb.onDecline)
            },
        )

        StepId.Theme -> StepLayout(
            body = {
                IconBubble(brand = true, reduceMotion = ui.reduceMotion) { PingIcon(Lucide.Palette, c.onPill, 44.dp, strokeWidth = 1.8f) }
                StepTitle("Choose your look")
                StepBody("Pick a theme. You can change it later in Settings.")
                Box(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 20.dp)) { ThemePicker(ui.settings.themeMode, c.isDark, cb.onSelectTheme) }
            },
            actions = { PrimaryButton("Continue", onClick = cb.onNext) },
        )

        StepId.Restricted -> StepLayout(
            body = {
                IconBubble(ring = !ui.restrictedAck, ok = ui.restrictedAck, brand = true, reduceMotion = ui.reduceMotion) { PingIcon(Lucide.ShieldCheck, c.onPill, 44.dp, strokeWidth = 1.8f) }
                StepTitle("Allow restricted settings")
                StepBody("If you installed Ping from an APK file instead of an app store, Android 13 and newer can block sensitive permissions until you allow restricted settings. Android 15 added SMS to that list. Without this, the SMS permission may not work.")
                Box(Modifier.padding(top = 16.dp)) { StatusChip(ui.restrictedAck, "Marked as done", "Not confirmed") }
                Box(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 20.dp)) {
                    StepCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OnboardingRules.RestrictedSteps.forEachIndexed { i, text ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(24.dp).clip(CircleShape).background(c.pill), contentAlignment = Alignment.Center) { PingText("${i + 1}", 12f, c.onPill, weight = FontWeight.Bold) }
                                    PingText(text, 14f, c.variant, modifier = Modifier.weight(1f).padding(top = 2.dp))
                                }
                            }
                        }
                        PingText("Can\u2019t find the option? On some phones Android only shows it after it has blocked a permission. Continue to the SMS step, tap Grant once, then come back here.", 12f, c.variant, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            },
            actions = {
                PrimaryButton("Open App Info", Lucide.ExternalLink, onClick = { cb.onOpenSettings(false) })
                TonalButton("I\u2019ve done this", onClick = { cb.onRestrictedDone(); cb.onNext() })
                TextActionButton("Skip for now", cb.onNext)
            },
        )

        StepId.Sms, StepId.Notifications, StepId.Contacts -> {
            val group = OnboardingRules.groupOf(step)!!
            val ok = status?.granted(group) == true
            val blocked = status?.blocked(group) == true
            val canAsk = OnboardingRules.canAsk(group, sdk)
            val needsSettings = OnboardingRules.needsSettings(ok, blocked, canAsk)
            StepLayout(
                body = {
                    IconBubble(ring = !ok, ok = ok, brand = true, reduceMotion = ui.reduceMotion) { PingIcon(groupIcon(group), c.onPill, 44.dp, strokeWidth = 1.8f) }
                    StepTitle(OnboardingRules.permTitle(group))
                    StepBody(OnboardingRules.permReason(group))
                    Box(Modifier.padding(top = 16.dp)) { StatusChip(ok) }
                    if (needsSettings) Box(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 20.dp)) {
                        StepCard {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PingIcon(Lucide.ShieldAlert, if (c.isDark) androidx.compose.ui.graphics.Color(0xFFFBBF24) else androidx.compose.ui.graphics.Color(0xFFD97706), 20.dp)
                                PingText(OnboardingRules.needsSettingsText(group, showRestricted), 14f, c.variant, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                },
                actions = {
                    if (ok) PrimaryButton("Continue", onClick = cb.onNext)
                    else {
                        if (needsSettings) {
                            PrimaryButton(OnboardingRules.settingsButton(group), Lucide.ExternalLink, onClick = { cb.onOpenSettings(group == PermGroup.Notifications) })
                            if (canAsk) TonalButton(if (ui.busy) "Waiting\u2026" else "Try Grant again", onClick = { cb.onGrant(group) })
                        } else PrimaryButton(if (ui.busy) "Waiting\u2026" else "Grant", enabled = !ui.busy, onClick = { cb.onGrant(group) })
                        TextActionButton("Skip for now", cb.onNext)
                    }
                },
            )
        }

        StepId.Summary -> {
            val rows = OnboardingRules.summaryRows(ui.settings.themeMode, showRestricted, ui.restrictedAck, status)
            val missing = OnboardingRules.missing(rows)
            StepLayout(
                body = {
                    IconBubble(ok = missing == 0, brand = true, reduceMotion = ui.reduceMotion) { PingIcon(Lucide.Sparkles, c.onPill, 44.dp, strokeWidth = 1.8f) }
                    StepTitle(OnboardingRules.summaryTitle(missing))
                    StepBody(OnboardingRules.summaryBody(missing))
                    Column(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { r -> SummaryRowView(r, cb) }
                    }
                },
                actions = { PrimaryButton("Get started", onClick = cb.onFinish) },
            )
        }
    }
}

@Composable
private fun AppLogo() {
    Image(painterResource(R.drawable.ping_icon), null, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
}

@Composable
private fun SummaryRowView(r: SummaryRow, cb: OnboardingCallbacks) {
    val c = PingTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val icon = when { r.group != null -> groupIcon(r.group); r.key == "restricted" -> Lucide.ShieldCheck; else -> Lucide.Palette }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(SettingsColors.card).border(1.dp, c.cardLine, shape).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PingIcon(icon, c.accent, 20.dp)
        PingText(r.label, 14f, c.onSurface, weight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
        if (!r.ok && r.fix != null) {
            Box(
                Modifier.clip(CircleShape).background(SettingsColors.chip).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { cb.onGoTo(r.fix) }.padding(horizontal = 12.dp, vertical = 4.dp),
            ) { PingText("Fix", 12f, c.accent, weight = FontWeight.SemiBold) }
        }
        StatusChip(r.ok, r.okLabel ?: "Granted", r.noLabel ?: "Not granted")
    }
}
