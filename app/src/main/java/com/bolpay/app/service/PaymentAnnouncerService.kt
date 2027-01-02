package com.bolpay.app.service

import android.app.Notification
import android.app.Person
import android.content.ComponentName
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
import android.os.PowerManager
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
import com.bolpay.app.utils.CallQueueStore
import com.bolpay.app.utils.ChimeManager
import com.bolpay.app.utils.DebugLogStore
import com.bolpay.app.utils.DuplicateFilter
import com.bolpay.app.utils.QueuedPaymentAlert
import com.bolpay.app.utils.QuietHours
import com.bolpay.app.utils.SpeechFormatter
import com.bolpay.app.utils.TtsVoiceSelector
import com.bolpay.app.widget.BolPayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.ArrayDeque

private data class ExtractedNotification(
    val texts: List<String>,
    val sender: String?,
    val eventId: String?
)

private data class PendingAnnouncement(
    val phrase: String,
    val appCustomChimePath: String?,
    val utteranceId: String,
    val retriedOffline: Boolean = false,
    val retriedReinit: Boolean = false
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
    private lateinit var audioManager: AudioManager
    private lateinit var powerManager: PowerManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var chimePlayer: MediaPlayer? = null
    private lateinit var duplicateFilter: DuplicateFilter
    private lateinit var db: AppDatabase

    // Serialized FIFO queue prevents rapid payments from cancelling/overwriting each other
    private val announcementQueue = ArrayDeque<PendingAnnouncement>()
    private var activeAnnouncement: PendingAnnouncement? = null
    private var isDrainingQueue = false
    private var utteranceStarted = false
    private var startWatchdogRunnable: Runnable? = null
    private var doneWatchdogRunnable: Runnable? = null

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
    @Volatile private var quietHoursEnabled = false
    @Volatile private var quietHoursStartMin = 22 * 60 + 30
    @Volatile private var quietHoursEndMin = 7 * 60
    @Volatile private var autoCleanDays = 0
    @Volatile private var debugLogEnabled = false
    @Volatile private var perAppChimePaths: Map<String, String> = emptyMap()
    @Volatile private var voiceNameForLang = ""
    @Volatile private var preferHdVoice = true
    private var appChimePlayer: MediaPlayer? = null
    private var callQueueWatcherRunning = false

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
        activeInstance = this
        Log.i(TAG, "PaymentAnnouncerService created")
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        duplicateFilter = DuplicateFilter()
        db = AppDatabase.getDatabase(applicationContext)

        reinitTtsEngine()
        initChimePlayer(useCustom = false, customPath = "")
        DebugLogStore.ensureLoaded(applicationContext)
        CallQueueStore.ensureLoaded(applicationContext)
        observePrefs()
        if (CallQueueStore.queued.value.isNotEmpty()) {
            scheduleCallQueueDrain()
        }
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
        Log.w(TAG, "NotificationListener disconnected — requesting immediate rebind")
        runCatching {
            requestRebind(ComponentName(this, PaymentAnnouncerService::class.java))
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val wl = wakeLock ?: powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "BolPay::AnnouncementWakeLock"
            ).apply {
                setReferenceCounted(false)
            }.also { wakeLock = it }
            // Hard safety timeout so battery can never drain if anything hangs
            wl.acquire(15_000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
    }

    private fun reinitTtsEngine() {
        mainHandler.post {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            isTtsReady = false
            tts = TextToSpeech(applicationContext, this)
        }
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
                quietHoursEnabled = data[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] ?: false
                quietHoursStartMin = data[AppPrefsKeys.QUIET_HOURS_START_MIN_KEY] ?: (22 * 60 + 30)
                quietHoursEndMin = data[AppPrefsKeys.QUIET_HOURS_END_MIN_KEY] ?: (7 * 60)
                val newAutoClean = data[AppPrefsKeys.AUTO_CLEAN_DAYS_KEY] ?: 0
                val cleanChanged = newAutoClean != autoCleanDays
                autoCleanDays = newAutoClean
                debugLogEnabled = data[AppPrefsKeys.DEBUG_LOG_ENABLED_KEY] ?: false
                perAppChimePaths = ChimeManager.supportedAppChimes.mapNotNull { (key, _) ->
                    val p = data[stringPreferencesKey("${AppPrefsKeys.APP_CHIME_PATH_PREFIX}$key")].orEmpty()
                    if (p.isNotBlank()) key to p else null
                }.toMap()
                voiceNameForLang = newVoice
                preferHdVoice = newPreferHd

                if (cleanChanged && newAutoClean > 0) {
                    val cutoff = System.currentTimeMillis() - (newAutoClean.toLong() * 86_400_000L)
                    runCatching {
                        val removed = db.paymentDao().deleteOlderThan(cutoff)
                        if (removed > 0) {
                            Log.i(TAG, "Auto-cleaned $removed payments older than $newAutoClean days")
                        }
                    }
                }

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
                BolPayTileService.requestRefresh(applicationContext)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post {
                        if (activeAnnouncement?.utteranceId == utteranceId) {
                            utteranceStarted = true
                            cancelStartWatchdog()
                        }
                    }
                }
                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        if (activeAnnouncement?.utteranceId == utteranceId) {
                            finishActiveAnnouncement()
                        }
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        if (activeAnnouncement?.utteranceId == utteranceId) {
                            handleTtsFailure("onError($utteranceId)")
                        }
                    }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post {
                        if (activeAnnouncement?.utteranceId == utteranceId) {
                            handleTtsFailure("onError($utteranceId, code=$errorCode)")
                        }
                    }
                }
            })
            applyTtsConfig(forceOffline = false)
            Log.i(TAG, "TTS initialized successfully (rate=$speechRate, voice=${tts?.voice?.name})")
            mainHandler.post {
                if (activeAnnouncement != null && !utteranceStarted) {
                    speakItem(activeAnnouncement!!, forceOffline = activeAnnouncement!!.retriedOffline)
                } else if (!isDrainingQueue && announcementQueue.isNotEmpty()) {
                    drainNextAnnouncement()
                }
            }
        } else {
            isTtsReady = false
            Log.e(TAG, "TTS initialization failed with status=$status")
            mainHandler.post {
                if (activeAnnouncement != null) {
                    finishActiveAnnouncement()
                }
            }
        }
    }

    private fun applyTtsConfig(forceOffline: Boolean = false) {
        val engine = tts ?: return
        val result = TtsVoiceSelector.configure(
            tts = engine,
            langCode = currentLang,
            speechRate = speechRate,
            preferredVoiceName = voiceNameForLang,
            preferHdVoice = preferHdVoice,
            forceOffline = forceOffline
        )
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "TTS language not installed: $currentLang (result=$result)")
        } else {
            Log.i(TAG, "Active voice: ${engine.voice?.name} (hd=$preferHdVoice, forceOffline=$forceOffline)")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val packageName = sbn?.packageName ?: return
        if (packageName !in NotificationParser.supportedPackages) return

        val notification = sbn.notification ?: return
        val extractedList = extractNotifications(packageName, notification)

        if (extractedList.isEmpty()) {
            val keys = notification.extras?.keySet()?.joinToString(",") ?: "none"
            Log.w(TAG, "Ignored $packageName: empty text (flags=${notification.flags}, keys=[$keys])")
            if (debugLogEnabled) {
                DebugLogStore.record(
                    applicationContext,
                    NotificationParser.friendlyAppName(packageName),
                    "IGNORED",
                    "empty notification payload (keys=$keys)"
                )
            }
            return
        }

        for (extracted in extractedList) {
            processParsedEntry(
                packageName = packageName,
                texts = extracted.texts,
                explicitSender = extracted.sender,
                eventId = extracted.eventId
            )
        }
    }

    /**
     * Extracts ALL unseen messages from MessagingStyle bundles (oldest -> newest) so rapid
     * batched payments are never dropped, with fallbacks for Person senders, publicVersion,
     * conversationTitle, summaryText, and infoText.
     */
    private fun extractNotifications(packageName: String, notification: Notification): List<ExtractedNotification> {
        val extras: Bundle? = notification.extras

        if (extras != null) {
            @Suppress("DEPRECATION")
            val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (!messages.isNullOrEmpty()) {
                val bundles = messages.filterIsInstance<Bundle>()
                    .sortedBy { it.getLong("time", 0L) }
                val fallbackSender = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                    ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.substringBefore(":")?.trim()
                val titleContext = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()

                val extractedWithTimes = bundles.mapNotNull { bundle ->
                    val msgText = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                    if (msgText.isEmpty()) return@mapNotNull null

                    val personSender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        @Suppress("DEPRECATION")
                        (bundle.getParcelable("sender_person") as? Person)?.name?.toString()?.trim()
                    } else null
                    val msgSender = bundle.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                        ?: personSender?.takeIf { it.isNotEmpty() }
                        ?: fallbackSender?.takeIf { it.isNotEmpty() }

                    val msgTime = bundle.getLong("time", 0L)
                    // Include message text hash so two distinct payments within the same second never collide
                    val eventId = if (msgTime > 0L) "$packageName|$msgSender|$msgTime|${msgText.hashCode()}" else null

                    // Combine title if msgText alone looks short or missing credit verb (e.g. "₹500" or "From Rahul")
                    val texts = if ((msgText.length < 18 || !msgText.contains("received", true) && !msgText.contains("sent", true) && !msgText.contains("paid", true) && !msgText.contains("credit", true)) && !titleContext.isNullOrEmpty()) {
                        listOf(titleContext, msgText)
                    } else {
                        listOf(msgText)
                    }

                    msgTime to ExtractedNotification(texts = texts, sender = msgSender, eventId = eventId)
                }
                if (extractedWithTimes.isNotEmpty()) {
                    // Only process recent messages (last 2 min) so rapid batched payments are all
                    // caught without replaying old thread history after a service restart.
                    val now = System.currentTimeMillis()
                    val recent = extractedWithTimes.mapNotNull { (msgTime, item) ->
                        if (msgTime == 0L || now - msgTime <= 120_000L) item else null
                    }
                    return if (recent.isNotEmpty()) recent else listOf(extractedWithTimes.last().second)
                }
            }
        }

        fun collectFromExtras(bundle: Bundle?): List<String> {
            if (bundle == null) return emptyList()
            val list = mutableListOf<String>()
            bundle.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.let { list.add(it) }
            bundle.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.let { list.add(it) }
            bundle.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { line ->
                line?.toString()?.let { list.add(it) }
            }
            return list
        }

        val parts = mutableListOf<String>()
        parts.addAll(collectFromExtras(extras))
        notification.tickerText?.toString()?.let { parts.add(it) }

        // Fallback to publicVersion if the primary notification extras were blank OR redacted by Android 15/16
        if (parts.all { it.isBlank() } || NotificationParser.isSensitiveRedacted(parts)) {
            val pubParts = collectFromExtras(notification.publicVersion?.extras)
            if (pubParts.any { it.isNotBlank() } && !NotificationParser.isSensitiveRedacted(pubParts)) {
                parts.clear()
                parts.addAll(pubParts)
            }
        }

        val clean = parts.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return emptyList()

        return listOf(ExtractedNotification(texts = clean, sender = null, eventId = null))
    }

    private fun isPhoneCallActive(): Boolean {
        val mode = audioManager.mode
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    private fun scheduleCallQueueDrain() {
        if (callQueueWatcherRunning) return
        callQueueWatcherRunning = true
        mainHandler.postDelayed(object : Runnable {
            override fun run() {
                if (CallQueueStore.queued.value.isEmpty()) {
                    callQueueWatcherRunning = false
                    return
                }
                if (isPhoneCallActive()) {
                    mainHandler.postDelayed(this, 3_000L)
                    return
                }
                callQueueWatcherRunning = false
                val pending = CallQueueStore.drainAll(applicationContext)
                if (pending.isNotEmpty()) {
                    Log.i(TAG, "Call ended — announcing ${pending.size} queued payment(s)")
                    pending.forEachIndexed { idx, alert ->
                        mainHandler.postDelayed({
                            announce(
                                ParsedPayment(
                                    amount = alert.amount,
                                    senderName = alert.senderName,
                                    appName = alert.appName,
                                    isCredit = true,
                                    rawMessage = ""
                                )
                            )
                        }, idx * 3_500L)
                    }
                }
            }
        }, 3_000L)
    }

    private fun announce(parsed: ParsedPayment) {
        val phrase = SpeechFormatter.buildAnnouncementPhrase(
            rawAmount = parsed.amount,
            appName = parsed.appName,
            lang = currentLang,
            senderName = parsed.senderName,
            templateId = phraseTemplate
        )
        val appKey = ChimeManager.appKeyFor(parsed.appName)
        val appCustomPath = appKey?.let { perAppChimePaths[it] }.orEmpty().takeIf { it.isNotBlank() }
        val item = PendingAnnouncement(
            phrase = phrase,
            appCustomChimePath = appCustomPath,
            utteranceId = "BolPay-${System.nanoTime()}"
        )

        mainHandler.post {
            // Keep screen-off CPU awake while queue plays so nothing stalls in Doze
            acquireWakeLock()
            announcementQueue.addLast(item)
            Log.i(TAG, "Queued announcement (queueSize=${announcementQueue.size}): '$phrase'")
            if (!isDrainingQueue) {
                drainNextAnnouncement()
            }
        }
    }

    private fun drainNextAnnouncement() {
        cancelStartWatchdog()
        cancelDoneWatchdog()
        cancelPendingSpeak()

        val next = announcementQueue.pollFirst()
        if (next == null) {
            activeAnnouncement = null
            isDrainingQueue = false
            restoreVolumeAndBoost()
            releaseAudioFocus()
            releaseWakeLock()
            return
        }

        isDrainingQueue = true
        activeAnnouncement = next
        utteranceStarted = false
        acquireWakeLock()
        requestAudioFocus()
        applyLoudBoostIfEnabled()

        if (chimeEnabled) {
            playChimeThenSpeak(next)
        } else {
            speakItem(next, forceOffline = next.retriedOffline)
        }
    }

    private fun finishActiveAnnouncement() {
        cancelStartWatchdog()
        cancelDoneWatchdog()
        cancelPendingSpeak()
        activeAnnouncement = null
        utteranceStarted = false
        // Brief breathing room before next queued announcement
        if (announcementQueue.isNotEmpty()) {
            mainHandler.postDelayed({ drainNextAnnouncement() }, 220L)
        } else {
            drainNextAnnouncement()
        }
    }

    private fun handleTtsFailure(reason: String) {
        val current = activeAnnouncement ?: return
        cancelStartWatchdog()
        cancelDoneWatchdog()
        Log.w(TAG, "TTS failure ($reason) for '${current.phrase}' (retriedOffline=${current.retriedOffline}, retriedReinit=${current.retriedReinit})")

        when {
            // 1. First retry immediately with guaranteed local OFFLINE voice (fixes Doze/network-voice hangs!)
            !current.retriedOffline -> {
                val offlineRetry = current.copy(
                    retriedOffline = true,
                    utteranceId = "BolPay-off-${System.nanoTime()}"
                )
                activeAnnouncement = offlineRetry
                utteranceStarted = false
                speakItem(offlineRetry, forceOffline = true)
            }
            // 2. If offline voice also fails, recycle/re-init Google TTS engine and retry once initialized
            !current.retriedReinit -> {
                val reinitRetry = current.copy(
                    retriedOffline = true,
                    retriedReinit = true,
                    utteranceId = "BolPay-re-${System.nanoTime()}"
                )
                activeAnnouncement = reinitRetry
                utteranceStarted = false
                reinitTtsEngine()
                val wd = Runnable {
                    if (activeAnnouncement?.utteranceId == reinitRetry.utteranceId && !utteranceStarted) {
                        Log.e(TAG, "TTS re-init timed out; moving on")
                        finishActiveAnnouncement()
                    }
                }
                doneWatchdogRunnable = wd
                mainHandler.postDelayed(wd, 6_000L)
            }
            // 3. Give up cleanly on this item so the queue never deadlocks
            else -> finishActiveAnnouncement()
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

    private fun playChimeThenSpeak(item: PendingAnnouncement) {
        var spoke = false
        val speakOnce = {
            if (!spoke && activeAnnouncement?.utteranceId == item.utteranceId) {
                spoke = true
                cancelPendingSpeak()
                speakItem(item, forceOffline = item.retriedOffline)
            }
        }

        try {
            val useCustomOverride = !item.appCustomChimePath.isNullOrBlank()
            val player = if (useCustomOverride) {
                runCatching { appChimePlayer?.release() }
                appChimePlayer = ChimeManager.createPlayer(applicationContext, useCustom = true, customPath = item.appCustomChimePath!!)
                appChimePlayer ?: chimePlayer
            } else {
                // Reload chimePlayer if it was released or invalid
                chimePlayer ?: ChimeManager.createPlayer(
                    applicationContext,
                    useCustom = chimeSound == "custom" && customChimePath.isNotBlank(),
                    customPath = customChimePath
                ).also { chimePlayer = it }
            } ?: run {
                speakOnce()
                return
            }
            if (player.isPlaying) {
                runCatching { player.pause() }
            }
            player.setOnCompletionListener {
                mainHandler.postDelayed({ speakOnce() }, 100L)
            }
            player.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "Chime MediaPlayer error ($what/$extra); speaking immediately")
                if (!useCustomOverride) {
                    runCatching { chimePlayer?.release() }
                    chimePlayer = null
                }
                mainHandler.post { speakOnce() }
                true
            }
            player.seekTo(0)
            player.start()

            // Fallback in case completion listener doesn't fire under Doze
            val fallback = Runnable { speakOnce() }
            pendingSpeakRunnable = fallback
            mainHandler.postDelayed(fallback, 2_000L)
        } catch (e: Exception) {
            Log.e(TAG, "Chime play error — speaking directly", e)
            runCatching { chimePlayer?.release() }
            chimePlayer = null
            speakOnce()
        }
    }

    private fun speakItem(item: PendingAnnouncement, forceOffline: Boolean) {
        if (!isTtsReady || tts == null) {
            Log.w(TAG, "TTS not ready yet — initializing for '${item.phrase}'")
            if (!item.retriedReinit) {
                activeAnnouncement = item.copy(retriedReinit = true)
                reinitTtsEngine()
                val wd = Runnable {
                    if (activeAnnouncement?.utteranceId == item.utteranceId && !utteranceStarted) {
                        finishActiveAnnouncement()
                    }
                }
                doneWatchdogRunnable = wd
                mainHandler.postDelayed(wd, 6_000L)
            } else {
                finishActiveAnnouncement()
            }
            return
        }

        // Prefer offline voice automatically if network voice stalls or screen is off/Doze
        val screenOff = !powerManager.isInteractive
        val useOffline = forceOffline || (screenOff && preferHdVoice && voiceNameForLang.isBlank())
        applyTtsConfig(forceOffline = useOffline)

        val status = runCatching {
            tts?.speak(item.phrase, TextToSpeech.QUEUE_FLUSH, null, item.utteranceId)
        }.getOrDefault(TextToSpeech.ERROR) ?: TextToSpeech.ERROR

        Log.i(TAG, "TTS speak('${item.phrase}', rate=$speechRate, offline=$useOffline) -> status=$status")

        if (status != TextToSpeech.SUCCESS) {
            handleTtsFailure("speak() returned $status")
            return
        }

        // Start watchdog: if Google TTS hangs silently (common with network voices when screen is locked),
        // retry offline automatically after 2.6 seconds.
        cancelStartWatchdog()
        val startWd = Runnable {
            if (activeAnnouncement?.utteranceId == item.utteranceId && !utteranceStarted) {
                handleTtsFailure("onStart timeout (2.6s)")
            }
        }
        startWatchdogRunnable = startWd
        mainHandler.postDelayed(startWd, 2_600L)

        // Completion watchdog: guarantees queue never deadlocks even if onDone() is dropped
        cancelDoneWatchdog()
        val doneWd = Runnable {
            if (activeAnnouncement?.utteranceId == item.utteranceId) {
                Log.w(TAG, "onDone watchdog fired — advancing queue")
                finishActiveAnnouncement()
            }
        }
        doneWatchdogRunnable = doneWd
        mainHandler.postDelayed(doneWd, 8_500L)
    }

    private fun cancelStartWatchdog() {
        startWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        startWatchdogRunnable = null
    }

    private fun cancelDoneWatchdog() {
        doneWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        doneWatchdogRunnable = null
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
                BolPayTileService.requestRefresh(applicationContext)
            } catch (e: Exception) {
                Log.e(TAG, "DB insert error", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeInstance === this) activeInstance = null
        Log.i(TAG, "PaymentAnnouncerService destroyed")
        cancelPendingSpeak()
        cancelStartWatchdog()
        cancelDoneWatchdog()
        announcementQueue.clear()
        activeAnnouncement = null
        isDrainingQueue = false
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isTtsReady = false
        releaseWakeLock()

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
        try {
            appChimePlayer?.release()
        } catch (_: Exception) {
        }
        appChimePlayer = null
        releaseAudioFocus()
    }

    private fun processParsedEntry(
        packageName: String,
        texts: List<String>,
        explicitSender: String?,
        eventId: String?
    ) {
        Log.i(TAG, "Notif [$packageName] sender=$explicitSender eventId=$eventId texts=$texts")

        val result = NotificationParser.parseWithReason(
            packageName = packageName,
            texts = texts,
            duplicateFilter = duplicateFilter,
            explicitSender = explicitSender,
            eventId = eventId
        )
        val parsed = when (result) {
            is ParseResult.Success -> result.payment
            is ParseResult.Ignored -> {
                Log.i(TAG, "Ignored $packageName: ${result.reason}")
                val isRedacted = result.reason.startsWith("HIDDEN BY ANDROID")
                if (isRedacted || debugLogEnabled) {
                    val status = when {
                        isRedacted -> "REDACTED"
                        result.reason.contains("duplicate", ignoreCase = true) -> "SKIPPED_DUP"
                        else -> "IGNORED"
                    }
                    val detail = if (isRedacted) {
                        "Android hid payment text. Turn off Enhanced Notifications in Settings → Notifications."
                    } else result.reason
                    DebugLogStore.record(applicationContext, NotificationParser.friendlyAppName(packageName), status, detail)
                }
                return
            }
        }

        Log.i(TAG, "Parsed payment: ${parsed.amount} on ${parsed.appName} (sender=${parsed.senderName})")

        // Always persist detected payments to Room history so the user never misses a record
        saveToDb(parsed)

        if (announcementsPaused) {
            Log.i(TAG, "Saved silently (announcements paused): ${parsed.amount}")
            if (debugLogEnabled) {
                DebugLogStore.record(applicationContext, parsed.appName, "SKIPPED_PAUSED", "${parsed.amount} (muted)")
            }
            return
        }

        if (QuietHours.isActiveNow(quietHoursEnabled, quietHoursStartMin, quietHoursEndMin)) {
            Log.i(
                TAG,
                "Saved silently (quiet hours ${QuietHours.formatMinutes(quietHoursStartMin)}-" +
                    "${QuietHours.formatMinutes(quietHoursEndMin)}): ${parsed.amount}"
            )
            if (debugLogEnabled) {
                DebugLogStore.record(applicationContext, parsed.appName, "SKIPPED_QUIET", "${parsed.amount} (quiet hours)")
            }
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
                if (debugLogEnabled) {
                    DebugLogStore.record(applicationContext, parsed.appName, "SKIPPED_LIMIT", "${parsed.amount} > ₹$maxAnnounceAmount")
                }
                return
            }
        }

        if (isPhoneCallActive()) {
            Log.i(TAG, "Phone call active — queued alert: ${parsed.amount} on ${parsed.appName}")
            CallQueueStore.enqueue(
                applicationContext,
                QueuedPaymentAlert(
                    amount = parsed.amount,
                    appName = parsed.appName,
                    senderName = parsed.senderName,
                    timestamp = System.currentTimeMillis()
                )
            )
            if (debugLogEnabled) {
                DebugLogStore.record(applicationContext, parsed.appName, "QUEUED_CALL", "${parsed.amount} (active call)")
            }
            scheduleCallQueueDrain()
            return
        }

        if (debugLogEnabled) {
            val who = parsed.senderName?.takeIf { it.isNotBlank() } ?: "unknown"
            DebugLogStore.record(applicationContext, parsed.appName, "ANNOUNCED", "${parsed.amount} from $who")
        }
        announce(parsed)
    }

    companion object {
        private const val TAG = "BolPay"
        @Volatile private var activeInstance: PaymentAnnouncerService? = null

        /** Reuses the active service's parser/dedup/single TTS engine when an opt-in bank SMS arrives. */
        fun handleExternalSms(context: Context, sender: String, body: String) {
            val svc = activeInstance
            val texts = listOf(sender, body).filter { it.isNotBlank() }
            if (svc != null) {
                svc.serviceScope.launch {
                    svc.processParsedEntry(
                        packageName = "com.google.android.apps.messaging",
                        texts = texts,
                        explicitSender = sender.takeIf { it.isNotBlank() },
                        eventId = "sms|$sender|${body.hashCode()}"
                    )
                }
            } else {
                // Listener not bound — still persist valid incoming bank SMS to Room
                val res = NotificationParser.parseWithReason(
                    packageName = "com.google.android.apps.messaging",
                    texts = texts,
                    duplicateFilter = DuplicateFilter(),
                    explicitSender = sender.takeIf { it.isNotBlank() },
                    eventId = "sms|$sender|${body.hashCode()}"
                )
                if (res is ParseResult.Success) {
                    val parsed = res.payment
                    kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                        runCatching {
                            AppDatabase.getDatabase(context).paymentDao().insert(
                                PaymentEntity(
                                    amount = parsed.amount,
                                    senderName = parsed.senderName,
                                    appName = parsed.appName,
                                    timestamp = System.currentTimeMillis(),
                                    rawMessage = parsed.rawMessage
                                )
                            )
                            BolPayWidgetProvider.refreshAll(context)
                        }
                    }
                }
            }
        }

        /**
         * Triggers a real end-to-end background pipeline self-test after [delayMs] ms
         * (parser -> chime -> wake lock -> audio focus -> TTS) without polluting Room history.
         * Returns false if NotificationListenerService is not currently bound.
         */
        fun scheduleSelfTest(context: Context, delayMs: Long = 5_000L): Boolean {
            val svc = activeInstance ?: return false
            val appCtx = context.applicationContext
            svc.mainHandler.postDelayed({
                val current = activeInstance ?: return@postDelayed
                val parsedRes = NotificationParser.parseWithReason(
                    packageName = "com.phonepe.app",
                    texts = listOf("PhonePe", "Ananya Sharma paid you ₹10"),
                    duplicateFilter = DuplicateFilter(),
                    explicitSender = "Ananya Sharma",
                    eventId = "selftest|${System.nanoTime()}"
                )
                if (parsedRes is ParseResult.Success) {
                    val payment = parsedRes.payment
                    Log.i(TAG, "Running background self-test: ${payment.amount} on ${payment.appName}")
                    DebugLogStore.record(appCtx, "SelfTest", "ANNOUNCED", "${payment.amount} on ${payment.appName} (no DB write)")
                    current.announce(payment)
                }
            }, delayMs)
            return true
        }

        fun openNotificationAccessSettings(): Intent =
            Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")

        fun openBatteryOptimizationSettings(packageName: String): Intent =
            Intent("android.settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS").apply {
                data = Uri.parse("package:$packageName")
            }
    }
}
