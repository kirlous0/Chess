package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val RuknDarkScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBg,
    primaryContainer = ElevatedSlate,
    onPrimaryContainer = WarmAmber,
    secondary = EmeraldVictory,
    onSecondary = ObsidianBg,
    secondaryContainer = CharcoalSurface,
    onSecondaryContainer = AlabasterIvory,
    tertiary = WarmAmber,
    background = ObsidianBg,
    onBackground = AlabasterIvory,
    surface = CharcoalSurface,
    onSurface = AlabasterIvory,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = MutedPewter,
    outline = SubtleBorderDark,
    error = CrimsonBlunder,
    onError = AlabasterIvory
)

private val RuknLightScheme = lightColorScheme(
    primary = AntiqueGoldDark,
    onPrimary = IvoryCard,
    primaryContainer = SoftWarmSurface,
    onPrimaryContainer = DeepObsidianText,
    secondary = EmeraldVictory,
    onSecondary = IvoryCard,
    secondaryContainer = SoftWarmSurface,
    onSecondaryContainer = DeepObsidianText,
    background = ParchmentBg,
    onBackground = DeepObsidianText,
    surface = IvoryCard,
    onSurface = DeepObsidianText,
    surfaceVariant = SoftWarmSurface,
    onSurfaceVariant = MutedStoneText,
    outline = SubtleBorderLight,
    error = CrimsonBlunder,
    onError = IvoryCard
)

private val RuknShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RuknChessTheme(
    darkTheme: Boolean = true,
    isArabic: Boolean = false,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RuknDarkScheme else RuknLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildRuknTypography(isArabic = isArabic, scale = fontScale),
        shapes = RuknShapes,
        content = content
    )
}
