package com.upright.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D6E66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF4F0),
    onPrimaryContainer = Color(0xFF042F2B),
    secondary = Color(0xFF3E5956),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBF2F0),
    onSecondaryContainer = Color(0xFF152927),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF101918),
    surface = Color.White,
    onSurface = Color(0xFF101918),
    surfaceVariant = Color(0xFFEDF2F0),
    onSurfaceVariant = Color(0xFF556664),
    outline = Color(0xFFBAC7C4),
    outlineVariant = Color(0xFFE0E8E6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4FD1C5),
    onPrimary = Color(0xFF00332F),
    primaryContainer = Color(0xFF123B37),
    onPrimaryContainer = Color(0xFFCFF7F1),
    secondary = Color(0xFF9AB6B2),
    onSecondary = Color(0xFF0E2623),
    secondaryContainer = Color(0xFF182423),
    onSecondaryContainer = Color(0xFFD6E8E5),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3B2300),
    background = Color(0xFF0B1010),
    onBackground = Color(0xFFEDF2F1),
    surface = Color(0xFF121A19),
    onSurface = Color(0xFFEDF2F1),
    surfaceVariant = Color(0xFF1A2423),
    onSurfaceVariant = Color(0xFF96A9A6),
    outline = Color(0xFF3B4C49),
    outlineVariant = Color(0xFF1E2B29)
)

val UpRightShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

object UpRightSemanticColors {
    val GoodLight = Color(0xFF059669)
    val GoodDark = Color(0xFF34D399)
    val WarningLight = Color(0xFFD97706)
    val WarningDark = Color(0xFFFBBF24)

    @Composable
    fun goodColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        GoodDark
    } else {
        GoodLight
    }

    @Composable
    fun warningColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        WarningDark
    } else {
        WarningLight
    }
}

@Composable
fun UpRightTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (useDarkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colors,
        typography = UpRightTypography,
        shapes = UpRightShapes
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
            content()
        }
    }
}
