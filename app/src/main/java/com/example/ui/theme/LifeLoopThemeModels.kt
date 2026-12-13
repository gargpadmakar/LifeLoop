package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class LifeLoopThemeId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val signatureDark: Boolean
) {
    MIDNIGHT(
        id = "midnight",
        displayName = "Midnight",
        subtitle = "Deep navy & restrained emerald",
        signatureDark = true
    ),
    PURE_LIGHT(
        id = "pure_light",
        displayName = "Pure Light",
        subtitle = "Crisp white & neutral slate",
        signatureDark = false
    ),
    WARM_SAND(
        id = "warm_sand",
        displayName = "Warm Sand",
        subtitle = "Calm cream & earthy umber",
        signatureDark = false
    ),
    FOREST(
        id = "forest",
        displayName = "Forest",
        subtitle = "Deep pine & muted sage",
        signatureDark = true
    ),
    OCEAN(
        id = "ocean",
        displayName = "Ocean",
        subtitle = "Cool neutral & maritime blue",
        signatureDark = false
    ),
    ROSE(
        id = "rose",
        displayName = "Rose",
        subtitle = "Warm alabaster & muted rose",
        signatureDark = false
    );

    companion object {
        fun fromId(raw: String?): LifeLoopThemeId =
            entries.firstOrNull { it.id == raw } ?: MIDNIGHT
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(raw: String?): ThemeMode =
            entries.firstOrNull { it.id == raw } ?: SYSTEM
    }
}

@Immutable
data class LifeLoopColors(
    val primaryBackground: Color,
    val secondaryBackground: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val primaryBrand: Color,
    val onPrimaryBrand: Color,
    val secondaryAccent: Color,
    val onSecondaryAccent: Color,
    val border: Color,
    val divider: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val inputBackground: Color,
    val navigationBackground: Color,
    val cardBackground: Color,
    val shadowColor: Color,
    val isDark: Boolean
)

@Immutable
data class LifeLoopSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp
)

@Immutable
data class LifeLoopRadius(
    val xs: Dp = 6.dp,
    val sm: Dp = 10.dp,
    val md: Dp = 14.dp,
    val lg: Dp = 18.dp,
    val full: Dp = 999.dp
)

@Immutable
data class LifeLoopElevation(
    val none: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val card: Dp = 2.dp,
    val overlay: Dp = 6.dp
)

val LocalLifeLoopColors = staticCompositionLocalOf { MidnightDarkColors }
val LocalLifeLoopSpacing = staticCompositionLocalOf { LifeLoopSpacing() }
val LocalLifeLoopRadius = staticCompositionLocalOf { LifeLoopRadius() }
val LocalLifeLoopElevation = staticCompositionLocalOf { LifeLoopElevation() }
val LocalReducedMotion = staticCompositionLocalOf { false }
