package com.ping.sms.ui.settings

import com.ping.sms.data.settings.HapticLevel
import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.R
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.EdgeFade
import com.ping.sms.data.settings.GlassBlur
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.SpamSensitivity
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.settings.SettingsRules.QuickRange
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class BlockedItem(val id: String, val name: String, val number: String)

/** Everything the Settings screen shows. The host builds it from the stores; the screen itself holds no data. */
class SettingsUiState(
    val settings: PingSettings,
    val resolvedDark: Boolean,
    val isDefaultSms: Boolean,
    val currentDefaultPackage: String?,
    val permSms: Boolean,
    val permContacts: Boolean,
    val permNotifications: Boolean,
    val syncing: Boolean,
    val profilePhoto: ImageBitmap?,
    val learnedCount: Int,
    val blocked: List<BlockedItem>,
    /** conversations per section, keyed by "personal" / "transactions" / "services" / "promotions" */
    val backupCounts: Map<String, Int>,
    /** null = the Paddhu block is not shown yet (the old screen waited for the status of the Android side) */
    val paddhu: SettingsRules.PaddhuStatus?,
    val paddhuFrom: LocalDate,
    val paddhuTo: LocalDate,
    val paddhuCount: Int,
    val busy: Boolean,
    val versionName: String?,
    val versionCode: Int?,
    val toast: String?,
    val showSetupGuide: Boolean = true,
)

class SettingsCallbacks(
    val onBack: () -> Unit = {},
    val onUpdate: ((PingSettings) -> PingSettings) -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onPhotoEdit: () -> Unit = {},
    val onPhotoChoose: () -> Unit = {},
    val onPhotoRemove: () -> Unit = {},
    val onSetDefault: () -> Unit = {},
    val onSetupGuide: () -> Unit = {},
    val onRequestPermissions: () -> Unit = {},
    val onSyncAll: () -> Unit = {},
    val onSyncContacts: () -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onCleanOtps: () -> Unit = {},
    val onClearLogos: () -> Unit = {},
    val onResetLearned: () -> Unit = {},
    val onUnblock: (String) -> Unit = {},
    val onBackup: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onBackupSection: (String) -> Unit = {},
    val onPaddhuFrom: (LocalDate) -> Unit = {},
    val onPaddhuTo: (LocalDate) -> Unit = {},
    val onPaddhuQuick: (QuickRange) -> Unit = {},
    val onSendToPaddhu: () -> Unit = {},
    val onPrivacy: () -> Unit = {},
    val onLogs: () -> Unit = {},
    val onCredits: () -> Unit = {},
)

