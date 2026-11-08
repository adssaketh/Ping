package com.ping.sms.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * Port of `src/backStack.ts`. The back gesture closes the top-most thing first: a menu, a dialog, a chat, a tab ... and only
 * when nothing is left does Android take over (and leave the app). Every "layer" registers itself while it is open; the
 * layer registered LAST (the newest) is closed first. Order is by the moment a layer became active, not by where it sits in
 * the composition (which is why Compose's own `BackHandler` order is not used for this).
 */
class BackLayers {
    private class Layer(val id: Int, val tag: String, val run: () -> Unit)

    private val layers = ArrayList<Layer>()
    private var nextId = 1

    /** Observable by Compose: changes whenever a layer is added or removed. */
    private var version by mutableIntStateOf(0)

    /** Tag of the newest layer (null when nothing is open). Reading it from a composable subscribes to changes. */
    val topTag: String?
        get() { version; return layers.lastOrNull()?.tag }

    val hasLayers: Boolean get() { version; return layers.isNotEmpty() }

    /** Adds a layer; returns the function that removes it again (like `pushBackLayer`). */
    fun push(tag: String, run: () -> Unit): () -> Unit {
        val id = nextId++
        layers.add(Layer(id, tag, run))
        version++
        return {
            val index = layers.indexOfFirst { it.id == id }
            if (index >= 0) layers.removeAt(index)
            version++
        }
    }

    /** Closes the newest layer. Returns false when there is nothing to close (`handleBackPress`). */
    fun handleBack(): Boolean {
        val top = layers.lastOrNull() ?: return false
        top.run()
        return true
    }
}

val LocalBackLayers = compositionLocalOf { BackLayers() }

/** Registers [onBack] as a back layer while [active] is true (`useBackHandler`). */
@Composable
fun BackLayer(active: Boolean, tag: String = "layer", onBack: () -> Unit) {
    val layers = LocalBackLayers.current
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(active, layers) {
        if (!active) return@DisposableEffect onDispose { }
        val remove = layers.push(tag) { latest() }
        onDispose(remove)
    }
}
