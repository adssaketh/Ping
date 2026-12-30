package com.ping.sms.domain

import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/** One scam pattern of the model: adds [w] to the log-odds; a [strong] one also overrides the "registered sender" and "safe" shortcuts. */
class SpamRule(val re: Pattern, val w: Double, val strong: Boolean)

/**
 * The spam model file (`spam-model.json`, trained in CI by scripts/train-spam-model.mjs) with its regular expressions compiled.
 * Port of `compileModel` (src/spam/score.js). The expressions are compiled through [JsRegex] so they behave like JavaScript on
 * the JVM and on Android alike.
 */
class SpamModel(
    val version: Int,
    val bias: Double,
    val weights: Map<String, Double>,
    val rules: List<SpamRule>,
    val safe: List<Pattern>,
) {
    companion object {
        /** Throws when the text is not a model file: callers keep the model they already have. */
        fun parse(json: String): SpamModel {
            val root = Json.parseToJsonElement(json).jsonObject
            fun num(e: kotlinx.serialization.json.JsonElement?): Double = (e as? JsonPrimitive)?.doubleOrNull ?: 0.0
            val weights = HashMap<String, Double>()
            (root["weights"] as? JsonObject)?.forEach { (k, v) -> weights[k] = num(v) }
            val rules = ((root["rules"] as? JsonArray) ?: JsonArray(emptyList())).map { r ->
                val o = r.jsonObject
                SpamRule(
                    JsRegex.compile((o["re"] as JsonPrimitive).content, ignoreCase = true),
                    num(o["w"]),
                    (o["strong"] as? JsonPrimitive)?.booleanOrNull ?: false,
                )
            }
            val safe = ((root["safe"] as? JsonArray) ?: JsonArray(emptyList())).map { JsRegex.compile((it as JsonPrimitive).content, ignoreCase = true) }
            return SpamModel(num(root["version"]).toInt(), num(root["bias"]), weights, rules, safe)
        }
    }
}

/** What the scorer says about one text. `safe` = looks like an OTP / bank alert / delivery update: never filtered. */
class SpamResult(val p: Double, val logOdds: Double, val safe: Boolean, val strong: Boolean)

/**
 * Port of src/spam/tokenize.js, src/spam/score.js and the decision helpers in src/spam/classifier.ts, golden-tested against them
 * (native/tools/golden/gen-golden-phase5.mjs). SpamFilter.java (the old notification path) is a line-for-line copy of the same.
 *
 * Known difference from the old JavaScript, on purpose: in the old WebView code a message containing the word "constructor"
 * looked up Object.prototype and produced NaN; the old Java path (and now this one) simply treats it as an unknown word.
 */
object SpamScorer {
    private val URL = JsRegex.compile(
        "(?:https?:\\/\\/|www\\.)\\S+|\\b[a-z0-9-]{2,}\\.(?:com|in|co|ly|link|xyz|top|info|me|net|org|app|cc|tk|page|site|online)\\b(?:\\/\\S*)?",
    )
    private val MONEY = JsRegex.compile("(?:rs\\.?|inr|\\u20B9)\\s*\\d[\\d,]*(?:\\.\\d+)?")
    private val PHONE = JsRegex.compile("\\b(?:\\+?91[\\s-]?)?[6-9]\\d{9}\\b")
    private val DIGITS = JsRegex.compile("\\d+")
    private val WORD: Pattern = Pattern.compile("[\\p{L}\\p{M}_]{2,}")
    private val REGISTERED_SENDER = JsRegex.compile("^[a-z]{2}-[a-z0-9]{3,10}(?:-[a-z])?$", ignoreCase = true)
    private val EDGE_WS = Regex("^[${JsRegex.WS}]+|[${JsRegex.WS}]+$")

    /** The thresholds the Settings screen offers (Relaxed / Balanced / Strict). */
    val THRESHOLDS: Map<String, Double> = mapOf("relaxed" to 0.95, "balanced" to 0.85, "strict" to 0.65)

    private const val LEARN_RATE = 2.0
    private const val LEARN_MIN_ERROR = 0.25
    private const val LEARN_MAX = 2.0
    const val LEARN_CAP = 2000
    private const val NEUTRAL_WEIGHT = 0.15

    private fun jsTrim(s: String) = s.replace(EDGE_WS, "")

