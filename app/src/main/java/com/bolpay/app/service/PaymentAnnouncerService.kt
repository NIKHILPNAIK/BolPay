package com.bolpay.app.service

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.bolpay.app.R
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bolpay.app.data.local.AppDatabase
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.data.prefs.AppPrefsKeys
import com.bolpay.app.data.prefs.dataStore
import com.bolpay.app.utils.ChimeManager
import com.bolpay.app.utils.DuplicateFilter
import com.bolpay.app.utils.SpeechFormatter
import com.bolpay.app.utils.TtsVoiceSelector
import com.bolpay.app.widget.BolPayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private data class ExtractedNotification(
    val texts: List<String>,
    val sender: String?,
    val eventId: String?
)

/**
 * NotificationListenerService that:
 * 1. Watches UPI payment & bank app notifications (including MessagingStyle updates like PhonePe).
 * 2. Parses incoming credit amounts reliably (e.g. "sent ₹1 to you.", "received ₹500", "credited").
 * 3. Always saves detected payments to Room history (local only).
 * 4. Plays an optional chime and speaks cleanly formatted announcements via TTS.
 */
class PaymentAnnouncerService : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingPhrase: String? = null
    private lateinit var audioManager: AudioManager
    private var chimePlayer: MediaPlayer? = null
    private lateinit var duplicateFilter: DuplicateFilter
    private lateinit var db: AppDatabase

    @Volatile private var currentLang = "en"
    @Volatile private var maxAnnounceAmount = "2000"
    @Volatile private var thresholdEnabled = true
    @Volatile private var speechRate = 0.90f
    @Volatile private var chimeEnabled = true
    @Volatile private var chimeSound = "default"
    @Volatile private var customChimePath = ""
    @Volatile private var phraseTemplate = "amount_app"
    @Volatile private var loudBoost = false
    @Volatile private var announcementsPaused = false
    @Volatile private var voiceNameForLang = ""
    @Volatile private var preferHdVoice = true

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingSpeakRunnable: Runnable? = null
    private var savedPreviousVolume: Int? = null
    private var chimeEnhancer: LoudnessEnhancer? = null
    private var globalEnhancer: LoudnessEnhancer? = null
    private var restoreBoostRunnable: Runnable? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener {
        // No-op; transient focus is only needed during the announcement.
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "PaymentAnnouncerService created")
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        duplicateFilter = DuplicateFilter()
        db = AppDatabase.getDatabase(applicationContext)

        tts = TextToSpeech(applicationContext, this)
        initChimePlayer(useCustom = false, customPath = "")
        observePrefs()
    }

    private fun initChimePlayer(useCustom: Boolean, customPath: String) {
        try {
            chimeEnhancer?.release()
        } catch (_: Exception) {
        }
        chimeEnhancer = null
        try {
            globalEnhancer?.release()
        } catch (_: Exception) {
        }
        globalEnhancer = null
        restoreVolumeAndBoost()

        try {
            chimePlayer?.release()
        } catch (_: Exception) {
        }
        chimePlayer = ChimeManager.createPlayer(applicationContext, useCustom, customPath)
        if (chimePlayer == null) {
            Log.w(TAG, "Chime player could not be loaded (useCustom=$useCustom)")
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "NotificationListener connected and ready")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "NotificationListener disconnected")
    }

    private fun observePrefs() {
        serviceScope.launch {
            applicationContext.dataStore.data.collectLatest { data ->
                val newLang = data[AppPrefsKeys.LANGUAGE_KEY] ?: "en"
                val newRate = data[AppPrefsKeys.SPEECH_RATE_KEY] ?: 0.90f
                val newChime = data[AppPrefsKeys.CHIME_SOUND_KEY] ?: "default"
                val newCustomPath = data[AppPrefsKeys.CUSTOM_CHIME_PATH_KEY] ?: ""
                val newVoice = data[stringPreferencesKey("${AppPrefsKeys.VOICE_NAME_PREFIX}$newLang")] ?: ""
                val newPreferHd = data[AppPrefsKeys.PREFER_HD_VOICE_KEY] ?: true
                val voiceChanged = (newLang != currentLang) ||
                    (newRate != speechRate) ||
                    (newVoice != voiceNameForLang) ||
                    (newPreferHd != preferHdVoice)
                val chimeChanged = (newChime != chimeSound) || (newCustomPath != customChimePath)

                currentLang = newLang
                maxAnnounceAmount = data[AppPrefsKeys.MAX_AMOUNT_KEY] ?: "2000"
                thresholdEnabled = data[AppPrefsKeys.THRESHOLD_ENABLED_KEY] ?: true
                speechRate = newRate
                chimeEnabled = data[AppPrefsKeys.CHIME_ENABLED_KEY] ?: true
                chimeSound = newChime
                customChimePath = newCustomPath
                phraseTemplate = data[AppPrefsKeys.PHRASE_TEMPLATE_KEY] ?: "amount_app"
                loudBoost = data[AppPrefsKeys.LOUD_BOOST_KEY] ?: false
                announcementsPaused = data[AppPrefsKeys.PAUSED_KEY] ?: false
                voiceNameForLang = newVoice
                preferHdVoice = newPreferHd

                Log.i(
                    TAG,
                    "Prefs synced: lang=$currentLang, template=$phraseTemplate, chime=$chimeSound($chimeEnabled), " +
                        "rate=$speechRate, boost=$loudBoost, hd=$preferHdVoice, paused=$announcementsPaused, max=$maxAnnounceAmount"
                )
                if (chimeChanged) {
                    val useCustom = newChime == "custom" && newCustomPath.isNotBlank()
                    mainHandler.post { initChimePlayer(useCustom, newCustomPath) }
                }
                if (voiceChanged && isTtsReady) {
                    mainHandler.post { applyTtsConfig() }
                }
                BolPayWidgetProvider.refreshAll(applicationContext)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        restoreVolumeAndBoost()
                        releaseAudioFocus()
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        restoreVolumeAndBoost()
                        releaseAudioFocus()
                    }
                }
            })
            applyTtsConfig()
            Log.i(TAG, "TTS initialized successfully (rate=$speechRate, voice=${tts?.voice?.name})")
            pendingPhrase?.let { phrase ->
                pendingPhrase = null
                speakNow(phrase)
            }
        } else {
            Log.e(TAG, "TTS initialization failed with status=$status")
        }
    }

    private fun applyTtsConfig() {
        val engine = tts ?: return
        val result = TtsVoiceSelector.configure(
            tts = engine,
            langCode = currentLang,
            speechRate = speechRate,
            preferredVoiceName = voiceNameForLang,
            preferHdVoice = preferHdVoice
        )
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "TTS language not installed: $currentLang (result=$result)")
        } else {
            Log.i(TAG, "Active voice: ${engine.voice?.name} (hd=$preferHdVoice)")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val packageName = sbn?.packageName ?: return
        if (packageName !in NotificationParser.supportedPackages) return

        val notification = sbn.notification ?: return
        val extracted = extractNotification(packageName, notification)
        Log.i(TAG, "Notif [$packageName] sender=${extracted.sender} eventId=${extracted.eventId} texts=${extracted.texts}")

        if (extracted.texts.isEmpty()) {
            Log.w(TAG, "Ignored $packageName: notification text was empty")
            return
        }

        val result = NotificationParser.parseWithReason(
            packageName = packageName,
            texts = extracted.texts,
            duplicateFilter = duplicateFilter,
            explicitSender = extracted.sender,
            eventId = extracted.eventId
        )
        val parsed = when (result) {
            is ParseResult.Success -> result.payment
            is ParseResult.Ignored -> {
                Log.i(TAG, "Ignored $packageName: ${result.reason}")
                return
            }
        }

        Log.i(TAG, "Parsed payment: ${parsed.amount} on ${parsed.appName} (sender=${parsed.senderName})")

        // Always persist detected payments to Room history so the user never misses a record
        saveToDb(parsed)

        if (announcementsPaused) {
            Log.i(TAG, "Saved silently (announcements paused): ${parsed.amount}")
            return
        }

        // Amount ceiling gate (controls voice/chime announcement only)
        if (thresholdEnabled) {
            val amountValue = parsed.amount
                .replace("₹", "")
                .replace(",", "")
                .trim()
                .toDoubleOrNull() ?: 0.0
            val limit = maxAnnounceAmount.toDoubleOrNull() ?: 2000.0
            if (amountValue > limit) {
                Log.i(TAG, "Saved silently (above limit): ${parsed.amount} > ₹$maxAnnounceAmount")
                return
            }
        }

        announce(parsed)
    }

    private fun extractNotification(packageName: String, notification: Notification): ExtractedNotification {
        val extras: Bundle? = notification.extras

        // Prefer the LATEST message inside MessagingStyle (e.g. PhonePe stacks multiple messages).
        if (extras != null) {
            @Suppress("DEPRECATION")
            val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (!messages.isNullOrEmpty()) {
                val bundles = messages.filterIsInstance<Bundle>()
                val latest = bundles.maxByOrNull { it.getLong("time", 0L) } ?: bundles.lastOrNull()
                if (latest != null) {
                    val msgText = latest.getCharSequence("text")?.toString()?.trim().orEmpty()
                    val msgSender = latest.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    val msgTime = latest.getLong("time", 0L)
                    if (msgText.isNotEmpty()) {
                        val eventId = if (msgTime > 0L) "$packageName|$msgSender|$msgTime" else null
                        return ExtractedNotification(
                            texts = listOf(msgText),
                            sender = msgSender,
                            eventId = eventId
                        )
                    }
                }
            }
        }

        val parts = mutableListOf<String>()
        if (extras != null) {
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.let { parts.add(it) }
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.let { parts.add(it) }
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let { parts.add(it) }
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let { parts.add(it) }
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let { parts.add(it) }
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { line ->
                line?.toString()?.let { parts.add(it) }
            }
        }
        notification.tickerText?.toString()?.let { parts.add(it) }

        return ExtractedNotification(
            texts = parts.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            sender = null,
            eventId = null
        )
    }

    private fun announce(parsed: ParsedPayment) {
        val phrase = SpeechFormatter.buildAnnouncementPhrase(
            rawAmount = parsed.amount,
            appName = parsed.appName,
            lang = currentLang,
            senderName = parsed.senderName,
            templateId = phraseTemplate
        )

        requestAudioFocus()
        cancelPendingSpeak()
        applyLoudBoostIfEnabled()

        if (chimeEnabled && chimePlayer != null) {
            playChimeThenSpeak(phrase)
        } else {
            triggerSpeak(phrase)
        }
    }

    private fun applyLoudBoostIfEnabled() {
        restoreBoostRunnable?.let { mainHandler.removeCallbacks(it) }
        if (!loudBoost) return

        // 1. Temporarily push STREAM_MUSIC to MAX (saving previous volume to restore after speech)
        if (savedPreviousVolume == null) {
            savedPreviousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)
        }

        // 2. Apply +9 dB perceived LoudnessEnhancer gain on chime session (+ best-effort global session 0)
        chimePlayer?.audioSessionId?.let { sessionId ->
            runCatching {
                chimeEnhancer?.release()
                chimeEnhancer = LoudnessEnhancer(sessionId).apply {
                    setTargetGain(900)
                    enabled = true
                }
            }
        }
        runCatching {
            if (globalEnhancer == null) {
                globalEnhancer = LoudnessEnhancer(0)
            }
            globalEnhancer?.setTargetGain(900)
            globalEnhancer?.enabled = true
        }

        // Safety fallback restore in case utterance callback never fires
        val restore = Runnable { restoreVolumeAndBoost() }
        restoreBoostRunnable = restore
        mainHandler.postDelayed(restore, 8_000)
    }

    private fun restoreVolumeAndBoost() {
        restoreBoostRunnable?.let { mainHandler.removeCallbacks(it) }
        restoreBoostRunnable = null
        runCatching { chimeEnhancer?.enabled = false }
        runCatching { globalEnhancer?.enabled = false }
        savedPreviousVolume?.let { prev ->
            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0) }
            savedPreviousVolume = null
        }
    }

    private fun playChimeThenSpeak(phrase: String) {
        var spoke = false
        val speakOnce = {
            if (!spoke) {
                spoke = true
                cancelPendingSpeak()
                triggerSpeak(phrase)
            }
        }

        try {
            val player = chimePlayer ?: run {
                speakOnce()
                return
            }
            if (player.isPlaying) {
                player.pause()
            }
            player.setOnCompletionListener {
                mainHandler.postDelayed({ speakOnce() }, 120)
            }
            player.seekTo(0)
            player.start()

            // Fallback in case completion listener doesn't fire
            val fallback = Runnable { speakOnce() }
            pendingSpeakRunnable = fallback
            mainHandler.postDelayed(fallback, 1800)
        } catch (e: Exception) {
            Log.e(TAG, "Chime play error", e)
            speakOnce()
        }
    }

    private fun triggerSpeak(phrase: String) {
        if (isTtsReady) {
            speakNow(phrase)
        } else {
            Log.w(TAG, "TTS not ready yet; queueing phrase")
            pendingPhrase = phrase
            if (tts == null) {
                tts = TextToSpeech(applicationContext, this)
            }
        }
    }

    private fun speakNow(phrase: String) {
        applyTtsConfig()
        val status = tts?.speak(phrase, TextToSpeech.QUEUE_ADD, null, "BolPay-${System.currentTimeMillis()}")
        Log.i(TAG, "TTS speak('$phrase', rate=$speechRate) -> status=$status")
    }

    private fun cancelPendingSpeak() {
        pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSpeakRunnable = null
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(TtsVoiceSelector.SPEECH_AUDIO_ATTRIBUTES)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun releaseAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusChangeListener)
        }
    }

    private fun saveToDb(parsed: ParsedPayment) {
        serviceScope.launch {
            try {
                db.paymentDao().insert(
                    PaymentEntity(
                        amount = parsed.amount,
                        senderName = parsed.senderName,
                        appName = parsed.appName,
                        timestamp = System.currentTimeMillis(),
                        rawMessage = parsed.rawMessage
                    )
                )
                Log.i(TAG, "Saved payment to DB: ${parsed.amount} on ${parsed.appName} (sender=${parsed.senderName})")
                BolPayWidgetProvider.refreshAll(applicationContext)
            } catch (e: Exception) {
                Log.e(TAG, "DB insert error", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "PaymentAnnouncerService destroyed")
        cancelPendingSpeak()
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isTtsReady = false
        pendingPhrase = null

        try {
            chimeEnhancer?.release()
        } catch (_: Exception) {
        }
        chimeEnhancer = null
        try {
            globalEnhancer?.release()
        } catch (_: Exception) {
        }
        globalEnhancer = null
        restoreVolumeAndBoost()

        try {
            chimePlayer?.release()
        } catch (_: Exception) {
        }
        chimePlayer = null
        releaseAudioFocus()
    }

    companion object {
        private const val TAG = "BolPay"

        fun openNotificationAccessSettings(): Intent =
            Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")

        fun openBatteryOptimizationSettings(packageName: String): Intent =
            Intent("android.settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS").apply {
                data = Uri.parse("package:$packageName")
            }
    }
}
