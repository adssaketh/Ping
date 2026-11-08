package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.isNull
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** extractOtpCode (src/utils/smsUtils.ts) against the old TypeScript. */
class OtpGoldenTest {
    @Test fun matchesTypeScriptOnEveryText() {
        val cases = Golden.load("otp.json").arr()
        assertTrue(cases.size > 100)
        var found = 0
        for (c in cases) {
            val o = c.obj()
            val t = o["t"]!!.str()
            val want = if (o["r"]!!.isNull()) null else o["r"]!!.str()
            if (want != null) found++
            assertEquals("text: ${t.take(80)}", want, OtpExtractor.extract(t))
        }
        assertTrue("some texts must contain a code", found > 15)
        assertTrue("some texts must not", found < cases.size - 15)
    }
}
