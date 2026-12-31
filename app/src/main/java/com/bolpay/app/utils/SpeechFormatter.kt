package com.bolpay.app.utils

import java.text.NumberFormat
import java.util.Locale

data class LanguageOption(
    val code: String,
    val nativeLabel: String,
    val shortLabel: String,
    val englishName: String,
    val localeTag: String
)

data class PhraseTemplateOption(
    val id: String,
    val label: String
)

/**
 * Formats BolPay payment announcements across 6 Indian languages and 4 custom phrase templates
 * with phonetic app names so TTS pronounces every word cleanly.
 */
object SpeechFormatter {

    val supportedLanguages: List<LanguageOption> = listOf(
        LanguageOption("en", "English", "EN", "Indian English", "en-IN"),
        LanguageOption("kn", "ಕನ್ನಡ", "ಕನ್ನಡ", "Kannada", "kn-IN"),
        LanguageOption("hi", "हिन्दी", "हिन्दी", "Hindi", "hi-IN"),
        LanguageOption("ta", "தமிழ்", "தமிழ்", "Tamil", "ta-IN"),
        LanguageOption("te", "తెలుగు", "తెలుగు", "Telugu", "te-IN"),
        LanguageOption("ml", "മലയാളം", "മലയാളം", "Malayalam", "ml-IN")
    )

    val phraseTemplates: List<PhraseTemplateOption> = listOf(
        PhraseTemplateOption("amount_only", "Short"),
        PhraseTemplateOption("amount_app", "Classic"),
        PhraseTemplateOption("sender_first", "Personal"),
        PhraseTemplateOption("formal", "Business")
    )

    fun languageOption(code: String): LanguageOption =
        supportedLanguages.firstOrNull { it.code == code } ?: supportedLanguages.first()

    fun spokenAppName(appName: String, lang: String): String = when (lang) {
        "kn" -> when {
            appName.contains("PhonePe", true) -> "ಫೋನ್ ಪೇ"
            appName.contains("Google Pay", true) -> "ಗೂಗಲ್ ಪೇ"
            appName.contains("Paytm", true) -> "ಪೇಟಿಎಂ"
            appName.contains("BHIM", true) -> "ಭೀಮ್"
            appName.contains("Amazon", true) -> "ಅಮೆಜಾನ್ ಪೇ"
            appName.contains("BharatPe", true) -> "ಭಾರತ್ ಪೇ"
            appName.contains("SMS", true) -> "ಬ್ಯಾಂಕ್"
            else -> appName
        }
        "hi" -> when {
            appName.contains("PhonePe", true) -> "फ़ोन पे"
            appName.contains("Google Pay", true) -> "गूगल पे"
            appName.contains("Paytm", true) -> "पेटीएम"
            appName.contains("BHIM", true) -> "भीम"
            appName.contains("Amazon", true) -> "अमेज़न पे"
            appName.contains("BharatPe", true) -> "भारत पे"
            appName.contains("SMS", true) -> "बैंक"
            else -> appName
        }
        "ta" -> when {
            appName.contains("PhonePe", true) -> "போன் பே"
            appName.contains("Google Pay", true) -> "கூகுள் பே"
            appName.contains("Paytm", true) -> "பேடிஎம்"
            appName.contains("BHIM", true) -> "பீம்"
            appName.contains("Amazon", true) -> "அமேசான் பே"
            appName.contains("SMS", true) -> "வங்கி"
            else -> appName
        }
        "te" -> when {
            appName.contains("PhonePe", true) -> "ఫోన్ పే"
            appName.contains("Google Pay", true) -> "గూగుల్ పే"
            appName.contains("Paytm", true) -> "పేటీఎం"
            appName.contains("BHIM", true) -> "భీమ్"
            appName.contains("Amazon", true) -> "అమెజాన్ పే"
            appName.contains("SMS", true) -> "బ్యాంక్"
            else -> appName
        }
        "ml" -> when {
            appName.contains("PhonePe", true) -> "ഫോൺ പേ"
            appName.contains("Google Pay", true) -> "ഗൂഗിൾ പേ"
            appName.contains("Paytm", true) -> "പേടിഎം"
            appName.contains("BHIM", true) -> "ഭീം"
            appName.contains("Amazon", true) -> "ആമസോൺ പേ"
            appName.contains("SMS", true) -> "ബാങ്ക്"
            else -> appName
        }
        else -> when {
            appName.contains("PhonePe", true) -> "Phone Pay"
            appName.contains("Google Pay", true) -> "Google Pay"
            appName.contains("Paytm", true) -> "Pay T M"
            appName.contains("BHIM", true) -> "Bheem"
            appName.contains("Amazon", true) -> "Amazon Pay"
            appName.contains("BharatPe", true) -> "Bharat Pay"
            appName.contains("CRED", true) -> "Cred"
            appName.contains("SBI", true) -> "S B I"
            appName.contains("HDFC", true) -> "H D F C Bank"
            appName.contains("ICICI", true) -> "I C I C I Bank"
            appName.contains("SMS", true) -> "your bank"
            else -> appName
        }
    }

