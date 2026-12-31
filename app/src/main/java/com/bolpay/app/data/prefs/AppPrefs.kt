package com.bolpay.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val PREF_NAME = "bolpay_prefs"

val Context.dataStore by preferencesDataStore(name = PREF_NAME)

object AppPrefsKeys {
    val LANGUAGE_KEY = stringPreferencesKey("selected_language") // en | kn | hi | ta | te | ml
    val MAX_AMOUNT_KEY = stringPreferencesKey("max_announce_amount")
    val THRESHOLD_ENABLED_KEY = booleanPreferencesKey("threshold_enabled")
    val SPEECH_RATE_KEY = floatPreferencesKey("speech_rate")
    val CHIME_ENABLED_KEY = booleanPreferencesKey("chime_enabled")
    val CHIME_SOUND_KEY = stringPreferencesKey("chime_sound") // default | custom
    val CUSTOM_CHIME_PATH_KEY = stringPreferencesKey("custom_chime_path")
    val CUSTOM_CHIME_NAME_KEY = stringPreferencesKey("custom_chime_name")
    val PHRASE_TEMPLATE_KEY = stringPreferencesKey("phrase_template") // amount_only | amount_app | sender_first | formal
    val LOUD_BOOST_KEY = booleanPreferencesKey("loud_boost") // temporarily max volume + LoudnessEnhancer gain
    val PAUSED_KEY = booleanPreferencesKey("announcements_paused")
    val VOICE_NAME_PREFIX = "voice_name_"
    val PREFER_HD_VOICE_KEY = booleanPreferencesKey("prefer_hd_voice")
    val VAULT_PIN_HASH_KEY = stringPreferencesKey("vault_pin_hash")
    val THEME_PALETTE_KEY = stringPreferencesKey("theme_palette") // neo | coral | mono | pop
    val APPEARANCE_MODE_KEY = stringPreferencesKey("appearance_mode") // system | light | dark
    val REDUCE_ANIMATIONS_KEY = booleanPreferencesKey("reduce_animations") // true = minimal motion for low-end devices
    val QUIET_HOURS_ENABLED_KEY = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_HOURS_START_MIN_KEY = intPreferencesKey("quiet_hours_start_min") // minutes since midnight
    val QUIET_HOURS_END_MIN_KEY = intPreferencesKey("quiet_hours_end_min")
    val COMPACT_DENSITY_KEY = booleanPreferencesKey("compact_density") // tighter payment list rows
    val SMS_FALLBACK_ENABLED_KEY = booleanPreferencesKey("sms_fallback_enabled") // opt-in bank SMS fallback
    val AUTO_CLEAN_DAYS_KEY = intPreferencesKey("auto_clean_days") // 0 = off | 30 | 90 | 180
    val DEBUG_LOG_ENABLED_KEY = booleanPreferencesKey("debug_log_enabled") // local-only notification debugger
    const val APP_CHIME_PATH_PREFIX = "custom_chime_path_"
    const val APP_CHIME_NAME_PREFIX = "custom_chime_name_"
}

// ---------- Write helpers ----------

suspend fun Context.saveLanguage(lang: String) =
    dataStore.edit { it[AppPrefsKeys.LANGUAGE_KEY] = lang }

suspend fun Context.saveMaxAmount(amount: String) =
    dataStore.edit { it[AppPrefsKeys.MAX_AMOUNT_KEY] = amount }

suspend fun Context.saveThresholdEnabled(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.THRESHOLD_ENABLED_KEY] = enabled }

suspend fun Context.saveSpeechRate(rate: Float) =
    dataStore.edit { it[AppPrefsKeys.SPEECH_RATE_KEY] = rate }

suspend fun Context.saveChimeEnabled(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.CHIME_ENABLED_KEY] = enabled }

suspend fun Context.saveChimeSound(chimeId: String) =
    dataStore.edit { it[AppPrefsKeys.CHIME_SOUND_KEY] = chimeId }

