package com.ping.sms.ui

import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.EdgeFade
import com.ping.sms.data.settings.GlassBlur
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.ui.components.EdgeConfig
import com.ping.sms.ui.components.EdgeEffectMode
import com.ping.sms.ui.components.GlassConfig

/** Settings > Bar style: Solid gives no glass; Glass gives the transparency, blur (Soft/Medium/Strong = 10/18/28) and the rim. */
fun PingSettings.glassConfig(): GlassConfig? =
    if (barStyle != BarStyle.GLASS) null
    else GlassConfig(
        opacityPercent = glassOpacity,
        blurPx = when (glassBlur) { GlassBlur.SOFT -> GlassConfig.Soft; GlassBlur.MEDIUM -> GlassConfig.Medium; GlassBlur.STRONG -> GlassConfig.Strong },
        border = glassBorder,
    )

/** Settings > Scroll edge effect, Blur strength, Fade height (InboxColumn.tsx 72-82). */
fun PingSettings.edgeConfig(): EdgeConfig = EdgeConfig(
    mode = when (edgeEffect) { EdgeEffect.OFF -> EdgeEffectMode.Off; EdgeEffect.FADE -> EdgeEffectMode.Fade; EdgeEffect.BLUR -> EdgeEffectMode.Blur },
    fadeExtraDp = when (edgeFade) { EdgeFade.SHORT -> 12; EdgeFade.MEDIUM -> 24; EdgeFade.TALL -> 44 },
    blurDp = when (edgeBlurLevel) { EdgeBlurLevel.OFF -> 10; EdgeBlurLevel.LIGHT -> 6; EdgeBlurLevel.MEDIUM -> 10; EdgeBlurLevel.STRONG -> 16 },
    glass = barStyle == BarStyle.GLASS,
)
