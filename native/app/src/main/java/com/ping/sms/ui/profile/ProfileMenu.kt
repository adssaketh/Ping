package com.ping.sms.ui.profile

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.TonalCircle
import com.ping.sms.ui.components.GlassConfig
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pingGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter

/** The numbers of the profile menu (TopSearchBar.tsx 98-117), as pure functions so they are unit-tested. */
object ProfileMenuRules {
    class Counts(val starred: Int, val archived: Int, val spam: Int, val blocked: Int, val unread: Int, val promotions: Int = 0)

    /**
     * archived / blocked: every such conversation; spam: Ping thinks so and not archived or blocked (`categoryCounts.spam`);
     * unread: conversations with unread messages that are neither archived nor blocked (spam ones count, like the old `unreadTotal`).
     */
    fun counts(conversations: List<InboxConv>, spamIds: Set<String>, starredMessages: Int) = Counts(
        starred = starredMessages,
        archived = conversations.count { it.isArchived },
        spam = conversations.count { it.id in spamIds && !it.isArchived && !it.isBlocked },
        blocked = conversations.count { it.isBlocked },
        unread = conversations.count { it.unread > 0 && !it.isArchived && !it.isBlocked },
        /** unread promotion conversations (the tab badge it used to have) */
        promotions = conversations.count { it.category == "promotions" && it.unread > 0 && !it.isArchived && !it.isBlocked && it.id !in spamIds },
    )

    /** The label of the chip shown under the bar while a folder is open (`FOLDER_LABELS`); null for the normal tabs. */
    fun folderLabel(f: InboxFilter): String? = when (f) {
        InboxFilter.Starred -> "Starred"
        InboxFilter.Promotions -> "Promotions"
        InboxFilter.Archived -> "Archived"
        InboxFilter.Spam -> "Spam"
        InboxFilter.Blocked -> "Blocked"
        else -> null
    }

    fun profileName(name: String): String = name.ifEmpty { "Your profile" }
    fun editLabel(hasPhoto: Boolean): String = if (hasPhoto) "Edit" else "Add profile picture"
}

/** Space above the card: it used to touch the bottom edge of the search bar (64 dp), now it floats 16 dp clear of it. */
private val MENU_TOP = 80.dp

class ProfileMenuCallbacks(
    val onPhotoEdit: () -> Unit,
    val onPhotoChange: () -> Unit,
    val onFolder: (InboxFilter) -> Unit,
    val onMarkAllRead: () -> Unit,
    val onSettings: () -> Unit,
    val onReminders: () -> Unit = {},
    val onBin: () -> Unit = {},
    val onBlockRules: () -> Unit = {},
)

/**
 * The floating menu under the profile picture (TopSearchBar.tsx 178-330): w-72, rounded 28, scale .85 -> 1 from the top right with
 * the bouncy spring, 100 ms out. Put it at the ROOT of the inbox; it draws a transparent catcher over the screen (a tap outside closes).
 */
