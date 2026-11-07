package com.ping.sms

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Loads golden vectors generated from the ORIGINAL TypeScript / Java (native/tools/golden/gen-golden-phase2.mjs). */
object Golden {
    fun load(name: String): JsonElement {
        val stream = Golden::class.java.classLoader!!.getResourceAsStream("golden/$name")
            ?: error("golden/$name not found: run `node --experimental-strip-types native/tools/golden/gen-golden-phase2.mjs`")
        return stream.use { Json.parseToJsonElement(it.readBytes().toString(Charsets.UTF_8)) }
    }
}

fun JsonElement.arr(): JsonArray = jsonArray
fun JsonElement.obj(): JsonObject = jsonObject
fun JsonElement.str(): String = jsonPrimitive.content
fun JsonElement.intv(): Int = jsonPrimitive.int
fun JsonElement.longv(): Long = jsonPrimitive.long
fun JsonElement.bool(): Boolean = jsonPrimitive.boolean
fun JsonElement.isNull(): Boolean = this is JsonPrimitive && this.jsonPrimitive.content == "null" && !jsonPrimitive.isString
fun JsonElement.intOrNull(): Int? = if (isNull()) null else intv()
