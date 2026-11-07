package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.bool
import com.ping.sms.isNull
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneGoldenTest {
    @Test fun phoneHelpersMatchTypeScript() {
        for (row in Golden.load("phone.json").arr()) {
            val o = row.obj()
            val s = o["s"]!!.str()
            assertEquals("digits '$s'", o["digits"]!!.str(), Phone.digits(s))
            assertEquals("key '$s'", o["key"]!!.str(), Phone.key(s))
            assertEquals("isPhone '$s'", o["isPhone"]!!.bool(), Phone.isPhoneNumber(s))
            assertEquals("normalize '$s'", o["norm"]!!.str(), Phone.normalizeText(s))
            val biz = o["biz"]!!
            assertEquals("businessKey '$s'", if (biz.isNull()) null else biz.str(), Phone.businessKey(s))
        }
    }
}
