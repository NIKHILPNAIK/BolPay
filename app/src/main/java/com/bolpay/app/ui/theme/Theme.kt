package com.bolpay.app.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.bolpay.app.ui.components.LocalReduceMotion

enum class BolPayPalette(val id: String, val label: String, val swatch: Color) {
    OCEAN("ocean", "Ocean", OceanPrimaryLight),
    VIOLET("violet", "Violet", VioletPrimaryLight),
    MONO("mono", "Mono", MonoPrimaryLight),
    MINT("mint", "Mint", MintPrimaryLight);

    companion object {
        fun fromId(id: String): BolPayPalette =
            entries.firstOrNull { it.id == id } ?: OCEAN
    }
}

private fun buildLightScheme(palette: BolPayPalette): ColorScheme = when (palette) {
    BolPayPalette.OCEAN -> lightColorScheme(
        primary = OceanPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = OceanContainerLight,
        onPrimaryContainer = OceanOnContainerLight,
        secondary = OceanSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF075985),
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = OceanCanvasLight,
        onBackground = OceanInkLight,
        surface = OceanSurfaceLight,
        onSurface = OceanInkLight,
        surfaceVariant = OceanSubtleLight,
        onSurfaceVariant = OceanMutedLight,
        outline = OceanBorderLight,
        outlineVariant = OceanBorderLight
    )
    BolPayPalette.VIOLET -> lightColorScheme(
        primary = VioletPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = VioletContainerLight,
        onPrimaryContainer = VioletOnContainerLight,
        secondary = VioletSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFAE8FF),
        onSecondaryContainer = Color(0xFF701A75),
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = VioletCanvasLight,
        onBackground = VioletInkLight,
        surface = VioletSurfaceLight,
        onSurface = VioletInkLight,
        surfaceVariant = VioletSubtleLight,
        onSurfaceVariant = VioletMutedLight,
        outline = VioletBorderLight,
        outlineVariant = VioletBorderLight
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
    BolPayPalette.MINT -> lightColorScheme(
        primary = MintPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = MintContainerLight,
        onPrimaryContainer = MintOnContainerLight,
        secondary = MintSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCFCE7),
        onSecondaryContainer = Color(0xFF14532D),
        error = AlertRed,
        onError = Color.White,
        errorContainer = AlertRedBg,
        onErrorContainer = Color(0xFF991B1B),
        background = MintCanvasLight,
        onBackground = MintInkLight,
        surface = MintSurfaceLight,
        onSurface = MintInkLight,
        surfaceVariant = MintSubtleLight,
        onSurfaceVariant = MintMutedLight,
        outline = MintBorderLight,
        outlineVariant = MintBorderLight
    )
}

private fun buildDarkScheme(palette: BolPayPalette): ColorScheme = when (palette) {
    BolPayPalette.OCEAN -> darkColorScheme(
        primary = OceanPrimaryDark,
        onPrimary = Color.White,
        primaryContainer = OceanContainerDark,
        onPrimaryContainer = OceanOnContainerDark,
        secondary = OceanSecondaryDark,
        onSecondary = Color(0xFF082F49),
        secondaryContainer = Color(0xFF163A59),
        onSecondaryContainer = Color(0xFFBAE6FD),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = OceanCanvasDark,
        onBackground = OceanInkDark,
        surface = OceanSurfaceDark,
        onSurface = OceanInkDark,
        surfaceVariant = OceanSubtleDark,
        onSurfaceVariant = OceanMutedDark,
        outline = OceanBorderDark,
        outlineVariant = OceanBorderDark
    )
    BolPayPalette.VIOLET -> darkColorScheme(
        primary = VioletPrimaryDark,
        onPrimary = Color(0xFF210A47),
        primaryContainer = VioletContainerDark,
        onPrimaryContainer = VioletOnContainerDark,
        secondary = VioletSecondaryDark,
        onSecondary = Color(0xFF3B0764),
        secondaryContainer = Color(0xFF42154A),
        onSecondaryContainer = Color(0xFFF5D0FE),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = VioletCanvasDark,
        onBackground = VioletInkDark,
        surface = VioletSurfaceDark,
        onSurface = VioletInkDark,
        surfaceVariant = VioletSubtleDark,
        onSurfaceVariant = VioletMutedDark,
        outline = VioletBorderDark,
        outlineVariant = VioletBorderDark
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
    BolPayPalette.MINT -> darkColorScheme(
        primary = MintPrimaryDark,
        onPrimary = Color(0xFF042F2E),
        primaryContainer = MintContainerDark,
        onPrimaryContainer = MintOnContainerDark,
        secondary = MintSecondaryDark,
        onSecondary = Color(0xFF052E16),
        secondaryContainer = Color(0xFF103324),
        onSecondaryContainer = Color(0xFFBBF7D0),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFEE2E2),
        background = MintCanvasDark,
        onBackground = MintInkDark,
        surface = MintSurfaceDark,
        onSurface = MintInkDark,
        surfaceVariant = MintSubtleDark,
        onSurfaceVariant = MintMutedDark,
        outline = MintBorderDark,
        outlineVariant = MintBorderDark
    )
}

@Composable
fun BolPayTheme(
    paletteId: String = "ocean",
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

    CompositionLocalProvider(LocalReduceMotion provides reduceAnimations) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BolPayTypography,
            content = content
        )
    }
}
