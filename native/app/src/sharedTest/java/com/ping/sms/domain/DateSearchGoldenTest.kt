package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.intOrNull
import com.ping.sms.isNull
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateSearchGoldenTest {
    private fun criteria(o: kotlinx.serialization.json.JsonObject) =
        DateCriteria(o["year"]?.intOrNull(), o["month"]?.intOrNull(), o["day"]?.intOrNull())

    @Test fun parseSearchQueryMatchesTypeScript() {
        val rows = Golden.load("datesearch-parse.json").arr()
        var withDate = 0
        for (row in rows) {
            val o = row.obj()
            val q = o["q"]!!.str()
            val r = o["r"]!!.obj()
            val got = DateSearch.parseSearchQuery(q)
            assertEquals("text of '$q'", r["text"]!!.str(), got.text)
            val d = r["date"]!!
            if (d.isNull()) assertEquals("date of '$q'", null, got.date)
            else { withDate++; assertEquals("date of '$q'", criteria(d.obj()), got.date) }
        }
        assertTrue(withDate > 40)
    }

    @Test fun describeDateMatchesTypeScript() {
        for (row in Golden.load("datesearch-describe.json").arr()) {
            val o = row.obj()
            assertEquals(o["d"]!!.str(), DateSearch.describeDate(criteria(o["c"]!!.obj())))
        }
    }
}
