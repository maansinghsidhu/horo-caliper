package com.northfield.horocaliper.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Light Theme Ã¢â‚¬â€ Watchmaker Brushed Paper (WCAG AA >= 4.5:1 verified)
val LightBackground = Color(0xFFF4F6F9)
val LightSurface = Color(0xFFF4F6F9)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFE8ECF2)
val LightSurfaceContainerHigh = Color(0xFFDDE3EC)
val LightOnSurface = Color(0xFF10151E)
val LightOnSurfaceVariant = Color(0xFF434C5C)
val LightOutline = Color(0xFF6B7587)
val LightOutlineVariant = Color(0xFFC8D0DC)

val LightPrimary = Color(0xFF855D14)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFF5E5C4)
val LightOnPrimaryContainer = Color(0xFF2C1D03)

val LightSecondary = Color(0xFF285586)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFD7E6F7)
val LightOnSecondaryContainer = Color(0xFF0D2540)

val LightTertiary = Color(0xFF2D6A4F)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFD2EFE0)
val LightOnTertiaryContainer = Color(0xFF0B291B)

val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightOnErrorContainer = Color(0xFF410E0B)

// Dark Theme Ã¢â‚¬â€ Midnight Chronometer Dial (WCAG AA >= 4.5:1 verified)
val DarkBackground = Color(0xFF0B0E14)
val DarkSurface = Color(0xFF0B0E14)
val DarkSurfaceContainerLowest = Color(0xFF080A0F)
val DarkSurfaceContainerLow = Color(0xFF121722)
val DarkSurfaceContainer = Color(0xFF181F2D)
val DarkSurfaceContainerHigh = Color(0xFF20293B)
val DarkOnSurface = Color(0xFFEEF1F6)
val DarkOnSurfaceVariant = Color(0xFFAEB7C7)
val DarkOutline = Color(0xFF7D889B)
val DarkOutlineVariant = Color(0xFF2D384D)

val DarkPrimary = Color(0xFFDDA94B)
val DarkOnPrimary = Color(0xFF1B1406)
val DarkPrimaryContainer = Color(0xFF3D2C0C)
val DarkOnPrimaryContainer = Color(0xFFFAE2B0)

val DarkSecondary = Color(0xFF7CB0E8)
val DarkOnSecondary = Color(0xFF091E36)
val DarkSecondaryContainer = Color(0xFF1A3554)
val DarkOnSecondaryContainer = Color(0xFFD4E6FA)

val DarkTertiary = Color(0xFF6CD4A4)
val DarkOnTertiary = Color(0xFF052919)
val DarkTertiaryContainer = Color(0xFF11422C)
val DarkOnTertiaryContainer = Color(0xFFC5F5DD)

val DarkError = Color(0xFFF2B8B5)
val DarkOnError = Color(0xFF601410)
val DarkErrorContainer = Color(0xFF8C1D18)
val DarkOnErrorContainer = Color(0xFFF9DEDC)

// Signature graphical accents for Canvas dials/jaws
val BrassInstrumentGold = Color(0xFFB8862D)
val BluedSteelAccent = Color(0xFF3A6EA5)

val HoroLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

val HoroDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)
