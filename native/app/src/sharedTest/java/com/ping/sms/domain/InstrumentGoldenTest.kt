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

    @Test fun theCommittedCodeCarriesNoAccountData() {
        // the user's real table is private: without the git-ignored asset the table is empty and nothing resolves
        KnownAccountsData.install(null)
        assertTrue(KnownAccountsData.table.isEmpty())
        assertEquals(null, Instrument.known("axis:account:1234"))
    }

    @Test fun anInstalledTableResolvesExactKeysAndEndings() {
        KnownAccountsData.install("""[{"key":"alpha:account:1111","name":"Test A","closed":false},{"key":"alpha:credit_card:2222","name":"Test Card","closed":true},{"key":"alpha:account:1111","name":"Duplicate","closed":false}]""")
        try {
            assertEquals(2, KnownAccountsData.table.size)
            assertEquals(KnownAccount("Duplicate", false), Instrument.known("alpha:account:1111"))
            assertEquals(KnownAccount("Test Card", true), Instrument.known("alpha:credit_card:2222"))
            assertEquals("a shorter ending of the same issuer resolves", KnownAccount("Duplicate", false), Instrument.known("alpha:account:111"))
            assertEquals("a longer number does not", null, Instrument.known("alpha:account:91111"))
        } finally { KnownAccountsData.install(null) }
    }

    @Test fun aMissingOrDamagedFileLeavesTheTableEmpty() {
        for (bad in listOf(null, "", "   ", "not json", "{}", "[1,2]", """[{"name":"no key"}]""")) {
            KnownAccountsData.install(bad)
            assertTrue("input: $bad", KnownAccountsData.table.isEmpty())
        }
    }
}
