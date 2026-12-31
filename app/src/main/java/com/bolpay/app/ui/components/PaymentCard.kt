package com.bolpay.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.ui.theme.AmazonNavy
import com.bolpay.app.ui.theme.BankSlate
import com.bolpay.app.ui.theme.BhimOrange
import com.bolpay.app.ui.theme.GPayBlue
import com.bolpay.app.ui.theme.PaytmCyan
import com.bolpay.app.ui.theme.PhonePePurple
import com.bolpay.app.ui.theme.SuccessGreen
import com.bolpay.app.ui.theme.SuccessGreenDark
import com.bolpay.app.ui.theme.bolPayCardBorder
import com.bolpay.app.ui.theme.popCardShadow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Polished payment card with:
 * - Modern gradient squircle sender monogram + corner app indicator dot
 * - Cached compact timestamp ("9:21 PM" today, "31 Dec, 9:21 PM" older)
 * - Bouncy replay button with live SoundWaveBars while playing
 */
@Composable
fun PaymentCard(
    payment: PaymentEntity,
    isPlaying: Boolean,
    compact: Boolean = false,
    onClick: (PaymentEntity) -> Unit,
    onListenAgain: (PaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val dateLabel = remember(payment.timestamp) { formatCompactTime(payment.timestamp) }
    val (appColor, appGlyph) = remember(payment.appName) { appBadgeStyle(payment.appName) }
    val displayTitle = payment.senderName?.takeIf { it.isNotBlank() } ?: payment.appName
    val initials = remember(displayTitle) { computeInitials(displayTitle) }
    val replayBg by animateColorAsState(
        targetValue = if (isPlaying) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.primaryContainer,
        animationSpec = if (reduceMotion) tween(0) else tween(220),
        label = "replayBg"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = if (compact) 2.5.dp else 4.dp)
            .popCardShadow(cornerRadius = if (compact) 14.dp else 18.dp, offset = 3.dp)
            .bouncyClick(pressedScale = 0.98f, haptic = false) { onClick(payment) },
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = bolPayCardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 7.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (compact) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(appColor.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = appGlyph,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            } else {
                // Gradient squircle monogram + corner app badge
                Box(modifier = Modifier.size(46.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        appColor.copy(alpha = 0.88f),
                                        appColor.copy(alpha = 0.62f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .background(appColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = appGlyph,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(if (compact) 9.dp else 12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = if (compact) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    else MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${payment.appName} • $dateLabel",
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))

            Text(
                text = "+${payment.amount}",
                fontSize = if (compact) 14.sp else 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSystemInDarkTheme()) SuccessGreenDark else SuccessGreen,
                maxLines = 1
            )

            Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))

            Box(
                modifier = Modifier
                    .size(if (compact) 28.dp else 36.dp)
                    .clip(CircleShape)
                    .background(replayBg)
                    .bouncyClick(pressedScale = 0.85f) { onListenAgain(payment) },
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    SoundWaveBars(color = MaterialTheme.colorScheme.onPrimary, barHeight = if (compact) 11.dp else 14.dp)
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Replay announcement",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(if (compact) 14.dp else 18.dp)
                    )
                }
            }
        }
    }
}

private fun computeInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "₹"
        words.size == 1 -> words[0].take(2).uppercase(Locale.ROOT)
        else -> "${words[0].first()}${words[1].first()}".uppercase(Locale.ROOT)
    }
}

private fun formatCompactTime(timestamp: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val isToday = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    val pattern = if (isToday) "h:mm a" else "d MMM, h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}

fun appBadgeStyle(appName: String): Pair<Color, String> = when {
    appName.contains("PhonePe", ignoreCase = true) -> PhonePePurple to "P"
    appName.contains("Google Pay", ignoreCase = true) -> GPayBlue to "G"
    appName.contains("Paytm", ignoreCase = true) -> PaytmCyan to "₹"
    appName.contains("BHIM", ignoreCase = true) -> BhimOrange to "B"
    appName.contains("Amazon", ignoreCase = true) -> AmazonNavy to "A"
    else -> BankSlate to appName.take(1).uppercase(Locale.ROOT)
}
