package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SurviveTimeDarkColorScheme = darkColorScheme(
  primary = ElectricCyan,
  onPrimary = Color.White,
  primaryContainer = DeepNeonBlue,
  onPrimaryContainer = ElectricCyanBright,
  secondary = ElectricCyanBright,
  onSecondary = PureBlack,
  secondaryContainer = DeepNeonBlueFill,
  onSecondaryContainer = ElectricCyanBright,
  tertiary = AmberAccent,
  onTertiary = PureBlack,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = AmberWarm,
  background = PureBlack,
  onBackground = TextPrimary,
  surface = NeonSurface,
  onSurface = TextPrimary,
  surfaceVariant = NeonElevated,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = PureBlack,
  surfaceContainerLow = NeonSurface,
  surfaceContainer = NeonElevated,
  surfaceContainerHigh = NeonCard,
  surfaceContainerHighest = NeonHighest,
  outline = DeepNeonBlue,
  outlineVariant = NeonBorderDim,
  error = AmberWarm,
  onError = PureBlack,
  errorContainer = AmberContainer,
  onErrorContainer = AmberWarm,
)

@Composable
fun SurviveTimeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = SurviveTimeDarkColorScheme,
    typography = SurviveTimeTypography,
    shapes = SurviveTimeShapes,
    content = content,
  )
}