suspend fun Context.saveCustomChime(path: String, displayName: String) =
    dataStore.edit {
        it[AppPrefsKeys.CUSTOM_CHIME_PATH_KEY] = path
        it[AppPrefsKeys.CUSTOM_CHIME_NAME_KEY] = displayName
        it[AppPrefsKeys.CHIME_SOUND_KEY] = "custom"
    }

suspend fun Context.clearCustomChime() =
    dataStore.edit {
        it.remove(AppPrefsKeys.CUSTOM_CHIME_PATH_KEY)
        it.remove(AppPrefsKeys.CUSTOM_CHIME_NAME_KEY)
        it[AppPrefsKeys.CHIME_SOUND_KEY] = "default"
    }

suspend fun Context.savePhraseTemplate(templateId: String) =
    dataStore.edit { it[AppPrefsKeys.PHRASE_TEMPLATE_KEY] = templateId }

suspend fun Context.saveLoudBoost(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.LOUD_BOOST_KEY] = enabled }

suspend fun Context.savePaused(paused: Boolean) =
    dataStore.edit { it[AppPrefsKeys.PAUSED_KEY] = paused }

suspend fun Context.saveVoiceName(lang: String, voiceName: String) =
    dataStore.edit {
        it[stringPreferencesKey("${AppPrefsKeys.VOICE_NAME_PREFIX}$lang")] = voiceName
    }

suspend fun Context.savePreferHdVoice(preferHd: Boolean) =
    dataStore.edit { it[AppPrefsKeys.PREFER_HD_VOICE_KEY] = preferHd }

suspend fun Context.saveVaultPinHash(hash: String) =
    dataStore.edit { it[AppPrefsKeys.VAULT_PIN_HASH_KEY] = hash }

suspend fun Context.saveThemePalette(palette: String) =
    dataStore.edit { it[AppPrefsKeys.THEME_PALETTE_KEY] = palette }

suspend fun Context.saveAppearanceMode(mode: String) =
    dataStore.edit { it[AppPrefsKeys.APPEARANCE_MODE_KEY] = mode }

suspend fun Context.saveReduceAnimations(reduce: Boolean) =
    dataStore.edit { it[AppPrefsKeys.REDUCE_ANIMATIONS_KEY] = reduce }

suspend fun Context.saveQuietHours(enabled: Boolean, startMin: Int, endMin: Int) =
    dataStore.edit {
        it[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] = enabled
        it[AppPrefsKeys.QUIET_HOURS_START_MIN_KEY] = startMin.coerceIn(0, 1439)
        it[AppPrefsKeys.QUIET_HOURS_END_MIN_KEY] = endMin.coerceIn(0, 1439)
    }

suspend fun Context.saveQuietHoursEnabled(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] = enabled }

suspend fun Context.saveCompactDensity(compact: Boolean) =
    dataStore.edit { it[AppPrefsKeys.COMPACT_DENSITY_KEY] = compact }

suspend fun Context.saveSmsFallbackEnabled(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.SMS_FALLBACK_ENABLED_KEY] = enabled }

suspend fun Context.saveAutoCleanDays(days: Int) =
    dataStore.edit { it[AppPrefsKeys.AUTO_CLEAN_DAYS_KEY] = days }

suspend fun Context.saveDebugLogEnabled(enabled: Boolean) =
    dataStore.edit { it[AppPrefsKeys.DEBUG_LOG_ENABLED_KEY] = enabled }

suspend fun Context.saveAppChime(appKey: String, path: String, displayName: String) =
    dataStore.edit {
        it[stringPreferencesKey("${AppPrefsKeys.APP_CHIME_PATH_PREFIX}$appKey")] = path
        it[stringPreferencesKey("${AppPrefsKeys.APP_CHIME_NAME_PREFIX}$appKey")] = displayName
    }

suspend fun Context.clearAppChime(appKey: String) =
    dataStore.edit {
        it.remove(stringPreferencesKey("${AppPrefsKeys.APP_CHIME_PATH_PREFIX}$appKey"))
        it.remove(stringPreferencesKey("${AppPrefsKeys.APP_CHIME_NAME_PREFIX}$appKey"))
    }

// ---------- Read helpers ----------

