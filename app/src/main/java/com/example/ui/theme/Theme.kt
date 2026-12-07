package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ApexColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianAsphalt,
    primaryContainer = Color(0xFF003B4D),
    onPrimaryContainer = ElectricCyan,
    secondary = MoltenTangerine,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF4A1910),
    onSecondaryContainer = Color(0xFFFFB5A6),
    tertiary = ChampionshipGold,
    onTertiary = ObsidianAsphalt,
    background = ObsidianAsphalt,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = TextSecondary,
    outline = CarbonOutline,
    error = CrimsonAlert,
    onError = Color.White
)

private val ApexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun ApexRushTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ApexColorScheme,
        typography = AppTypography,
        shapes = ApexShapes,
        content = content
    )
}