private val DateShown: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun SettingsScreen(state: SettingsUiState, cb: SettingsCallbacks, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val s = state.settings
    // Only the first screen is drawn while the panel slides in; the sections further down follow right after (`sectionsReady`, 380 ms)
    var sectionsReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(380); sectionsReady = true }

    Box(modifier.fillMaxSize().background(c.screen)) {
        Column(Modifier.fillMaxSize()) {
            // top app bar: h-16 px-4, white / d1, line under it
            Row(
                Modifier.fillMaxWidth().height(64.dp).background(SettingsColors.card).drawBehind { drawRect(c.cardLine, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx())) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier.pressScale(source).size(36.dp).clip(CircleShape).clickable(interactionSource = source, indication = null, onClick = cb.onBack),
                    contentAlignment = Alignment.Center,
                ) { PingIcon(Lucide.ArrowLeft, c.variant, 20.dp) }
                PingText("Ping settings", 16f, c.strong, weight = FontWeight.SemiBold)
            }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                ProfileCard(state, cb)
                DefaultSmsCard(state, cb)
                ThemeCard(state, cb)
                if (sectionsReady) {
                    OrganizationCard(s, cb)
                    GesturesCard(s, cb)
                    NotificationsCard(state, cb)
                    CarrierCard(s, cb)
                    SpamCard(state, cb)
                    BackupCard(state, cb)
                } else Box(Modifier.height(900.dp))

                NavCard(SettingsTile.Logs, "Logs", "View, copy or save crash reports and recent activity", cb.onLogs, Lucide.ChevronRight)
                Footer(state)
            }
        }

        // toast: a dark pill 64 dp from the top, centred
        AnimatedVisibility(
            visible = state.toast != null,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
            enter = fadeIn(tween(PingMotion.FadeMs)) + slideInVertically(tween(PingMotion.FadeMs)) { -14 } + scaleIn(PingMotion.bouncy(), 0.9f),
            exit = fadeOut(tween(PingMotion.FadeMs)) + slideOutVertically(tween(PingMotion.FadeMs)) { -8 } + scaleOut(targetScale = 0.95f),
        ) {
            Row(
                Modifier.cssShadow(CircleShape, Shadows.X2l).clip(CircleShape).background(if (c.isDark) c.slots.onSurfaceDk else c.slots.onSurface).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PingIcon(Lucide.Check, Color(0xFF34D399), 14.dp)
                PingText(state.toast ?: "", 12f, if (c.isDark) c.slots.onSurface else Color.White, weight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------- profile

@Composable
private fun ProfileCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    val hasPhoto = state.profilePhoto != null
    SettingsCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (hasPhoto) cb.onPhotoEdit() else cb.onPhotoChoose() }) {
                ProfileAvatarView(state.profilePhoto, state.settings.profileName, 72.dp)
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(28.dp).clip(CircleShape).background(SettingsColors.card).padding(2.dp)
                        .clip(CircleShape).background(c.accent.let { if (c.isDark) c.slots.primaryLight else c.slots.primary }),
                    contentAlignment = Alignment.Center,
                ) { PingIcon(Lucide.Camera, c.onAccent, 14.dp) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // the field keeps its own text so the cursor never jumps while the store catches up
                var typed by remember { mutableStateOf<String?>(null) }
                val name = typed ?: state.settings.profileName // the stored name loads after the first frame
                BasicTextField(
                    value = name, onValueChange = { val next = SettingsRules.clampName(it); typed = next; cb.onNameChange(next) }, singleLine = true,
                    textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, fontFamily = PingFonts.FullStack),
                    cursorBrush = SolidColor(c.slots.primary),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().clip(CircleShape).background(SettingsColors.chip).padding(horizontal = 16.dp, vertical = 10.dp)) {
                            if (name.isEmpty()) PingText("Your name", 14f, c.outline)
                            inner()
                        }
                    },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasPhoto) PillButton("Edit", cb.onPhotoEdit, if (c.isDark) c.slots.primaryLight else c.slots.primary, c.onAccent)
                    PillButton(if (hasPhoto) "Change" else "Add profile picture", cb.onPhotoChoose, c.pill, c.onPill)
                    if (hasPhoto) PillButton("Remove", cb.onPhotoRemove, SettingsColors.dangerBg, SettingsColors.danger, icon = Lucide.Trash2)
                }
            }
        }
        // the card's `space-y-4` does not apply to this card: the note sits 12 dp under the row
        PingText("Your picture and name stay on this phone and are only shown inside Ping.", 11f, c.outline, modifier = Modifier.offset(y = (-4).dp))
    }
}

// ---------------------------------------------------------------- default SMS app

