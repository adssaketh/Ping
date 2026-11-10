package com.ping.sms.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import com.ping.sms.data.logo.LogoRepository
import com.ping.sms.domain.BrandTable

/** The business-logo repository of the running app (null in previews and tests: no logos, initials stay). */
val LocalLogos = staticCompositionLocalOf<LogoRepository?> { null }

/**
 * The logo for a sender, or null (phone numbers, unknown senders, nothing found). Whatever is already decoded shows in the very
 * first frame; the rest is loaded off the main thread, like [com.ping.sms.ui.inbox.rememberPhoto].
 */
@Composable
fun rememberLogo(address: String?): ImageBitmap? {
    val repo = LocalLogos.current ?: return null
    val brand = remember(address) { BrandTable.forSender(address) } ?: return null
    val version by repo.changes.collectAsState()
    return produceState(repo.peek(address), brand.key, version) { value = repo.forBrand(brand) }.value
}
