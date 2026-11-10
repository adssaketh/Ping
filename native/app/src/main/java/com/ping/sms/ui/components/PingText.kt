package com.ping.sms.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts

/** Tailwind sizes and their line heights (px = sp): text-xs 12/16, text-sm 14/20, text-base 16/24, text-3xl 30/36; `text-[Npx]` inherits the 1.5 body line height. */
object PingType {
    const val BodyLineHeight = 1.5f
    const val Relaxed = 1.625f
    fun lineHeight(sizeSp: Float): Float = when (sizeSp) {
        12f -> 16f
        14f -> 20f
        16f -> 24f
        30f -> 36f
        else -> sizeSp * BodyLineHeight
    }
}

/** The old app's text: the font stack of [PingFonts], CSS-style line height centred in the line box. */
@Composable
fun PingText(
    text: String,
    sizeSp: Float,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    lineHeightSp: Float = PingType.lineHeight(sizeSp),
    maxLines: Int = Int.MAX_VALUE,
    mono: Boolean = false,
    letterSpacingEm: Float = 0f,
    tabularNums: Boolean = false,
    italic: Boolean = false,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Unspecified,
) {
    BasicText(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        style = TextStyle(
            color = color,
            textAlign = textAlign,
            fontSize = sizeSp.sp,
            fontWeight = weight,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
            fontFamily = if (mono) FontFamily.Monospace else PingFonts.FullStack,
            lineHeight = lineHeightSp.sp,
            letterSpacing = if (letterSpacingEm == 0f) TextUnit.Unspecified else letterSpacingEm.em,
            fontFeatureSettings = if (tabularNums) "tnum" else null,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
    )
}
