package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.bool
import com.ping.sms.intv
import com.ping.sms.obj
import com.ping.sms.str
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tokenizer, scorer, decision and learning (src/spam: tokenize.js, score.js, classifier.ts) against the original JavaScript, with the SAME model file. */
class SpamGoldenTest {
    private val model: SpamModel by lazy {
        val stream = Golden::class.java.classLoader!!.getResourceAsStream("golden/spam-model.json") ?: error("golden/spam-model.json missing")
        SpamModel.parse(stream.use { it.readBytes().toString(Charsets.UTF_8) })
    }

    private fun JsonElement.dbl(): Double = (this as JsonPrimitive).doubleOrNull ?: error("not a number: $this")
    private fun JsonObject.toMap(): Map<String, Double> = entries.associate { (k, v) -> k to v.dbl() }

    @Test fun modelFileLoadsLikeTheOriginal() {
        val f = Golden.load("spam-model-facts.json").obj()
        assertEquals(f["version"]!!.dbl().toInt(), model.version)
        assertEquals(f["bias"]!!.dbl(), model.bias, 1e-12)
        assertEquals(f["weightCount"]!!.intv(), model.weights.size)
        assertEquals(f["rules"]!!.intv(), model.rules.size)
        assertEquals(f["safe"]!!.intv(), model.safe.size)
        val t = f["thresholds"]!!.obj()
        for ((k, v) in SpamScorer.THRESHOLDS) assertEquals(t[k]!!.dbl(), v, 0.0)
    }

    @Test fun tokenizerMatchesOnEveryText() {
        val cases = Golden.load("spam-tokenize.json").arr()
        assertTrue(cases.size > 200)
        for (c in cases) {
            val t = c.obj()["t"]!!.str()
            assertEquals("text: ${t.take(80)}", c.obj()["tokens"]!!.arr().map { it.str() }, SpamScorer.tokenize(t))
        }
    }

    @Test fun scoresMatchWithAndWithoutLearnedWords() {
        val learned = Golden.load("spam-learned-sample.json").obj().toMap()
        val cases = Golden.load("spam-score.json").arr()
        var strong = 0
        var safe = 0
        for (c in cases) {
            val o = c.obj()
            val t = o["t"]!!.str()
            for ((key, l) in listOf("a" to null, "b" to learned)) {
                val want = o[key]!!.obj()
                val got = SpamScorer.score(model, t, l)
                assertEquals("p $key: ${t.take(60)}", want["p"]!!.dbl(), got.p, 1e-9)
                assertEquals("logOdds $key: ${t.take(60)}", want["lo"]!!.dbl(), got.logOdds, 1e-9)
                assertEquals("safe $key: ${t.take(60)}", want["safe"]!!.bool(), got.safe)
                assertEquals("strong $key: ${t.take(60)}", want["strong"]!!.bool(), got.strong)
                if (got.strong) strong++
                if (got.safe) safe++
            }
        }
        assertTrue("some texts must trip a strong rule", strong > 10)
        assertTrue("some texts must look safe", safe > 20)
    }

    @Test fun decisionMatchesForEverySenderAndSensitivity() {
        val d = Golden.load("spam-decision.json").obj()
        val senders = d["senders"]!!.arr().map { it.str() }
        val levels = d["levels"]!!.arr().map { it.str() }
        var spam = 0
        var notSpam = 0
        for (c in d["cases"]!!.arr()) {
            val t = c.obj()["t"]!!.str()
            val r = SpamScorer.score(model, t)
            val grid = c.obj()["d"]!!.arr()
            for ((si, sender) in senders.withIndex()) {
                for ((li, level) in levels.withIndex()) {
                    val want = grid[si].arr()[li].bool()
                    assertEquals("sender '$sender' $level: ${t.take(60)}", want, SpamScorer.isSpam(r, sender, level))
                    if (want) spam++ else notSpam++
                }
            }
        }
        assertTrue("some decisions must be spam ($spam)", spam > 50)
        assertTrue("some must not ($notSpam)", notSpam > 500)
    }

    @Test fun senderKeysMatch() {
        for (c in Golden.load("spam-senderkey.json").arr()) {
            assertEquals("sender '${c.obj()["s"]!!.str()}'", c.obj()["k"]!!.str(), SpamScorer.senderKey(c.obj()["s"]!!.str()))
        }
    }

    @Test fun learningMatchesStepByStep() {
        val seqs = Golden.load("spam-learn.json").arr()
        assertEquals(3, seqs.size)
        for ((si, seq) in seqs.withIndex()) {
            var learned: Map<String, Double> = seq.obj()["start"]!!.obj().toMap()
            for ((i, step) in seq.obj()["steps"]!!.arr().withIndex()) {
                val o = step.obj()
                learned = SpamScorer.learnStep(model, learned, o["t"]!!.str(), o["spam"]!!.bool())
                val want = o["learned"]!!.obj().toMap()
                val wantKeys = o["keys"]!!.arr().map { it.str() }
                assertEquals("seq $si step $i keys", wantKeys.toSet(), learned.keys)
                assertEquals("seq $si step $i order", wantKeys, learned.keys.toList())
                for ((k, v) in want) assertEquals("seq $si step $i word $k", v, learned.getValue(k), 1e-9)
            }
        }
    }

    @Test fun learnedWeightsStayWithinBounds() {
        var learned: Map<String, Double> = emptyMap()
        for (i in 0 until 40) learned = SpamScorer.learnStep(model, learned, "uniqueword${('a' + i % 26)}${('a' + i / 26)} zzqx${('a' + i % 26)}", true)
        assertTrue(learned.size <= SpamScorer.LEARN_CAP)
        assertTrue(learned.values.all { it in -2.0..2.0 })
    }

    @Test fun theWordConstructorIsJustAnUnknownWord() {
        // the old WebView code produced NaN for it (Object.prototype lookup); the Java path and this port ignore it
        val r = SpamScorer.score(model, "constructor valueof tostring")
        assertTrue(r.p in 0.0..1.0)
    }
}
