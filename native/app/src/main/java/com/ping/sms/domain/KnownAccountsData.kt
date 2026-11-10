package com.ping.sms.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

/**
 * The user's own account names (for example "My Axis Savings", keyed by `issuer:kind:last digits`), used to name and mark
 * account chips. This is PRIVATE data and is NOT in the repository: it is read at start-up from `assets/known-accounts.json`, a file
 * that git ignores. Without that file the table is empty and chips show the plain `Bank ••1234` text parsed from the message.
 * Format: `[{"key":"axis:account:1234","name":"My Axis Savings","closed":false}]`.
 * Local builds: `node --experimental-strip-types native/tools/private/export-known-accounts.mjs`. CI: see docs/private-accounts.md.
 */
object KnownAccountsData {
    const val ASSET_NAME = "known-accounts.json"

    @Volatile
    var table: List<Pair<String, KnownAccount>> = emptyList()
        private set

    /** Installs the table from the file's text. null, empty or damaged text leaves the table empty (never throws). */
    fun install(json: String?) {
        table = if (json.isNullOrBlank()) emptyList() else runCatching { parse(json) }.getOrDefault(emptyList())
    }

    fun parse(json: String): List<Pair<String, KnownAccount>> {
        val out = LinkedHashMap<String, KnownAccount>()
        for (e in Json.parseToJsonElement(json) as JsonArray) {
            val o = e.jsonObject
            val key = (o["key"] as? JsonPrimitive)?.content ?: continue
            val name = (o["name"] as? JsonPrimitive)?.content ?: continue
            out[key] = KnownAccount(name, (o["closed"] as? JsonPrimitive)?.booleanOrNull ?: false)
        }
        return out.entries.map { it.key to it.value }
    }
}