@Composable
private fun DefaultSmsCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    SettingsCard {
        Column {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painterResource(R.drawable.ping_icon), null,
                    Modifier.size(44.dp).cssShadow(RoundedCornerShape(16.dp), Shadows.Xs).clip(RoundedCornerShape(16.dp)).background(c.slots.primary),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PingText("Default SMS App", 14f, c.strong, weight = FontWeight.SemiBold)
                        val ok = state.isDefaultSms
                        Row(
                            Modifier.clip(CircleShape).background(if (ok) SettingsColors.okBg else SettingsColors.warnBg).padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PingIcon(if (ok) Lucide.CheckCircle2 else Lucide.AlertCircle, if (ok) SettingsColors.okText else SettingsColors.warnText, 12.dp)
                            PingText(if (ok) "Active Default" else "Not Default", 10f, if (ok) SettingsColors.okText else SettingsColors.warnText, weight = FontWeight.SemiBold)
                        }
                    }
                    PingText(SettingsRules.defaultSmsText(state.isDefaultSms), 12f, c.outline, modifier = Modifier.padding(top = 2.dp))
                    if (!state.isDefaultSms) SettingsRules.notDefaultPackageLine(state.currentDefaultPackage)?.let {
                        PingText(it, 11f, c.outline, mono = true, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (!state.isDefaultSms) {
                PillButton("Set as default", cb.onSetDefault, c.slots.primary, Color.White, modifier = Modifier.padding(top = 12.dp))
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(c.cardLine))
        }

        // permissions
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PingText("Device Permissions", 12f, c.outline, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.showSetupGuide) LinkText("Setup guide", cb.onSetupGuide)
                    // nothing to request when all three are granted (cleanup, 10 Nov 2026)
                    if (!(state.permSms && state.permContacts && state.permNotifications)) LinkText("Request Permissions", cb.onRequestPermissions)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 2) {
                PermissionChip("Read & Send SMS", state.permSms, Modifier.weight(1f))
                PermissionChip("Contacts", state.permContacts, Modifier.weight(1f))
                PermissionChip("Notifications", state.permNotifications, Modifier.fillMaxWidth())
            }
        }

        // sync
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                if (state.syncing) "Syncing Device..." else "Sync Device SMS & Contacts", cb.onSyncAll, SettingsColors.chip, c.accent,
                icon = Lucide.RefreshCw, enabled = !state.syncing,
            )
        }
    }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)) {
        PingText(text, 12f, c.accent, weight = FontWeight.Medium)
    }
}

