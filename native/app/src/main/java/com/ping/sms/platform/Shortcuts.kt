package com.ping.sms.platform

import android.content.Intent
import kotlinx.coroutines.channels.Channel

/** The four app-icon shortcuts (`MainActivity.handleShortcutIntent`, `App.tsx applyShortcut`). */
enum class ShortcutTarget { NewMessage, Search, Personal, Transactions }

object ShortcutRules {
    const val ACTION_NEW_MESSAGE = "com.ping.sms.action.NEW_MESSAGE"
    const val ACTION_SEARCH = "com.ping.sms.action.SEARCH"
    const val ACTION_PERSONAL = "com.ping.sms.action.PERSONAL"
    const val ACTION_TRANSACTIONS = "com.ping.sms.action.TRANSACTIONS"

    /** Same mapping as the old switch: anything else is no shortcut. */
    fun targetFor(action: String?): ShortcutTarget? = when (action) {
        ACTION_NEW_MESSAGE -> ShortcutTarget.NewMessage
        ACTION_SEARCH -> ShortcutTarget.Search
        ACTION_PERSONAL -> ShortcutTarget.Personal
        ACTION_TRANSACTIONS -> ShortcutTarget.Transactions
        else -> null
    }

    /** Old delays: the new-message sheet opens after 120 ms, the search field is focused after 350 ms. */
    const val NEW_MESSAGE_DELAY_MS = 120L
    const val SEARCH_FOCUS_DELAY_MS = 350L
}

/**
 * Carries a shortcut from the activity to the UI exactly once (the old `pendingShortcut` + `consumeLaunchShortcut`): the activity
 * puts it in on launch or when it is re-opened, the UI takes it. Conflated: a second tap before the UI looked replaces the first.
 */
object ShortcutHub {
    private val channel = Channel<ShortcutTarget>(Channel.CONFLATED)
    val targets get() = channel

    /** Reads the intent; when it is a shortcut, hands it over and clears the action so a rotation or restart does not run it again. */
    fun handle(intent: Intent?): Boolean {
        val target = ShortcutRules.targetFor(intent?.action) ?: return false
        intent?.action = Intent.ACTION_MAIN
        channel.trySend(target)
        return true
    }
}
