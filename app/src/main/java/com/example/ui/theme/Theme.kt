package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiquidLightColorScheme = lightColorScheme(
    primary = AzurePrimary,
    onPrimary = Color.White,
    primaryContainer = AzureContainer,
    onPrimaryContainer = AzurePrimary,
    secondary = CobaltAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = CobaltAccent,
    tertiary = AmberFuel,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFF92400E),
    background = MistBgTop,
    onBackground = InkPrimary,
    surface = LightSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftCardSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = MistBgBottom,
    surfaceContainer = MistBgTop,
    surfaceContainerHigh = MistBgMid,
    surfaceContainerHighest = Color(0xFFDCE8F5),
    outline = HairlineBorder,
    outlineVariant = Color(0x2464748B),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert
)

private val LiquidShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UniKIddGarageTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LiquidLightColorScheme,
        typography = Typography,
        shapes = LiquidShapes,
        content = content
    )
}
