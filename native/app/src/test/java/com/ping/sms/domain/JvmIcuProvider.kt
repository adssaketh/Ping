package com.ping.sms.domain

import com.ibm.icu.text.Collator
import com.ibm.icu.text.DateFormat
import com.ibm.icu.util.TimeZone
import com.ibm.icu.util.ULocale
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** icu4j stands in for `android.icu` in JVM unit tests (same API and CLDR data family). */
object JvmIcuProvider : IcuProvider {
    override fun dates(locale: Locale, zone: ZoneId): IcuDates {
        val icuZone = TimeZone.getTimeZone(zone.id)
        val cache = HashMap<String, DateFormat>()
        return IcuDates { skeleton, ms ->
            cache.getOrPut(skeleton) { DateFormat.getInstanceForSkeleton(skeleton, ULocale.forLocale(locale)).also { it.timeZone = icuZone } }.format(Date(ms))
        }
    }

    override fun collator(locale: Locale): Comparator<String> {
        val c = Collator.getInstance(ULocale.forLocale(locale))
        return Comparator { a, b -> c.compare(a, b) }
    }
}

class DateTextGoldenJvmTest : DateTextGoldenBase(JvmIcuProvider)
class ContactSearchGoldenJvmTest : ContactSearchGoldenBase(JvmIcuProvider)