@Composable
fun ProfileMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    name: String,
    photo: ImageBitmap?,
    counts: ProfileMenuRules.Counts,
    callbacks: ProfileMenuCallbacks,
    modifier: Modifier = Modifier,
    glass: GlassConfig? = null,
    hazeState: HazeState? = null,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return
    val t = updateTransition(state, label = "profileMenu")
    val p = t.animateFloat({ if (targetState) PingMotion.bouncy() else tween(100) }, label = "p") { if (it) 1f else 0f }
    val c = PingTheme.colors
    // 0.74: the card starts lower now (MENU_TOP) and the menu has more rows, so it must stop above the bottom tabs and scroll instead
    val maxH = LocalConfiguration.current.screenHeightDp.dp * 0.74f

    Box(modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }) {
        // Everything behind the menu is blurred and dimmed, so the rows under the panel stop competing with it.
        // Works for both Bar styles: the inbox list is always a blur source. Dim only if no source is given (previews).
        val dim = Color.Black.copy(alpha = if (c.isDark) 0.45f else 0.28f)
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = p.value.coerceIn(0f, 1f) }
                .then(
                    if (hazeState != null) Modifier.hazeBlur(
                        HazeInput.Sources(hazeState),
                        HazeBlurStyle { blurRadius(24.dp); noiseFactor(0f); colorEffects(listOf(HazeColorEffect.tint(dim))) },
                    ) else Modifier.background(dim),
                ),
        )
        // right edge: row px-4 (16) + wrapper right-2 (8); top: row pt-2.5 (10) + 6 to the picture button + top-12 (48)
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = MENU_TOP, end = 24.dp).width(288.dp)
                .graphicsLayer {
                    val v = p.value
                    transformOrigin = TransformOrigin(1f, 0f)
                    alpha = v.coerceIn(0f, 1f)
                    val s = if (visible) 0.85f + 0.15f * v else 0.96f + 0.04f * v
                    scaleX = s; scaleY = s
                    translationY = (if (visible) -8.dp else -4.dp).toPx() * (1f - v)
                }
                .heightIn(max = maxH)
                .then(
                    // Bar style Glass: the same frosted panel as the tabs and the search bar
                    if (glass != null && hazeState != null) Modifier.pingGlass(hazeState, RoundedCornerShape(28.dp), GlassConfig(maxOf(glass.opacityPercent, 88), glass.blurPx, glass.border))
                    else Modifier.cssShadow(RoundedCornerShape(28.dp), Shadows.X2l)
                        .clip(RoundedCornerShape(28.dp)).background(c.card).border(1.dp, c.cardLine, RoundedCornerShape(28.dp)),
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .verticalScroll(rememberScrollState()).padding(8.dp),
        ) {
            // picture + name + Edit / Change
            Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(52.dp).clickable { if (photo != null) callbacks.onPhotoEdit() else callbacks.onPhotoChange() }) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(c.pill), contentAlignment = Alignment.Center) {
                        if (photo != null) androidx.compose.foundation.Image(photo, null, Modifier.size(52.dp), contentScale = ContentScale.Crop)
                        else PingText(name.trim().take(1).uppercase().ifEmpty { "S" }, 22f, c.accent, weight = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(24.dp).clip(CircleShape).background(c.accent)
                            .border(2.dp, c.card, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { PingIcon(Lucide.Camera, c.onAccent, 12.dp) }
                }
                Column(Modifier.weight(1f)) {
                    PingText(ProfileMenuRules.profileName(name), 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PingText(ProfileMenuRules.editLabel(photo != null), 12f, c.accent, weight = FontWeight.Medium, modifier = Modifier.clickable { if (photo != null) callbacks.onPhotoEdit() else callbacks.onPhotoChange() })
                        if (photo != null) PingText("Change", 12f, c.accent, weight = FontWeight.Medium, modifier = Modifier.clickable(onClick = callbacks.onPhotoChange))
                    }
                }
            }
            Box(Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp).fillMaxWidth().height(1.dp).background(c.cardLine))

            MenuRow(Lucide.Tag, "Promotions", counts.promotions) { callbacks.onFolder(InboxFilter.Promotions) }
            MenuRow(Lucide.Star, "Starred", counts.starred) { callbacks.onFolder(InboxFilter.Starred) }
            MenuRow(Lucide.Archive, "Archived", counts.archived) { callbacks.onFolder(InboxFilter.Archived) }
            MenuRow(Lucide.ShieldAlert, "Spam", counts.spam) { callbacks.onFolder(InboxFilter.Spam) }
            MenuRow(Lucide.Ban, "Blocked", counts.blocked) { callbacks.onFolder(InboxFilter.Blocked) }
            MenuRow(Lucide.Trash2, "Recycle bin", 0, onClick = callbacks.onBin)
            MenuRow(Lucide.ShieldCheck, "Block rules", 0, onClick = callbacks.onBlockRules)
            MenuRow(Lucide.CheckCheck, "Mark all as read", counts.unread, enabled = counts.unread > 0, onClick = callbacks.onMarkAllRead)
            Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(c.cardLine))
            MenuRow(Lucide.Settings, "Settings", 0, onClick = callbacks.onSettings)
        }
    }
}

@Composable
private fun MenuRow(icon: LucideIcon, label: String, count: Int, enabled: Boolean = true, onClick: () -> Unit) {
    val c = PingTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.4f }.clip(RoundedCornerShape(16.dp))
            .background(if (pressed && enabled) (if (c.isDark) c.slots.d3 else c.slots.surfaceHi) else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TonalCircle(icon, c.pill, c.onPill)
        PingText(label, 12f, c.onSurface, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (count > 0) PingText(count.toString(), 11f, c.outline)
    }
}
