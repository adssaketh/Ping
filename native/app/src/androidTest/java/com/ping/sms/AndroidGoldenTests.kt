package com.ping.sms

import com.ping.sms.domain.ContactSearchGoldenBase
import com.ping.sms.domain.DateTextGoldenBase
import com.ping.sms.domain.IcuDates
import com.ping.sms.domain.IcuProvider
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.platform.androidCollator
import java.time.ZoneId
import java.util.Locale

/** The golden tests of src/sharedTest on a real Android: ICU regex engine, `android.icu` dates and collation. */
object AndroidIcuProvider : IcuProvider {
    override fun dates(locale: Locale, zone: ZoneId): IcuDates = AndroidIcuDates(locale, zone)
    override fun collator(locale: Locale): Comparator<String> = androidCollator(locale)
}

class DateTextGoldenAndroidTest : DateTextGoldenBase(AndroidIcuProvider)
class ContactSearchGoldenAndroidTest : ContactSearchGoldenBase(AndroidIcuProvider)
