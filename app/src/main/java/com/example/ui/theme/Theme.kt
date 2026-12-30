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
  primary = NavyPrimary,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFDCE8F8),
  onPrimaryContainer = NavyDeep,
  secondary = TealAccent,
  onSecondary = Color.White,
  secondaryContainer = TealContainer,
  onSecondaryContainer = OnTealContainer,
  tertiary = IndigoInfo,
  onTertiary = Color.White,
  tertiaryContainer = IndigoSoft,
  onTertiaryContainer = Color(0xFF1E1B4B),
  background = SurfaceBg,
  onBackground = InkPrimary,
  surface = SurfaceCard,
  onSurface = InkPrimary,
  surfaceVariant = SurfaceElevated,
  onSurfaceVariant = InkSecondary,
  outline = OutlineStrong,
  outlineVariant = OutlineSubtle,
  error = CrimsonErr,
  onError = Color.White,
  errorContainer = CrimsonSoft,
  onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColorScheme = darkColorScheme(
  primary = Color(0xFF60A5FA),
  onPrimary = NavyDeep,
  primaryContainer = Color(0xFF1E3A5F),
  onPrimaryContainer = Color(0xFFDBEAFE),
  secondary = TealLight,
  onSecondary = Color(0xFF042F2E),
  secondaryContainer = Color(0xFF115E59),
  onSecondaryContainer = TealContainer,
  tertiary = Color(0xFF818CF8),
  onTertiary = Color(0xFF1E1B4B),
  background = DarkBg,
  onBackground = DarkInk,
  surface = DarkSurface,
  onSurface = DarkInk,
  surfaceVariant = DarkCard,
  onSurfaceVariant = DarkInkSecondary,
  outline = Color(0xFF475569),
  outlineVariant = DarkOutline,
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = CrimsonSoft,
)

private val MonicoShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = MonicoTypography,
    shapes = MonicoShapes,
    content = content,
  )
}
