package com.bolpay.app.service

import com.bolpay.app.utils.DuplicateFilter
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Result of parsing a notification.
 */
data class ParsedPayment(
    val amount: String,          // e.g. "₹500"
    val senderName: String?,     // best-effort sender
    val appName: String,         // e.g. "PhonePe"
    val rawMessage: String,      // full notification text
    val isCredit: Boolean        // true = incoming money
)

/**
 * Result of attempting to parse a notification, with diagnostic reason when ignored.
 */
sealed class ParseResult {
    data class Success(val payment: ParsedPayment) : ParseResult()
    data class Ignored(val reason: String) : ParseResult()
}

/**
 * Parses UPI payment notifications from PhonePe, Google Pay, Paytm, BHIM, Amazon Pay, and bank apps.
 * Handles PhonePe MessagingStyle ("sent ₹1 to you."), GPay ("paid you ₹50"), bank credits, etc.
 */
object NotificationParser {

    /** Packages we watch */
    val supportedPackages = setOf(
        "com.phonepe.app",
        "com.phonepe.app.business",
        "com.google.android.apps.nbu.paisa.user",
        "com.google.android.apps.nbu.paisa.merchant",
        "net.one97.paytm",
        "com.paytm.business",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping",
        "com.bharatpe.app",
        "com.dreamplug.androidapp",
        "com.naviapp",
        "com.fampay.in",
        "com.lcode.kblmbank",
        "com.hdfcbank.android.now",
        "com.sbi.lotusintouch",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile",
        "com.google.android.apps.messaging",
        "com.android.mms"
    )

    private val smsPackages = setOf(
        "com.google.android.apps.messaging",
        "com.android.mms"
    )

    /** Strong literal phrases indicating incoming money */
    private val creditPhrases = listOf(
        "sent you",
        "paid you",
        "paid to you",
        "paid to your",
        "received",
        "credited",
        "money received",
        "payment received",
        "deposited",
        "received from",
        "got paid",
        "transferred to you",
        "has sent you",
        "just sent you"
    )

    /**
     * Regexes for incoming credit patterns where the amount sits between verb and "to you",
     * e.g. PhonePe MessagingStyle: "sent ₹1 to you." or "paid ₹500 to you."
     */
    private val creditRegexes = listOf(
        Pattern.compile("\\b(?:sent|paid|transferred)\\b.+?\\bto\\s+(?:you|your\\s+(?:account|a/c|bank|wallet))\\b", Pattern.CASE_INSENSITIVE)
    )

    /** Strictly reject failure, outgoing debit, OTP, and request alerts even if credit words appear */
    private val strictRejectPhrases = listOf(
        "debited",
        "you sent",
        "you paid",
        "withdrawn",
        "declined",
        "failed",
        "unsuccessful",
        "collect request",
        "request from",
        "otp",
        "one time password",
        "login",
        "password",
        "transaction limit"
    )

    private val strictRejectRegexes = listOf(
        Pattern.compile("\\brequested\\s+(?:₹|rs\\.?|inr|rupees?)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bpaid\\s+(?:₹|rs\\.?|inr)\\s*[0-9,.]+\\s+to\\s+(?!you\\b|your\\b)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bsent\\s+(?:₹|rs\\.?|inr)\\s*[0-9,.]+\\s+to\\s+(?!you\\b|your\\b)", Pattern.CASE_INSENSITIVE)
    )

    /** Promotional noise phrases — only reject if there's no strong credit signal */
    private val promoKeywords = listOf(
        "offer", "cashback", "promo", "reward", "coupon", "discount", "win up to", "flat ₹", "upto ₹", "up to ₹"
    )

