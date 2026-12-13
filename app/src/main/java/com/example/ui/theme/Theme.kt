package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LifeLoopShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private fun LifeLoopColors.toMaterialColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = primaryBrand,
        onPrimary = onPrimaryBrand,
        primaryContainer = elevatedSurface,
        onPrimaryContainer = primaryText,
        secondary = secondaryAccent,
        onSecondary = onSecondaryAccent,
        secondaryContainer = secondaryBackground,
        onSecondaryContainer = primaryText,
        tertiary = info,
        onTertiary = onPrimaryBrand,
        background = primaryBackground,
        onBackground = primaryText,
        surface = surface,
        onSurface = primaryText,
        surfaceVariant = secondaryBackground,
        onSurfaceVariant = secondaryText,
        surfaceContainerLowest = primaryBackground,
        surfaceContainerLow = secondaryBackground,
        surfaceContainer = surface,
        surfaceContainerHigh = elevatedSurface,
        surfaceContainerHighest = elevatedSurface,
        outline = border,
        outlineVariant = divider,
        error = error,
        onError = onPrimaryBrand,
        errorContainer = errorContainer,
        onErrorContainer = error
    )
} else {
    lightColorScheme(
        primary = primaryBrand,
        onPrimary = onPrimaryBrand,
        primaryContainer = secondaryBackground,
        onPrimaryContainer = primaryText,
        secondary = secondaryAccent,
        onSecondary = onSecondaryAccent,
        secondaryContainer = secondaryBackground,
        onSecondaryContainer = primaryText,
        tertiary = info,
        onTertiary = onPrimaryBrand,
        background = primaryBackground,
        onBackground = primaryText,
        surface = surface,
        onSurface = primaryText,
        surfaceVariant = secondaryBackground,
        onSurfaceVariant = secondaryText,
        surfaceContainerLowest = surface,
        surfaceContainerLow = primaryBackground,
        surfaceContainer = secondaryBackground,
        surfaceContainerHigh = elevatedSurface,
        surfaceContainerHighest = elevatedSurface,
        outline = border,
        outlineVariant = divider,
        error = error,
        onError = onPrimaryBrand,
        errorContainer = errorContainer,
        onErrorContainer = error
    )
}

@Composable
private fun animatedColor(target: Color, reducedMotion: Boolean): Color {
    if (reducedMotion) return target
    return animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 220),
        label = "themeColor"
    ).value
}

@Composable
fun LifeLoopTheme(
    themeId: LifeLoopThemeId = LifeLoopThemeId.MIDNIGHT,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val target = resolveLifeLoopColors(themeId = themeId, themeMode = themeMode, systemDark = systemDark)

    val animatedColors = LifeLoopColors(
        primaryBackground = animatedColor(target.primaryBackground, reducedMotion),
        secondaryBackground = animatedColor(target.secondaryBackground, reducedMotion),
        surface = animatedColor(target.surface, reducedMotion),
        elevatedSurface = animatedColor(target.elevatedSurface, reducedMotion),
        primaryText = animatedColor(target.primaryText, reducedMotion),
        secondaryText = animatedColor(target.secondaryText, reducedMotion),
        mutedText = animatedColor(target.mutedText, reducedMotion),
        primaryBrand = animatedColor(target.primaryBrand, reducedMotion),
        onPrimaryBrand = animatedColor(target.onPrimaryBrand, reducedMotion),
        secondaryAccent = animatedColor(target.secondaryAccent, reducedMotion),
        onSecondaryAccent = animatedColor(target.onSecondaryAccent, reducedMotion),
        border = animatedColor(target.border, reducedMotion),
        divider = animatedColor(target.divider, reducedMotion),
        success = animatedColor(target.success, reducedMotion),
        successContainer = animatedColor(target.successContainer, reducedMotion),
        warning = animatedColor(target.warning, reducedMotion),
        warningContainer = animatedColor(target.warningContainer, reducedMotion),
        error = animatedColor(target.error, reducedMotion),
        errorContainer = animatedColor(target.errorContainer, reducedMotion),
        info = animatedColor(target.info, reducedMotion),
        infoContainer = animatedColor(target.infoContainer, reducedMotion),
        inputBackground = animatedColor(target.inputBackground, reducedMotion),
        navigationBackground = animatedColor(target.navigationBackground, reducedMotion),
        cardBackground = animatedColor(target.cardBackground, reducedMotion),
        shadowColor = target.shadowColor,
        isDark = target.isDark
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !target.isDark
            insetsController.isAppearanceLightNavigationBars = !target.isDark
        }
    }

    CompositionLocalProvider(
        LocalLifeLoopColors provides animatedColors,
        LocalLifeLoopSpacing provides LifeLoopSpacing(),
        LocalLifeLoopRadius provides LifeLoopRadius(),
        LocalLifeLoopElevation provides LifeLoopElevation(),
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = animatedColors.toMaterialColorScheme(),
            typography = Typography,
            shapes = LifeLoopShapes,
            content = content
        )
    }
}

object LifeLoopThemeTokens {
    val colors: LifeLoopColors
        @Composable get() = LocalLifeLoopColors.current
    val spacing: LifeLoopSpacing
        @Composable get() = LocalLifeLoopSpacing.current
    val radius: LifeLoopRadius
        @Composable get() = LocalLifeLoopRadius.current
    val elevation: LifeLoopElevation
        @Composable get() = LocalLifeLoopElevation.current
    val reducedMotion: Boolean
        @Composable get() = LocalReducedMotion.current
}
