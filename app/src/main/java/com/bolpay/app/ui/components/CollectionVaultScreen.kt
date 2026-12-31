package com.bolpay.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.ui.theme.bolPayCardBorder
import com.bolpay.app.ui.theme.popCardShadow
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Private Collection Vault — only accessible after biometric / device PIN authentication.
 * Auto-locks when leaving the screen or backgrounding the app.
 */
@Composable
fun CollectionVaultScreen(
    payments: List<PaymentEntity>,
    currentLang: String,
    onLockAndBack: () -> Unit,
    onShareSummary: (todayTotal: Double, todayCount: Int, todayPayments: List<PaymentEntity>) -> Unit,
    onExportCsv: () -> Unit
) {
    val stats = remember(payments) {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayMs = 86_400_000L
        val startOfWeek = startOfDay - (6L * dayMs)
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())

        fun amt(p: PaymentEntity): Double =
            p.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0

        val today = payments.filter { it.timestamp >= startOfDay }
        val week = payments.filter { it.timestamp >= startOfWeek }
        val breakdown = today
            .groupBy { it.appName }
            .map { (app, list) -> Triple(app, list.sumOf(::amt), list.size) }
            .sortedByDescending { it.second }

        val dailyTotals = (6 downTo 0).map { offset ->
            val dStart = startOfDay - (offset * dayMs)
            val dEnd = dStart + dayMs
            val sum = payments.filter { it.timestamp in dStart until dEnd }.sumOf(::amt)
            val label = if (offset == 0) "Today" else dayFmt.format(Date(dStart)).take(3)
            DailyBar(label = label, amount = sum, isToday = offset == 0)
        }

        VaultStats(
            todayPayments = today,
            todayTotal = today.sumOf(::amt),
            weekTotal = week.sumOf(::amt),
            allTimeTotal = payments.sumOf(::amt),
            byApp = breakdown,
            dailyBars = dailyTotals
        )
    }
    val todayPayments = stats.todayPayments
    val todayTotal = stats.todayTotal
    val weekTotal = stats.weekTotal
    val allTimeTotal = stats.allTimeTotal
    val byApp = stats.byApp
    val dailyBars = stats.dailyBars

    val fmt = remember {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
            maximumFractionDigits = 2
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item(key = "vault-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .bouncyClick(pressedScale = 0.88f, onClick = onLockAndBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Lock and go back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = if (currentLang == "kn") "ಸಂಗ್ರಹ ವಾಲ್ಟ್" else "Collection Vault",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    modifier = Modifier.bouncyClick(pressedScale = 0.92f, onClick = onLockAndBack),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (currentLang == "kn") "ಲಾಕ್" else "Lock",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // --- Today's Total Hero ---
        item(key = "vault-today") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .popCardShadow(cornerRadius = 24.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                border = bolPayCardBorder()
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentLang == "kn") "ಇಂದಿನ ಒಟ್ಟು ಸಂಗ್ರಹ" else "TODAY'S COLLECTION",
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f))
                                .bouncyClick(pressedScale = 0.88f) {
                                    onShareSummary(todayTotal, todayPayments.size, todayPayments)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share summary",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "₹${fmt.format(todayTotal)}",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (currentLang == "kn") {
                            "${todayPayments.size} ಪಾವತಿಗಳು"
                        } else {
                            if (todayPayments.size == 1) "1 payment today" else "${todayPayments.size} payments today"
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // --- Week & All-Time Bento Row ---
        item(key = "vault-stats") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    label = if (currentLang == "kn") "7 ದಿನಗಳು" else "LAST 7 DAYS",
                    value = "₹${fmt.format(weekTotal)}"
                )
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    label = if (currentLang == "kn") "ಒಟ್ಟು" else "ALL TIME",
                    value = "₹${fmt.format(allTimeTotal)}"
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // --- 7-Day Collection Bar Chart ---
        item(key = "vault-chart") {
            val maxBar = remember(dailyBars) { dailyBars.maxOfOrNull { it.amount }?.coerceAtLeast(1.0) ?: 1.0 }
            val reduceMotion = LocalReduceMotion.current
            var started by remember { mutableStateOf(reduceMotion) }
            LaunchedEffect(Unit) { started = true }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .popCardShadow(cornerRadius = 20.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = bolPayCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentLang == "kn") "7 ದಿನಗಳ ಗ್ರಾಫ್" else "Last 7 Days",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Peak ₹${fmt.format(dailyBars.maxOfOrNull { it.amount } ?: 0.0)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dailyBars.forEachIndexed { idx, bar ->
                            val rawFrac = if (bar.amount > 0.0) (bar.amount / maxBar).toFloat().coerceIn(0.10f, 1f) else 0.05f
                            val animFrac by animateFloatAsState(
                                targetValue = if (started) rawFrac else 0.05f,
                                animationSpec = if (reduceMotion) tween(0) else tween(500, delayMillis = idx * 45, easing = FastOutSlowInEasing),
                                label = "dayBar$idx"
                            )
                            val barColor = when {
                                bar.isToday -> MaterialTheme.colorScheme.primary
                                bar.amount > 0.0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Fixed-height bar + value slot so all 7 day labels sit on one clean baseline and never clip
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(112.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    if (bar.amount > 0.0) {
                                        Text(
                                            text = "₹${compactAmount(bar.amount)}",
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (bar.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((84f * animFrac).dp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                            .background(barColor)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = bar.label,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = if (bar.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // --- Export CSV Action ---
        item(key = "vault-export") {
            OutlinedButton(
                onClick = onExportCsv,
                enabled = payments.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (currentLang == "kn") "CSV ಎಕ್ಸ್‌ಪೋರ್ಟ್ ಮಾಡಿ" else "Export All Payments (CSV)",
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // --- Per-App Breakdown ---
        item(key = "vault-breakdown") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .popCardShadow(cornerRadius = 20.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = bolPayCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = if (currentLang == "kn") "ಆ್ಯಪ್ ಪ್ರಕಾರ ವಿವರ" else "Today by App",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (byApp.isEmpty()) {
                        Text(
                            text = if (currentLang == "kn") "ಇಂದು ಯಾವುದೇ ಪಾವತಿಗಳಿಲ್ಲ"
                            else "No payments recorded today yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        byApp.forEachIndexed { idx, (app, sum, count) ->
                            val (color, _) = appBadgeStyle(app)
                            val targetFrac = if (todayTotal > 0.0) (sum / todayTotal).toFloat().coerceIn(0f, 1f) else 0f
                            val reduceMotion = LocalReduceMotion.current
                            var started by remember { mutableStateOf(reduceMotion) }
                            LaunchedEffect(Unit) { started = true }
                            val animatedFrac by animateFloatAsState(
                                targetValue = if (started) targetFrac else 0f,
                                animationSpec = if (reduceMotion) tween(0) else tween(550, delayMillis = idx * 80, easing = FastOutSlowInEasing),
                                label = "barFrac"
                            )
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$app ($count)",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "₹${fmt.format(sum)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedFrac)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(color)
                                    )
                                }
                            }
                            if (idx == byApp.lastIndex) Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.popCardShadow(cornerRadius = 18.dp, offset = 3.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = bolPayCardBorder()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun compactAmount(value: Double): String = when {
    value >= 100_000 -> String.format(Locale.ROOT, "%.1fL", value / 100_000.0)
    value >= 1_000 -> String.format(Locale.ROOT, "%.1fk", value / 1_000.0)
    else -> value.toInt().toString()
}

private data class DailyBar(
    val label: String,
    val amount: Double,
    val isToday: Boolean
)

private data class VaultStats(
    val todayPayments: List<PaymentEntity>,
    val todayTotal: Double,
    val weekTotal: Double,
    val allTimeTotal: Double,
    val byApp: List<Triple<String, Double, Int>>,
    val dailyBars: List<DailyBar>
)
