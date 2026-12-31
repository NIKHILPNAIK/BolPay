package com.bolpay.app.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.bolpay.app.data.prefs.AppPrefsKeys
import com.bolpay.app.data.prefs.dataStore
import com.bolpay.app.data.prefs.savePaused
import com.bolpay.app.widget.BolPayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Android Quick Settings Tile ("BolPay").
 * Lets users swipe down from any screen and toggle Mute / Active with one tap.
 */
class BolPayTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val prefs = applicationContext.dataStore.data.first()
            val paused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
            val newPaused = !paused
            applicationContext.savePaused(newPaused)
            BolPayWidgetProvider.refreshAll(applicationContext)
            updateTileState(newPaused)
        }
    }

    private fun refreshTile() {
        scope.launch {
            val prefs = applicationContext.dataStore.data.first()
            val paused = prefs[AppPrefsKeys.PAUSED_KEY] ?: false
            updateTileState(paused)
        }
    }

    private fun updateTileState(isPaused: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isPaused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = "BolPay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isPaused) "Muted" else "Listening"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, BolPayTileService::class.java)
                )
            }
        }
    }
}
