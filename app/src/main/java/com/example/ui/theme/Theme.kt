package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AyurbotLightColorScheme = lightColorScheme(
    primary = NeemForest,
    onPrimary = WarmIvory,
    primaryContainer = SageLeafContainer,
    onPrimaryContainer = DeepPine,
    secondary = TurmericGold,
    onSecondary = PureWhite,
    secondaryContainer = TurmericMist,
    onSecondaryContainer = DeepAmberBark,
    tertiary = TerracottaClay,
    onTertiary = PureWhite,
    tertiaryContainer = RoseClayContainer,
    onTertiaryContainer = DeepClay,
    background = ParchmentBackground,
    onBackground = EspressoInk,
    surface = CreamCard,
    onSurface = EspressoInk,
    surfaceVariant = SoftSand,
    onSurfaceVariant = HerbMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CreamCard,
    surfaceContainer = SoftSand,
    surfaceContainerHigh = WarmOat,
    surfaceContainerHighest = SoftStoneVariant,
    outline = StoneOutline,
    outlineVariant = SoftStoneVariant,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight
)

private val AyurbotDarkColorScheme = darkColorScheme(
    primary = DarkSagePrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkTurmeric,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTerracotta,
    onTertiary = DeepClay,
    background = DarkNeemSurface,
    onBackground = DarkOnBackground,
    surface = DarkCard,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkNeemSurface,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkCardElevated,
    outline = DarkOutline,
    outlineVariant = DarkCardElevated
)

val AyurbotShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AyurbotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AyurbotDarkColorScheme else AyurbotLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AyurbotTypography,
        shapes = AyurbotShapes,
        content = content
    )
}
