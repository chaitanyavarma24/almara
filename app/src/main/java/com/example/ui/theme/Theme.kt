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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val WardrobeDarkColorScheme = darkColorScheme(
    primary = SilverBluePrimary,
    onPrimary = OnSilverBlue,
    primaryContainer = SilverBlueContainer,
    onPrimaryContainer = OnSilverBlueContainer,
    secondary = SilverBlueBright,
    onSecondary = OnSilverBlue,
    secondaryContainer = GraphiteSurfaceHighest,
    onSecondaryContainer = IceSilver,
    tertiary = SteelSecondary,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = IceSilver,
    surface = ObsidianBackground,
    onSurface = IceSilver,
    surfaceVariant = GraphiteSurface,
    onSurfaceVariant = SteelSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceElevated,
    surfaceContainerHigh = GraphiteSurfaceHighest,
    surfaceContainerHighest = Color(0xFF28303B),
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
    error = ErrorDark,
    onError = ObsidianBackground,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorDark,
)

private val WardrobeLightColorScheme = lightColorScheme(
    primary = SteelBluePrimary,
    onPrimary = Color.White,
    primaryContainer = SteelBlueContainer,
    onPrimaryContainer = OnSteelBlueContainer,
    secondary = Color(0xFF566E82),
    onSecondary = Color.White,
    secondaryContainer = MistSurfaceElevated,
    onSecondaryContainer = CarbonText,
    tertiary = SlateTextSecondary,
    onTertiary = Color.White,
    background = AlabasterBackground,
    onBackground = CarbonText,
    surface = AlabasterBackground,
    onSurface = CarbonText,
    surfaceVariant = CoolWhiteSurface,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = CoolWhiteSurface,
    surfaceContainerLow = CoolWhiteSurface,
    surfaceContainer = MistSurfaceElevated,
    surfaceContainerHigh = MistSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDCE3EB),
    outline = PewterBorder,
    outlineVariant = Color(0xFFE7ECF2),
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorLight,
)

val WardrobeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

data class WardrobeExtendedColors(
    val isDark: Boolean,
    val statusAvailable: Color,
    val statusReserved: Color,
    val statusWorn: Color,
    val statusLaundry: Color,
    val statusWashing: Color,
    val statusDrying: Color,
    val statusIroning: Color,
    val statusReady: Color,
    val statusDamaged: Color,
    val statusArchived: Color,
    val subtleText: Color,
    val hairlineBorder: Color,
)

private val DarkExtendedColors = WardrobeExtendedColors(
    isDark = true,
    statusAvailable = StatusAvailableDark,
    statusReserved = StatusReservedDark,
    statusWorn = StatusWornDark,
    statusLaundry = StatusLaundryDark,
    statusWashing = StatusWashingDark,
    statusDrying = StatusDryingDark,
    statusIroning = StatusIroningDark,
    statusReady = StatusReadyDark,
    statusDamaged = StatusDamagedDark,
    statusArchived = StatusArchivedDark,
    subtleText = SteelTertiary,
    hairlineBorder = SlateBorder,
)

private val LightExtendedColors = WardrobeExtendedColors(
    isDark = false,
    statusAvailable = StatusAvailableLight,
    statusReserved = StatusReservedLight,
    statusWorn = StatusWornLight,
    statusLaundry = StatusLaundryLight,
    statusWashing = StatusWashingLight,
    statusDrying = StatusDryingLight,
    statusIroning = StatusIroningLight,
    statusReady = StatusReadyLight,
    statusDamaged = StatusDamagedLight,
    statusArchived = StatusArchivedLight,
    subtleText = SlateTextTertiary,
    hairlineBorder = PewterBorder,
)

val LocalWardrobeColors = staticCompositionLocalOf { DarkExtendedColors }

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

@Composable
fun WardrobeOsTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) WardrobeDarkColorScheme else WardrobeLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalWardrobeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WardrobeTypography,
            shapes = WardrobeShapes,
            content = content,
        )
    }
}
