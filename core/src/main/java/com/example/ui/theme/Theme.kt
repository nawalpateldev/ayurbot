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
    primary = ObsidianPrimary,
    onPrimary = PureWhite,
    primaryContainer = PearlContainer,
    onPrimaryContainer = DeepObsidian,
    secondary = ChampagneGold,
    onSecondary = PureWhite,
    secondaryContainer = ChampagneMist,
    onSecondaryContainer = DeepBronze,
    tertiary = TerracottaCoral,
    onTertiary = PureWhite,
    tertiaryContainer = RoseMist,
    onTertiaryContainer = DeepRose,
    background = AlabasterBackground,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftMist,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = SoftMist,
    surfaceContainerHigh = CloudGray,
    surfaceContainerHighest = HairlineDivider,
    outline = BorderOutline,
    outlineVariant = HairlineDivider,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight
)

private val AyurbotDarkColorScheme = darkColorScheme(
    primary = DarkObsidianPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkChampagne,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkCoral,
    onTertiary = DeepRose,
    background = DarkCanvas,
    onBackground = DarkOnBackground,
    surface = DarkCard,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkCardElevated,
    outline = DarkOutline,
    outlineVariant = DarkCardElevated
)

val AyurbotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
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
