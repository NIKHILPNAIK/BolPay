package com.bolpay.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing a single detected incoming UPI payment.
 * All data stays 100% local on the device — no internet, no bank login, no backend.
 */
@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,

    @ColumnInfo(name = "amount") val amount: String,          // e.g. "₹500"
    @ColumnInfo(name = "sender_name") val senderName: String?, // e.g. "Ramesh" (best-effort)
    @ColumnInfo(name = "app_name") val appName: String,        // e.g. "PhonePe", "Google Pay", "Paytm"
    @ColumnInfo(name = "timestamp") val timestamp: Long,       // epoch millis
    @ColumnInfo(name = "raw_message") val rawMessage: String   // full notification text for debugging
)
