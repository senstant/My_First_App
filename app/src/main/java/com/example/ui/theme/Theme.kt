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

private val VelouraLightColorScheme = lightColorScheme(
    primary = DeepEspresso,
    onPrimary = WarmIvory,
    primaryContainer = WarmChampagne,
    onPrimaryContainer = DeepEspresso,
    secondary = BurnishedCognac,
    onSecondary = Color.White,
    secondaryContainer = BlushSand,
    onSecondaryContainer = DarkChestnut,
    tertiary = BrushedGold,
    onTertiary = Color.White,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = DeepEspresso,
    background = AlabasterBg,
    onBackground = InkEspresso,
    surface = PureLinenSurface,
    onSurface = InkEspresso,
    surfaceVariant = SoftTravertine,
    onSurfaceVariant = MutedUmber,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = SoftTravertine,
    surfaceContainer = WarmSand,
    surfaceContainerHigh = PuttyStone,
    outline = WarmTaupeOutline,
    outlineVariant = HairlineSand,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = SoftErrorContainer,
    onErrorContainer = Color(0xFF410002)
)

private val VelouraDarkColorScheme = darkColorScheme(
    primary = DarkChampagne,
    onPrimary = ObsidianBg,
    primaryContainer = DarkUmberHigh,
    onPrimaryContainer = DarkChampagne,
    secondary = DarkCognac,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF4A3122),
    onSecondaryContainer = BlushSand,
    tertiary = DarkGold,
    onTertiary = ObsidianBg,
    tertiaryContainer = Color(0xFF47371D),
    onTertiaryContainer = WarmAmberContainer,
    background = ObsidianBg,
    onBackground = LightIvoryText,
    surface = DarkWalnutSurface,
    onSurface = LightIvoryText,
    surfaceVariant = DarkUmberContainer,
    onSurfaceVariant = MutedSandText,
    surfaceContainerLowest = Color(0xFF0E0B0A),
    surfaceContainerLow = DarkUmberLow,
    surfaceContainer = DarkUmberContainer,
    surfaceContainerHigh = DarkUmberHigh,
    outline = DarkOutline,
    outlineVariant = Color(0xFF342C26),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val VelouraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VelouraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VelouraDarkColorScheme else VelouraLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VelouraTypography,
        shapes = VelouraShapes,
        content = content
    )
}
