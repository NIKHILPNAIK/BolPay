package com.bolpay.app.utils

import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

data class VoiceOption(
    val id: String,
    val label: String,
    val isHd: Boolean,
    val quality: Int
)

/**
 * Selects the clearest available Google TTS voice model across all 6 supported Indian languages.
 */
object TtsVoiceSelector {

    val SPEECH_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun listVoicesForLocale(tts: TextToSpeech?, langCode: String): List<VoiceOption> {
        val engine = tts ?: return emptyList()
        val langOpt = SpeechFormatter.languageOption(langCode)
        val targetLocale = Locale.forLanguageTag(langOpt.localeTag)

        val candidates = runCatching {
            engine.voices
                ?.filter { voice ->
                    voice.locale.language.equals(targetLocale.language, ignoreCase = true) &&
                        voice.locale.country.equals(targetLocale.country, ignoreCase = true) &&
                        voice.features?.contains("notInstalled") != true
                }
                ?.sortedWith(
                    compareByDescending<Voice> { it.isNetworkConnectionRequired }
                        .thenByDescending { it.quality }
                        .thenBy { it.name }
                )
                ?: emptyList()
        }.getOrDefault(emptyList())

        return candidates.mapIndexed { idx, voice ->
            val isHd = voice.isNetworkConnectionRequired || voice.quality >= Voice.QUALITY_HIGH
            val shortTag = voice.name
                .substringAfter("-x-", missingDelimiterValue = "")
                .substringBefore("-")
                .uppercase(Locale.ROOT)
                .take(4)
            val baseLabel = "${langOpt.englishName} ${idx + 1}" +
                if (shortTag.isNotEmpty()) " ($shortTag)" else ""
            val qualityBadge = when {
                voice.isNetworkConnectionRequired -> "HD Online"
                voice.quality >= Voice.QUALITY_HIGH -> "HD Offline"
                else -> "Offline"
            }
            VoiceOption(
                id = voice.name,
                label = "$baseLabel · $qualityBadge",
                isHd = isHd,
                quality = voice.quality
            )
        }
    }

    fun configure(
        tts: TextToSpeech,
        langCode: String,
        speechRate: Float,
        preferredVoiceName: String = "",
        preferHdVoice: Boolean = true,
        forceOffline: Boolean = false
    ): Int {
        tts.setAudioAttributes(SPEECH_AUDIO_ATTRIBUTES)
        tts.setSpeechRate(speechRate.coerceIn(0.6f, 1.4f))
        tts.setPitch(0.98f)

        val targetLocale = Locale.forLanguageTag(SpeechFormatter.languageOption(langCode).localeTag)
        val result = tts.setLanguage(targetLocale)

        val voices = runCatching {
            tts.voices?.filter { voice ->
                voice.locale.language.equals(targetLocale.language, ignoreCase = true) &&
                    voice.locale.country.equals(targetLocale.country, ignoreCase = true) &&
                    voice.features?.contains("notInstalled") != true &&
                    (!forceOffline || !voice.isNetworkConnectionRequired)
            }
        }.getOrNull().orEmpty()

        val explicit = if (!forceOffline && preferredVoiceName.isNotBlank()) {
            voices.firstOrNull { it.name == preferredVoiceName }
        } else null

        val useNetwork = preferHdVoice && !forceOffline
        val chosen = explicit ?: voices.maxByOrNull { voice ->
            var score = voice.quality
            if (useNetwork && voice.isNetworkConnectionRequired) score += 250
            if (!useNetwork && !voice.isNetworkConnectionRequired) score += 250
            if (voice.name.contains("local", ignoreCase = true)) score += 10
            score
        }

        if (chosen != null) {
            runCatching { tts.voice = chosen }
        }

        return result
    }
}
