package com.bolpay.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bolpay.app.R
import com.bolpay.app.data.local.AppDatabase
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.data.prefs.appChimeName
import com.bolpay.app.data.prefs.appChimePath
import com.bolpay.app.data.prefs.appearanceMode
import com.bolpay.app.data.prefs.autoCleanDays
import com.bolpay.app.data.prefs.chimeEnabled
import com.bolpay.app.data.prefs.chimeSound
import com.bolpay.app.data.prefs.clearAppChime
import com.bolpay.app.data.prefs.clearCustomChime
import com.bolpay.app.data.prefs.compactDensity
import com.bolpay.app.data.prefs.customChimeName
import com.bolpay.app.data.prefs.customChimePath
import com.bolpay.app.data.prefs.debugLogEnabled
import com.bolpay.app.data.prefs.language
import com.bolpay.app.data.prefs.loudBoost
import com.bolpay.app.data.prefs.maxAmount
import com.bolpay.app.data.prefs.phraseTemplate
import com.bolpay.app.data.prefs.preferHdVoice
import com.bolpay.app.data.prefs.quietHoursEnabled
import com.bolpay.app.data.prefs.quietHoursEndMin
import com.bolpay.app.data.prefs.quietHoursStartMin
import com.bolpay.app.data.prefs.reduceAnimations
import com.bolpay.app.data.prefs.saveAppChime
import com.bolpay.app.data.prefs.saveAppearanceMode
import com.bolpay.app.data.prefs.saveAutoCleanDays
import com.bolpay.app.data.prefs.saveChimeEnabled
import com.bolpay.app.data.prefs.saveChimeSound
import com.bolpay.app.data.prefs.saveCompactDensity
import com.bolpay.app.data.prefs.saveCustomChime
import com.bolpay.app.data.prefs.saveDebugLogEnabled
import com.bolpay.app.data.prefs.saveLanguage
import com.bolpay.app.data.prefs.saveLoudBoost
import com.bolpay.app.data.prefs.announcementsPaused
import com.bolpay.app.data.prefs.saveMaxAmount
import com.bolpay.app.data.prefs.savePaused
import com.bolpay.app.data.prefs.savePhraseTemplate
import com.bolpay.app.data.prefs.savePreferHdVoice
import com.bolpay.app.data.prefs.saveQuietHours
import com.bolpay.app.data.prefs.saveQuietHoursEnabled
import com.bolpay.app.data.prefs.saveReduceAnimations
import com.bolpay.app.data.prefs.saveSmsFallbackEnabled
import com.bolpay.app.data.prefs.saveSpeechRate
import com.bolpay.app.data.prefs.saveThemePalette
import com.bolpay.app.data.prefs.saveThresholdEnabled
import com.bolpay.app.data.prefs.saveVaultPinHash
import com.bolpay.app.data.prefs.saveVoiceName
import com.bolpay.app.data.prefs.smsFallbackEnabled
import com.bolpay.app.data.prefs.speechRate
import com.bolpay.app.data.prefs.themePalette
import com.bolpay.app.data.prefs.thresholdEnabled
import com.bolpay.app.data.prefs.vaultPinHash
import com.bolpay.app.data.prefs.voiceNameFor
import com.bolpay.app.ui.components.AmountLimitCard
import com.bolpay.app.ui.components.BolPayMark
import com.bolpay.app.ui.components.CollectionVaultScreen
import com.bolpay.app.service.PaymentAnnouncerService
import com.bolpay.app.ui.components.DataAndUpdatesCard
import com.bolpay.app.ui.components.KeepAliveCard
import com.bolpay.app.ui.components.LanguageToggle
import com.bolpay.app.ui.components.LocalReduceMotion
import com.bolpay.app.ui.components.PaymentCard
import com.bolpay.app.ui.components.PermissionDialog
import com.bolpay.app.ui.components.QuietHoursCard
import com.bolpay.app.ui.components.SoundWaveBars
import com.bolpay.app.ui.components.StatusCard
import com.bolpay.app.ui.components.ThemeSettingsCard
import com.bolpay.app.ui.components.VoiceSettingsCard
import com.bolpay.app.ui.components.VolumeSlider
import com.bolpay.app.ui.components.appBadgeStyle
import com.bolpay.app.ui.components.bouncyClick
import com.bolpay.app.ui.components.staggeredFadeIn
import com.bolpay.app.ui.theme.AlertRed
import com.bolpay.app.ui.theme.SuccessGreen
import com.bolpay.app.ui.theme.SuccessGreenBg
import com.bolpay.app.ui.theme.SuccessGreenDark
import com.bolpay.app.ui.theme.WarningAmber
import com.bolpay.app.ui.theme.WarningAmberBg
import com.bolpay.app.ui.theme.bolPayCardBorder
import com.bolpay.app.ui.theme.popCardShadow
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import com.bolpay.app.service.BolPayTileService
import com.bolpay.app.utils.BackupManager
import com.bolpay.app.utils.CallQueueStore
import com.bolpay.app.utils.ChimeImportResult
import com.bolpay.app.utils.ChimeManager
import com.bolpay.app.utils.CsvExporter
import com.bolpay.app.utils.DebugLogEntry
import com.bolpay.app.utils.DebugLogStore
import com.bolpay.app.utils.QueuedPaymentAlert
import com.bolpay.app.utils.SpeechFormatter
import com.bolpay.app.utils.TtsVoiceSelector
import com.bolpay.app.utils.UpdateCheckResult
import com.bolpay.app.utils.UpdateChecker
import com.bolpay.app.utils.VaultAuth
import com.bolpay.app.utils.VoiceOption
import com.bolpay.app.widget.BolPayWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class BolPayScreen { Home, Settings, Vault }