@Composable
private fun PermissionChip(label: String, granted: Boolean, modifier: Modifier) {
    val c = PingTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape).background(c.screen).border(1.dp, c.cardLine, shape).let { if (c.isDark) it.background(c.slots.d3) else it }.padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        PingText(label, 12f, c.strong)
        if (granted) PingIcon(Lucide.CheckCircle2, SettingsColors.ok, 16.dp)
        else PingText("Needed", 10f, SettingsColors.warnText.let { if (c.isDark) it else Color(0xFFD97706) }, weight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------- theme

@Composable
private fun ThemeCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    SettingsCard {
        SectionHeader(SettingsTile.Theme, "Theme")
        Column {
            PingText("Choose theme", 14f, c.strong, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
            PingText("Adjust light and dark mode for standard SMS", 12f, c.outline, modifier = Modifier.padding(bottom = 12.dp))
            ThemePicker(state.settings.themeMode, state.resolvedDark, { m -> cb.onUpdate { it.copy(themeMode = m) } })
        }
    }
}

// ---------------------------------------------------------------- swipe and haptics

@Composable
private fun GesturesCard(s: PingSettings, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    SettingsCard {
        SectionHeader(SettingsTile.Gestures, "Gestures")
        Column {
            PingText("Swipe on a message", 14f, c.strong, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
            PingText("Row action: right marks read or unread, left archives.", 12f, c.outline, modifier = Modifier.padding(bottom = 12.dp))
            ChoiceChips(s.rowSwipeActions, listOf(false to "Change tab", true to "Row action"), { v -> cb.onUpdate { it.copy(rowSwipeActions = v) } })
        }
        DividedRow {
            Column {
                PingText("Haptics", 14f, c.strong, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
                ChoiceChips(
                    s.haptics, listOf(HapticLevel.OFF to "Off", HapticLevel.LIGHT to "Light", HapticLevel.NORMAL to "Normal", HapticLevel.STRONG to "Strong"),
                    { v -> cb.onUpdate { it.copy(haptics = v) } },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- message organization

@Composable
private fun OrganizationCard(s: PingSettings, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    SettingsCard {
        SectionHeader(SettingsTile.Organization, "Message Organization")
        ToggleRow(
            "Message Category Tabs", "Organize standard SMS into All, Personal, Transactions, and Promotions tabs",
            s.showCategoriesTabs, { v -> cb.onUpdate { it.copy(showCategoriesTabs = v) } },
        )
        DividedRow {
            ToggleRow(
                "Fetch business logos",
                "Show the logo of a bank or brand instead of its initials. Ping looks it up online using only the brand's website name, never your messages or numbers. Logos that come with Ping show either way.",
                s.fetchBusinessLogos, { v -> cb.onUpdate { it.copy(fetchBusinessLogos = v) } },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = cb.onClearLogos).padding(horizontal = 12.dp, vertical = 6.dp)) {
                PingText("Clear logo cache", 12f, c.accent, weight = FontWeight.Medium)
            }
        }
        var advanced by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxWidth().drawBehind { drawRect(c.cardLine, Offset.Zero, Size(size.width, 1.dp.toPx())) }.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                PingText("Bar style", 14f, c.strong, weight = FontWeight.Medium)
                PingText("Solid colour, or frosted glass that lets messages show through (uses a little more battery).", 12f, c.outline, modifier = Modifier.padding(bottom = 10.dp))
                ChoiceChips(s.barStyle, listOf(BarStyle.SOLID to "Solid", BarStyle.GLASS to "Glass"), { v -> cb.onUpdate { it.copy(barStyle = v) } })
            }
            if (s.barStyle == BarStyle.GLASS) Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SettingsColors.chip).padding(16.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PingText("Glass transparency", 14f, c.strong, weight = FontWeight.Medium)
                    PingText("${SettingsRules.transparencyOf(s.glassOpacity)}%", 12f, c.accent, weight = FontWeight.SemiBold)
                }
                PingSlider(
                    SettingsRules.transparencyOf(s.glassOpacity), SettingsRules.TransparencyMin, SettingsRules.TransparencyMax,
                    { v -> cb.onUpdate { it.copy(glassOpacity = SettingsRules.opacityOf(v)) } }, Modifier.padding(top = 8.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PingText("Frosted", 10f, c.outline)
                    PingText("Clear", 10f, c.outline)
                }
            }
            // the rarely changed look options live behind one row (cleanup, 10 Nov 2026); nothing about them changed
            Row(
                Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { advanced = !advanced },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    PingText("Advanced look", 14f, c.strong, weight = FontWeight.Medium)
                    PingText("Scroll edge effect, blur and fade${if (s.barStyle == BarStyle.GLASS) ", glass blur and edge" else ""}", 12f, c.outline)
                }
                PingIcon(if (advanced) Lucide.ChevronDown else Lucide.ChevronRight, c.variant, 20.dp)
            }
            if (advanced) Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column {
                    PingText("Scroll edge effect", 14f, c.strong, weight = FontWeight.Medium)
                    PingText(
                        "What happens to messages as they slide under the search bar and bottom bar. Fade is clean and light on the phone; Blur adds a soft blur while they fade.",
                        12f, c.outline, modifier = Modifier.padding(bottom = 10.dp),
                    )
                    ChoiceChips(s.edgeEffect, listOf(EdgeEffect.OFF to "Off", EdgeEffect.FADE to "Fade", EdgeEffect.BLUR to "Fade + blur"), { v -> cb.onUpdate { it.copy(edgeEffect = v) } })
                }
                if (SettingsRules.showBlurStrength(s.edgeEffect)) Column {
                    PingText("Blur strength", 14f, c.strong, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 10.dp))
                    ChoiceChips(
                        SettingsRules.blurChipValue(s.edgeBlurLevel),
                        listOf(EdgeBlurLevel.LIGHT to "Light", EdgeBlurLevel.MEDIUM to "Medium", EdgeBlurLevel.STRONG to "Strong"),
                        { v -> cb.onUpdate { it.copy(edgeBlurLevel = v) } },
                    )
                }
                if (SettingsRules.showFadeHeight(s.edgeEffect)) Column {
                    PingText("Fade height", 14f, c.strong, weight = FontWeight.Medium)
                    PingText("How far from the bars messages start to fade away.", 12f, c.outline, modifier = Modifier.padding(bottom = 10.dp))
                    ChoiceChips(s.edgeFade, listOf(EdgeFade.SHORT to "Short", EdgeFade.MEDIUM to "Medium", EdgeFade.TALL to "Tall"), { v -> cb.onUpdate { it.copy(edgeFade = v) } })
                }
                if (s.barStyle == BarStyle.GLASS) {
                    Column {
                        PingText("Glass blur", 14f, c.strong, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
                        ChoiceChips(s.glassBlur, listOf(GlassBlur.SOFT to "Soft", GlassBlur.MEDIUM to "Medium", GlassBlur.STRONG to "Strong"), { v -> cb.onUpdate { it.copy(glassBlur = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            PingText("Glass edge", 14f, c.strong, weight = FontWeight.Medium)
                            PingText("A thin light rim around the bars.", 12f, c.outline)
                        }
                        PingSwitch(s.glassBorder, { v -> cb.onUpdate { it.copy(glassBorder = v) } })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- notifications

@Composable
private fun NotificationsCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    val s = state.settings
    SettingsCard {
        SectionHeader(SettingsTile.Notifications, "Notifications & Copy OTP")
        ToggleRow(
            "Show \"Copy OTP\" in Notification Bar & Banner", "Provides 1-click clipboard button in Android notifications whenever a bank or login code arrives",
            s.showOtpInNotifications, { v -> cb.onUpdate { it.copy(showOtpInNotifications = v) } },
        )
        DividedRow { ToggleRow("Heads-up Notification Banner", "Slide down top banner notification on incoming text messages", s.headsUpBannerEnabled, { v -> cb.onUpdate { it.copy(headsUpBannerEnabled = v) } }) }
        DividedRow { ToggleRow("SMS Audio Chime", "Play sound when sending and receiving text messages", s.soundEnabled, { v -> cb.onUpdate { it.copy(soundEnabled = v) } }) }
    }
}

// ---------------------------------------------------------------- carrier

@Composable
private fun CarrierCard(s: PingSettings, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    SettingsCard {
        SectionHeader(SettingsTile.Carrier, "Standard Text & Carrier Preferences")
        ToggleRow(
            "Auto-delete OTPs after 24 hours", "Automatically delete one-time verification passwords after 24 hours to keep inbox clean",
            s.autoDeleteOtps24h, { v -> cb.onUpdate { it.copy(autoDeleteOtps24h = v) } },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = cb.onCleanOtps).padding(horizontal = 12.dp, vertical = 6.dp)) {
                PingText("Clean expired OTPs now", 12f, c.accent, weight = FontWeight.Medium)
            }
        }
        DividedRow { ToggleRow("SMS Delivery Reports", "Request delivery confirmation status for each standard text message", s.smsDeliveryReports, { v -> cb.onUpdate { it.copy(smsDeliveryReports = v) } }) }
        DividedRow { ToggleRow("Character & SMS Segment Counter", "Display live character count and standard 160-character GSM-7 segment indicator", s.characterCounterEnabled, { v -> cb.onUpdate { it.copy(characterCounterEnabled = v) } }) }
        DividedRow {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    PingText("Tappable links in messages", 14f, c.strong, weight = FontWeight.Medium)
                    PingText(SettingsRules.tappableLinksText(s.tappableLinks), 12f, c.outline)
                }
                PingSwitch(s.tappableLinks, { v -> cb.onUpdate { it.copy(tappableLinks = v) } })
            }
        }
    }
}

// ---------------------------------------------------------------- spam and blocked

@Composable
private fun SpamCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    val s = state.settings
    SettingsCard {
        SectionHeader(SettingsTile.Spam, "Spam & Blocked Numbers")
        ToggleRow(
            "Spam Protection", "Identify and warn about suspected phishing, spam texts, and untrusted senders",
            s.spamProtectionEnabled, { v -> cb.onUpdate { it.copy(spamProtectionEnabled = v) } },
        )
        if (s.spamProtectionEnabled) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PingText("Spam sensitivity", 12f, c.variant, weight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SpamSensitivity.RELAXED to "Relaxed", SpamSensitivity.BALANCED to "Balanced", SpamSensitivity.STRICT to "Strict").forEach { (id, label) ->
                    val selected = s.spamSensitivity == id
                    val source = remember { MutableInteractionSource() }
                    Box(
                        Modifier.weight(1f).pressScale(source).clip(CircleShape).background(if (selected) c.pill else SettingsColors.chip)
                            .clickable(interactionSource = source, indication = null) { cb.onUpdate { it.copy(spamSensitivity = id) } }.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { PingText(label, 12f, if (selected) c.onPill else c.variant, weight = FontWeight.SemiBold) }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SettingsColors.chip).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    PingText("Learned from your taps", 12f, c.onSurface, weight = FontWeight.SemiBold)
                    PingText(SettingsRules.learnedText(state.learnedCount), 11f, c.outline)
                }
                val enabled = state.learnedCount > 0
                PillButton("Reset", cb.onResetLearned, if (c.isDark) c.slots.d2 else Color.White, c.accent, enabled = enabled, modifier = Modifier.alpha(if (enabled) 1f else 0.4f), vPad = 8.dp)
            }
            PingText(
                "Suspected spam goes to the Spam folder in the menu and is never deleted, and its notifications stay quiet. OTPs, bank alerts, delivery updates, your contacts, senders you have replied to and registered business senders are not filtered unless they look like a scam. Checking and learning happen on your phone. Built from the open-source Indian Telecom SMS Spam Collection by junioralive (github.com/junioralive/india-spam-sms-classification).",
                11f, c.outline, lineHeightSp = 11f * PingType1625,
            )
        }
        DividedRow {
            Column {
                PingText(SettingsRules.blockedTitle(state.blocked.size), 12f, c.variant, weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                if (state.blocked.isEmpty()) {
                    PingText("No blocked numbers. Numbers you block will appear here.", 12f, c.outline, italic = true)
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.blocked.forEach { b ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SettingsColors.chip).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                PingText(b.name, 12f, c.strong, weight = FontWeight.SemiBold)
                                PingText(b.number, 12f, c.outline, mono = true)
                            }
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { cb.onUnblock(b.id) }.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                PingText("Unblock", 12f, c.accent, weight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val PingType1625 = 1.625f

// ---------------------------------------------------------------- backup and Paddhu

@Composable
private fun BackupCard(state: SettingsUiState, cb: SettingsCallbacks) {
    val c = PingTheme.colors
    val s = state.settings
    val zone = remember { java.time.ZoneId.systemDefault() }
    val range = SettingsRules.range(state.paddhuFrom, state.paddhuTo, zone)
    SettingsCard {
        SectionHeader(SettingsTile.Backup, "SMS Backup & Data")
        PingText(
            "Save all your messages to a file you choose (for example in Downloads) and restore them later. The file is not encrypted, so keep it somewhere safe. Putting messages back into your phone needs Ping to be the default SMS app.",
            12f, c.outline,
        )
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Back up SMS", cb.onBackup, SettingsColors.chip, c.accent, icon = Lucide.Download, enabled = !state.busy)
            PillButton("Restore SMS", cb.onRestore, SettingsColors.chip, c.accent, icon = Lucide.Upload, enabled = !state.busy)
        }
        Column(Modifier.padding(top = 12.dp)) {
            PingText("Back up one section", 12f, c.strong, weight = FontWeight.SemiBold)
            PingText(
                "Save only that section\u2019s conversations and messages. Restoring it adds them back without touching your other sections.",
                11f, c.outline, modifier = Modifier.padding(top = 2.dp),
            )
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsRules.BackupSections.forEach { (id, label) ->
                    val n = state.backupCounts[id] ?: 0
                    val enabled = SettingsRules.backupEnabled(state.busy, n)
                    PillButton(SettingsRules.backupLabel(label, n), { cb.onBackupSection(id) }, SettingsColors.chip, c.accent, icon = Lucide.Download, enabled = enabled, modifier = Modifier.alpha(if (enabled) 1f else 0.5f), hPad = 14.dp)
                }
            }
        }

        state.paddhu?.let { st ->
            Column(Modifier.padding(top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        PingText("Send new bank messages automatically", 12f, c.strong, weight = FontWeight.SemiBold)
                        PingText(
                            "Each new bank or payment message is handed to Paddhu Pusthakam in the background, without opening it. Paddhu Pusthakam saves the ones it is sure about (a known account and merchant) when you next open it, and keeps the rest in a review list. Messages from people and spam are never sent.",
                            11f, c.outline, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    PingSwitch(s.paddhuAutoSend, { v -> cb.onUpdate { it.copy(paddhuAutoSend = v) } })
                }
                if (s.paddhuAutoSend) PingText(SettingsRules.paddhuStatusLine(st, zone), 11f, c.outline, modifier = Modifier.padding(top = 6.dp))
            }
        }

        Column(Modifier.padding(top = 12.dp)) {
            PingText("Send to Paddhu Pusthakam", 12f, c.strong, weight = FontWeight.SemiBold)
            PingText(
                "Sends only bank and payment messages (debits, credits, card spends) of a date range, not OTPs, promotions or chats with people. Pick Paddhu Pusthakam in the share sheet, then tick what to save there.",
                11f, c.outline, modifier = Modifier.padding(top = 2.dp),
            )
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField("From", state.paddhuFrom, cb.onPaddhuFrom)
                DateField("To", state.paddhuTo, cb.onPaddhuTo)
            }
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(QuickRange.Month to "This month", QuickRange.Year to "This year", QuickRange.All to "All time").forEach { (k, label) ->
                    PillButton(label, { cb.onPaddhuQuick(k) }, SettingsColors.chip, c.accent, hPad = 12.dp, vPad = 6.dp, textSize = 11f)
                }
            }
            val sendOk = SettingsRules.sendEnabled(state.busy, range.valid, state.paddhuCount)
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                PillButton("Send to Paddhu Pusthakam", cb.onSendToPaddhu, SettingsColors.chip, c.accent, icon = Lucide.Send, enabled = sendOk, modifier = Modifier.alpha(if (sendOk) 1f else 0.5f))
                PingText(SettingsRules.countText(range.valid, state.paddhuCount), 11f, c.outline)
            }
        }
    }
}

/** "From" / "To": the old screen used `<input type="date">`; the phone showed it as a pill with a chevron (screenshots settings-01, -02). */
@Composable
private fun DateField(label: String, value: LocalDate, onPick: (LocalDate) -> Unit) {
    val c = PingTheme.colors
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PingText(label, 11f, c.outline)
        Row(
            Modifier.height(38.dp).clip(CircleShape).background(SettingsColors.chip).border(1.dp, c.cardLine, CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    DatePickerDialog(ctx, { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) }, value.year, value.monthValue - 1, value.dayOfMonth).show()
                }.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PingText(DateShown.format(value), 16f, c.strong)
            PingIcon(Lucide.ChevronDown, c.variant, 18.dp)
        }
    }
}

// ---------------------------------------------------------------- footer

@Composable
private fun Footer(state: SettingsUiState) {
    val c = PingTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Image(
            painterResource(R.drawable.ping_icon), null,
            Modifier.padding(bottom = 8.dp).size(56.dp).cssShadow(RoundedCornerShape(16.dp), Shadows.Xs).clip(RoundedCornerShape(16.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
        PingText("Ping - SMS Edition", 12f, c.strong, weight = FontWeight.SemiBold)
        PingText(SettingsRules.versionLine(state.versionName, state.versionCode), 11f, c.outline)
    }
}