    fun spokenAmount(rawAmount: String, lang: String): String {
        val cleaned = rawAmount
            .replace("₹", "")
            .replace(",", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .trim()

        val value = cleaned.toDoubleOrNull() ?: return cleaned
        val totalPaise = Math.round(value * 100.0)
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()
        val num = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(rupees)

        return when (lang) {
            "kn" -> when {
                rupees > 0L && paise > 0 -> "$num ರೂಪಾಯಿ $paise ಪೈಸೆ"
                rupees > 0L -> "$num ರೂಪಾಯಿ"
                else -> "$paise ಪೈಸೆ"
            }
            "hi" -> when {
                rupees > 0L && paise > 0 -> "$num रुपये और $paise पैसे"
                rupees == 1L -> "1 रुपया"
                rupees > 0L -> "$num रुपये"
                else -> "$paise पैसे"
            }
            "ta" -> when {
                rupees > 0L && paise > 0 -> "$num ரூபாய் $paise பைசா"
                rupees > 0L -> "$num ரூபாய்"
                else -> "$paise பைசா"
            }
            "te" -> when {
                rupees > 0L && paise > 0 -> "$num రూపాయల $paise పైసలు"
                rupees == 1L -> "1 రూపాయి"
                rupees > 0L -> "$num రూపాయలు"
                else -> "$paise పైసలు"
            }
            "ml" -> when {
                rupees > 0L && paise > 0 -> "$num രൂപ $paise പൈസ"
                rupees > 0L -> "$num രൂപ"
                else -> "$paise പൈസ"
            }
            else -> {
                val rWord = if (rupees == 1L) "rupee" else "rupees"
                val pWord = if (paise == 1) "paisa" else "paise"
                when {
                    rupees > 0L && paise > 0 -> "$num $rWord and $paise $pWord"
                    rupees > 0L -> "$num $rWord"
                    else -> "$paise $pWord"
                }
            }
        }
    }

    fun buildAnnouncementPhrase(
        rawAmount: String,
        appName: String,
        lang: String,
        senderName: String? = null,
        templateId: String = "amount_app"
    ): String {
        val amountText = spokenAmount(rawAmount, lang)
        val appText = spokenAppName(appName, lang)
        val cleanSender = senderName
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(appName, ignoreCase = true) }

        return when (lang) {
            "kn" -> when (templateId) {
                "amount_only" -> "$amountText ಬಂದಿದೆ"
                "sender_first" -> if (cleanSender != null) "$cleanSender ಅವರಿಂದ $amountText ಬಂದಿದೆ" else "$appText ನಲ್ಲಿ $amountText ಬಂದಿದೆ"
                "formal" -> "$appText ಮೂಲಕ $amountText ಪಾವತಿ ಸ್ವೀಕರಿಸಲಾಗಿದೆ"
                else -> "$appText ನಲ್ಲಿ $amountText ಬಂದಿದೆ"
            }
            "hi" -> when (templateId) {
                "amount_only" -> "$amountText प्राप्त हुए"
                "sender_first" -> if (cleanSender != null) "$cleanSender ने $appText पर $amountText भेजे" else "$appText पर $amountText प्राप्त हुए"
                "formal" -> "$appText के माध्यम से $amountText का भुगतान प्राप्त हुआ"
                else -> "$appText पर $amountText प्राप्त हुए"
            }
            "ta" -> when (templateId) {
                "amount_only" -> "$amountText பெறப்பட்டது"
                "sender_first" -> if (cleanSender != null) "$cleanSender $appText வழியாக $amountText அனுப்பினார்" else "$appText இல் $amountText பெறப்பட்டது"
                "formal" -> "$appText மூலம் $amountText கட்டணம் பெறப்பட்டது"
                else -> "$appText இல் $amountText பெறப்பட்டது"
            }
            "te" -> when (templateId) {
                "amount_only" -> "$amountText వచ్చింది"
                "sender_first" -> if (cleanSender != null) "$cleanSender $appText లో $amountText పంపారు" else "$appText లో $amountText వచ్చింది"
                "formal" -> "$appText ద్వారా $amountText చెల్లింపు అందింది"
                else -> "$appText లో $amountText వచ్చింది"
            }
            "ml" -> when (templateId) {
                "amount_only" -> "$amountText ലഭിച്ചു"
                "sender_first" -> if (cleanSender != null) "$cleanSender $appText വഴി $amountText അയച്ചു" else "$appText ഇൽ $amountText ലഭിച്ചു"
                "formal" -> "$appText വഴി $amountText പേയ്‌മെന്റ് ലഭിച്ചു"
                else -> "$appText ഇൽ $amountText ലഭിച്ചു"
            }
            else -> when (templateId) {
                "amount_only" -> "$amountText received"
                "sender_first" -> if (cleanSender != null) "$cleanSender sent $amountText on $appText" else "$amountText received on $appText"
                "formal" -> "Payment of $amountText received via $appText"
                else -> "$amountText received on $appText"
            }
        }
    }
}
