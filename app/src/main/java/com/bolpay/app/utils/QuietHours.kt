package com.bolpay.app.utils

import java.util.Calendar
import java.util.Locale

/**
 * Overnight-safe quiet hours schedule helper.
 * Payments are still logged to local history during quiet hours, just without sound.
 */
object QuietHours {

    fun isActiveNow(
        enabled: Boolean,
        startMin: Int,
        endMin: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!enabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val s = startMin.coerceIn(0, 1439)
        val e = endMin.coerceIn(0, 1439)
        if (s == e) return false
        return if (s < e) {
            nowMin in s until e
        } else {
            // Overnight range (e.g., 22:30 -> 07:00)
            nowMin >= s || nowMin < e
        }
    }

    fun formatMinutes(minutesSinceMidnight: Int): String {
        val m = minutesSinceMidnight.coerceIn(0, 1439)
        val h24 = m / 60
        val min = m % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", h12, min, amPm)
    }
}
