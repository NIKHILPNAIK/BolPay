package com.bolpay.app

import com.bolpay.app.service.NotificationParser
import com.bolpay.app.service.ParseResult
import com.bolpay.app.utils.DuplicateFilter
import com.bolpay.app.utils.QuietHours
import com.bolpay.app.utils.SpeechFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Comprehensive test suite covering:
 * - Every major Indian UPI, bank & SMS notification format
 * - Unicode spaces, decimal paisa, 4–6 digit comma-formatted amounts
 * - Debit / OTP / promo / failed transaction rejection vs real credit SMS containing OTP footer
 * - Sender-aware cross-app deduplication
 * - Rapid-fire 50-payment burst stress test (zero dropped valid payments)
 * - Overnight Quiet Hours & SpeechFormatter phonetic phrasing
 */
class PaymentPipelineStressTest {

    private fun parse(
        pkg: String,
        vararg texts: String,
        sender: String? = null,
        eventId: String? = null,
        filter: DuplicateFilter = DuplicateFilter()
    ): ParseResult = NotificationParser.parseWithReason(
        packageName = pkg,
        texts = texts.toList(),
        duplicateFilter = filter,
        explicitSender = sender,
        eventId = eventId
    )

    @Test
    fun parsesPhonePeMessagingStyle() {
        val r = parse("com.phonepe.app", "sent ₹1 to you.", sender = "Rahul Sharma", eventId = "pp|1")
        assertTrue("Expected success, got $r", r is ParseResult.Success)
        val p = (r as ParseResult.Success).payment
        assertEquals("₹1", p.amount)
        assertEquals("PhonePe", p.appName)
        assertEquals("Rahul Sharma", p.senderName)
    }

    @Test
    fun parsesPhonePeTrailingCurrencySingularRupeeAndZeroWidthChars() {
        val cases = listOf(
            "500 rupees received from Ananya" to "₹500",
            "100 Rs. credited to your account" to "₹100",
            "Re. 1 received from Kiran" to "₹1",
            "Payment of ₹\u200B250\u200C received successfully" to "₹250",
            "Money received" + " " + "₹\u202F1,200.50 from Rohan" to "₹1200.50",
            "Payment of ₹75 successful from Meera" to "₹75",
            "Paid ₹300 to you by Vikram" to "₹300"
        )
        for ((text, expected) in cases) {
            val r = parse("com.phonepe.app", text)
            assertTrue("Expected success for '$text', got $r", r is ParseResult.Success)
            assertEquals(expected, (r as ParseResult.Success).payment.amount)
        }
    }

    @Test
    fun detectsAndroidSensitiveNotificationRedactionExplicitly() {
        val r = parse("com.phonepe.app", "PhonePe", "Sensitive notification content hidden")
        assertTrue("Expected Ignored for redacted notification", r is ParseResult.Ignored)
        val reason = (r as ParseResult.Ignored).reason
        assertTrue("Expected explicit HIDDEN BY ANDROID reason, got: $reason", reason.contains("HIDDEN BY ANDROID"))
        assertTrue(NotificationParser.isSensitiveRedacted(listOf("PhonePe", "Sensitive notification content hidden")))
    }

    @Test
    fun parsesGooglePayAndPaytmAndBhimAndAmazon() {
        val cases = listOf(
            Triple("com.google.android.apps.nbu.paisa.user", "Ananya paid you ₹500", "₹500"),
            Triple("com.google.android.apps.nbu.paisa.merchant", "Received ₹1,250.50 from Rohan", "₹1250.50"),
            Triple("net.one97.paytm", "Received Rs. 2,400 from Kiran", "₹2400"),
            Triple("com.paytm.business", "You got ₹75 on Paytm", "₹75"),
            Triple("in.org.npci.upiapp", "₹300 credited to your account from Priya", "₹300"),
            Triple("in.amazon.mShop.android.shopping", "Money received ₹1,000.00 from Vikram", "₹1000.00"),
            Triple("money.super.payments", "Received a payment of ₹250 from Neha", "₹250"),
            Triple("com.bharatpe.app", "Payment received ₹10,500", "₹10500"),
            Triple("com.myairtelapp", "INR 499 credited to your account", "₹499")
        )
        for ((pkg, text, expected) in cases) {
            val r = parse(pkg, text)
            assertTrue("Failed for $pkg ($text): $r", r is ParseResult.Success)
            assertEquals(expected, (r as ParseResult.Success).payment.amount)
        }
    }

    @Test
    fun parsesIndianBankAppsAndTranssionSms() {
        val cases = listOf(
            "com.lcode.kblmbank" to "Dear Customer, INR 1,500.00 credited to your A/c XXXX1234 via UPI.",
            "com.hdfcbank.android.now" to "Rs.2500.00 credited to a/c XX9876 on 01-01-27 by UPI from SNEHA.",
            "com.sbi.lotusintouch" to "Your A/C XX4321 credited by Rs 750.00 on 01Jan27 transfer from ARJUN",
            "com.csam.icici.bank.imobile" to "Acct XX1111 credited with INR\u00A05000.00 via UPI",
            "com.axis.mobile" to "INR 320.00 CR to your account via UPI",
            "com.msf.kbank.mobile" to "Rs.999 added to your bank account from MEERA",
            "com.transsion.smartmessage" to "Rs.1,200.00 credited to your A/c XX5511 via UPI. Do not share OTP with anyone.",
            "com.google.android.apps.messaging" to "Your bank account is credited with INR 450 via UPI. Never share OTP."
        )
        for ((pkg, msg) in cases) {
            val r = parse(pkg, msg)
            assertTrue("Should accept $pkg: $msg -> $r", r is ParseResult.Success)
        }
    }

