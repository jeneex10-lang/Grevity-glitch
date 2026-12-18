package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val GravityGlitchColorScheme = darkColorScheme(
  primary = NeonCyan,
  onPrimary = VoidBlack,
  primaryContainer = CyberSurfaceVariant,
  onPrimaryContainer = NeonCyan,
  secondary = NeonMagenta,
  onSecondary = TextPrimary,
  secondaryContainer = NeonMagentaDim,
  onSecondaryContainer = TextPrimary,
  tertiary = NeonYellow,
  onTertiary = VoidBlack,
  background = VoidBlack,
  onBackground = TextPrimary,
  surface = CyberDeep,
  onSurface = TextPrimary,
  surfaceVariant = CyberSurface,
  onSurfaceVariant = TextSecondary,
  outline = CyberOutline,
  error = NeonMagenta,
  onError = TextPrimary,
)

private val GravityGlitchShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun GravityGlitchTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = GravityGlitchColorScheme,
    typography = GravityGlitchTypography,
    shapes = GravityGlitchShapes,
    content = content,
  )
}
