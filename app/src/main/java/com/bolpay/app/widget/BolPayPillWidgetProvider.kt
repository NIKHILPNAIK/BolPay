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

/**
 * Ultra-compact 2×1 Pill widget: status dot + latest amount (or "BolPay") + 1-tap ON/MUTED toggle.
 */
class BolPayPillWidgetProvider : AppWidgetProvider() {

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
            val ids = manager.getAppWidgetIds(ComponentName(context, BolPayPillWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateInternal(context, manager, ids)
        }

        private suspend fun updateInternal(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray
        ) {
            val prefs = context.dataStore.data.first()
            val isPaused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
            val latest = runCatching {
                AppDatabase.getDatabase(context).paymentDao().getLatest()
            }.getOrNull()

            val openPending = PendingIntent.getActivity(
                context,
                201,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val togglePending = PendingIntent.getBroadcast(
                context,
                202,
                Intent(context, BolPayPillWidgetProvider::class.java).apply {
                    action = BolPayWidgetProvider.ACTION_TOGGLE_MUTE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_bolpay_pill).apply {
                setImageViewResource(
                    R.id.pill_dot,
                    if (isPaused) R.drawable.widget_dot_muted else R.drawable.widget_dot_live
                )
                setTextViewText(R.id.pill_text, latest?.amount ?: "BolPay")
                setTextViewText(R.id.pill_toggle_btn, if (isPaused) "OFF" else "ON")
                setInt(
                    R.id.pill_toggle_btn,
                    "setBackgroundResource",
                    if (isPaused) R.drawable.widget_btn_muted else R.drawable.widget_btn_active
                )
                setOnClickPendingIntent(R.id.pill_root, openPending)
                setOnClickPendingIntent(R.id.pill_toggle_btn, togglePending)
            }
            widgetIds.forEach { manager.updateAppWidget(it, views) }
        }
    }
}
