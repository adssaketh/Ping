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

/** calculateSmsCount (src/utils/smsUtils.ts) against the old TypeScript. */
class SmsCountGoldenTest {
    @Test fun matchesTypeScriptOnEveryText() {
        val cases = Golden.load("smscount.json").arr()
        assertTrue(cases.size > 150)
        for (c in cases) {
            val o = c.obj()
            val t = o["t"]!!.str()
            val r = o["r"]!!.obj()
            val got = SmsCount.calculate(t)
            val msg = "text(${t.length}) ${t.take(40)}"
            assertEquals(msg, r["charCount"]!!.intv(), got.charCount)
            assertEquals(msg, r["segmentCount"]!!.intv(), got.segmentCount)
            assertEquals(msg, r["remainingInSegment"]!!.intv(), got.remainingInSegment)
            assertEquals(msg, r["isGsm"]!!.bool(), got.isGsm)
            assertEquals(msg, r["limitPerSegment"]!!.intv(), got.limitPerSegment)
        }
    }
}