val Context.language: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.LANGUAGE_KEY] ?: "en" }.distinctUntilChanged()

val Context.maxAmount: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.MAX_AMOUNT_KEY] ?: "2000" }.distinctUntilChanged()

val Context.thresholdEnabled: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.THRESHOLD_ENABLED_KEY] ?: true }.distinctUntilChanged()

val Context.speechRate: Flow<Float>
    get() = dataStore.data.map { it[AppPrefsKeys.SPEECH_RATE_KEY] ?: 0.90f }.distinctUntilChanged()

val Context.chimeEnabled: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.CHIME_ENABLED_KEY] ?: true }.distinctUntilChanged()

val Context.chimeSound: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.CHIME_SOUND_KEY] ?: "default" }.distinctUntilChanged()

val Context.customChimePath: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.CUSTOM_CHIME_PATH_KEY] ?: "" }.distinctUntilChanged()

val Context.customChimeName: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.CUSTOM_CHIME_NAME_KEY] ?: "" }.distinctUntilChanged()

val Context.phraseTemplate: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.PHRASE_TEMPLATE_KEY] ?: "amount_app" }.distinctUntilChanged()

val Context.loudBoost: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.LOUD_BOOST_KEY] ?: false }.distinctUntilChanged()

val Context.announcementsPaused: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.PAUSED_KEY] ?: false }.distinctUntilChanged()

fun Context.voiceNameFor(lang: String): Flow<String> =
    dataStore.data.map {
        it[stringPreferencesKey("${AppPrefsKeys.VOICE_NAME_PREFIX}$lang")] ?: ""
    }.distinctUntilChanged()

val Context.preferHdVoice: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.PREFER_HD_VOICE_KEY] ?: true }.distinctUntilChanged()

val Context.vaultPinHash: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.VAULT_PIN_HASH_KEY] ?: "" }.distinctUntilChanged()

val Context.themePalette: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.THEME_PALETTE_KEY] ?: "neo" }.distinctUntilChanged()

val Context.appearanceMode: Flow<String>
    get() = dataStore.data.map { it[AppPrefsKeys.APPEARANCE_MODE_KEY] ?: "system" }.distinctUntilChanged()

val Context.reduceAnimations: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.REDUCE_ANIMATIONS_KEY] ?: true }.distinctUntilChanged()

val Context.quietHoursEnabled: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.QUIET_HOURS_ENABLED_KEY] ?: false }.distinctUntilChanged()

val Context.quietHoursStartMin: Flow<Int>
    get() = dataStore.data.map { it[AppPrefsKeys.QUIET_HOURS_START_MIN_KEY] ?: (22 * 60 + 30) }.distinctUntilChanged()

val Context.quietHoursEndMin: Flow<Int>
    get() = dataStore.data.map { it[AppPrefsKeys.QUIET_HOURS_END_MIN_KEY] ?: (7 * 60) }.distinctUntilChanged()

val Context.compactDensity: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.COMPACT_DENSITY_KEY] ?: false }.distinctUntilChanged()

val Context.smsFallbackEnabled: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.SMS_FALLBACK_ENABLED_KEY] ?: false }.distinctUntilChanged()

val Context.autoCleanDays: Flow<Int>
    get() = dataStore.data.map { it[AppPrefsKeys.AUTO_CLEAN_DAYS_KEY] ?: 0 }.distinctUntilChanged()

val Context.debugLogEnabled: Flow<Boolean>
    get() = dataStore.data.map { it[AppPrefsKeys.DEBUG_LOG_ENABLED_KEY] ?: false }.distinctUntilChanged()

fun Context.appChimeName(appKey: String): Flow<String> =
    dataStore.data.map {
        it[stringPreferencesKey("${AppPrefsKeys.APP_CHIME_NAME_PREFIX}$appKey")] ?: ""
    }.distinctUntilChanged()

fun Context.appChimePath(appKey: String): Flow<String> =
    dataStore.data.map {
        it[stringPreferencesKey("${AppPrefsKeys.APP_CHIME_PATH_PREFIX}$appKey")] ?: ""
    }.distinctUntilChanged()
