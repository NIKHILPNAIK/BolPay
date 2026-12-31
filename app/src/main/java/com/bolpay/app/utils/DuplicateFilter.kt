package com.bolpay.app.utils

import java.util.Locale

/**
 * Prevents announcing or saving the same incoming payment multiple times:
 * 1. Exact event deduplication (e.g. MessagingStyle message timestamps) so OS re-posts never repeat.
 * 2. Cross-app deduplication: when PhonePe, Google Pay, Paytm, or Bank SMS all notify about
 *    the SAME amount within the merge window (15s for apps, 25s if SMS is involved),
 *    only the FIRST app's notification is announced and saved.
 *    Two genuine back-to-back payments of the same amount on the SAME app with distinct
 *    event IDs are still accepted.
 */
class DuplicateFilter(
    private val sameAppWindowMs: Long = 10_000,
    private val crossAppWindowMs: Long = 15_000,
    private val smsCrossWindowMs: Long = 25_000,
    private val maxEventIds: Int = 200
) {

    private data class SeenAmount(
        val packageName: String,
        val timestampMs: Long,
        val isSms: Boolean
    )

    private val seenKeys = mutableMapOf<String, Long>()
    private val seenEventIds = LinkedHashSet<String>()
    private val seenAmounts = mutableMapOf<String, MutableList<SeenAmount>>()

    /**
     * Checks whether this notification is a duplicate (either same-app repeat or cross-app echo).
     * Returns null when accepted, or a human-readable ignore reason when suppressed.
     */
    @Synchronized
    fun checkDuplicateReason(
        packageName: String,
        key: String,
        rawAmount: String? = null,
        eventId: String? = null,
        isSms: Boolean = false,
        now: Long = System.currentTimeMillis()
    ): String? {
        // 1. Exact event ID dedup (MessagingStyle message timestamps)
        val hasEventId = !eventId.isNullOrBlank()
        if (hasEventId && seenEventIds.contains(eventId)) {
            return "duplicate eventId ($eventId)"
        }

        // 2. Evict expired entries
        seenKeys.entries.removeAll { (_, time) -> now - time > sameAppWindowMs }
        seenAmounts.entries.removeAll { (_, list) ->
            list.removeAll { now - it.timestampMs > smsCrossWindowMs }
            list.isEmpty()
        }

        // 3. Same-package text fallback dedup (when no explicit eventId exists)
        if (!hasEventId) {
            val lastSameText = seenKeys[key]
            if (lastSameText != null && now - lastSameText <= sameAppWindowMs) {
                return "duplicate notification text within ${sameAppWindowMs / 1000}s"
            }
        }

        // 4. Cross-app same-amount dedup (PhonePe + GPay + Paytm + Bank SMS echo of the SAME payment)
        val amountKey = rawAmount?.let(::normalizeAmount)
        if (!amountKey.isNullOrEmpty()) {
            val history = seenAmounts[amountKey]
            val crossMatch = history?.firstOrNull { prev ->
                if (prev.packageName == packageName) return@firstOrNull false
                val window = if (isSms || prev.isSms) smsCrossWindowMs else crossAppWindowMs
                now - prev.timestampMs <= window
            }
            if (crossMatch != null) {
                // Still record eventId so future OS re-posts of this ignored notification stay ignored
                if (hasEventId) recordEventId(eventId!!)
                val ageMs = now - crossMatch.timestampMs
                return "cross-app duplicate of ₹$amountKey (already handled by ${crossMatch.packageName} ${ageMs}ms ago)"
            }
        }

        // Record as accepted
        if (hasEventId) {
            recordEventId(eventId!!)
        } else {
            seenKeys[key] = now
        }
        if (!amountKey.isNullOrEmpty()) {
            seenAmounts.getOrPut(amountKey) { mutableListOf() }
                .add(SeenAmount(packageName = packageName, timestampMs = now, isSms = isSms))
        }

        return null
    }

    /** Convenience boolean wrapper */
    fun isDuplicate(
        key: String,
        eventId: String? = null,
        now: Long = System.currentTimeMillis()
    ): Boolean = checkDuplicateReason(
        packageName = key.substringBefore("|"),
        key = key,
        rawAmount = null,
        eventId = eventId,
        isSms = false,
        now = now
    ) != null

    private fun recordEventId(eventId: String) {
        if (seenEventIds.size >= maxEventIds) {
            val oldest = seenEventIds.firstOrNull()
            if (oldest != null) seenEventIds.remove(oldest)
        }
        seenEventIds.add(eventId)
    }

    /**
     * Normalizes "₹1", "1.00", "INR 1,000.00", "500.5" into canonical numeric keys
     * ("1", "1000", "500.5") so different app formatting still matches cleanly.
     */
    private fun normalizeAmount(raw: String): String {
        val cleaned = raw
            .replace("₹", "")
            .replace(",", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .trim()
        val value = cleaned.toDoubleOrNull() ?: return cleaned
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