    @Test
    fun handlesUnicodeNarrowAndNonBreakingSpaces() {
        val r1 = parse("com.phonepe.app", "sent ₹\u00A0100 to you.", sender = "Amit")
        val r2 = parse("com.phonepe.app", "sent Rs.\u202F2,345.75 to you.", sender = "Amit")
        assertEquals("₹100", (r1 as ParseResult.Success).payment.amount)
        assertEquals("₹2345.75", (r2 as ParseResult.Success).payment.amount)
    }

    @Test
    fun rejectsDebitsOtpsFailedPromosAndRequests() {
        val rejects = listOf(
            "com.phonepe.app" to "You paid ₹500 to Rahul",
            "com.phonepe.app" to "Paid ₹500 to Rahul",
            "com.phonepe.app" to "Successfully sent ₹200 to Papa",
            "com.phonepe.app" to "You sent ₹200 to Papa",
            "com.google.android.apps.nbu.paisa.user" to "Rahul requested ₹500 from you",
            "com.phonepe.app" to "Collect request of ₹100 from unknown",
            "net.one97.paytm" to "Rs 1500 debited from your A/c XX1234",
            "com.hdfcbank.android.now" to "Payment of ₹300 failed",
            "com.sbi.lotusintouch" to "Transaction declined for Rs 400",
            "com.transsion.smartmessage" to "Your OTP for login is 482910. Do not share.",
            "com.phonepe.app" to "Flat ₹50 cashback offer on next recharge!",
            "com.google.android.apps.nbu.paisa.user" to "Earn up to ₹100 reward today",
            "com.transsion.smartmessage" to "Hello friend see you at 5pm"
        )
        for ((pkg, msg) in rejects) {
            val r = parse(pkg, msg)
            assertTrue("Should reject $pkg: $msg -> $r", r is ParseResult.Ignored)
        }
    }

    @Test
    fun crossAppDedupSuppressesEchoButKeepsDifferentSenders() {
        val filter = DuplicateFilter()
        val t0 = 1_000_000L

        // Real payment #1 on PhonePe
        val r1 = filter.checkDuplicateReason("com.phonepe.app", "pp|1", "₹100", "Rahul Sharma", "e1", false, t0)
        assertNull(r1)

        // Same payment echoed by GPay 3s later -> suppressed
        val r2 = filter.checkDuplicateReason("com.google.android.apps.nbu.paisa.user", "gp|1", "₹100", "Rahul", "e2", false, t0 + 3_000)
        assertNotNull(r2)

        // Bank SMS echo with no sender 7s later -> suppressed
        val r3 = filter.checkDuplicateReason("com.transsion.smartmessage", "sms|1", "₹100.00", null, "e3", true, t0 + 7_000)
        assertNotNull(r3)

        // DIFFERENT sender paying SAME ₹100 just 4s later -> ACCEPTED!
        val r4 = filter.checkDuplicateReason("com.google.android.apps.nbu.paisa.user", "gp|2", "₹100", "Priya Patel", "e4", false, t0 + 4_000)
        assertNull(r4)
    }

    @Test
    fun rapidFireStressTest50DistinctPaymentsNeverDropped() {
        val filter = DuplicateFilter()
        val pkgs = listOf(
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping"
        )
        var accepted = 0
        for (i in 1..50) {
            val pkg = pkgs[i % pkgs.size]
            val amount = i * 10
            val sender = "Customer$i"
            val r = parse(
                pkg,
                "Received ₹$amount from $sender",
                sender = sender,
                eventId = "$pkg|$i|10000$i",
                filter = filter
            )
            assertTrue("Payment #$i dropped unexpectedly: $r", r is ParseResult.Success)
            accepted++
        }
        assertEquals(50, accepted)
    }

    @Test
    fun overnightQuietHoursWorksProperly() {
        fun timeAt(hour: Int, min: Int): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, min)
            set(Calendar.SECOND, 0)
        }.timeInMillis

        // 22:30 -> 07:00 overnight window
        assertTrue(QuietHours.isActiveNow(true, 22 * 60 + 30, 7 * 60, timeAt(23, 0)))
        assertTrue(QuietHours.isActiveNow(true, 22 * 60 + 30, 7 * 60, timeAt(2, 15)))
        assertTrue(!QuietHours.isActiveNow(true, 22 * 60 + 30, 7 * 60, timeAt(12, 0)))
        assertTrue(!QuietHours.isActiveNow(false, 22 * 60 + 30, 7 * 60, timeAt(23, 0)))
    }

    @Test
    fun speechFormatterFormatsAllTemplatesCleanly() {
        val short = SpeechFormatter.buildAnnouncementPhrase("₹500", "PhonePe", "en", "Rahul", "amount_only")
        val classic = SpeechFormatter.buildAnnouncementPhrase("₹500", "PhonePe", "en", "Rahul", "amount_app")
        val personal = SpeechFormatter.buildAnnouncementPhrase("₹500", "PhonePe", "en", "Rahul", "sender_first")
        assertTrue(short.contains("500"))
        assertTrue(classic.contains("Phone Pay"))
        assertTrue(personal.contains("Rahul"))
    }
}
