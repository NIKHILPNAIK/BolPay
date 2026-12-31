package com.bolpay.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.bolpay.app.ui.components.LocalReduceMotion

/** True only when the Neo-Brutalist "Pop" theme is active. */
val LocalPopStyle = compositionLocalOf { false }

/**
 * Draws a crisp hard-offset shadow (Neo-Brutalist tactile pop look) when [LocalPopStyle] is active;
 * completely zero-cost no-op for Ocean, Violet, and Mono themes.
 */
@Composable
fun Modifier.popCardShadow(
    cornerRadius: Dp = 20.dp,
    offset: Dp = 3.5.dp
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

/** 2dp bold ink border in Pop mode, crisp 1dp hairline border in other themes. */
@Composable
fun bolPayCardBorder(): BorderStroke =
    BorderStroke(
        width = if (LocalPopStyle.current) 2.dp else 1.dp,
        color = MaterialTheme.colorScheme.outline
    )

enum class BolPayPalette(val id: String, val label: String, val swatch: Color) {
    OCEAN("ocean", "Ocean", OceanPrimaryLight),
    VIOLET("violet", "Violet", VioletPrimaryLight),
    MONO("mono", "Mono", MonoPrimaryLight),
    POP("pop", "Pop", PopSecondaryLight);

    companion object {
        fun fromId(id: String): BolPayPalette = when (id) {
            "mint" -> POP // smooth migration for anyone who previously picked Mint
            else -> entries.firstOrNull { it.id == id } ?: OCEAN
        }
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
    paletteId: String = "ocean",
    appearanceMode: String = "system",
    useDynamicColor: Boolean = false,
    reduceAnimations: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appearanceMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val palette = BolPayPalette.fromId(paletteId)
    val dynamicActive = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val targetScheme = when {
        dynamicActive && darkTheme -> dynamicDarkColorScheme(context)
        dynamicActive -> dynamicLightColorScheme(context)
        darkTheme -> buildDarkScheme(palette)
        else -> buildLightScheme(palette)
    }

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

    val isPop = !dynamicActive && palette == BolPayPalette.POP
    CompositionLocalProvider(
        LocalReduceMotion provides reduceAnimations,
        LocalPopStyle provides isPop
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BolPayTypography,
            content = content
        )
    }
}
