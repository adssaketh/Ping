package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.bool
import com.ping.sms.intv
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorizerGoldenTest {
    @Test fun categorizeSmsMatchesTypeScript() {
        val g = Golden.load("categorize.json").obj()
        val senders = g["senders"]!!.arr().map { it.str() }
        val bodies = g["bodies"]!!.arr().map { it.str() }
        val cases = g["cases"]!!.arr()
        assertTrue(cases.size > 5000)
        val seen = HashSet<String>()
        for (c in cases) {
            val r = c.arr()
            val sender = senders[r[0].intv()]
            val body = bodies[r[1].intv()]
            val expected = r[3].str()
            seen.add(expected)
            assertEquals("sender '$sender' body '${body.take(60)}' contact ${r[2].bool()}", expected, Categorizer.categorizeSms(sender, body, r[2].bool()).key)
        }
        assertEquals("every category must be exercised", setOf("personal", "transactions", "services", "promotions"), seen)
    }

    @Test fun categorizeThreadMatchesTypeScript() {
        val threads = Golden.load("threads.json").arr()
        assertTrue(threads.size >= 140)
        val seen = HashSet<String>()
        for (t in threads) {
            val o = t.obj()
            val bodies = o["bodies"]!!.arr().map { it.str() }
            val expected = o["result"]!!.str()
            seen.add(expected)
            assertEquals("thread ${o["address"]!!.str()} (${bodies.size} bodies)", expected,
                Categorizer.categorizeThread(o["address"]!!.str(), o["last"]!!.str(), bodies, o["isContact"]!!.bool()).key)
        }
        assertEquals(setOf("personal", "transactions", "services", "promotions"), seen)
    }
}
