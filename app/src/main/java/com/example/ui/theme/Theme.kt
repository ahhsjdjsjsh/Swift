package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SwiftAskColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = OnElectricMint,
    primaryContainer = ElectricMintContainer,
    onPrimaryContainer = OnElectricMintContainer,
    secondary = SolarAmber,
    onSecondary = OnSolarAmber,
    secondaryContainer = SolarAmberContainer,
    onSecondaryContainer = OnSolarAmberContainer,
    tertiary = PulseCyan,
    onTertiary = OnElectricMint,
    tertiaryContainer = PulseCyanContainer,
    onTertiaryContainer = OnPulseCyanContainer,
    error = SignalCoral,
    onError = OnSignalCoral,
    errorContainer = SignalCoralContainer,
    onErrorContainer = OnSignalCoralContainer,
    background = CarbonVoid,
    onBackground = FrostWhite,
    surface = CarbonSurface,
    onSurface = FrostWhite,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = FrostSecondary,
    surfaceContainerLowest = CarbonVoid,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonElevated,
    surfaceContainerHigh = CarbonHighest,
    surfaceContainerHighest = CarbonHighest,
    outline = CarbonOutline,
    outlineVariant = CarbonOutlineSubtle
)

private val SwiftAskShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SwiftAskTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SwiftAskColorScheme,
        typography = SwiftAskTypography,
        shapes = SwiftAskShapes,
        content = content
    )
}
