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

/** parseInstrument, the resolver, labels and the known-account lookup (src/utils/instrument.ts) against the old TypeScript. */
class InstrumentGoldenTest {
    private val g = Golden.load("instrument.json").obj()

    @Test fun parseMatchesTypeScript() {
        val cases = g["parse"]!!.arr()
        assertTrue(cases.size > 1500)
        for (c in cases) {
            val o = c.obj()
            val r = o["r"]!!.obj()
            val got = Instrument.parse(o["s"]!!.str(), o["b"]!!.str())
            assertEquals("sender ${o["s"]!!.str()} body ${o["b"]!!.str().take(70)}", Triple(r["issuer"]!!.str(), r["kind"]!!.str(), r["last"]!!.str()), Triple(got.issuer, got.kind.wire, got.last))
        }
        val kinds = cases.map { it.obj()["r"]!!.obj()["kind"]!!.str() }.toSet()
        assertEquals(setOf("account", "credit_card", "debit_card", "card", "wallet", "unknown"), kinds)
    }

    @Test fun labelAndClosedMatchTypeScript() {
        for (c in g["labels"]!!.arr()) {
            val o = c.obj()
            val k = o["k"]!!.str()
            val want = if (o["label"]!!.isNull()) null else o["label"]!!.str()
            assertEquals("label $k", want, Instrument.label(k))
            assertEquals("closed $k", o["closed"]!!.bool(), Instrument.isClosed(k))
        }
    }

    @Test fun indexMatchesTypeScript() {
        val cases = g["index"]!!.arr()
        for (c in cases) {
            val o = c.obj()
            val msgs = o["msgs"]!!.arr().map { m -> Triple(m.arr()[0].str(), m.arr()[1].str(), m.arr()[2].str()) }
            val sender = msgs.associate { it.first to it.second }
            val got = Instrument.index(msgs.map { it.first to it.third }) { id -> sender[id] ?: "" }
            val want = o["result"]!!.arr().map { it.arr()[0].str() to it.arr()[1].str() }
            assertEquals(want, got.entries.map { it.key to it.value })
        }
        assertTrue("the big mailbox must resolve many messages", cases.last().obj()["result"]!!.arr().size > 20)
    }

    @Test fun knownAccountLookupMatchesTypeScriptOnASyntheticTable() {
        val k = Golden.load("known-accounts.json").obj()
        val table = k["table"]!!.arr().map { r -> r.arr()[0].str() to KnownAccount(r.arr()[1].str(), r.arr()[2].bool()) }
        for (c in k["cases"]!!.arr()) {
            val o = c.obj()
            val key = o["k"]!!.str()
            val want = if (o["r"]!!.isNull()) null else KnownAccount(o["r"]!!.obj()["name"]!!.str(), o["r"]!!.obj()["closed"]!!.bool())
            assertEquals("known($key)", want, Instrument.known(key, table))
        }
    }

    @Test fun theRealTableIsLoadedAndExactKeysResolve() {
        val t = KnownAccountsData.table
        assertTrue(t.size >= 40)
        assertEquals("no duplicate keys", t.size, t.map { it.first }.toSet().size)
        for ((k, v) in t) assertEquals(v, Instrument.known(k))
    }
}
