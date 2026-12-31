package com.bolpay.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
 * Privacy-first BolPay Home Screen Widget:
 * Shows live listening status, the latest payment (never daily totals),
 * and a 1-tap Mute / Resume button.
 */
class BolPayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_MUTE) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = context.dataStore.data.first()
                    val currentlyPaused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
                    context.savePaused(!currentlyPaused)
                    refreshAllSync(context)
                    BolPayTileService.requestRefresh(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_MUTE = "com.bolpay.app.widget.ACTION_TOGGLE_MUTE"

        /** Triggers an immediate refresh of ALL BolPay home screen widgets (4×1, 2×1 pill, 4×2 recent 3). */
        fun refreshAll(context: Context) {
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                refreshAllSync(appCtx)
            }
        }

        suspend fun refreshAllSync(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(
                ComponentName(appCtx, BolPayWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                updateWidgetsInternal(appCtx, manager, ids)
            }
            BolPayPillWidgetProvider.updateAll(appCtx)
            BolPayLargeWidgetProvider.updateAll(appCtx)
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray
        ) {
            if (widgetIds.isEmpty()) return

            val prefs = context.dataStore.data.first()
            val isPaused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
            val latest = runCatching {
                AppDatabase.getDatabase(context).paymentDao().getLatest()
            }.getOrNull()

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                101,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val toggleIntent = Intent(context, BolPayWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_MUTE
            }
            val togglePending = PendingIntent.getBroadcast(
                context,
                102,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_bolpay).apply {
                setImageViewResource(
                    R.id.widget_status_dot,
                    if (isPaused) R.drawable.widget_dot_muted else R.drawable.widget_dot_live
                )
                setTextViewText(
                    R.id.widget_status_label,
                    if (isPaused) "BOLPAY · MUTED" else "BOLPAY · LIVE"
                )
                setTextViewText(
                    R.id.widget_amount,
                    latest?.amount ?: "Waiting…"
                )
                setTextViewText(
                    R.id.widget_subtitle,
                    if (latest != null) {
                        val who = latest.senderName?.takeIf { it.isNotBlank() } ?: latest.appName
                        val time = SimpleDateFormat("h:mm a", Locale.getDefault())
                            .format(Date(latest.timestamp))
                        "from $who • $time"
                    } else {
                        "Tap to open BolPay"
                    }
                )
                setTextViewText(
                    R.id.widget_mute_btn,
                    if (isPaused) "Resume" else "Mute"
                )
                setInt(
                    R.id.widget_mute_btn,
                    "setBackgroundResource",
                    if (isPaused) R.drawable.widget_btn_muted else R.drawable.widget_btn_active
                )

                setOnClickPendingIntent(R.id.widget_root, openPending)
                setOnClickPendingIntent(R.id.widget_mute_btn, togglePending)
            }

            widgetIds.forEach { id -> manager.updateAppWidget(id, views) }
        }
    }
}
