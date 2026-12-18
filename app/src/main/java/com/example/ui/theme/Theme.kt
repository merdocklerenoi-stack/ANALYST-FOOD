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

private val LightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = BrandOrangeSoft,
    onPrimaryContainer = BrandCharcoal,
    secondary = BrandOrangeSecondary,
    onSecondary = BrandCharcoal,
    secondaryContainer = BrandLightGrey,
    onSecondaryContainer = BrandCharcoal,
    tertiary = MacroProtein,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3F2EE),
    onTertiaryContainer = Color(0xFF154238),
    background = BrandCream,
    onBackground = BrandCharcoal,
    surface = BrandCardWhite,
    onSurface = BrandCharcoal,
    surfaceVariant = BrandLightGrey,
    onSurfaceVariant = BrandMutedText,
    outline = BrandLightGrey,
    outlineVariant = Color(0xFFDCD9D0),
    error = StatusError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandOrange,
    onPrimary = BrandCharcoal,
    primaryContainer = Color(0xFF4D2A1A),
    onPrimaryContainer = BrandOrangeSoft,
    secondary = BrandOrangeSecondary,
    onSecondary = BrandCharcoal,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = Color(0xFF5FB8A2),
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    error = Color(0xFFE87A68),
    onError = DarkBackground
)

val AnalystFoodShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AnalystFoodTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AnalystFoodTypography,
        shapes = AnalystFoodShapes,
        content = content
    )
}
