package com.ping.sms.ui.banner

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.ToastPill
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image

/** `SmsNotificationItem` (src/types.ts) */
data class BannerItem(
    val id: String, val conversationId: String, val senderName: String, val phoneNumber: String,
    val text: String, val timestamp: Long, val otpCode: String?, val isCopied: Boolean = false,
)

object BannerRules {
    const val AutoDismissMs = 8000L
    const val CopiedDismissMs = 1800L
    const val ToastMs = 2500L
    const val DragDismissPx = 24f
    const val DragElasticUp = 0.6f

    fun copyLabel(b: BannerItem) = if (b.isCopied) "Copied ${b.otpCode}!" else "Copy OTP: ${b.otpCode}"
    fun toastText(code: String) = "OTP $code copied to clipboard!"

    /** framer-motion `dragElastic={{ top: 0.6, bottom: 0 }}` with constraints 0: upwards follows the finger at 60 %, downwards does not move. */
    fun dragOffset(rawDy: Float) = if (rawDy < 0f) rawDy * DragElasticUp else 0f

    /** `info.offset.y < -24` on release */
    fun dismissedByDrag(totalDy: Float) = totalDy < -DragDismissPx
}

/** The in-app heads-up banner for a message that arrives while Ping is open (`activeBanner` in SMSContext.tsx). */
class BannerState {
    var active by mutableStateOf<BannerItem?>(null)
        private set

    fun show(item: BannerItem) { active = item }
    fun dismiss() { active = null }

    /** `copyOtpFromNotification`: marks the code as copied; the banner leaves 1.8 s later. */
    fun markCopied(id: String) { active?.takeIf { it.id == id }?.let { active = it.copy(isCopied = true) } }
}

@Composable
fun NotificationBannerHost(
    state: BannerState,
    onOpenChat: (conversationId: String) -> Unit,
    onMarkRead: (conversationId: String) -> Unit,
    onCopyOtp: (code: String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val c = PingTheme.colors
    val scope = rememberCoroutineScope()
    val active = state.active
    // keep the last banner so it can slide out after it was dismissed
    var last by remember { mutableStateOf(active) }
    if (active != null) last = active
    val banner = active ?: last

    val progress = remember { Animatable(0f) }
    LaunchedEffect(active?.id) {
        if (active != null) progress.animateTo(1f, PingMotion.standard()) else progress.animateTo(0f, PingMotion.standard())
    }
    // auto-dismiss after 8 s (a new banner starts the time again)
    LaunchedEffect(active?.id) { if (active != null) { delay(BannerRules.AutoDismissMs); state.dismiss() } }
    // a copied code: the banner leaves after 1.8 s
    LaunchedEffect(active?.isCopied) { if (active?.isCopied == true) { delay(BannerRules.CopiedDismissMs); state.dismiss() } }

    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(BannerRules.ToastMs); toast = null } }

    Box(modifier) {
        toast?.let { Box(Modifier.align(Alignment.TopCenter).padding(top = 80.dp)) { ToastPill(it) } }
        if (banner == null || (progress.value <= 0.001f && active == null)) return@Box
        val drag = remember(banner.id) { Animatable(0f) }
        var raw by remember(banner.id) { mutableStateOf(0f) }
        Box(
            Modifier.align(Alignment.TopCenter).padding(start = 12.dp, end = 12.dp, top = 8.dp).fillMaxWidth()
                .graphicsLayer {
                    val p = progress.value
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (if (active != null) -90.dp.toPx() else -70.dp.toPx()) * (1f - p) + drag.value
                    val from = if (active != null) 0.94f else 0.96f
                    val s = from + (1f - from) * p; scaleX = s; scaleY = s
                }
                .pointerInput(banner.id) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            val dismissed = BannerRules.dismissedByDrag(raw)
                            scope.launch { drag.animateTo(0f, PingMotion.standard()) }
                            raw = 0f
                            if (dismissed) state.dismiss()
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, PingMotion.standard()) }; raw = 0f },
                    ) { _, dy -> raw += dy; scope.launch { drag.snapTo(BannerRules.dragOffset(raw)) } }
                },
        ) {
            val shape = RoundedCornerShape(24.dp)
            val line = c.cardLine
            Column(
                Modifier.fillMaxWidth().cssShadow(shape, Shadows.Lg).clip(shape)
                    .background(if (c.isDark) c.slots.d2.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f)).border(1.dp, line, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenChat(banner.conversationId); state.dismiss() }
                    .padding(14.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Image(painterResource(R.drawable.ping_icon), null, Modifier.size(16.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                        PingText("Ping", 12f, c.strong, weight = FontWeight.SemiBold)
                        PingText("\u00B7", 12f, c.outline)
                        PingText("now", 12f, c.outline)
                    }
                    Box(
                        Modifier.offset4().size(24.dp).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.dismiss() },
                        contentAlignment = Alignment.Center,
                    ) { PingIcon(Lucide.X, c.outline, 16.dp) }
                }
                Column(Modifier.padding(bottom = 10.dp)) {
                    PingText(banner.senderName, 14f, c.strong, weight = FontWeight.Bold, maxLines = 1)
                    PingText(banner.text, 12f, c.variant, maxLines = 2, lineHeightSp = 12f * 1.625f, modifier = Modifier.padding(top = 2.dp))
                }
                Row(
                    Modifier.fillMaxWidth().drawBehind { drawRect(line.copy(alpha = 0.70f), Offset.Zero, Size(size.width, 1.dp.toPx())) }.padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (banner.otpCode != null) {
                        val code = banner.otpCode
                        BannerButton(
                            if (banner.isCopied) Lucide.Check else Lucide.Copy, BannerRules.copyLabel(banner),
                            background = if (banner.isCopied) Color(0xFF059669) else if (c.isDark) c.slots.primaryLight else c.slots.primary,
                            textColor = if (banner.isCopied) Color.White else c.onAccent, weight = FontWeight.SemiBold, hPad = 14.dp,
                        ) {
                            if (onCopyOtp(code)) { state.markCopied(banner.id); toast = BannerRules.toastText(code) }
                        }
                    }
                    BannerButton(Lucide.CheckCheck, "Mark as read", background = Color.Transparent, textColor = c.variant, weight = FontWeight.Medium, hPad = 12.dp) {
                        onMarkRead(banner.conversationId); state.dismiss()
                    }
                }
            }
        }
    }
}

private fun Modifier.offset4() = this.padding(end = 0.dp)

@Composable
private fun BannerButton(icon: LucideIcon, label: String, background: Color, textColor: Color, weight: FontWeight, hPad: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.pressScale(source, pressedScale = 0.95f).clip(CircleShape).background(background)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = hPad, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingIcon(icon, textColor, 14.dp)
        PingText(label, 12f, textColor, weight = weight)
    }
}
