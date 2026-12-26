package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class HisabExtraColors(
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroOnText: Color,
    val heroOnMuted: Color,
    val cardBorder: Color,
)

val LightExtraColors = HisabExtraColors(
    positive = Emerald600,
    positiveContainer = Emerald50,
    warning = WarningAmber,
    warningContainer = WarningAmberContainer,
    danger = DangerCrimson,
    dangerContainer = DangerCrimsonContainer,
    heroStart = Navy900,
    heroEnd = Navy700,
    heroOnText = Color.White,
    heroOnMuted = Color(0xFFB8CCE0),
    cardBorder = LightOutlineVariant,
)

val DarkExtraColors = HisabExtraColors(
    positive = Emerald300,
    positiveContainer = Color(0xFF064E3B),
    warning = Color(0xFFFBBF24),
    warningContainer = WarningAmberDarkContainer,
    danger = Color(0xFFF87171),
    dangerContainer = DangerCrimsonDarkContainer,
    heroStart = Color(0xFF0D253D),
    heroEnd = Color(0xFF1A4268),
    heroOnText = Color.White,
    heroOnMuted = Color(0xFFAAC4DD),
    cardBorder = DarkOutlineVariant,
)

val LocalHisabColors = staticCompositionLocalOf { LightExtraColors }

private val LightColors = lightColorScheme(
    primary = Navy900,
    onPrimary = Color.White,
    primaryContainer = Navy100,
    onPrimaryContainer = Navy950,
    secondary = Emerald500,
    onSecondary = Color.White,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald700,
    tertiary = InfoSlate,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = DangerCrimson,
    onError = Color.White,
    errorContainer = DangerCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = Emerald400,
    onPrimary = Navy950,
    primaryContainer = Navy800,
    onPrimaryContainer = Color(0xFFE2ECF7),
    secondary = Emerald300,
    onSecondary = Navy950,
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Emerald100,
    tertiary = Color(0xFF38BDF8),
    onTertiary = Navy950,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Navy950,
    errorContainer = DangerCrimsonDarkContainer,
    onErrorContainer = Color(0xFFFECACA),
)

private val HisabShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HisabBookTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalHisabColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HisabTypography,
            shapes = HisabShapes,
            content = content
        )
    }
}
