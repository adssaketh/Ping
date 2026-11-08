package com.ping.sms.platform

import android.content.Context
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

/**
 * "SIM 1" / "SIM 2" for the SIM a conversation's last incoming message arrived on (the capsule in the details sheet).
 * Uses only calls that need no permission: the modem count (API 30) tells whether the phone has two SIM slots, and the static
 * `SubscriptionManager.getSlotIndex` maps a subscription id to its slot. NOT verified on a dual-SIM phone yet.
 */
class SimLabels(private val context: Context) {
    fun label(subscriptionId: Int?): String? {
        if (subscriptionId == null || subscriptionId < 0) return null
        return try {
            val modems = (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.activeModemCount ?: 1
            if (modems < 2) return null
            format(SubscriptionManager.getSlotIndex(subscriptionId), modems)
        } catch (e: Exception) { null }
    }

    companion object {
        /** Slot index (0-based) to the capsule text; unknown slots (-1) show nothing. */
        fun format(slotIndex: Int, modems: Int): String? = if (modems >= 2 && slotIndex >= 0) "SIM ${slotIndex + 1}" else null
    }
}
