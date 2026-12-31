package com.ping.sms.theme

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Settings > Theme: System default / Light / Dark (`themeMode` in DEFAULT_SETTINGS, default 'system'). */
enum class ThemeMode { System, Light, Dark }

val LocalPingColors = staticCompositionLocalOf { PingColors(PingSlots.Baseline, false) }

object PingTheme {
    val colors: PingColors
        @Composable get() = LocalPingColors.current
}

/**
 * [useWallpaperColors] = Material You: the 21 slots come from the wallpaper palettes (Android 12+, always true on our
 * minSdk 33) through [DynamicColor.buildSlots]; off = the baseline Ping blue (only for the gallery comparison).
 */
@Composable
fun PingTheme(
    mode: ThemeMode = ThemeMode.System,
    useWallpaperColors: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current // re-read when the wallpaper / uiMode changes
    val systemDark = isSystemInDarkTheme()
    val isDark = when (mode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val slots = remember(useWallpaperColors, configuration, systemDark) {
        if (useWallpaperColors) DynamicColor.resolve(DynamicColor.readSystemPalettes(context)) else PingSlots.Baseline
    }
    val target = remember(slots, isDark) { PingColors(slots, isDark) }

    // Theme change: photograph the old screen, switch at once, fade the photo away (260 ms). Nothing recomposes per frame.
    val view = LocalView.current
    var colors by remember { mutableStateOf(target) }
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (colors !== target) {
            val window = (view.context as? Activity)?.window
            old = if (window != null && ValueAnimator.areAnimatorsEnabled()) snapshot(window) else null
            fade.snapTo(1f)
            colors = target
        }
        if (old != null) {
            fade.animateTo(0f, tween(PingMotion.ThemeMs, easing = PingMotion.Beat))
            old = null
        }
    }

    // Old app: smsBridge.setSystemBarsTheme(isDark, surface). Edge-to-edge here: transparent bars, icon colour follows theme.
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !colors.isDark
            controller.isAppearanceLightNavigationBars = !colors.isDark
            window.decorView.setBackgroundColor(colors.screen.toArgb())
        }
    }
    CompositionLocalProvider(LocalPingColors provides colors) {
        Box(propagateMinConstraints = true) {
            content()
            old?.let { Image(it, null, Modifier.matchParentSize().graphicsLayer { alpha = fade.value }, contentScale = ContentScale.FillBounds) }
        }
    }
}

private suspend fun snapshot(window: Window): ImageBitmap? = suspendCancellableCoroutine { result ->
    val root = window.decorView
    if (root.width <= 0 || root.height <= 0) { result.resume(null); return@suspendCancellableCoroutine }
    val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    runCatching {
        PixelCopy.request(window, bitmap, { code -> result.resume(if (code == PixelCopy.SUCCESS) bitmap.asImageBitmap() else null) }, Handler(Looper.getMainLooper()))
    }.onFailure { result.resume(null) }
}
