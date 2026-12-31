package com.bolpay.app.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class QueuedPaymentAlert(
    val amount: String,
    val appName: String,
    val senderName: String?,
    val timestamp: Long
)

/**
 * Stores payments that arrived while the phone was in an active voice call.
 * Automatically drained when the call ends — or replayed manually from the Home pill banner.
 */
object CallQueueStore {

    private const val MAX_QUEUE = 15
    private const val FILE_NAME = "call_queue.json"
    private val lock = Any()
    private var loaded = false

    private val _queued = MutableStateFlow<List<QueuedPaymentAlert>>(emptyList())
    val queued: StateFlow<List<QueuedPaymentAlert>> = _queued.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            loaded = true
            _queued.value = readFromDisk(context)
        }
    }

    fun enqueue(context: Context, alert: QueuedPaymentAlert) {
        synchronized(lock) {
            if (!loaded) {
                loaded = true
                _queued.value = readFromDisk(context)
            }
            val updated = (_queued.value + alert).takeLast(MAX_QUEUE)
            _queued.value = updated
            writeToDisk(context, updated)
        }
    }

    fun drainAll(context: Context): List<QueuedPaymentAlert> {
        synchronized(lock) {
            if (!loaded) {
                loaded = true
                _queued.value = readFromDisk(context)
            }
            val snapshot = _queued.value
            if (snapshot.isNotEmpty()) {
                _queued.value = emptyList()
                runCatching { File(context.filesDir, FILE_NAME).delete() }
            }
            return snapshot
        }
    }

    private fun readFromDisk(context: Context): List<QueuedPaymentAlert> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            QueuedPaymentAlert(
                amount = o.getString("amt"),
                appName = o.getString("app"),
                senderName = if (o.isNull("snd")) null else o.optString("snd").takeIf { it.isNotBlank() },
                timestamp = o.optLong("ts", System.currentTimeMillis())
            )
        }
    }.getOrDefault(emptyList())

    private fun writeToDisk(context: Context, list: List<QueuedPaymentAlert>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { a ->
                arr.put(JSONObject().apply {
                    put("amt", a.amount)
                    put("app", a.appName)
                    put("snd", a.senderName ?: JSONObject.NULL)
                    put("ts", a.timestamp)
                })
            }
            File(context.filesDir, FILE_NAME).writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
