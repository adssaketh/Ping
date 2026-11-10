package com.ping.sms.data.spam

import android.content.Context
import com.ping.sms.domain.SpamModel
import java.io.File

/** Where the spam model comes from. Returns null when no usable model exists: spam protection then stays off, nothing breaks. */
fun interface SpamModelSource {
    suspend fun load(): SpamModel?
}

/**
 * A model file Ping downloaded (kept in the app's private folder) wins when it parses; otherwise the one built into the app
 * (`assets/spam-model.json`, trained in CI from the Indian Telecom SMS Spam Collection) is used. A damaged downloaded file is ignored.
 */
class AndroidSpamModelSource(private val context: Context) : SpamModelSource {
    override suspend fun load(): SpamModel? {
        val downloaded = File(context.filesDir, DOWNLOADED_NAME)
        if (downloaded.isFile) runCatching { SpamModel.parse(downloaded.readText()) }.getOrNull()?.let { return it }
        return runCatching { context.assets.open(ASSET_NAME).use { SpamModel.parse(it.readBytes().toString(Charsets.UTF_8)) } }.getOrNull()
    }

    companion object {
        const val ASSET_NAME = "spam-model.json"
        const val DOWNLOADED_NAME = "spam-model-downloaded.json"
    }
}
