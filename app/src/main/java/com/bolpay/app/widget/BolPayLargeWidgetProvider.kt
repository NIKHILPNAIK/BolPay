package com.bolpay.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.bolpay.app.MainActivity
import com.bolpay.app.R
import com.bolpay.app.data.local.AppDatabase
import com.bolpay.app.data.prefs.AppPrefsKeys
import com.bolpay.app.data.prefs.dataStore
import com.bolpay.app.data.prefs.savePaused
import com.bolpay.app.service.BolPayTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Privacy-first 4×2 Home Screen Widget showing the last 3 payments (never daily totals)
 * plus a 1-tap Mute / Resume toggle.
 */
class BolPayLargeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateInternal(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BolPayWidgetProvider.ACTION_TOGGLE_MUTE) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = context.dataStore.data.first()
                    val currentlyPaused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
                    context.savePaused(!currentlyPaused)
                    BolPayWidgetProvider.refreshAllSync(context)
                    BolPayTileService.requestRefresh(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        suspend fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BolPayLargeWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateInternal(context, manager, ids)
        }

        private suspend fun updateInternal(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray
        ) {
            val prefs = context.dataStore.data.first()
            val isPaused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
            val recent = runCatching {
                AppDatabase.getDatabase(context).paymentDao().getRecent(3)
            }.getOrDefault(emptyList())

            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

            val openPending = PendingIntent.getActivity(
                context,
                301,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val togglePending = PendingIntent.getBroadcast(
                context,
                302,
                Intent(context, BolPayLargeWidgetProvider::class.java).apply {
                    action = BolPayWidgetProvider.ACTION_TOGGLE_MUTE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_bolpay_large).apply {
                setImageViewResource(
                    R.id.large_status_dot,
                    if (isPaused) R.drawable.widget_dot_muted else R.drawable.widget_dot_live
                )
                setTextViewText(
                    R.id.large_status_label,
                    if (isPaused) "BOLPAY · MUTED" else "BOLPAY · RECENT 3"
                )
                setTextViewText(R.id.large_mute_btn, if (isPaused) "Resume" else "Mute")
                setInt(
                    R.id.large_mute_btn,
                    "setBackgroundResource",
                    if (isPaused) R.drawable.widget_btn_muted else R.drawable.widget_btn_active
                )

                val rows = listOf(
                    Triple(R.id.large_row_1, R.id.large_row1_title, R.id.large_row1_amount),
                    Triple(R.id.large_row_2, R.id.large_row2_title, R.id.large_row2_amount),
                    Triple(R.id.large_row_3, R.id.large_row3_title, R.id.large_row3_amount)
                )
                if (recent.isEmpty()) {
                    setViewVisibility(R.id.large_row_1, View.VISIBLE)
                    setTextViewText(R.id.large_row1_title, "Waiting for payments…")
                    setTextViewText(R.id.large_row1_amount, "")
                    setViewVisibility(R.id.large_row_2, View.GONE)
                    setViewVisibility(R.id.large_row_3, View.GONE)
                } else {
                    rows.forEachIndexed { idx, (containerId, titleId, amtId) ->
                        val p = recent.getOrNull(idx)
                        if (p == null) {
                            setViewVisibility(containerId, View.GONE)
                        } else {
                            val who = p.senderName?.takeIf { it.isNotBlank() } ?: p.appName
                            setViewVisibility(containerId, View.VISIBLE)
                            setTextViewText(titleId, "$who · ${timeFmt.format(Date(p.timestamp))}")
                            setTextViewText(amtId, "+${p.amount}")
                        }
                    }
                }

                setOnClickPendingIntent(R.id.large_root, openPending)
                setOnClickPendingIntent(R.id.large_mute_btn, togglePending)
            }
            widgetIds.forEach { manager.updateAppWidget(it, views) }
        }
    }
}
