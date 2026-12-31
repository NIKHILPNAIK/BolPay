package com.bolpay.app.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DebugLogEntry(
    val timestamp: Long,
    val source: String,
    val status: String, // ANNOUNCED | QUEUED_CALL | SKIPPED | IGNORED
    val detail: String
)

/**
 * Local-only ring buffer storing the last 20 notification decisions so users can
 * inspect why an alert was announced, skipped, queued, or ignored.
 * Never uploaded anywhere; cleared when toggled off or cleared manually.
 */
object DebugLogStore {

    private const val MAX_ENTRIES = 20
    private const val FILE_NAME = "debug_log.json"
    private val lock = Any()
    private var loaded = false

    private val _entries = MutableStateFlow<List<DebugLogEntry>>(emptyList())
    val entries: StateFlow<List<DebugLogEntry>> = _entries.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            loaded = true
            _entries.value = readFromDisk(context)
        }
    }

    fun record(context: Context, source: String, status: String, detail: String) {
        val entry = DebugLogEntry(
            timestamp = System.currentTimeMillis(),
            source = source.take(40),
            status = status,
            detail = detail.replace("\n", " ").take(140)
        )
        synchronized(lock) {
            if (!loaded) {
                loaded = true
                _entries.value = readFromDisk(context)
            }
            val updated = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
            _entries.value = updated
            writeToDisk(context, updated)
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            loaded = true
            _entries.value = emptyList()
            runCatching { File(context.filesDir, FILE_NAME).delete() }
        }
    }

    fun formatForCopy(list: List<DebugLogEntry>): String {
        val fmt = SimpleDateFormat("dd MMM HH:mm:ss", Locale.ROOT)
        if (list.isEmpty()) return "BolPay Debug Log — empty"
        return buildString {
            appendLine("BolPay Local Notification Log (last ${list.size}):")
            list.forEach { e ->
                appendLine("[${fmt.format(Date(e.timestamp))}] ${e.status} | ${e.source} | ${e.detail}")
            }
        }.trim()
    }

    private fun readFromDisk(context: Context): List<DebugLogEntry> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DebugLogEntry(
                timestamp = o.getLong("ts"),
                source = o.optString("src"),
                status = o.optString("st"),
                detail = o.optString("dt")
            )
        }.take(MAX_ENTRIES)
    }.getOrDefault(emptyList())

    private fun writeToDisk(context: Context, list: List<DebugLogEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(JSONObject().apply {
                    put("ts", e.timestamp)
                    put("src", e.source)
                    put("st", e.status)
                    put("dt", e.detail)
                })
            }
            File(context.filesDir, FILE_NAME).writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
