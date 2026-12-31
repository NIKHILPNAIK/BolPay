package com.bolpay.app.utils

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bolpay.app.data.local.AppDatabase
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.data.prefs.AppPrefsKeys
import com.bolpay.app.data.prefs.dataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupStats(val paymentsCount: Int, val settingsRestored: Boolean)

/**
 * Password-protected AES-256-GCM encrypted local backup (.bolpay).
 * Uses PBKDF2WithHmacSHA256 key derivation — zero external crypto dependencies.
 * Format: MAGIC(4="BLPY") | VERSION(1=1) | SALT(16) | IV(12) | CIPHERTEXT+TAG
 */
object BackupManager {

    private val MAGIC = byteArrayOf('B'.code.toByte(), 'L'.code.toByte(), 'P'.code.toByte(), 'Y'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    suspend fun exportEncryptedBackup(
        context: Context,
        uri: Uri,
        passphrase: String
    ): Result<Int> = runCatching {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }

        val db = AppDatabase.getDatabase(context)
        val payments = db.paymentDao().getAllOnce()
        val prefs = context.dataStore.data.first()

        val root = JSONObject().apply {
            put("app", "BolPay")
            put("version", 1)
            put("createdAt", System.currentTimeMillis())

            val prefsObj = JSONObject().apply {
                val lang = prefs[AppPrefsKeys.LANGUAGE_KEY] ?: "en"
                put("language", lang)
                put("maxAmount", prefs[AppPrefsKeys.MAX_AMOUNT_KEY] ?: "2000")
                put("thresholdEnabled", prefs[AppPrefsKeys.THRESHOLD_ENABLED_KEY] ?: true)
                put("speechRate", (prefs[AppPrefsKeys.SPEECH_RATE_KEY] ?: 0.90f).toDouble())
                put("chimeEnabled", prefs[AppPrefsKeys.CHIME_ENABLED_KEY] ?: true)
                put("phraseTemplate", prefs[AppPrefsKeys.PHRASE_TEMPLATE_KEY] ?: "amount_app")
                put("loudBoost", prefs[AppPrefsKeys.LOUD_BOOST_KEY] ?: false)
                put("preferHdVoice", prefs[AppPrefsKeys.PREFER_HD_VOICE_KEY] ?: true)
                put("themePalette", prefs[AppPrefsKeys.THEME_PALETTE_KEY] ?: "ocean")
                put("appearanceMode", prefs[AppPrefsKeys.APPEARANCE_MODE_KEY] ?: "system")
                put("reduceAnimations", prefs[AppPrefsKeys.REDUCE_ANIMATIONS_KEY] ?: true)
                put("quietHoursEnabled", prefs[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] ?: false)
                put("quietHoursStartMin", prefs[AppPrefsKeys.QUIET_HOURS_START_MIN_KEY] ?: (22 * 60 + 30))
                put("quietHoursEndMin", prefs[AppPrefsKeys.QUIET_HOURS_END_MIN_KEY] ?: (7 * 60))
                put("vaultPinHash", prefs[AppPrefsKeys.VAULT_PIN_HASH_KEY] ?: "")
                val voicesObj = JSONObject()
                SpeechFormatter.supportedLanguages.forEach { l ->
                    val v = prefs[stringPreferencesKey("${AppPrefsKeys.VOICE_NAME_PREFIX}${l.code}")].orEmpty()
                    if (v.isNotBlank()) voicesObj.put(l.code, v)
                }
                put("voices", voicesObj)
            }
            put("prefs", prefsObj)

            val arr = JSONArray()
            payments.forEach { p ->
                arr.put(JSONObject().apply {
                    put("amount", p.amount)
                    put("senderName", p.senderName ?: JSONObject.NULL)
                    put("appName", p.appName)
                    put("timestamp", p.timestamp)
                    put("rawMessage", p.rawMessage)
                })
            }
            put("payments", arr)
        }

        val plainBytes = root.toString().toByteArray(Charsets.UTF_8)
        val encrypted = encrypt(plainBytes, passphrase)

        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open backup destination")
        stream.use { it.write(encrypted); it.flush() }

        payments.size
    }

    suspend fun importEncryptedBackup(
        context: Context,
        uri: Uri,
        passphrase: String
    ): Result<BackupStats> = runCatching {
        require(passphrase.isNotEmpty()) { "Enter backup passphrase" }

        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Could not open backup file")
        val raw = stream.use { it.readBytes() }
        val plainBytes = decrypt(raw, passphrase)
        val root = JSONObject(String(plainBytes, Charsets.UTF_8))

        if (root.optString("app") != "BolPay") {
            error("Not a valid BolPay backup file")
        }

        val db = AppDatabase.getDatabase(context)
        val existingKeys = db.paymentDao().getAllOnce()
            .map { "${it.timestamp}|${it.amount}|${it.appName}" }
            .toHashSet()

        val arr = root.optJSONArray("payments") ?: JSONArray()
        val toInsert = mutableListOf<PaymentEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val ts = obj.getLong("timestamp")
            val amount = obj.getString("amount")
            val appName = obj.getString("appName")
            val dedupKey = "$ts|$amount|$appName"
            if (dedupKey !in existingKeys) {
                val sender = if (obj.isNull("senderName")) null else obj.optString("senderName").takeIf { it.isNotBlank() }
                toInsert.add(
                    PaymentEntity(
                        amount = amount,
                        senderName = sender,
                        appName = appName,
                        timestamp = ts,
                        rawMessage = obj.optString("rawMessage", "")
                    )
                )
                existingKeys.add(dedupKey)
            }
        }
        if (toInsert.isNotEmpty()) {
            db.paymentDao().insertAll(toInsert)
        }

