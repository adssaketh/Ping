package com.ping.sms.platform

import android.icu.text.Collator
import android.icu.text.DateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import com.ping.sms.domain.IcuDates
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** [IcuDates] on the phone's own ICU (Android 7+ `android.icu`): same locale data the WebView used. */
class AndroidIcuDates(private val locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()) : IcuDates {
    private val icuZone = TimeZone.getTimeZone(zone.id)
    private val cache = HashMap<String, DateFormat>()

    @Synchronized
    override fun format(skeleton: String, epochMs: Long): String =
        cache.getOrPut(skeleton) {
            DateFormat.getInstanceForSkeleton(skeleton, ULocale.forLocale(locale)).also { it.timeZone = icuZone }
        }.format(Date(epochMs))
}

/** What JavaScript's `a.localeCompare(b)` does in the old app: ICU collation for the phone's locale. */
fun androidCollator(locale: Locale = Locale.getDefault()): Comparator<String> {
    val c = Collator.getInstance(ULocale.forLocale(locale))
    return Comparator { a, b -> synchronized(c) { c.compare(a, b) } }
}
