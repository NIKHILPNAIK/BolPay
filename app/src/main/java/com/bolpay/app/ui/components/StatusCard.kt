package com.bolpay.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolpay.app.data.local.PaymentEntity
import com.bolpay.app.ui.theme.BrandBrass
import com.bolpay.app.ui.theme.BrandBrassLight
import com.bolpay.app.ui.theme.LocalPopStyle
import com.bolpay.app.ui.theme.bolPayCardBorder
import com.bolpay.app.ui.theme.popCardShadow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Privacy-first Warm Minimalism Bento Hero:
 * - Main editorial tile displays ONLY the latest payment (never Today's Collection total).
 * - 2-column action row: Test Sound + Mute/Resume.
 * - 2-column micro-Bento strip: LOCKED TOTAL (biometric/PIN vault) + VOICE settings.
 */
@Composable
fun StatusCard(
    isEnabled: Boolean,
    isPaused: Boolean,
    isPlayingTest: Boolean,
    latestPayment: PaymentEntity?,
    speedLabel: String,
    volumePct: Int,
    currentLang: String,
    onOpenSettings: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenVault: () -> Unit,
    onTogglePause: () -> Unit,
    onTestSound: () -> Unit,
    onReplayLatest: (PaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when {
        !isEnabled -> Color(0xFFEF4444)
        isPaused -> BrandBrassLight
        else -> Color(0xFF22C55E)
    }

    val statusText = when {
        !isEnabled -> if (currentLang == "kn") "ಅನುಮತಿ ನೀಡಿ" else "Access off"
        isPaused -> if (currentLang == "kn") "ವಿರಾಮದಲ್ಲಿದೆ" else "Muted"
        else -> if (currentLang == "kn") "ಸಕ್ರಿಯ" else "Listening live"
    }

    val reduceMotion = LocalReduceMotion.current
    val muteBg by animateColorAsState(
        targetValue = if (isPaused) BrandBrass else MaterialTheme.colorScheme.surface,
        animationSpec = if (reduceMotion) tween(0) else tween(220),
        label = "muteBg"
    )
    val muteContent by animateColorAsState(
        targetValue = if (isPaused) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = if (reduceMotion) tween(0) else tween(220),
        label = "muteFg"
    )

    val latestTime = remember(latestPayment?.timestamp) {
        latestPayment?.let { formatLatestTime(it.timestamp) }.orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .staggeredFadeIn(delayMillis = 30),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val isPop = LocalPopStyle.current
        // --- 1. Latest Payment Editorial Tile (Privacy-first: NO daily total here!) ---
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .popCardShadow(cornerRadius = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = if (!isEnabled) {
                BorderStroke(
                    width = if (isPop) 2.dp else 1.dp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                )
            } else bolPayCardBorder()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isPop) {
                            val dotTint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
                            Modifier.drawBehind {
                                val step = 14.dp.toPx()
                                val radius = 1.4.dp.toPx()
                                var y = step / 2f
                                while (y < size.height) {
                                    var x = step / 2f
                                    while (x < size.width) {
                                        drawCircle(
                                            color = dotTint,
                                            radius = radius,
                                            center = Offset(x, y)
                                        )
                                        x += step
                                    }
                                    y += step
                                }
                            }
                        } else Modifier
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .bouncyClick(pressedScale = 0.94f, onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePulseDot(color = dotColor, pulse = isEnabled && !isPaused)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (latestPayment != null) {
                        if (currentLang == "kn") "ಕೊನೆಯ ಪಾವತಿ" else "LATEST PAYMENT"
                    } else {
                        if (currentLang == "kn") "ಸಿದ್ಧವಾಗಿದೆ" else "READY TO ANNOUNCE"
                    },
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                AnimatedContent(
                    targetState = latestPayment,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 2 } + fadeIn(tween(240))) togetherWith
                                (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(180)))
                        }
                    },
                    label = "latestPayment"
                ) { payment ->
                    if (payment == null) {
                        Column {
                            Text(
                                text = if (currentLang == "kn") "ಕಾಯುತ್ತಿದೆ" else "Waiting…",
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (currentLang == "kn") {
                                    "ಹಣ ಬಂದಾಗ ಇಲ್ಲಿ ತಕ್ಷಣ ಕಾಣಿಸುತ್ತದೆ"
                                } else {
                                    "The newest payment will appear right here"
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val sender = payment.senderName?.takeIf { it.isNotBlank() } ?: payment.appName
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = payment.amount,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "from $sender • ${payment.appName} • $latestTime",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .bouncyClick(pressedScale = 0.88f) { onReplayLatest(payment) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Replay latest payment",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 2. Bento Action Row (Test Sound + Mute / Enable Access) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isEnabled) {
                Surface(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(54.dp)
                        .bouncyClick(onClick = onOpenSettings),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.error
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (currentLang == "kn") "ಅನುಮತಿ ಆನ್ ಮಾಡಿ" else "Enable Access",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .weight(1.25f)
                        .height(54.dp)
                        .popCardShadow(cornerRadius = 18.dp, offset = 3.dp)
                        .bouncyClick(onClick = onTestSound),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    border = if (isPop) bolPayCardBorder() else null
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isPop) {
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
                                    )
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPlayingTest) {
                            SoundWaveBars(color = MaterialTheme.colorScheme.onPrimary, barHeight = 16.dp)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPlayingTest) {
                                if (currentLang == "kn") "ಹೇಳುತ್ತಿದೆ..." else "Speaking..."
                            } else {
                                if (currentLang == "kn") "ಧ್ವನಿ ಪರೀಕ್ಷೆ" else "Test Sound"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                    }
                }
            }

            if (!isEnabled) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .bouncyClick(onClick = onTestSound),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (currentLang == "kn") "ಧ್ವನಿ" else "Test",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .popCardShadow(cornerRadius = 18.dp, offset = 3.dp)
                        .bouncyClick(onClick = onTogglePause),
                    shape = RoundedCornerShape(18.dp),
                    color = muteBg,
                    border = if (isPaused && !isPop) null else bolPayCardBorder()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.AutoMirrored.Rounded.VolumeUp
                            else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = muteContent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPaused) {
                                if (currentLang == "kn") "ಚಾಲನೆ" else "Resume"
                            } else {
                                if (currentLang == "kn") "ವಿರಾಮ" else "Mute"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = muteContent,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // --- 3. Micro-Bento Row (Locked Collection Vault + Voice Settings) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniBentoTile(
                modifier = Modifier.weight(1f),
                overline = if (currentLang == "kn") "ಇಂದಿನ ಒಟ್ಟು" else "TODAY'S TOTAL",
                value = "₹ ••••",
                icon = Icons.Rounded.Lock,
                onClick = onOpenVault
            )
            MiniBentoTile(
                modifier = Modifier.weight(1f),
                overline = if (currentLang == "kn") "ಧ್ವನಿ" else "VOICE",
                value = "$speedLabel • $volumePct%",
                icon = Icons.Rounded.Tune,
                onClick = onOpenVoiceSettings
            )
        }
    }
}

@Composable
private fun MiniBentoTile(
    overline: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .popCardShadow(cornerRadius = 16.dp, offset = 3.dp)
            .bouncyClick(pressedScale = 0.96f, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = bolPayCardBorder()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = overline,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatLatestTime(timestamp: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val isToday = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    val pattern = if (isToday) "h:mm a" else "d MMM, h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}
