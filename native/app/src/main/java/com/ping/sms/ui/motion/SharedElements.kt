// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/motion/SharedElements.kt
@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.ping.sms.ui.motion

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.ping.sms.theme.PingMotion

/** Null = nothing travels (two-pane layout, previews, tests, the pager's side pages). */
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalOpenChatId = compositionLocalOf<String?> { null }

/** The avatar or name of [chatId] travels between its list row and the chat header. */
@Composable
fun Modifier.travels(part: String, chatId: String, inChat: Boolean): Modifier {
    val scope = LocalSharedScope.current ?: return this
    val open = LocalOpenChatId.current
    return with(scope) {
        this@travels.sharedElementWithCallerManagedVisibility(
            rememberSharedContentState("$part-$chatId"),
            visible = if (inChat) open == chatId else open != chatId,
            boundsTransform = { _, _ -> tween(PingMotion.SlowMs, easing = PingMotion.Morph) },
        ).skipToLookaheadSize() // a name is never cut or re-wrapped on the way
    }
}
