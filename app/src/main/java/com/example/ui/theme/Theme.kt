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

@Immutable
data class FollowUpPhaseColors(
    val ipAccent: Color,
    val cpAccent: Color
)

private val LightFollowUpPhaseColors = FollowUpPhaseColors(
    ipAccent = IpRedLight,
    cpAccent = CpGreenLight
)

private val DarkFollowUpPhaseColors = FollowUpPhaseColors(
    ipAccent = IpRedDark,
    cpAccent = CpGreenDark
)

val LocalFollowUpPhaseColors = staticCompositionLocalOf { LightFollowUpPhaseColors }

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealOnContainer,
    secondary = TerracottaPrimary,
    onSecondary = TerracottaOnPrimary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = SageAccent,
    onTertiary = TealOnPrimary,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
    error = ErrorRed,
    errorContainer = ErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = SeafoamPrimary,
    onPrimary = SeafoamOnPrimary,
    primaryContainer = SeafoamContainer,
    onPrimaryContainer = SeafoamOnContainer,
    secondary = CoralPrimary,
    onSecondary = CoralOnPrimary,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralOnContainer,
    tertiary = SeafoamPrimary,
    onTertiary = SeafoamOnPrimary,
    background = ObsidianBackground,
    onBackground = DarkInkPrimary,
    surface = ObsidianSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark
)

val DaySpanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DaySpanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val phaseColors = if (darkTheme) DarkFollowUpPhaseColors else LightFollowUpPhaseColors

    CompositionLocalProvider(LocalFollowUpPhaseColors provides phaseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DaySpanTypography,
            shapes = DaySpanShapes,
            content = content
        )
    }
}