        val prefsObj = root.optJSONObject("prefs")
        var settingsRestored = false
        if (prefsObj != null) {
            context.dataStore.edit { p ->
                if (prefsObj.has("language")) p[AppPrefsKeys.LANGUAGE_KEY] = prefsObj.getString("language")
                if (prefsObj.has("maxAmount")) p[AppPrefsKeys.MAX_AMOUNT_KEY] = prefsObj.getString("maxAmount")
                if (prefsObj.has("thresholdEnabled")) p[AppPrefsKeys.THRESHOLD_ENABLED_KEY] = prefsObj.getBoolean("thresholdEnabled")
                if (prefsObj.has("speechRate")) p[AppPrefsKeys.SPEECH_RATE_KEY] = prefsObj.getDouble("speechRate").toFloat()
                if (prefsObj.has("chimeEnabled")) p[AppPrefsKeys.CHIME_ENABLED_KEY] = prefsObj.getBoolean("chimeEnabled")
                if (prefsObj.has("phraseTemplate")) p[AppPrefsKeys.PHRASE_TEMPLATE_KEY] = prefsObj.getString("phraseTemplate")
                if (prefsObj.has("loudBoost")) p[AppPrefsKeys.LOUD_BOOST_KEY] = prefsObj.getBoolean("loudBoost")
                if (prefsObj.has("preferHdVoice")) p[AppPrefsKeys.PREFER_HD_VOICE_KEY] = prefsObj.getBoolean("preferHdVoice")
                if (prefsObj.has("themePalette")) p[AppPrefsKeys.THEME_PALETTE_KEY] = prefsObj.getString("themePalette")
                if (prefsObj.has("appearanceMode")) p[AppPrefsKeys.APPEARANCE_MODE_KEY] = prefsObj.getString("appearanceMode")
                if (prefsObj.has("reduceAnimations")) p[AppPrefsKeys.REDUCE_ANIMATIONS_KEY] = prefsObj.getBoolean("reduceAnimations")
                if (prefsObj.has("quietHoursEnabled")) p[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] = prefsObj.getBoolean("quietHoursEnabled")
                if (prefsObj.has("quietHoursStartMin")) p[AppPrefsKeys.QUIET_HOURS_START_MIN_KEY] = prefsObj.getInt("quietHoursStartMin")
                if (prefsObj.has("quietHoursEndMin")) p[AppPrefsKeys.QUIET_HOURS_END_MIN_KEY] = prefsObj.getInt("quietHoursEndMin")
                if (prefsObj.has("vaultPinHash")) {
                    val pin = prefsObj.optString("vaultPinHash", "")
                    if (pin.isNotBlank()) p[AppPrefsKeys.VAULT_PIN_HASH_KEY] = pin
                }
                prefsObj.optJSONObject("voices")?.let { voicesObj ->
                    val keys = voicesObj.keys()
                    while (keys.hasNext()) {
                        val lang = keys.next()
                        p[stringPreferencesKey("${AppPrefsKeys.VOICE_NAME_PREFIX}$lang")] = voicesObj.getString(lang)
                    }
                }
            }
            settingsRestored = true
        }

        BackupStats(paymentsCount = toInsert.size, settingsRestored = settingsRestored)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    private fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val cipherText = cipher.doFinal(plain)

        val out = ByteArrayOutputStream(MAGIC.size + 1 + SALT_LEN + IV_LEN + cipherText.size)
        out.write(MAGIC)
        out.write(FORMAT_VERSION.toInt())
        out.write(salt)
        out.write(iv)
        out.write(cipherText)
        return out.toByteArray()
    }

    private fun decrypt(data: ByteArray, passphrase: String): ByteArray {
        if (data.size < MAGIC.size + 1 + SALT_LEN + IV_LEN + 16) {
            error("Backup file is corrupted or too short")
        }
        val buf = ByteBuffer.wrap(data)
        val magic = ByteArray(MAGIC.size).also { buf.get(it) }
        if (!magic.contentEquals(MAGIC)) error("Not a BolPay encrypted backup")
        val version = buf.get()
        if (version != FORMAT_VERSION) error("Unsupported backup version ($version)")

        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }
        val cipherText = ByteArray(buf.remaining()).also { buf.get(it) }

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return try {
            cipher.doFinal(cipherText)
        } catch (_: Exception) {
            error("Incorrect passphrase or corrupted backup file")
        }
    }
}
