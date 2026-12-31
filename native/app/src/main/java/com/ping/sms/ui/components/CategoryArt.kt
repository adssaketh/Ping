// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/.../icon/Categories.kt, CategoryIcon.kt, CategoryPictures.kt. Pictures: res/drawable-nodpi/ic_cat_*.webp.
package com.ping.sms.ui.components

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.icons.LineIcons

/** [image] null = the amber one-time-code tile with the "123" icon. */
enum class CategoryArt(val image: Int?, val lightTile: Color, val darkTile: Color) {
    Code(null, Color(0xFFFFF1CC), Color(0xFF4A3A1E)),
    Travel(R.drawable.ic_cat_travel, Color(0xFFE3F4FF), Color(0xFF003C6E)),
    Trip(R.drawable.ic_cat_travel, Color(0xFFE0F1F0), Color(0xFF114345)),
    Bills(R.drawable.ic_cat_bills, Color(0xFFF1E8FF), Color(0xFF4B2B59)),
    Shopping(R.drawable.ic_cat_shopping, Color(0xFFF7E7F0), Color(0xFF4B3142)),
    Offers(R.drawable.ic_cat_gifts_rewards, Color(0xFFF3E8FF), Color(0xFF462967));

    companion object {
        private val travelWords = Regex("\\b(pnr|irctc|railways?|flight|boarding|airlines?|indigo)\\b", RegexOption.IGNORE_CASE)
        private val orderWords = Regex("\\b(order|delivery|delivered|shipped|parcel|courier)\\b", RegexOption.IGNORE_CASE)

        /** A picture only: the message's tab is decided elsewhere. Null = initials. */
        fun of(category: String, name: String, text: String?, hasCode: Boolean): CategoryArt? {
            val all = "$name ${text.orEmpty()}"
            return when {
                category == "personal" -> null
                hasCode -> Code
                travelWords.containsMatchIn(all) -> Travel
                orderWords.containsMatchIn(all) -> Shopping
                category == "transactions" -> Bills
                category == "promotions" -> Offers
                else -> null
            }
        }
    }
}

fun tileShape(size: Dp): Shape = RoundedCornerShape(size * 0.3f)

/** Decoded once, not again for each row that scrolls in. */
private val pictures = LruCache<Int, ImageBitmap>(8)

@Composable
fun CategoryTile(art: CategoryArt, size: Dp, modifier: Modifier = Modifier) {
    val dark = PingTheme.colors.isDark
    val shape = tileShape(size)
    val ink = if (dark) Color(0xFFF2CF8F) else Color(0xFF7A4F00)
    Box(
        modifier.size(size).clip(shape).background(if (dark) art.darkTile else art.lightTile)
            .border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val res = art.image
        if (res == null) Image(rememberVectorPainter(LineIcons.Code), null, Modifier.size(size * 0.55f), colorFilter = ColorFilter.tint(ink))
        else {
            val resources = LocalContext.current.resources
            val bitmap = remember(res) { pictures[res] ?: ImageBitmap.imageResource(resources, res).also { pictures.put(res, it) } }
            Image(bitmap, null, Modifier.size(size * 0.72f))
        }
    }
}
