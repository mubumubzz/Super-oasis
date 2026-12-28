package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalSalonDarkTheme = staticCompositionLocalOf { false }

// Light Theme: Pearl Mist Liquid Glass, Obsidian Ink & Ruby Crimson
private val SalonLightColorScheme = lightColorScheme(
    primary = BurnishedBrass,
    onPrimary = Color.White,
    primaryContainer = BurnishedBrassLight,
    onPrimaryContainer = Color(0xFF4C0519),
    secondary = EspressoDark,
    onSecondary = Color.White,
    secondaryContainer = WarmSurfaceVariant,
    onSecondaryContainer = EspressoDark,
    tertiary = SageEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SageEmeraldLight,
    onTertiaryContainer = Color(0xFF064E3B),
    background = LinenBackground,
    onBackground = InkPrimary,
    surface = CreamSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    inverseSurface = EspressoDark,
    inverseOnSurface = Color.White
)

// Dark Theme: Midnight Obsidian Smoked Glass & Luminous Rose Crimson
private val SalonDarkColorScheme = darkColorScheme(
    primary = WarmAmberGlow,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3C101E),
    onPrimaryContainer = Color(0xFFFFD6E0),
    secondary = Color(0xFFE6E9F2),
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = InkOnDark,
    tertiary = MintEmeraldGlow,
    onTertiary = DarkBackground,
    tertiaryContainer = Color(0xFF0B2E26),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DarkBackground,
    onBackground = InkOnDark,
    surface = DarkSurface,
    onSurface = InkOnDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = InkMutedOnDark,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    inverseSurface = Color.White,
    inverseOnSurface = InkPrimary
)

val SalonShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun SalonTurnTheme(
    darkTheme: Boolean = false,
    isMalayalam: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SalonDarkColorScheme else SalonLightColorScheme
    CompositionLocalProvider(LocalSalonDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography(isMalayalam = isMalayalam),
            shapes = SalonShapes,
            content = content
        )
    }
}
