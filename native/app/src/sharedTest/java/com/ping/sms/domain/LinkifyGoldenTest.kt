package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.bool
import com.ping.sms.isNull
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** splitLinks / isWebUrl / hostOf / toHref (src/utils/linkify.ts) against the old TypeScript. */
class LinkifyGoldenTest {
    private val g = Golden.load("linkify.json").obj()

    @Test fun splitMatchesTypeScriptOnEveryText() {
        val cases = g["texts"]!!.arr()
        assertTrue(cases.size > 200)
        for (c in cases) {
            val o = c.obj()
            val t = o["t"]!!.str()
            val want = o["parts"]!!.arr().map { p -> TextPart(p.obj()["text"]!!.str(), p.obj()["href"]?.str()) }
            assertEquals("text: $t", want, Linkify.split(t))
        }
        assertTrue("some texts must contain links", cases.count { it.obj()["parts"]!!.arr().any { p -> p.obj().containsKey("href") } } > 40)
    }

    @Test fun webUrlAndHostMatchTypeScript() {
        for (c in g["hrefs"]!!.arr()) {
            val o = c.obj()
            val h = o["h"]!!.str()
            assertEquals("isWebUrl: $h", o["web"]!!.bool(), Linkify.isWebUrl(h))
            assertEquals("hostOf: $h", o["host"]!!.str(), Linkify.hostOf(h))
        }
    }

    @Test fun toHrefMatchesTypeScript() {
        for (c in g["toHref"]!!.arr()) assertEquals(c.obj()["l"]!!.str(), c.obj()["r"]!!.str(), Linkify.toHref(c.obj()["l"]!!.str()))
    }
}