    /** Unique tokens in order of first appearance; links, amounts, phone numbers and other numbers become marker tokens. */
    fun tokenize(text: String?): List<String> {
        var t = (text ?: "").lowercase()
        t = URL.matcher(t).replaceAll(" __url__ ")
        t = MONEY.matcher(t).replaceAll(" __money__ ")
        t = PHONE.matcher(t).replaceAll(" __phone__ ")
        t = DIGITS.matcher(t).replaceAll(" __num__ ")
        val found = LinkedHashSet<String>()
        val m = WORD.matcher(t)
        while (m.find()) found.add(m.group())
        return found.toList()
    }

    fun score(model: SpamModel, text: String?, learned: Map<String, Double>? = null): SpamResult {
        val body = text ?: ""
        var logOdds = model.bias
        for (tok in tokenize(body)) {
            model.weights[tok]?.let { logOdds += it }
            learned?.get(tok)?.let { logOdds += it }
        }
        var strong = false
        for (rule in model.rules) {
            if (rule.re.matcher(body).find()) {
                logOdds += rule.w
                if (rule.strong) strong = true
            }
        }
        val safe = !strong && model.safe.any { it.matcher(body).find() }
        val clamped = max(-30.0, min(30.0, logOdds))
        return SpamResult(1.0 / (1.0 + exp(-clamped)), logOdds, safe, strong)
    }

    /**
     * Final yes/no. OTP / bank / delivery style texts are never spam; registered sender IDs (AX-EPFOHO-S) are ordinary marketing
     * unless a strong scam pattern also fires; everything else is spam when its score reaches [threshold].
     */
    fun isSpam(result: SpamResult, sender: String?, threshold: Double): Boolean {
        if (result.safe) return false
        if (REGISTERED_SENDER.matcher(jsTrim(sender ?: "")).find() && !result.strong) return false
        return result.p >= threshold
    }

    fun isSpam(result: SpamResult, sender: String?, sensitivityKey: String): Boolean =
        isSpam(result, sender, THRESHOLDS[sensitivityKey] ?: THRESHOLDS.getValue("balanced"))

    /** "AX-EPFOHO-S": a sender registered under Indian telecom rules (a company, not a person). */
    fun isRegisteredSender(sender: String?): Boolean = REGISTERED_SENDER.matcher(jsTrim(sender ?: "")).find()

    /** Last 10 digits for phone numbers (so +91 94942 02618 and 9494202618 are one sender), else the lower-cased sender ID. */
    fun senderKey(phoneNumberOrSender: String?): String {
        val raw = jsTrim(phoneNumberOrSender ?: "")
        val digits = raw.filter { it in '0'..'9' }
        if (digits.length >= 10) return digits.substring(digits.length - 10)
        return if (digits.length >= 7) digits else raw.lowercase()
    }

    /** JavaScript's Math.round: halves go up (towards +infinity). */
    private fun jsRound(x: Double) = floor(x + 0.5)

    /**
     * New learned map after the user said this text is (or is not) spam. Only distinctive words move, so everyday words never turn
     * into spam signals. The result keeps the order of [learned] with new words appended; past [LEARN_CAP] words the strongest stay.
     */
    fun learnStep(model: SpamModel, learned: Map<String, Double>?, text: String?, isSpam: Boolean): Map<String, Double> {
        val current = learned ?: emptyMap()
        val tokens = tokenize(text).filter { tok ->
            if (tok.startsWith("__")) return@filter false
            val base = model.weights[tok]
            base == null || abs(base) >= NEUTRAL_WEIGHT
        }
        if (tokens.isEmpty()) return current

        val p = score(model, text, current).p
        val error = (if (isSpam) 1.0 else 0.0) - p
        val magnitude = max(abs(error), LEARN_MIN_ERROR)
        val step = ((if (isSpam) 1.0 else -1.0) * LEARN_RATE * magnitude) / sqrt(tokens.size.toDouble())

        val next = LinkedHashMap(current)
        for (tok in tokens) {
            val old = next[tok] ?: 0.0
            val w = max(-LEARN_MAX, min(LEARN_MAX, old + step))
            next[tok] = jsRound(w * 1000.0) / 1000.0
        }
        if (next.size > LEARN_CAP) {
            val kept = LinkedHashMap<String, Double>()
            for ((k, v) in next.entries.sortedByDescending { abs(it.value) }.take(LEARN_CAP)) kept[k] = v
            return kept
        }
        return next
    }
}
