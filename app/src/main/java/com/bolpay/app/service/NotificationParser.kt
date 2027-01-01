package com.bolpay.app.service

import com.bolpay.app.utils.DuplicateFilter
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

data class ParsedPayment(
    val amount: String,
    val senderName: String?,
    val appName: String,
    val rawMessage: String,
    val isCredit: Boolean
)

sealed class ParseResult {
    data class Success(val payment: ParsedPayment) : ParseResult()
    data class Ignored(val reason: String) : ParseResult()
}

/**
 * Parses UPI payment notifications from PhonePe, Google Pay, Paytm, BHIM, Amazon Pay, and bank apps.
 * Handles Unicode spaces (NBSP), bank SMS safety footers ("do not share OTP"), MessagingStyle
 * ("sent ₹1 to you."), credit abbreviations ("CR"), and sender-aware cross-app deduplication.
 */
object NotificationParser {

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
        "money.super.payments",
        "com.mobikwik_new",
        "com.freecharge.android",
        "in.slice.android",
        "com.slice.pay",
        "com.myairtelapp",
        "com.jio.myjio",
        "com.jupiter.money",
        "com.epifi.paisa",
        "com.lcode.kblmbank",
        "com.hdfcbank.android.now",
        "com.sbi.lotusintouch",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile",
        "com.kotak.mobile.banking",
        "com.bankofbaroda.mconnect",
        "com.canarabank.mobility",
        "com.pnb.one",
        "com.unionbank.ecommerce.mobile.android",
        "com.indusind.mobile",
        "com.yesbank.yesmobile",
        "com.fedmobile",
        "com.idfcfirstbank.optimus",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.transsion.smartmessage",
        "com.samsung.android.messaging",
        "com.oneplus.mms",
        "com.miui.sms",
        "com.coloros.mms"
    )

    private val smsPackages = setOf(
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.transsion.smartmessage",
        "com.samsung.android.messaging",
        "com.oneplus.mms",
        "com.miui.sms",
        "com.coloros.mms"
    )

    private val creditPhrases = listOf(
        "sent you",
        "paid you",
        "paid to you",
        "paid to your",
        "paid by",
        "received",
        "credited",
        "money received",
        "payment received",
        "received a payment",
        "deposited",
        "received from",
        "got paid",
        "you got",
        "transferred to you",
        "has sent you",
        "just sent you",
        "in your account",
        "into your account",
        "added to your bank",
        "cr to your",
        "amt cr"
    )

    private val creditRegexes = listOf(
        Pattern.compile("\\b(?:sent|paid|transferred)\\b.+?\\bto\\s+(?:you|your\\s+(?:account|a/c|bank|wallet))\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bcr\\.?\\s+(?:by|to|with|rs|inr|₹)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("(?:₹|rs\\.?|inr)[\\s\\u00A0\\u2007\\u202F]*[0-9,.]+\\s+cr\\b", Pattern.CASE_INSENSITIVE)
    )

    /** Unambiguous transaction failures/debits — always reject */
    private val alwaysRejectPhrases = listOf(
        "debited",
        "you sent",
        "you paid",
        "withdrawn",
        "declined",
        "failed",
        "unsuccessful",
        "collect request",
        "request from"
    )

    /** Security/auth phrases — only reject when there is NO incoming credit signal */
    private val nonPaymentSecurityPhrases = listOf(
        "otp",
        "one time password",
        "login",
        "password",
        "transaction limit"
    )

    private val strictRejectRegexes = listOf(
        Pattern.compile("\\brequested[\\s\\u00A0\\u2007\\u202F]+(?:₹|rs\\.?|inr|rupees?)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bpaid[\\s\\u00A0\\u2007\\u202F]+(?:₹|rs\\.?|inr)[\\s\\u00A0\\u2007\\u202F]*[0-9,.]+[\\s\\u00A0]+to[\\s\\u00A0]+(?!you\\b|your\\b)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bsent[\\s\\u00A0\\u2007\\u202F]+(?:₹|rs\\.?|inr)[\\s\\u00A0\\u2007\\u202F]*[0-9,.]+[\\s\\u00A0]+to[\\s\\u00A0]+(?!you\\b|your\\b)", Pattern.CASE_INSENSITIVE)
    )

    private val promoKeywords = listOf(
        "offer", "cashback", "promo", "reward", "coupon", "discount", "win up to", "flat ₹", "upto ₹", "up to ₹"
    )

    /**
     * Handles regular spaces AND Unicode NBSP/narrow spaces (\u00A0, \u2007, \u202F)
     * that UPI/bank apps commonly insert after "₹" or "Rs.".
     */
    private val amountPattern = Pattern.compile(
        "(?:₹|Rs\\.?|INR|rupees?)[\\s\\u00A0\\u2007\\u202F]*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    fun parseWithReason(
        packageName: String,
        texts: List<String>,
        duplicateFilter: DuplicateFilter,
        explicitSender: String? = null,
        eventId: String? = null
    ): ParseResult {
        val combinedText = texts.joinToString(" ")
            .replace('\u00A0', ' ')
            .replace('\u2007', ' ')
            .replace('\u202F', ' ')
            .trim()
        if (combinedText.isEmpty()) return ParseResult.Ignored("empty text")

        val normalized = combinedText.lowercase(Locale.ROOT)
        val hasCreditSignal = creditPhrases.any { normalized.contains(it) } ||
            creditRegexes.any { it.matcher(combinedText).find() }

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

        // 1. Always reject unambiguous debits/failures/requests
        val matchedAlwaysReject = alwaysRejectPhrases.firstOrNull { normalized.contains(it) }
        if (matchedAlwaysReject != null) {
            return ParseResult.Ignored("matched reject phrase: '$matchedAlwaysReject'")
        }
        if (strictRejectRegexes.any { it.matcher(combinedText).find() }) {
            return ParseResult.Ignored("matched outgoing payment/request regex")
        }

        // 2. Reject OTP/login/security alerts ONLY when there is no credit signal
        // (so real bank credit SMS saying "Credited Rs 500. Do not share OTP." still passes!)
        if (!hasCreditSignal) {
            val matchedSecurity = nonPaymentSecurityPhrases.firstOrNull { normalized.contains(it) }
            if (matchedSecurity != null) {
                return ParseResult.Ignored("matched security phrase without credit signal: '$matchedSecurity'")
            }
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

        // 4. Resolve sender BEFORE dedup so cross-app dedup can compare sender names
        val senderName = explicitSender?.trim()?.takeIf { it.isNotEmpty() }?.take(32)
            ?: extractSenderName(combinedText)

        // 5. Deduplicate (exact eventId + sender-aware cross-app echo suppression)
        val dedupeKey = "$packageName|$normalized|$amountRaw"
        val dupReason = duplicateFilter.checkDuplicateReason(
            packageName = packageName,
            key = dedupeKey,
            rawAmount = amountRaw,
            senderName = senderName,
            eventId = eventId,
            isSms = packageName in smsPackages
        )
        if (dupReason != null) {
            return ParseResult.Ignored(dupReason)
        }

        return ParseResult.Success(
            ParsedPayment(
                amount = "₹$amountRaw",
                senderName = senderName,
                appName = friendlyAppName(packageName),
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
        "money.super.payments" -> "Super.money"
        "com.mobikwik_new" -> "MobiKwik"
        "com.freecharge.android" -> "Freecharge"
        "in.slice.android", "com.slice.pay" -> "Slice"
        "com.myairtelapp" -> "Airtel Pay"
        "com.jio.myjio" -> "JioPay"
        "com.jupiter.money" -> "Jupiter"
        "com.epifi.paisa" -> "Fi Money"
        "com.lcode.kblmbank" -> "Karnataka Bank"
        "com.hdfcbank.android.now" -> "HDFC Bank"
        "com.sbi.lotusintouch" -> "SBI"
        "com.csam.icici.bank.imobile" -> "ICICI Bank"
        "com.axis.mobile" -> "Axis Bank"
        "com.msf.kbank.mobile", "com.kotak.mobile.banking" -> "Kotak Bank"
        "com.bankofbaroda.mconnect" -> "Bank of Baroda"
        "com.canarabank.mobility" -> "Canara Bank"
        "com.pnb.one" -> "PNB"
        "com.unionbank.ecommerce.mobile.android" -> "Union Bank"
        "com.indusind.mobile" -> "IndusInd Bank"
        "com.yesbank.yesmobile" -> "YES Bank"
        "com.fedmobile" -> "Federal Bank"
        "com.idfcfirstbank.optimus" -> "IDFC FIRST"
        "com.google.android.apps.messaging", "com.android.mms",
        "com.transsion.smartmessage", "com.samsung.android.messaging",
        "com.oneplus.mms", "com.miui.sms", "com.coloros.mms" -> "Bank SMS"
        else -> packageName
    }

    private fun extractSenderName(text: String): String? {
        val patterns = listOf(
            Pattern.compile("^([A-Za-z][A-Za-z .'-]{1,30}?)\\s+(?:has\\s+|just\\s+)?(?:sent|paid)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("from\\s+([A-Za-z][A-Za-z0-9 .'-]{1,30}?)(?:\\s+(?:₹|Rs\\.?|INR|on|via|to|at|ref|upi)|\\s*[.,]|\\s*$)", Pattern.CASE_INSENSITIVE),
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
