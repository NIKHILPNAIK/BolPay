package com.bolpay.app.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.bolpay.app.ui.components.LocalReduceMotion

/** True when a Neubrutalist palette ("Neo" or "Pop") is active. */
val LocalPopStyle = compositionLocalOf { false }

/** Border width for Neubrutalist cards: 2.5dp for Neo, 2dp for Pop, 1dp for minimal themes. */
val LocalBrutalBorderWidth = compositionLocalOf { 1.dp }

/**
 * Draws a crisp hard-offset shadow (Neubrutalist look) when a brutalist palette (Neo or Pop) is active;
 * completely zero-cost no-op for Coral and Mono themes.
 */
@Composable
fun Modifier.popCardShadow(
    cornerRadius: Dp = 20.dp,
    offset: Dp = 4.dp
): Modifier {
    if (!LocalPopStyle.current) return this
    val shadowColor = MaterialTheme.colorScheme.outline
    return this.drawBehind {
        val px = offset.toPx()
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(px, px),
            size = size,
            cornerRadius = CornerRadius(r, r)
        )
    }
}

/** Bold ink border in Neo (2.5dp) / Pop (2dp) mode, crisp 1dp hairline border in Coral/Mono. */
@Composable
fun bolPayCardBorder(): BorderStroke =
    BorderStroke(
        width = LocalBrutalBorderWidth.current,
        color = MaterialTheme.colorScheme.outline
    )

enum class BolPayPalette(val id: String, val label: String, val swatch: Color) {
    NEO("neo", "Neo", NeoPrimaryLight),
    CORAL("coral", "Coral", CoralPrimaryLight),
    MONO("mono", "Mono", MonoPrimaryLight),
    POP("pop", "Pop", PopSecondaryLight);

    companion object {
        fun fromId(id: String): BolPayPalette = when (id) {
            "ocean" -> NEO     // smooth migration for previous Ocean users
            "mint" -> POP      // smooth migration for previous Mint users
            "violet" -> CORAL  // smooth migration for previous Violet users
            else -> entries.firstOrNull { it.id == id } ?: NEO
        }
    }
}

private fun buildLightScheme(palette: BolPayPalette): ColorScheme = when (palette) {
    BolPayPalette.NEO -> lightColorScheme(
        primary = NeoPrimaryLight,
        onPrimary = NeoOnPrimaryLight,
        primaryContainer = NeoContainerLight,
        onPrimaryContainer = NeoOnContainerLight,
        secondary = NeoSecondaryLight,
        onSecondary = NeoInkLight,
        secondaryContainer = Color(0xFFECFCCB),
        onSecondaryContainer = NeoInkLight,
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = NeoCanvasLight,
        onBackground = NeoInkLight,
        surface = NeoSurfaceLight,
        onSurface = NeoInkLight,
        surfaceVariant = NeoSubtleLight,
        onSurfaceVariant = NeoMutedLight,
        outline = NeoBorderLight,
        outlineVariant = NeoBorderLight
    )
    BolPayPalette.CORAL -> lightColorScheme(
        primary = CoralPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = CoralContainerLight,
        onPrimaryContainer = CoralOnContainerLight,
        secondary = CoralSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFEF3C7),
        onSecondaryContainer = Color(0xFF78350F),
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = CoralCanvasLight,
        onBackground = CoralInkLight,
        surface = CoralSurfaceLight,
        onSurface = CoralInkLight,
        surfaceVariant = CoralSubtleLight,
        onSurfaceVariant = CoralMutedLight,
        outline = CoralBorderLight,
        outlineVariant = CoralBorderLight
    )
    BolPayPalette.MONO -> lightColorScheme(
        primary = MonoPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = MonoContainerLight,
        onPrimaryContainer = MonoOnContainerLight,
        secondary = MonoSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = MonoSubtleLight,
        onSecondaryContainer = MonoInkLight,
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = MonoCanvasLight,
        onBackground = MonoInkLight,
        surface = MonoSurfaceLight,
        onSurface = MonoInkLight,
        surfaceVariant = MonoSubtleLight,
        onSurfaceVariant = MonoMutedLight,
        outline = MonoBorderLight,
        outlineVariant = MonoBorderLight
    )
    BolPayPalette.POP -> lightColorScheme(
        primary = PopPrimaryLight,
        onPrimary = PopOnPrimaryLight,
        primaryContainer = PopContainerLight,
        onPrimaryContainer = PopOnContainerLight,
        secondary = PopSecondaryLight,
        onSecondary = PopPrimaryLight,
        secondaryContainer = PopContainerLight,
        onSecondaryContainer = PopPrimaryLight,
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = PopCanvasLight,
        onBackground = PopInkLight,
        surface = PopSurfaceLight,
        onSurface = PopInkLight,
        surfaceVariant = PopSubtleLight,
        onSurfaceVariant = PopMutedLight,
        outline = PopBorderLight,
        outlineVariant = PopBorderLight
    )
}

