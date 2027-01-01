package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.logcat.LogLevel

private val DroidDockDarkScheme = darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = Color(0xFF042116),
    primaryContainer = EmeraldDim,
    onPrimaryContainer = EmeraldAccent,
    secondary = CyanAccent,
    onSecondary = Color(0xFF041A33),
    secondaryContainer = CyanDim,
    onSecondaryContainer = CyanAccent,
    tertiary = LogWarnDark,
    onTertiary = Color(0xFF2B1C00),
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2B3645),
    outline = HairlineBorderStrong,
    outlineVariant = HairlineBorder,
    error = LogErrorDark,
    onError = Color(0xFF330604),
    errorContainer = Color(0xFF3B1214),
    onErrorContainer = LogFatalDark
)

private val DroidDockLightScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF003822),
    secondary = CyanLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = Color(0xFF052B52),
    tertiary = LogWarnLight,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFCFDCE8),
    outline = Color(0xFF94A3B8),
    outlineVariant = LightBorder,
    error = LogErrorLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val DroidDockShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DroidDockTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DroidDockDarkScheme else DroidDockLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DroidDockTypography,
        shapes = DroidDockShapes,
        content = content
    )
}

@Composable
fun logLevelColor(level: LogLevel, isDark: Boolean): Color = when (level) {
    LogLevel.VERBOSE -> if (isDark) LogVerboseDark else LogVerboseLight
    LogLevel.DEBUG -> if (isDark) LogDebugDark else LogDebugLight
    LogLevel.INFO -> if (isDark) LogInfoDark else LogInfoLight
    LogLevel.WARN -> if (isDark) LogWarnDark else LogWarnLight
    LogLevel.ERROR -> if (isDark) LogErrorDark else LogErrorLight
    LogLevel.ASSERT -> if (isDark) LogFatalDark else LogFatalLight
}
