package com.bolpay.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.bolpay.app.data.prefs.AppPrefsKeys
import com.bolpay.app.data.prefs.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opt-in direct bank SMS fallback receiver (disabled by default for privacy).
 * Reuses PaymentAnnouncerService's shared parser, duplicate filter, database, and single TTS engine
 * so zero extra memory or duplicate announcements are created.
 */
class SmsPaymentReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = appCtx.dataStore.data.first()
                val enabled = prefs[AppPrefsKeys.SMS_FALLBACK_ENABLED_KEY] ?: false
                if (!enabled) return@launch

                val sender = messages.firstOrNull()?.displayOriginatingAddress?.trim().orEmpty()
                val body = messages.joinToString("") { it.displayMessageBody.orEmpty() }.trim()
                if (body.isBlank()) return@launch

                Log.i("BolPay", "SMS fallback received from=$sender")
                PaymentAnnouncerService.handleExternalSms(appCtx, sender, body)
            } finally {
                pending.finish()
            }
        }
    }
}
