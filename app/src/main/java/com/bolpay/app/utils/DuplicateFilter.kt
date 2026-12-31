package com.bolpay.app.utils

import java.util.Locale

/**
 * Prevents announcing or saving the same incoming payment multiple times:
 * 1. Exact event deduplication (e.g. MessagingStyle message timestamps + content hash).
 * 2. Sender-aware cross-app deduplication:
 *    - When PhonePe, Google Pay, Paytm, or Bank SMS echo the SAME amount within the merge window
 *      (12s app-to-app, 20s if SMS is involved) AND the sender matches (or either side lacks a sender),
 *      suppress the echo.
 *    - When two clearly DIFFERENT senders pay the same amount within seconds (e.g. "Papa" and "Akhii"),
 *      BOTH payments are accepted.
 */
class DuplicateFilter(
    private val sameAppWindowMs: Long = 10_000,
    private val crossAppWindowMs: Long = 12_000,
    private val smsCrossWindowMs: Long = 20_000,
    private val maxEventIds: Int = 300
) {

    private data class SeenAmount(
        val packageName: String,
        val senderKey: String?,
        val timestampMs: Long,
        val isSms: Boolean
    )

    private val seenKeys = mutableMapOf<String, Long>()
    private val seenEventIds = LinkedHashSet<String>()
    private val seenAmounts = mutableMapOf<String, MutableList<SeenAmount>>()

    @Synchronized
    fun checkDuplicateReason(
        packageName: String,
        key: String,
        rawAmount: String? = null,
        senderName: String? = null,
        eventId: String? = null,
        isSms: Boolean = false,
        now: Long = System.currentTimeMillis()
    ): String? {
        val hasEventId = !eventId.isNullOrBlank()
        if (hasEventId && seenEventIds.contains(eventId)) {
            return "duplicate eventId ($eventId)"
        }

        // Evict expired entries
        seenKeys.entries.removeAll { (_, time) -> now - time > sameAppWindowMs }
        seenAmounts.entries.removeAll { (_, list) ->
            list.removeAll { now - it.timestampMs > smsCrossWindowMs }
            list.isEmpty()
        }

        // Same-package text fallback dedup (when no explicit eventId exists)
        if (!hasEventId) {
            val lastSameText = seenKeys[key]
            if (lastSameText != null && now - lastSameText <= sameAppWindowMs) {
                return "duplicate notification text within ${sameAppWindowMs / 1000}s"
            }
        }

        // Sender-aware cross-app same-amount dedup
        val amountKey = rawAmount?.let(::normalizeAmount)
        val normSender = normalizeSender(senderName)
        if (!amountKey.isNullOrEmpty()) {
            val history = seenAmounts[amountKey]
            val crossMatch = history?.firstOrNull { prev ->
                if (prev.packageName == packageName) return@firstOrNull false
                val window = if (isSms || prev.isSms) smsCrossWindowMs else crossAppWindowMs
                if (now - prev.timestampMs > window) return@firstOrNull false
                sendersMayMatch(prev.senderKey, normSender)
            }
            if (crossMatch != null) {
                if (hasEventId) recordEventId(eventId!!)
                val ageMs = now - crossMatch.timestampMs
                return "cross-app duplicate of ₹$amountKey (already handled by ${crossMatch.packageName} ${ageMs}ms ago)"
            }
        }

        if (hasEventId) {
            recordEventId(eventId!!)
        } else {
            seenKeys[key] = now
        }
        if (!amountKey.isNullOrEmpty()) {
            seenAmounts.getOrPut(amountKey) { mutableListOf() }
                .add(
                    SeenAmount(
                        packageName = packageName,
                        senderKey = normSender,
                        timestampMs = now,
                        isSms = isSms
                    )
                )
        }

        return null
    }

    fun isDuplicate(
        key: String,
        eventId: String? = null,
        now: Long = System.currentTimeMillis()
    ): Boolean = checkDuplicateReason(
        packageName = key.substringBefore("|"),
        key = key,
        rawAmount = null,
        senderName = null,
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
     * Returns true if either notification lacks a sender (e.g. Bank SMS) OR if the two
     * sender names look like the same person (e.g. "Akhii" vs "Akhilesh K").
     * Returns false for clearly different senders (e.g. "Papa" vs "Rahul").
     */
    private fun sendersMayMatch(a: String?, b: String?): Boolean {
        if (a.isNullOrEmpty() || b.isNullOrEmpty()) return true
        if (a == b) return true
        if (a.contains(b) || b.contains(a)) return true
        val prefixLen = minOf(4, a.length, b.length)
        if (prefixLen >= 3 && a.take(prefixLen) == b.take(prefixLen)) return true
        return false
    }

    private fun normalizeSender(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        return cleaned.takeIf { it.length >= 2 }
    }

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