@Composable
fun HomeUi(
    onOpenSettings: () -> Unit,
    onOpenBattery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { AppDatabase.getDatabase(context) }

    var activeScreen by remember { mutableStateOf(BolPayScreen.Home) }
    BackHandler(enabled = activeScreen != BolPayScreen.Home) {
        activeScreen = BolPayScreen.Home
    }

    val currentLang by remember(context) { context.language }.collectAsState(initial = "en")
    val thresholdEnabled by remember(context) { context.thresholdEnabled }.collectAsState(initial = true)
    val maxAmount by remember(context) { context.maxAmount }.collectAsState(initial = "2000")
    val speechRate by remember(context) { context.speechRate }.collectAsState(initial = 0.90f)
    val chimeEnabled by remember(context) { context.chimeEnabled }.collectAsState(initial = true)
    val chimeSound by remember(context) { context.chimeSound }.collectAsState(initial = "default")
    val customChimePath by remember(context) { context.customChimePath }.collectAsState(initial = "")
    val customChimeName by remember(context) { context.customChimeName }.collectAsState(initial = "")
    val phraseTemplate by remember(context) { context.phraseTemplate }.collectAsState(initial = "amount_app")
    val loudBoost by remember(context) { context.loudBoost }.collectAsState(initial = false)
    val isPaused by remember(context) { context.announcementsPaused }.collectAsState(initial = false)
    val selectedVoiceName by remember(context, currentLang) {
        context.voiceNameFor(currentLang)
    }.collectAsState(initial = "")
    val preferHdVoice by remember(context) { context.preferHdVoice }.collectAsState(initial = true)
    val vaultPinHash by remember(context) { context.vaultPinHash }.collectAsState(initial = "")
    val themePalette by remember(context) { context.themePalette }.collectAsState(initial = "neo")
    val appearanceMode by remember(context) { context.appearanceMode }.collectAsState(initial = "system")
    val compactDensity by remember(context) { context.compactDensity }.collectAsState(initial = false)
    val reduceAnimations by remember(context) { context.reduceAnimations }.collectAsState(initial = true)
    val autoCleanDays by remember(context) { context.autoCleanDays }.collectAsState(initial = 0)
    val debugLogEnabled by remember(context) { context.debugLogEnabled }.collectAsState(initial = false)
    val quietHoursEnabled by remember(context) { context.quietHoursEnabled }.collectAsState(initial = false)
    val quietHoursStartMin by remember(context) { context.quietHoursStartMin }.collectAsState(initial = 22 * 60 + 30)
    val quietHoursEndMin by remember(context) { context.quietHoursEndMin }.collectAsState(initial = 7 * 60)
    val smsFallbackEnabled by remember(context) { context.smsFallbackEnabled }.collectAsState(initial = false)

    val phonePeChimeName by remember(context) { context.appChimeName("phonepe") }.collectAsState(initial = "")
    val gpayChimeName by remember(context) { context.appChimeName("gpay") }.collectAsState(initial = "")
    val paytmChimeName by remember(context) { context.appChimeName("paytm") }.collectAsState(initial = "")
    val phonePeChimePath by remember(context) { context.appChimePath("phonepe") }.collectAsState(initial = "")
    val gpayChimePath by remember(context) { context.appChimePath("gpay") }.collectAsState(initial = "")
    val paytmChimePath by remember(context) { context.appChimePath("paytm") }.collectAsState(initial = "")
    val perAppChimeNames = remember(phonePeChimeName, gpayChimeName, paytmChimeName) {
        mapOf("phonepe" to phonePeChimeName, "gpay" to gpayChimeName, "paytm" to paytmChimeName)
    }
    val perAppChimePaths = remember(phonePeChimePath, gpayChimePath, paytmChimePath) {
        mapOf("phonepe" to phonePeChimePath, "gpay" to gpayChimePath, "paytm" to paytmChimePath)
    }

    val debugLogs by DebugLogStore.entries.collectAsState()
    val queuedCallAlerts by CallQueueStore.queued.collectAsState()

    LaunchedEffect(context) {
        DebugLogStore.ensureLoaded(context)
        CallQueueStore.ensureLoaded(context)
    }

    LaunchedEffect(autoCleanDays) {
        if (autoCleanDays > 0) {
            val cutoff = System.currentTimeMillis() - (autoCleanDays.toLong() * 86_400_000L)
            val removed = withContext(Dispatchers.IO) { db.paymentDao().deleteOlderThan(cutoff) }
            if (removed > 0) {
                BolPayWidgetProvider.refreshAll(context)
            }
        }
    }

    val currentVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.1"
        }.getOrDefault("1.1")
    }

    // SQL pagination: keep only latest 100 rows in RAM by default (huge win on low-end devices)
    var homePageLimit by remember { mutableIntStateOf(100) }
    val payments by remember(db, homePageLimit) { db.paymentDao().observeRecent(homePageLimit) }.collectAsState(initial = emptyList())
    val totalPaymentCount by remember(db) { db.paymentDao().observeCount() }.collectAsState(initial = 0)
    val hasMorePayments = totalPaymentCount > payments.size

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var volumePct by remember(audioManager) {
        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableIntStateOf(((curV.toFloat() / maxV) * 100f).roundToInt())
    }

    var isPermissionEnabled by remember { mutableStateOf(isNotificationAccessEnabled(context)) }
    var isBatteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var showPermissionDialog by remember { mutableStateOf(!isPermissionEnabled) }
    var showPinDialog by remember { mutableStateOf(false) }
    var activePlayingId by remember { mutableStateOf<String?>(null) }

    // Backup / Restore / Update Checker / Per-app chime picker state
    var pendingExportBackupUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportBackupUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAppChimeKey by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var pendingPreviewAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var chimePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var savedPreviewVolume by remember { mutableStateOf<Int?>(null) }
    var previewEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }
    var previewGlobalEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    fun restorePreviewBoost() {
        runCatching { previewEnhancer?.enabled = false }
        runCatching { previewGlobalEnhancer?.enabled = false }
        savedPreviewVolume?.let { prev ->
            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0) }
            savedPreviewVolume = null
        }
    }

    fun releasePreviewAudio() {
        mainHandler.removeCallbacksAndMessages(null)
        restorePreviewBoost()
        runCatching { previewEnhancer?.release() }
        previewEnhancer = null
        runCatching { previewGlobalEnhancer?.release() }
        previewGlobalEnhancer = null
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        pendingPreviewAction = null
        runCatching { chimePlayer?.release() }
        chimePlayer = null
        activePlayingId = null
    }

    fun ensurePreviewTts() {
        if (tts != null) return
        val engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                mainHandler.post {
                    ttsReady = true
                    pendingPreviewAction?.let { act ->
                        pendingPreviewAction = null
                        act()
                    }
                }
            } else {
                mainHandler.post {
                    pendingPreviewAction = null
                    activePlayingId = null
                }
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    restorePreviewBoost()
                    activePlayingId = null
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    restorePreviewBoost()
                    activePlayingId = null
                }
            }
        })
        tts = engine
    }

    val availableVoices: List<VoiceOption> = remember(tts, ttsReady, currentLang) {
        if (ttsReady) TtsVoiceSelector.listVoicesForLocale(tts, currentLang) else emptyList()
    }

    // Only warm up UI TTS lazily when Settings is opened (avoids duplicate idle TTS RAM on launch!)
    LaunchedEffect(activeScreen) {
        if (activeScreen == BolPayScreen.Settings && tts == null) {
            ensurePreviewTts()
        }
    }

    // Reload cached preview chime only if already loaded
    LaunchedEffect(chimeSound, customChimePath) {
        if (chimePlayer != null) {
            val loaded = withContext(Dispatchers.IO) {
                val useCustom = chimeSound == "custom" && customChimePath.isNotBlank()
                ChimeManager.createPlayer(context.applicationContext, useCustom, customChimePath)
            }
            chimePlayer?.release()
            chimePlayer = loaded
        }
    }

    fun previewChime(useCustom: Boolean, path: String) {
        scope.launch {
            val player = withContext(Dispatchers.IO) {
                ChimeManager.createPlayer(context.applicationContext, useCustom, path)
            }
            player?.let { mp ->
                mp.setOnCompletionListener { it.release() }
                mp.start()
            }
        }
    }

    val chimePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    ChimeManager.importCustomChime(context, uri)
                }
                when (result) {
                    is ChimeImportResult.Success -> {
                        context.saveCustomChime(result.filePath, result.displayName)
                        Toast.makeText(context, "Custom chime set: ${result.displayName}", Toast.LENGTH_SHORT).show()
                        previewChime(useCustom = true, path = result.filePath)
                    }
                    is ChimeImportResult.Error -> {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val allRows = db.paymentDao().getAllOnce()
                    CsvExporter.writeCsv(context, uri, allRows)
                }
                res.onSuccess { count ->
                    Toast.makeText(context, "Exported $count payments to CSV", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch { context.saveSmsFallbackEnabled(true) }
            Toast.makeText(context, "Bank SMS fallback enabled", Toast.LENGTH_SHORT).show()
        } else {
            scope.launch { context.saveSmsFallbackEnabled(false) }
            Toast.makeText(context, "SMS permission denied — fallback stays off", Toast.LENGTH_LONG).show()
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) pendingExportBackupUri = uri
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingImportBackupUri = uri
    }

    val appChimePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val appKey = pendingAppChimeKey
        pendingAppChimeKey = null
        if (uri != null && !appKey.isNullOrBlank()) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    ChimeManager.importCustomChime(context, uri, appKey = appKey)
                }
                when (result) {
                    is ChimeImportResult.Success -> {
                        context.saveAppChime(appKey, result.filePath, result.displayName)
                        Toast.makeText(context, "Custom chime saved: ${result.displayName}", Toast.LENGTH_SHORT).show()
                        previewChime(useCustom = true, path = result.filePath)
                    }
                    is ChimeImportResult.Error -> {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { releasePreviewAudio() }
    }

    // Auto-lock the Collection Vault AND release duplicate preview TTS RAM on background
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isPermissionEnabled = isNotificationAccessEnabled(context)
                    isBatteryUnrestricted = isIgnoringBatteryOptimizations(context)
                    val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    volumePct = ((curV.toFloat() / maxV) * 100f).roundToInt()
                    if (isPermissionEnabled) showPermissionDialog = false
                }
                Lifecycle.Event.ON_PAUSE -> {
                    releasePreviewAudio()
                    if (activeScreen == BolPayScreen.Vault) {
                        activeScreen = BolPayScreen.Home
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestUnlockVault() {
        val activity = context as? FragmentActivity
        if (activity != null && VaultAuth.canUseDeviceAuth(activity)) {
            VaultAuth.authenticate(
                activity = activity,
                title = if (currentLang == "kn") "ಸಂಗ್ರಹ ವಾಲ್ಟ್ ಅನ್‌ಲಾಕ್" else "Unlock Collection Vault",
                subtitle = if (currentLang == "kn") {
                    "ಇಂದಿನ ಒಟ್ಟು ಮೊತ್ತ ನೋಡಲು ಫಿಂಗರ್‌ಪ್ರಿಂಟ್ ಅಥವಾ PIN ಬಳಸಿ"
                } else {
                    "Use fingerprint or device PIN to view today's totals"
                },
                onSuccess = { activeScreen = BolPayScreen.Vault },
                onError = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            // Device has no screen lock set — use BolPay's local 4-digit PIN dialog
            showPinDialog = true
        }
    }

    fun speakAnnouncement(
        rawAmount: String,
        appName: String,
        senderName: String?,
        playChimeFirst: Boolean,
        utteranceId: String,
        voiceOverride: String? = null
    ) {
        val phrase = SpeechFormatter.buildAnnouncementPhrase(
            rawAmount = rawAmount,
            appName = appName,
            lang = currentLang,
            senderName = senderName,
            templateId = phraseTemplate
        )
        val chosenVoice = voiceOverride ?: selectedVoiceName
        activePlayingId = utteranceId

        val startPlayback: () -> Unit = {
            val engine = tts
            if (engine != null && ttsReady) {
                if (loudBoost) {
                    if (savedPreviewVolume == null) {
                        savedPreviewVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    }
                    val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxV, 0) }
                    runCatching {
                        if (previewGlobalEnhancer == null) previewGlobalEnhancer = LoudnessEnhancer(0)
                        previewGlobalEnhancer?.setTargetGain(900)
                        previewGlobalEnhancer?.enabled = true
                    }
                    mainHandler.postDelayed({ restorePreviewBoost() }, 8_000)
                }

                var spoke = false
                val doSpeak = {
                    if (!spoke) {
                        spoke = true
                        mainHandler.removeCallbacksAndMessages(null)
                        TtsVoiceSelector.configure(
                            tts = engine,
                            langCode = currentLang,
                            speechRate = speechRate,
                            preferredVoiceName = chosenVoice,
                            preferHdVoice = preferHdVoice
                        )
                        engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                    }
                }

                if (playChimeFirst && chimeEnabled) {
                    scope.launch {
                        val loaded = chimePlayer ?: withContext(Dispatchers.IO) {
                            val useCustom = chimeSound == "custom" && customChimePath.isNotBlank()
                            ChimeManager.createPlayer(context.applicationContext, useCustom, customChimePath)
                        }.also { chimePlayer = it }
                        if (loaded != null) {
                            try {
                                if (loaded.isPlaying) loaded.pause()
                                loaded.setOnCompletionListener {
                                    mainHandler.postDelayed({ doSpeak() }, 90)
                                }
                                loaded.seekTo(0)
                                loaded.start()
                                mainHandler.postDelayed({ doSpeak() }, 1800)
                            } catch (_: Exception) {
                                doSpeak()
                            }
                        } else {
                            doSpeak()
                        }
                    }
                } else {
                    doSpeak()
                }
            } else {
                activePlayingId = null
            }
        }

        if (ttsReady && tts != null) {
            startPlayback()
        } else {
            pendingPreviewAction = startPlayback
            ensurePreviewTts()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AnimatedContent(
            targetState = activeScreen,
            transitionSpec = {
                if (reduceAnimations) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState != BolPayScreen.Home) {
                    (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(180)))
                }
            },
            label = "screenSwitch",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { screen ->
            when (screen) {
                BolPayScreen.Home -> {
                    HomeFeedContent(
                        db = db,
                        payments = payments,
                        hasMorePayments = hasMorePayments,
                        onLoadMore = { homePageLimit += 100 },
                        currentLang = currentLang,
                        isPermissionEnabled = isPermissionEnabled,
                        isBatteryUnrestricted = isBatteryUnrestricted,
                        isPaused = isPaused,
                        compactDensity = compactDensity,
                        queuedCallAlerts = queuedCallAlerts,
                        speechRate = speechRate,
                        volumePct = volumePct,
                        activePlayingId = activePlayingId,
                        onReplayQueuedAlerts = {
                            val pending = CallQueueStore.drainAll(context)
                            pending.forEachIndexed { idx, alert ->
                                mainHandler.postDelayed({
                                    speakAnnouncement(
                                        rawAmount = alert.amount,
                                        appName = alert.appName,
                                        senderName = alert.senderName,
                                        playChimeFirst = true,
                                        utteranceId = "queued-$idx"
                                    )
                                }, idx * 3_500L)
                            }
                        },
                        onLangChange = { lang -> scope.launch { context.saveLanguage(lang) } },
                        onOpenSettingsSheet = { activeScreen = BolPayScreen.Settings },
                        onOpenVault = { requestUnlockVault() },
                        onOpenPermission = {
                            if (isPermissionEnabled) onOpenSettings() else showPermissionDialog = true
                        },
                        onOpenBattery = onOpenBattery,
                        onTogglePause = {
                            scope.launch {
                                context.savePaused(!isPaused)
                                BolPayWidgetProvider.refreshAll(context)
                                BolPayTileService.requestRefresh(context)
                            }
                        },
                        onTestSound = {
                            speakAnnouncement(
                                rawAmount = "₹500",
                                appName = "PhonePe",
                                senderName = "Akhii",
                                playChimeFirst = true,
                                utteranceId = "test"
                            )
                        },
                        onReplayPayment = { payment, id ->
                            speakAnnouncement(
                                rawAmount = payment.amount,
                                appName = payment.appName,
                                senderName = payment.senderName,
                                playChimeFirst = id.startsWith("sheet-"),
                                utteranceId = id
                            )
                        }
                    )
                }

                BolPayScreen.Settings -> {
                    SettingsScreenContent(
                        currentLang = currentLang,
                        paletteId = themePalette,
                        appearanceMode = appearanceMode,
                        compactDensity = compactDensity,
                        reduceAnimations = reduceAnimations,
                        phraseTemplate = phraseTemplate,
                        speechRate = speechRate,
                        preferHdVoice = preferHdVoice,
                        selectedVoiceName = selectedVoiceName,
                        availableVoices = availableVoices,
                        chimeEnabled = chimeEnabled,
                        chimeSound = chimeSound,
                        customChimeName = customChimeName,
                        perAppChimeNames = perAppChimeNames,
                        loudBoost = loudBoost,
                        thresholdEnabled = thresholdEnabled,
                        maxAmount = maxAmount,
                        quietHoursEnabled = quietHoursEnabled,
                        quietHoursStartMin = quietHoursStartMin,
                        quietHoursEndMin = quietHoursEndMin,
                        smsFallbackEnabled = smsFallbackEnabled,
                        autoCleanDays = autoCleanDays,
                        debugLogEnabled = debugLogEnabled,
                        debugLogs = debugLogs,
                        currentVersion = currentVersion,
                        isCheckingUpdate = isCheckingUpdate,
                        updateStatusText = updateStatusText,
                        isBatteryUnrestricted = isBatteryUnrestricted,
                        isPlayingTest = activePlayingId == "settings-test",
                        onBack = {
                            val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            volumePct = ((curV.toFloat() / maxV) * 100f).roundToInt()
                            activeScreen = BolPayScreen.Home
                        },
                        onSelectPalette = { pal -> scope.launch { context.saveThemePalette(pal) } },
                        onSelectAppearance = { mode -> scope.launch { context.saveAppearanceMode(mode) } },
                        onToggleCompactDensity = { c -> scope.launch { context.saveCompactDensity(c) } },
                        onToggleReduceAnimations = { r -> scope.launch { context.saveReduceAnimations(r) } },
                        onSelectLanguage = { lang -> scope.launch { context.saveLanguage(lang) } },
                        onSelectTemplate = { tpl -> scope.launch { context.savePhraseTemplate(tpl) } },
                        onSelectSpeed = { rate -> scope.launch { context.saveSpeechRate(rate) } },
                        onToggleHdVoice = { hd -> scope.launch { context.savePreferHdVoice(hd) } },
                        onSelectVoice = { id -> scope.launch { context.saveVoiceName(currentLang, id) } },
                        onPreviewVoice = { id ->
                            speakAnnouncement(
                                rawAmount = "₹500",
                                appName = "PhonePe",
                                senderName = "Akhii",
                                playChimeFirst = false,
                                utteranceId = "voice-preview",
                                voiceOverride = id
                            )
                        },
                        onToggleChime = { enabled -> scope.launch { context.saveChimeEnabled(enabled) } },
                        onSelectDefaultChime = {
                            scope.launch { context.saveChimeSound("default") }
                            previewChime(useCustom = false, path = "")
                        },
                        onUseCustomChime = {
                            if (customChimePath.isNotBlank()) {
                                scope.launch { context.saveChimeSound("custom") }
                                previewChime(useCustom = true, path = customChimePath)
                            }
                        },
                        onPickCustomChime = {
                            chimePickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onRemoveCustomChime = {
                            scope.launch {
                                withContext(Dispatchers.IO) { ChimeManager.deleteCustomChime(context) }
                                context.clearCustomChime()
                                Toast.makeText(context, "Switched back to default chime", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPickAppChime = { appKey ->
                            pendingAppChimeKey = appKey
                            appChimePickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onPreviewAppChime = { appKey ->
                            val path = perAppChimePaths[appKey].orEmpty()
                            if (path.isNotBlank()) previewChime(useCustom = true, path = path)
                        },
                        onRemoveAppChime = { appKey ->
                            scope.launch {
                                withContext(Dispatchers.IO) { ChimeManager.deleteCustomChime(context, appKey = appKey) }
                                context.clearAppChime(appKey)
                                Toast.makeText(context, "Removed custom chime", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onToggleLoudBoost = { enabled -> scope.launch { context.saveLoudBoost(enabled) } },
                        onToggleThreshold = { enabled -> scope.launch { context.saveThresholdEnabled(enabled) } },
                        onSelectAmount = { amt -> scope.launch { context.saveMaxAmount(amt) } },
                        onToggleQuietHours = { enabled -> scope.launch { context.saveQuietHoursEnabled(enabled) } },
                        onChangeQuietRange = { s, e -> scope.launch { context.saveQuietHours(true, s, e) } },
                        onToggleSmsFallback = { enable ->
                            if (!enable) {
                                scope.launch { context.saveSmsFallbackEnabled(false) }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECEIVE_SMS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    scope.launch { context.saveSmsFallbackEnabled(true) }
                                } else {
                                    smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                                }
                            }
                        },
                        onSelectAutoCleanDays = { days -> scope.launch { context.saveAutoCleanDays(days) } },
                        onToggleDebugLog = { enabled ->
                            scope.launch {
                                context.saveDebugLogEnabled(enabled)
                                if (!enabled) DebugLogStore.clear(context)
                            }
                        },
                        onCopyDebugLog = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("BolPay Debug Log", DebugLogStore.formatForCopy(debugLogs)))
                            Toast.makeText(context, "Copied debug log", Toast.LENGTH_SHORT).show()
                        },
                        onClearDebugLog = {
                            DebugLogStore.clear(context)
                            Toast.makeText(context, "Cleared debug log", Toast.LENGTH_SHORT).show()
                        },
                        onRunBackgroundTest = {
                            val ok = PaymentAnnouncerService.scheduleSelfTest(context, 5_000L)
                            Toast.makeText(
                                context,
                                if (ok) "Test alert in 5s — go Home or lock your screen!"
                                else "Listener isn't active yet. Enable Notification Access.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onExportBackup = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                            backupExportLauncher.launch("BolPay-Backup-$stamp.bolpay")
                        },
                        onImportBackup = {
                            backupImportLauncher.launch(arrayOf("*/*"))
                        },
                        onCheckUpdates = {
                            isCheckingUpdate = true
                            updateStatusText = "Checking GitHub Releases…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    UpdateChecker.checkNow(currentVersion)
                                }
                                isCheckingUpdate = false
                                when (result) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        updateStatusText = "Update available: v${result.latestVersion}"
                                        availableUpdate = result
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        updateStatusText = "You're up to date (v${result.currentVersion})"
                                        Toast.makeText(context, "BolPay is up to date!", Toast.LENGTH_SHORT).show()
                                    }
                                    is UpdateCheckResult.Error -> {
                                        updateStatusText = "Check failed: ${result.message}"
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        onOpenTtsSettings = {
                            runCatching {
                                context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                            }
                        },
                        onOpenBattery = onOpenBattery,
                        onTestVoice = {
                            speakAnnouncement(
                                rawAmount = "₹500",
                                appName = "PhonePe",
                                senderName = "Akhii",
                                playChimeFirst = chimeEnabled,
                                utteranceId = "settings-test"
                            )
                        }
                    )
                }

                BolPayScreen.Vault -> {
                    val allVaultPayments by remember(db) { db.paymentDao().getAll() }.collectAsState(initial = payments)
                    CollectionVaultScreen(
                        payments = allVaultPayments,
                        currentLang = currentLang,
                        onLockAndBack = { activeScreen = BolPayScreen.Home },
                        onShareSummary = { total, count, todayList ->
                            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                            val totalFmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).format(total)
                            val byApp = todayList
                                .groupBy { it.appName }
                                .entries
                                .joinToString("\n") { (app, list) ->
                                    val sum = list.sumOf {
                                        it.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0
                                    }
                                    val sumFmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).format(sum)
                                    "• $app: ₹$sumFmt (${list.size})"
                                }
                            val body = buildString {
                                appendLine("BolPay — $dateStr")
                                appendLine("Today's Total: ₹$totalFmt ($count payments)")
                                if (byApp.isNotBlank()) {
                                    appendLine()
                                    appendLine(byApp)
                                }
                            }.trim()
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, body)
                                    },
                                    "Share daily summary"
                                )
                            )
                        },
                        onExportCsv = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                            csvExportLauncher.launch("BolPay-Payments-$stamp.csv")
                        }
                    )
                }
            }
        }
    }

    if (showPermissionDialog) {
        PermissionDialog(
            onDismiss = { showPermissionDialog = false },
            onOpenSettings = onOpenSettings
        )
    }

    if (showPinDialog) {
        VaultPinDialog(
            hasExistingPin = vaultPinHash.isNotBlank(),
            onDismiss = { showPinDialog = false },
            onConfirmPin = { entered ->
                val hashed = VaultAuth.hashPin(entered)
                if (vaultPinHash.isBlank()) {
                    scope.launch { context.saveVaultPinHash(hashed) }
                    showPinDialog = false
                    activeScreen = BolPayScreen.Vault
                    true
                } else if (hashed == vaultPinHash) {
                    showPinDialog = false
                    activeScreen = BolPayScreen.Vault
                    true
                } else {
                    false
                }
            }
        )
    }

    pendingExportBackupUri?.let { uri ->
        BackupPassphraseDialog(
            title = "Encrypt Backup",
            subtitle = "Choose a passphrase (min 4 chars) to lock your local .bolpay backup file. You'll need it to restore.",
            confirmLabel = "Save Encrypted",
            onDismiss = { pendingExportBackupUri = null },
            onConfirm = { pass ->
                pendingExportBackupUri = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        BackupManager.exportEncryptedBackup(context, uri, pass)
                    }
                    res.onSuccess { count ->
                        Toast.makeText(context, "Encrypted backup saved ($count payments)", Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Backup failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    pendingImportBackupUri?.let { uri ->
        BackupPassphraseDialog(
            title = "Restore Backup",
            subtitle = "Enter the passphrase used when creating this .bolpay backup. Duplicate payments are skipped automatically.",
            confirmLabel = "Restore",
            onDismiss = { pendingImportBackupUri = null },
            onConfirm = { pass ->
                pendingImportBackupUri = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        BackupManager.importEncryptedBackup(context, uri, pass)
                    }
                    res.onSuccess { stats ->
                        BolPayWidgetProvider.refreshAll(context)
                        Toast.makeText(
                            context,
                            "Restored ${stats.paymentsCount} new payments & settings",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Restore failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    availableUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Update Available: v${info.latestVersion}") },
            text = {
                Column {
                    Text(
                        text = "You have v${info.currentVersion}. A newer release is ready on GitHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (info.releaseNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = info.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        availableUpdate = null
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Download APK")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) { Text("Later") }
            }
        )
    }
}

@Composable
private fun BackupPassphraseDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it; error = null },
                    label = { Text("Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (passphrase.length < 4) {
                        error = "At least 4 characters required"
                    } else {
                        onConfirm(passphrase)
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun VaultPinDialog(
    hasExistingPin: Boolean,
    onDismiss: () -> Unit,
    onConfirmPin: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (hasExistingPin) "Enter Vault PIN" else "Set 4-digit Vault PIN",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                Text(
                    text = if (hasExistingPin) {
                        "Enter your BolPay PIN to view today's collection."
                    } else {
                        "Create a PIN to keep your daily totals private."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = { Text("4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin.length < 4) {
                        error = "Enter 4 digits"
                    } else if (!onConfirmPin(pin)) {
                        error = "Incorrect PIN"
                        pin = ""
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (hasExistingPin) "Unlock" else "Save & Open")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeFeedContent(
    db: AppDatabase,
    payments: List<PaymentEntity>,
    hasMorePayments: Boolean,
    onLoadMore: () -> Unit,
    currentLang: String,
    isPermissionEnabled: Boolean,
    isBatteryUnrestricted: Boolean,
    isPaused: Boolean,
    compactDensity: Boolean,
    queuedCallAlerts: List<QueuedPaymentAlert>,
    speechRate: Float,
    volumePct: Int,
    activePlayingId: String?,
    onReplayQueuedAlerts: () -> Unit,
    onLangChange: (String) -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenPermission: () -> Unit,
    onOpenBattery: () -> Unit,
    onTogglePause: () -> Unit,
    onTestSound: () -> Unit,
    onReplayPayment: (PaymentEntity, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedDateFilter by remember { mutableStateOf("All") }
    var selectedAppFilter by remember { mutableStateOf("All") }
    var selectedPayment by remember { mutableStateOf<PaymentEntity?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val latestPayment = payments.firstOrNull()
    val dateFilterOptions = remember { listOf("All", "Today", "Yesterday", "7 Days") }

    val appFilterOptions = remember(payments) {
        val uniqueApps = payments.map { it.appName }.distinct()
        if (uniqueApps.size <= 1) emptyList() else listOf("All") + uniqueApps
    }

    val filteredPayments = remember(payments, selectedAppFilter, selectedDateFilter, searchQuery) {
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfYesterday = startOfToday - 86_400_000L
        val startOfWeek = startOfToday - (6L * 86_400_000L)
        val q = searchQuery.trim().lowercase(Locale.ROOT)

        payments.filter { p ->
            val matchesDate = when (selectedDateFilter) {
                "Today" -> p.timestamp >= startOfToday
                "Yesterday" -> p.timestamp in startOfYesterday until startOfToday
                "7 Days" -> p.timestamp >= startOfWeek
                else -> true
            }
            val matchesApp = selectedAppFilter == "All" || p.appName == selectedAppFilter
            val matchesQuery = q.isEmpty() ||
                (p.senderName?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                p.amount.lowercase(Locale.ROOT).contains(q) ||
                p.appName.lowercase(Locale.ROOT).contains(q) ||
                p.rawMessage.lowercase(Locale.ROOT).contains(q)
            matchesDate && matchesApp && matchesQuery
        }
    }

    val speedLabel = when {
        speechRate < 0.85f -> if (currentLang == "kn") "ನಿಧಾನ" else "Slow"
        speechRate > 0.98f -> if (currentLang == "kn") "ವೇಗ" else "Fast"
        else -> if (currentLang == "kn") "ಸಾಮಾನ್ಯ" else "Normal"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // --- Brand Header ---
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredFadeIn(0)
                    .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BolPayMark(size = 32.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                                append("Bol")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append("Pay")
                            }
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.7).sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LanguageToggle(
                        currentLang = currentLang,
                        onLangChange = onLangChange
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .bouncyClick(pressedScale = 0.88f, onClick = onOpenSettingsSheet),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Voice settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // --- Privacy-First Editorial Bento Hero (Latest payment only; NO total shown!) ---
        item(key = "hero") {
            StatusCard(
                isEnabled = isPermissionEnabled,
                isPaused = isPaused,
                isPlayingTest = activePlayingId == "test",
                latestPayment = latestPayment,
                speedLabel = speedLabel,
                volumePct = volumePct,
                currentLang = currentLang,
                onOpenSettings = onOpenPermission,
                onOpenVoiceSettings = onOpenSettingsSheet,
                onOpenVault = onOpenVault,
                onTogglePause = onTogglePause,
                onTestSound = onTestSound,
                onReplayLatest = { p -> onReplayPayment(p, "hero-${p.id}") }
            )
        }

        if (queuedCallAlerts.isNotEmpty()) {
            item(key = "queued-call-banner") {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .bouncyClick(pressedScale = 0.97f, onClick = onReplayQueuedAlerts),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${queuedCallAlerts.size} missed during call — Tap to hear",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (!isBatteryUnrestricted) {
            item(key = "battery-warn") {
                Spacer(modifier = Modifier.height(10.dp))
                BatteryStatusRow(
                    isUnrestricted = false,
                    currentLang = currentLang,
                    onOpenBattery = onOpenBattery
                )
            }
        }

        // --- Recent Payments Header ---
        item(key = "recent-header") {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (currentLang == "kn") "ಇತ್ತೀಚಿನ ಪಾವತಿಗಳು" else "Recent Payments",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (payments.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (currentLang == "kn") "ಅಳಿಸಿ" else "Clear",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        if (payments.isNotEmpty()) {
            item(key = "history-search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search sender, amount, or app…",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .bouncyClick(pressedScale = 0.85f) { searchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            item(key = "date-chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dateFilterOptions.forEach { label ->
                        val selected = selectedDateFilter == label
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.bouncyClick(pressedScale = 0.93f) { selectedDateFilter = label }
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                    appFilterOptions.filter { it != "All" }.forEach { app ->
                        val selected = selectedAppFilter == app
                        val (dotColor, _) = remember(app) { appBadgeStyle(app) }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.bouncyClick(pressedScale = 0.93f) {
                                selectedAppFilter = if (selected) "All" else app
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) MaterialTheme.colorScheme.onSecondary else dotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = app,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        if (filteredPayments.isEmpty()) {
            item(key = "empty") {
                Spacer(modifier = Modifier.height(4.dp))
                EmptyPaymentsCard(currentLang = currentLang)
            }
        } else {
            items(
                items = filteredPayments,
                key = { it.id }
            ) { payment ->
                val playId = "row-${payment.id}"
                PaymentCard(
                    payment = payment,
                    isPlaying = activePlayingId == playId,
                    compact = compactDensity,
                    onClick = { selectedPayment = it },
                    onListenAgain = { p -> onReplayPayment(p, playId) },
                    modifier = if (reduceMotion) Modifier else Modifier.animateItem()
                )
            }
            if (hasMorePayments) {
                item(key = "load-more") {
                    TextButton(
                        onClick = onLoadMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Load older payments",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    selectedPayment?.let { payment ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val (badgeColor, badgeLetter) = remember(payment.appName) { appBadgeStyle(payment.appName) }
        val fullDate = remember(payment.timestamp) {
            SimpleDateFormat("dd MMM yyyy, h:mm:ss a", Locale.getDefault()).format(Date(payment.timestamp))
        }
        val sheetPlayId = "sheet-${payment.id}"

        ModalBottomSheet(
            onDismissRequest = { selectedPayment = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(badgeColor, badgeColor.copy(alpha = 0.7f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLetter,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "+${payment.amount}",
                    style = MaterialTheme.typography.displayLarge,
                    color = if (isSystemInDarkTheme()) SuccessGreenDark else SuccessGreen
                )

                Text(
                    text = payment.senderName?.takeIf { it.isNotBlank() } ?: payment.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(14.dp))

                DetailRow(label = "App", value = payment.appName)
                DetailRow(label = "Date & Time", value = fullDate)
                DetailRow(label = "Alert Text", value = payment.rawMessage)

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val id = payment.id
                            selectedPayment = null
                            scope.launch(Dispatchers.IO) {
                                db.paymentDao().deleteById(id)
                                BolPayWidgetProvider.refreshAll(context)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (currentLang == "kn") "ಅಳಿಸಿ" else "Delete")
                    }

                    Button(
                        onClick = { onReplayPayment(payment, sheetPlayId) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (currentLang == "kn") "ಮತ್ತೆ ಕೇಳಿ" else "Replay Alert")
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = if (currentLang == "kn") "ಇತಿಹಾಸ ಅಳಿಸಬೇಕೇ?" else "Clear payment history?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = if (currentLang == "kn") {
                        "ಇದು ಈ ಫೋನಿನಲ್ಲಿ ಉಳಿಸಿದ ಎಲ್ಲಾ ಪಾವತಿ ದಾಖಲೆಗಳನ್ನು ಅಳಿಸುತ್ತದೆ."
                    } else {
                        "This removes all locally saved payment logs from this device."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        selectedAppFilter = "All"
                        scope.launch(Dispatchers.IO) {
                            db.paymentDao().deleteAll()
                            BolPayWidgetProvider.refreshAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (currentLang == "kn") "ಅಳಿಸಿ" else "Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(if (currentLang == "kn") "ರದ್ದುಮಾಡಿ" else "Cancel")
                }
            }
        )
    }
}

private enum class SettingsTab(val label: String) {
    Sound("Sound"),
    Look("Look"),
    Rules("Rules"),
    Data("Data")
}

@Composable
private fun SettingsScreenContent(
    currentLang: String,
    paletteId: String,
    appearanceMode: String,
    compactDensity: Boolean,
    reduceAnimations: Boolean,
    phraseTemplate: String,
    speechRate: Float,
    preferHdVoice: Boolean,
    selectedVoiceName: String,
    availableVoices: List<VoiceOption>,
    chimeEnabled: Boolean,
    chimeSound: String,
    customChimeName: String,
    perAppChimeNames: Map<String, String>,
    loudBoost: Boolean,
    thresholdEnabled: Boolean,
    maxAmount: String,
    quietHoursEnabled: Boolean,
    quietHoursStartMin: Int,
    quietHoursEndMin: Int,
    smsFallbackEnabled: Boolean,
    autoCleanDays: Int,
    debugLogEnabled: Boolean,
    debugLogs: List<DebugLogEntry>,
    currentVersion: String,
    isCheckingUpdate: Boolean,
    updateStatusText: String?,
    isBatteryUnrestricted: Boolean,
    isPlayingTest: Boolean,
    onBack: () -> Unit,
    onSelectPalette: (String) -> Unit,
    onSelectAppearance: (String) -> Unit,
    onToggleCompactDensity: (Boolean) -> Unit,
    onToggleReduceAnimations: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectTemplate: (String) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleHdVoice: (Boolean) -> Unit,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    onToggleChime: (Boolean) -> Unit,
    onSelectDefaultChime: () -> Unit,
    onUseCustomChime: () -> Unit,
    onPickCustomChime: () -> Unit,
    onRemoveCustomChime: () -> Unit,
    onPickAppChime: (String) -> Unit,
    onPreviewAppChime: (String) -> Unit,
    onRemoveAppChime: (String) -> Unit,
    onToggleLoudBoost: (Boolean) -> Unit,
    onToggleThreshold: (Boolean) -> Unit,
    onSelectAmount: (String) -> Unit,
    onToggleQuietHours: (Boolean) -> Unit,
    onChangeQuietRange: (Int, Int) -> Unit,
    onToggleSmsFallback: (Boolean) -> Unit,
    onSelectAutoCleanDays: (Int) -> Unit,
    onToggleDebugLog: (Boolean) -> Unit,
    onCopyDebugLog: () -> Unit,
    onClearDebugLog: () -> Unit,
    onRunBackgroundTest: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenBattery: () -> Unit,
    onTestVoice: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(SettingsTab.Sound) }

    Column(modifier = Modifier.fillMaxSize()) {
        // --- Fixed Header ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .bouncyClick(pressedScale = 0.88f, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = if (currentLang == "kn") "ಸೆಟ್ಟಿಂಗ್‌ಗಳು" else "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            Surface(
                modifier = Modifier.bouncyClick(pressedScale = 0.92f, onClick = onTestVoice),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPlayingTest) {
                        SoundWaveBars(color = MaterialTheme.colorScheme.onPrimary, barHeight = 14.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (currentLang == "kn") "ಪರೀಕ್ಷೆ" else "Preview",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // --- Clean 4-Tab Segmented Bar (Sound | Look | Rules | Data) ---
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .popCardShadow(cornerRadius = 16.dp, offset = 3.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = bolPayCardBorder()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SettingsTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .bouncyClick(pressedScale = 0.94f) { activeTab = tab }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- Focused Tab Body (zero endless scrolling wall!) ---
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                if (reduceAnimations) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                }
            },
            label = "settingsTab",
            modifier = Modifier.weight(1f)
        ) { tab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                when (tab) {
                    SettingsTab.Sound -> {
                        item(key = "volume-card") {
                            VolumeSlider(
                                context = context,
                                currentLang = currentLang,
                                loudBoost = loudBoost,
                                onToggleLoudBoost = onToggleLoudBoost
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item(key = "voice-card") {
                            VoiceSettingsCard(
                                currentLang = currentLang,
                                phraseTemplate = phraseTemplate,
                                speechRate = speechRate,
                                preferHdVoice = preferHdVoice,
                                selectedVoiceName = selectedVoiceName,
                                availableVoices = availableVoices,
                                chimeEnabled = chimeEnabled,
                                chimeSound = chimeSound,
                                customChimeName = customChimeName,
                                perAppChimeNames = perAppChimeNames,
                                onSelectLanguage = onSelectLanguage,
                                onSelectTemplate = onSelectTemplate,
                                onSelectSpeed = onSelectSpeed,
                                onToggleHdVoice = onToggleHdVoice,
                                onSelectVoice = onSelectVoice,
                                onPreviewVoice = onPreviewVoice,
                                onToggleChime = onToggleChime,
                                onSelectDefaultChime = onSelectDefaultChime,
                                onUseCustomChime = onUseCustomChime,
                                onPickCustomChime = onPickCustomChime,
                                onRemoveCustomChime = onRemoveCustomChime,
                                onPickAppChime = onPickAppChime,
                                onPreviewAppChime = onPreviewAppChime,
                                onRemoveAppChime = onRemoveAppChime,
                                onOpenTtsSettings = onOpenTtsSettings
                            )
                        }
                    }

                    SettingsTab.Look -> {
                        item(key = "theme-card") {
                            ThemeSettingsCard(
                                paletteId = paletteId,
                                appearanceMode = appearanceMode,
                                compactDensity = compactDensity,
                                reduceAnimations = reduceAnimations,
                                onSelectPalette = onSelectPalette,
                                onSelectAppearance = onSelectAppearance,
                                onToggleCompactDensity = onToggleCompactDensity,
                                onToggleReduceAnimations = onToggleReduceAnimations
                            )
                        }
                    }

                    SettingsTab.Rules -> {
                        item(key = "limit-card") {
                            AmountLimitCard(
                                thresholdEnabled = thresholdEnabled,
                                maxAmount = maxAmount,
                                currentLang = currentLang,
                                onToggle = onToggleThreshold,
                                onSelectAmount = onSelectAmount
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item(key = "quiet-hours-card") {
                            QuietHoursCard(
                                enabled = quietHoursEnabled,
                                startMin = quietHoursStartMin,
                                endMin = quietHoursEndMin,
                                onToggle = onToggleQuietHours,
                                onChangeRange = onChangeQuietRange
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item(key = "keep-alive-card") {
                            KeepAliveCard(
                                smsFallbackEnabled = smsFallbackEnabled,
                                onToggleSmsFallback = onToggleSmsFallback
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item(key = "battery-card") {
                            BatteryStatusRow(
                                isUnrestricted = isBatteryUnrestricted,
                                currentLang = currentLang,
                                onOpenBattery = onOpenBattery
                            )
                        }
                    }

                    SettingsTab.Data -> {
                        item(key = "data-updates-card") {
                            DataAndUpdatesCard(
                                currentVersion = currentVersion,
                                autoCleanDays = autoCleanDays,
                                debugLogEnabled = debugLogEnabled,
                                debugLogs = debugLogs,
                                isCheckingUpdate = isCheckingUpdate,
                                updateStatusText = updateStatusText,
                                onSelectAutoCleanDays = onSelectAutoCleanDays,
                                onToggleDebugLog = onToggleDebugLog,
                                onCopyDebugLog = onCopyDebugLog,
                                onClearDebugLog = onClearDebugLog,
                                onRunBackgroundTest = onRunBackgroundTest,
                                onExportBackup = onExportBackup,
                                onImportBackup = onImportBackup,
                                onCheckUpdates = onCheckUpdates
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun BatteryStatusRow(
    isUnrestricted: Boolean,
    currentLang: String,
    onOpenBattery: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bg = when {
        isUnrestricted && isDark -> SuccessGreen.copy(alpha = 0.14f)
        isUnrestricted -> SuccessGreenBg.copy(alpha = 0.7f)
        isDark -> WarningAmber.copy(alpha = 0.16f)
        else -> WarningAmberBg
    }
    val iconColor = if (isUnrestricted) SuccessGreen else WarningAmber

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, iconColor.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isUnrestricted) Icons.Rounded.CheckCircle else Icons.Rounded.BatteryAlert,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isUnrestricted) {
                        if (currentLang == "kn") "ಬ್ಯಾಟರಿ ಅಪ್ರತಿಬಂಧಕವಾಗಿದೆ" else "Battery unrestricted"
                    } else {
                        if (currentLang == "kn") "ಬ್ಯಾಟರಿ ಸೆಟ್ಟಿಂಗ್ ಬದಲಿಸಿ" else "Keep running in background"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isUnrestricted) {
                        if (currentLang == "kn") "ಹಿನ್ನೆಲೆಯಲ್ಲಿ ಸೇವೆ ಸುರಕ್ಷಿತವಾಗಿದೆ"
                        else "Protected from Android battery saver"
                    } else {
                        if (currentLang == "kn") "ಸೇವೆ ನಿಲ್ಲುವುದನ್ನು ತಡೆಯಲು Unrestricted ಆರಿಸಿ"
                        else "Set battery usage to Unrestricted"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isUnrestricted) {
                TextButton(onClick = onOpenBattery) {
                    Text(
                        text = if (currentLang == "kn") "ಸೆಟ್ ಮಾಡಿ" else "Fix",
                        fontWeight = FontWeight.Bold,
                        color = WarningAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPaymentsCard(currentLang: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (currentLang == "kn") "ಇನ್ನೂ ಯಾವುದೇ ಪಾವತಿಗಳಿಲ್ಲ" else "No payments yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (currentLang == "kn") {
                    "PhonePe, GPay ಅಥವಾ Paytm ನಿಂದ ಹಣ ಬಂದಾಗ ಇಲ್ಲಿ ತೋರಿಸುತ್ತದೆ."
                } else {
                    "Incoming alerts from PhonePe, Google Pay, Paytm and bank apps will appear here automatically."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun isNotificationAccessEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )
    return flat?.contains(context.packageName) == true
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
