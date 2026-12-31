package com.bolpay.app.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Requests Android to rebind the NotificationListenerService after device reboot
 * (calling startService on a NotificationListenerService is restricted on API 26+).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                NotificationListenerService.requestRebind(
                    ComponentName(context, PaymentAnnouncerService::class.java)
                )
            } catch (e: Exception) {
                Log.w("BolPay", "Failed to request listener rebind after boot", e)
            }
        }
    }
}
