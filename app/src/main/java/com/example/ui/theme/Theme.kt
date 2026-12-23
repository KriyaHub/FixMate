package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = OnTealPrimaryLight,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = TerracottaSecondaryLight,
    onSecondary = OnTerracottaSecondaryLight,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = OnTerracottaContainerLight,
    tertiary = BrassTertiaryLight,
    onTertiary = OnBrassTertiaryLight,
    tertiaryContainer = BrassContainerLight,
    onTertiaryContainer = OnBrassTertiaryContainerLight,
    background = LinenBackgroundLight,
    onBackground = OnSurfaceLight,
    surface = LinenSurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceContainerLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColors = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = TerracottaSecondaryDark,
    onSecondary = OnTerracottaSecondaryDark,
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = OnTerracottaContainerDark,
    tertiary = BrassTertiaryDark,
    onTertiary = OnBrassTertiaryDark,
    tertiaryContainer = BrassContainerDark,
    onTertiaryContainer = OnBrassTertiaryContainerDark,
    background = SlateBackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SlateSurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

@Immutable
data class FixMateExtendedColors(
    val statusAvailable: Color,
    val statusAvailableContainer: Color,
    val statusPending: Color,
    val statusPendingContainer: Color,
    val statusInfo: Color,
    val statusInfoContainer: Color,
)

private val LightExtendedColors = FixMateExtendedColors(
    statusAvailable = StatusGreenLight,
    statusAvailableContainer = StatusGreenContainerLight,
    statusPending = StatusAmberLight,
    statusPendingContainer = StatusAmberContainerLight,
    statusInfo = StatusInfoLight,
    statusInfoContainer = StatusInfoContainerLight,
)

private val DarkExtendedColors = FixMateExtendedColors(
    statusAvailable = StatusGreenDark,
    statusAvailableContainer = StatusGreenContainerDark,
    statusPending = StatusAmberDark,
    statusPendingContainer = StatusAmberContainerDark,
    statusInfo = StatusInfoDark,
    statusInfoContainer = StatusInfoContainerDark,
)

val LocalFixMateColors = staticCompositionLocalOf { LightExtendedColors }

val FixMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FixMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFixMateColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = FixMateShapes,
            content = content
        )
    }
}
