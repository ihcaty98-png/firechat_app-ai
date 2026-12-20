package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FirechatDarkColorScheme = darkColorScheme(
    primary = TerracottaFlame,
    onPrimary = Color(0xFF1A120E),
    primaryContainer = Color(0xFF42271D),
    onPrimaryContainer = TerracottaSoft,
    secondary = WarmGold,
    onSecondary = Color(0xFF211A0E),
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkInk,
    tertiary = EmeraldSuccess,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkCanvas,
    onSurface = DarkInk,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF36322F),
    outline = DarkBorder,
    outlineVariant = Color(0xFF2C2926),
    error = CrimsonError,
    onError = Color.White
)

private val FirechatLightColorScheme = lightColorScheme(
    primary = TerracottaDeep,
    onPrimary = Color.White,
    primaryContainer = TerracottaSoft,
    onPrimaryContainer = Color(0xFF3B160B),
    secondary = Color(0xFF8C6239),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceElevated,
    onSecondaryContainer = LightInk,
    tertiary = EmeraldSuccess,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightCanvas,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceElevated,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFEBE6DD),
    surfaceContainerHighest = Color(0xFFE3DDD3),
    outline = LightBorder,
    outlineVariant = Color(0xFFECE7DF),
    error = CrimsonError,
    onError = Color.White
)

val FirechatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FirechatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FirechatDarkColorScheme else FirechatLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FirechatTypography,
        shapes = FirechatShapes,
        content = content
    )
}
