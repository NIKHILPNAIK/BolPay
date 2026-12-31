package com.bolpay.app.utils

import android.content.Context
import android.net.Uri
import com.bolpay.app.data.local.PaymentEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports BolPay payment history to a clean UTF-8 CSV (with BOM so Excel displays ₹ properly).
 */
object CsvExporter {

    fun writeCsv(context: Context, uri: Uri, payments: List<PaymentEntity>): Result<Int> {
        return runCatching {
            val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.ROOT)
            val sorted = payments.sortedByDescending { it.timestamp }

            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Could not open destination file")

            out.use { stream ->
                val writer = stream.bufferedWriter(Charsets.UTF_8)
                // UTF-8 BOM for Microsoft Excel compatibility with ₹ and Indic scripts
                writer.write("\uFEFF")
                writer.write("Date,Time,Amount (INR),Sender,App,Alert Text\n")
                for (p in sorted) {
                    val d = Date(p.timestamp)
                    val numericAmount = p.amount.replace("₹", "").replace(",", "").trim()
                    val row = listOf(
                        dateFmt.format(d),
                        timeFmt.format(d),
                        numericAmount,
                        p.senderName.orEmpty(),
                        p.appName,
                        p.rawMessage
                    ).joinToString(",") { escapeCsv(it) }
                    writer.write(row)
                    writer.write("\n")
                }
                writer.flush()
            }
            sorted.size
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"') || clean.startsWith("=") || clean.startsWith("+") || clean.startsWith("@")) {
            val safe = if (clean.startsWith("=") || clean.startsWith("+") || clean.startsWith("@")) "'$clean" else clean
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
