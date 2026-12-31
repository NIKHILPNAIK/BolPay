package com.bolpay.app.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.bolpay.app.R
import java.io.File
import java.util.Locale

sealed class ChimeImportResult {
    data class Success(val filePath: String, val displayName: String) : ChimeImportResult()
    data class Error(val message: String) : ChimeImportResult()
}

/**
 * Manages BolPay's opening chime:
 * - Default built-in chime (app/src/main/res/raw/chime.mp3)
 * - Optional user-uploaded custom audio clip (strictly <= 2.0 seconds)
 */
object ChimeManager {

    const val MAX_DURATION_MS = 2_000L
    private const val CUSTOM_FILE_NAME = "custom_chime_audio"

    /** Supported per-app chime keys and labels. */
    val supportedAppChimes: List<Pair<String, String>> = listOf(
        "phonepe" to "PhonePe",
        "gpay" to "Google Pay",
        "paytm" to "Paytm"
    )

    fun appKeyFor(appName: String): String? = when {
        appName.contains("PhonePe", ignoreCase = true) -> "phonepe"
        appName.contains("Google Pay", ignoreCase = true) || appName.contains("GPay", ignoreCase = true) -> "gpay"
        appName.contains("Paytm", ignoreCase = true) -> "paytm"
        else -> null
    }

    /**
     * Validates that the picked audio URI is readable and <= 2 seconds long, then copies it
     * into app-private storage so PaymentAnnouncerService can always play it offline.
     * Pass [appKey] ("phonepe" | "gpay" | "paytm") for a per-app chime, or null for global.
     */
    fun importCustomChime(context: Context, uri: Uri, appKey: String? = null): ChimeImportResult {
        val displayName = resolveDisplayName(context, uri) ?: "Custom chime"

        val durationMs = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                retriever.release()
            }
        }.getOrNull()

        if (durationMs == null || durationMs <= 0L) {
            return ChimeImportResult.Error("Could not read audio duration. Please pick another audio file.")
        }

        if (durationMs > MAX_DURATION_MS) {
            val seconds = String.format(Locale.US, "%.1f", durationMs / 1000.0)
            return ChimeImportResult.Error("Audio must be 2 seconds or shorter (selected: ${seconds}s).")
        }

        val targetName = if (appKey.isNullOrBlank()) CUSTOM_FILE_NAME else "${CUSTOM_FILE_NAME}_$appKey"
        return runCatching {
            val target = File(context.filesDir, targetName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return ChimeImportResult.Error("Unable to open the selected audio file.")

            ChimeImportResult.Success(filePath = target.absolutePath, displayName = displayName)
        }.getOrElse {
            ChimeImportResult.Error("Failed to save audio clip. Please try another file.")
        }
    }

    fun deleteCustomChime(context: Context, appKey: String? = null) {
        val targetName = if (appKey.isNullOrBlank()) CUSTOM_FILE_NAME else "${CUSTOM_FILE_NAME}_$appKey"
        runCatching {
            File(context.filesDir, targetName).delete()
        }
    }

    private val chimeAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /**
     * Creates a prepared MediaPlayer for either the user's custom chime or the default chime.mp3.
     */
    fun createPlayer(context: Context, useCustom: Boolean, customPath: String): MediaPlayer? {
        if (useCustom && customPath.isNotBlank()) {
            val file = File(customPath)
            if (file.exists() && file.length() > 0L) {
                val player = runCatching {
                    MediaPlayer().apply {
                        setAudioAttributes(chimeAudioAttributes)
                        setDataSource(file.absolutePath)
                        prepare()
                    }
                }.getOrNull()
                if (player != null) return player
            }
        }

        return MediaPlayer.create(context.applicationContext, R.raw.chime)?.apply {
            setAudioAttributes(chimeAudioAttributes)
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
