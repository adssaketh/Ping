package com.ping.sms.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingTheme
import com.ping.sms.util.AvatarColors

/**
 * Coloured initials circle (AvatarCircle.tsx + the classes ConversationList.tsx passes in):
 * list row = 48 dp, semibold, 14 sp, shadow-xs; latest card = 56 dp, bold, 16 sp. A photo replaces the initials.
 */
@Composable
fun AvatarCircle(
    seed: String,
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    textSizeSp: Float = 14f,
    weight: FontWeight = FontWeight.SemiBold,
    photo: ImageBitmap? = null,
    /** A business logo (bundled or online). Shown when there is no photo: the user's own picture and the contact photo always win. */
    logo: ImageBitmap? = null,
    shadow: Boolean = true,
    /** The category picture, shown when there is neither a photo nor a logo. */
    art: CategoryArt? = null,
) {
    val colors = PingTheme.colors
    val palette = AvatarColors.paletteFor(seed)
    val bg = if (colors.isDark) palette.darkBg else palette.lightBg
    val fg = if (colors.isDark) palette.darkText else palette.lightText
    // pictures and logos stay round; initials and category pictures sit on a rounded square
    val shape = if (photo != null || logo != null) CircleShape else tileShape(size)
    if (photo == null && logo == null && art != null) {
        CategoryTile(art, size, modifier)
        return
    }
    Box(
        modifier = modifier
            .then(if (shadow) Modifier.cssShadow(shape, Shadows.Xs) else Modifier)
            .size(size)
            .clip(shape)
            .background(if (photo == null && logo != null) LogoBackground else bg),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(photo, null, Modifier.size(size), contentScale = ContentScale.Crop)
        } else if (logo != null) {
            // logos are drawn with their own margin (see LogoRepository), so they just fill the circle
            Image(logo, null, Modifier.size(size), contentScale = ContentScale.Fit)
        } else {
            BasicText(initials, style = TextStyle(color = fg, fontSize = textSizeSp.sp, fontWeight = weight, fontFamily = PingFonts.FullStack))
        }
    }
}

/** Brand logos are made for a light background, in dark mode too. */
private val LogoBackground = androidx.compose.ui.graphics.Color.White