private fun buildDarkScheme(palette: BolPayPalette): ColorScheme = when (palette) {
    BolPayPalette.NEO -> darkColorScheme(
        primary = NeoPrimaryDark,
        onPrimary = NeoOnPrimaryDark,
        primaryContainer = NeoContainerDark,
        onPrimaryContainer = NeoOnContainerDark,
        secondary = NeoSecondaryDark,
        onSecondary = NeoOnPrimaryDark,
        secondaryContainer = Color(0xFF203011),
        onSecondaryContainer = Color(0xFFD9F99D),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = NeoCanvasDark,
        onBackground = NeoInkDark,
        surface = NeoSurfaceDark,
        onSurface = NeoInkDark,
        surfaceVariant = NeoSubtleDark,
        onSurfaceVariant = NeoMutedDark,
        outline = NeoBorderDark,
        outlineVariant = NeoBorderDark
    )
    BolPayPalette.CORAL -> darkColorScheme(
        primary = CoralPrimaryDark,
        onPrimary = Color(0xFF2B0E07),
        primaryContainer = CoralContainerDark,
        onPrimaryContainer = CoralOnContainerDark,
        secondary = CoralSecondaryDark,
        onSecondary = Color(0xFF2B1B03),
        secondaryContainer = Color(0xFF3A2910),
        onSecondaryContainer = Color(0xFFFDE68A),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = CoralCanvasDark,
        onBackground = CoralInkDark,
        surface = CoralSurfaceDark,
        onSurface = CoralInkDark,
        surfaceVariant = CoralSubtleDark,
        onSurfaceVariant = CoralMutedDark,
        outline = CoralBorderDark,
        outlineVariant = CoralBorderDark
    )
    BolPayPalette.MONO -> darkColorScheme(
        primary = MonoPrimaryDark,
        onPrimary = Color(0xFF09090B),
        primaryContainer = MonoContainerDark,
        onPrimaryContainer = MonoOnContainerDark,
        secondary = MonoSecondaryDark,
        onSecondary = Color(0xFF09090B),
        secondaryContainer = MonoSubtleDark,
        onSecondaryContainer = MonoInkDark,
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = MonoCanvasDark,
        onBackground = MonoInkDark,
        surface = MonoSurfaceDark,
        onSurface = MonoInkDark,
        surfaceVariant = MonoSubtleDark,
        onSurfaceVariant = MonoMutedDark,
        outline = MonoBorderDark,
        outlineVariant = MonoBorderDark
    )
    BolPayPalette.POP -> darkColorScheme(
        primary = PopPrimaryDark,
        onPrimary = PopOnPrimaryDark,
        primaryContainer = PopContainerDark,
        onPrimaryContainer = PopOnContainerDark,
        secondary = PopSecondaryDark,
        onSecondary = PopOnPrimaryDark,
        secondaryContainer = PopContainerDark,
        onSecondaryContainer = PopOnContainerDark,
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = PopCanvasDark,
        onBackground = PopInkDark,
        surface = PopSurfaceDark,
        onSurface = PopInkDark,
        surfaceVariant = PopSubtleDark,
        onSurfaceVariant = PopMutedDark,
        outline = PopBorderDark,
        outlineVariant = PopBorderDark
    )
}

@Composable
fun BolPayTheme(
    paletteId: String = "neo",
    appearanceMode: String = "system",
    reduceAnimations: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appearanceMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val palette = BolPayPalette.fromId(paletteId)
    val targetScheme = if (darkTheme) buildDarkScheme(palette) else buildLightScheme(palette)

    // Smooth cross-fade color transitions when switching palettes or Light/Dark mode
    val colorScheme = if (reduceAnimations) {
        targetScheme
    } else {
        val anim = tween<Color>(durationMillis = 260)
        val primary by animateColorAsState(targetScheme.primary, anim, label = "cPrimary")
        val secondary by animateColorAsState(targetScheme.secondary, anim, label = "cSecondary")
        val primaryContainer by animateColorAsState(targetScheme.primaryContainer, anim, label = "cPriCont")
        val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, anim, label = "cSecCont")
        val background by animateColorAsState(targetScheme.background, anim, label = "cBg")
        val surface by animateColorAsState(targetScheme.surface, anim, label = "cSurf")
        val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, anim, label = "cSurfVar")
        val outline by animateColorAsState(targetScheme.outline, anim, label = "cOut")
        targetScheme.copy(
            primary = primary,
            secondary = secondary,
            primaryContainer = primaryContainer,
            secondaryContainer = secondaryContainer,
            background = background,
            surface = surface,
            surfaceVariant = surfaceVariant,
            outline = outline,
            outlineVariant = outline
        )
    }

    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colorScheme.background.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val isBrutal = palette == BolPayPalette.POP || palette == BolPayPalette.NEO
    val borderWidth = when (palette) {
        BolPayPalette.NEO -> 2.5.dp
        BolPayPalette.POP -> 2.dp
        else -> 1.dp
    }
    CompositionLocalProvider(
        LocalReduceMotion provides reduceAnimations,
        LocalPopStyle provides isBrutal,
        LocalBrutalBorderWidth provides borderWidth
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BolPayTypography,
            content = content
        )
    }
}