    /**
     * Matches ₹, Rs., Rs, INR, rupees followed by an amount.
     * Note: the comma-grouped branch REQUIRES at least one comma so "₹1000" isn't truncated to "100".
     */
    private val amountPattern = Pattern.compile(
        "(?:₹|Rs\\.?|INR|rupees?)\\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Parses a payment and returns either Success or Ignored with the exact reason.
     */
    fun parseWithReason(
        packageName: String,
        texts: List<String>,
        duplicateFilter: DuplicateFilter,
        explicitSender: String? = null,
        eventId: String? = null
    ): ParseResult {
        val combinedText = texts.joinToString(" ").trim()
        if (combinedText.isEmpty()) return ParseResult.Ignored("empty text")

        val normalized = combinedText.lowercase(Locale.ROOT)
        val hasCreditSignal = creditPhrases.any { normalized.contains(it) } ||
            creditRegexes.any { it.matcher(combinedText).find() }

        // SMS apps can have lots of spam; require an explicit credit phrase AND a bank/UPI keyword.
        if (packageName in smsPackages) {
            val isBankSms = normalized.contains("upi") ||
                normalized.contains("a/c") ||
                normalized.contains("acct") ||
                normalized.contains("account") ||
                normalized.contains("bank")
            if (!hasCreditSignal || !isBankSms) {
                return ParseResult.Ignored("SMS without bank/credit signal")
            }
        }

        // 1. Reject strict debits/failures/requests/OTPs
        val matchedStrict = strictRejectPhrases.firstOrNull { normalized.contains(it) }
        if (matchedStrict != null) {
            return ParseResult.Ignored("matched reject phrase: '$matchedStrict'")
        }
        if (strictRejectRegexes.any { it.matcher(combinedText).find() }) {
            return ParseResult.Ignored("matched outgoing payment/request regex")
        }

        // 2. Require a clear incoming credit signal (and filter promo-only noise)
        if (!hasCreditSignal) {
            val matchedPromo = promoKeywords.firstOrNull { normalized.contains(it) }
            if (matchedPromo != null) {
                return ParseResult.Ignored("matched promo phrase without credit signal: '$matchedPromo'")
            }
            return ParseResult.Ignored("no incoming credit phrase found")
        }

        // 3. Extract amount
        val matcher: Matcher = amountPattern.matcher(combinedText)
        if (!matcher.find()) {
            return ParseResult.Ignored("no currency amount found")
        }
        val amountRaw = matcher.group(1)?.replace(",", "") ?: return ParseResult.Ignored("empty amount capture")

        // 4. Deduplicate (exact eventId + cross-app same-amount suppression)
        val dedupeKey = "$packageName|$normalized|$amountRaw"
        val dupReason = duplicateFilter.checkDuplicateReason(
            packageName = packageName,
            key = dedupeKey,
            rawAmount = amountRaw,
            eventId = eventId,
            isSms = packageName in smsPackages
        )
        if (dupReason != null) {
            return ParseResult.Ignored(dupReason)
        }

        // 5. Map package to friendly app name
        val appName = friendlyAppName(packageName)

        // 6. Clean sender name (prefer explicit MessagingStyle sender)
        val senderName = explicitSender?.trim()?.takeIf { it.isNotEmpty() }?.take(32)
            ?: extractSenderName(combinedText)

        return ParseResult.Success(
            ParsedPayment(
                amount = "₹$amountRaw",
                senderName = senderName,
                appName = appName,
                rawMessage = combinedText,
                isCredit = true
            )
        )
    }

    fun friendlyAppName(packageName: String): String = when (packageName) {
        "com.phonepe.app", "com.phonepe.app.business" -> "PhonePe"
        "com.google.android.apps.nbu.paisa.user", "com.google.android.apps.nbu.paisa.merchant" -> "Google Pay"
        "net.one97.paytm", "com.paytm.business" -> "Paytm"
        "in.org.npci.upiapp" -> "BHIM"
        "in.amazon.mShop.android.shopping" -> "Amazon Pay"
        "com.bharatpe.app" -> "BharatPe"
        "com.dreamplug.androidapp" -> "CRED"
        "com.naviapp" -> "Navi"
        "com.fampay.in" -> "FamPay"
        "com.lcode.kblmbank" -> "Karnataka Bank"
        "com.hdfcbank.android.now" -> "HDFC Bank"
        "com.sbi.lotusintouch" -> "SBI"
        "com.csam.icici.bank.imobile" -> "ICICI Bank"
        "com.axis.mobile" -> "Axis Bank"
        "com.msf.kbank.mobile" -> "Kotak Bank"
        "com.google.android.apps.messaging", "com.android.mms" -> "Bank SMS"
        else -> packageName
    }

    private fun extractSenderName(text: String): String? {
        val patterns = listOf(
            // "Ramesh Kumar sent you ₹100" / "Ramesh sent ₹100 to you"
            Pattern.compile("^([A-Za-z][A-Za-z .'-]{1,30}?)\\s+(?:has\\s+|just\\s+)?(?:sent|paid)\\b", Pattern.CASE_INSENSITIVE),
            // "Received ₹100 from Ramesh Kumar"
            Pattern.compile("from\\s+([A-Za-z][A-Za-z0-9 .'-]{1,30}?)(?:\\s+(?:₹|Rs\\.?|INR|on|via|to|at|ref|upi)|\\s*[.,]|\\s*$)", Pattern.CASE_INSENSITIVE),
            // "Paid by Ramesh Kumar"
            Pattern.compile("by\\s+([A-Za-z][A-Za-z0-9 .'-]{1,30}?)(?:\\s+(?:₹|Rs\\.?|INR|on|via|to|at|ref|upi)|\\s*[.,]|\\s*$)", Pattern.CASE_INSENSITIVE)
        )
        for (pattern in patterns) {
            val m = pattern.matcher(text)
            if (m.find()) {
                val candidate = m.group(1)?.trim()
                if (!candidate.isNullOrEmpty() && !candidate.equals("you", ignoreCase = true)) {
                    return candidate.take(32)
                }
            }
        }
        return null
    }
}
