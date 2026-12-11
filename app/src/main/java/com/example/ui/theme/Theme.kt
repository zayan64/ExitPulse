package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val ExitPulseDarkColorScheme = darkColorScheme(
  primary = PulseTeal,
  onPrimary = OnPulseTeal,
  primaryContainer = PulseTealContainer,
  onPrimaryContainer = OnPulseTealContainer,
  secondary = CobaltBlue,
  onSecondary = OnCobaltBlue,
  secondaryContainer = CobaltContainer,
  onSecondaryContainer = OnCobaltContainer,
  tertiary = AmberSignal,
  onTertiary = OnAmberSignal,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = OnAmberContainer,
  background = ObsidianBg,
  onBackground = TextPrimaryDark,
  surface = ObsidianSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = ObsidianSurfaceHigh,
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceHigh,
  surfaceContainerHigh = ObsidianSurfaceHighest,
  outline = ObsidianOutline,
  outlineVariant = ObsidianOutline.copy(alpha = 0.5f),
  error = ErrorRedDark,
)

private val ExitPulseLightColorScheme = lightColorScheme(
  primary = TealLightPrimary,
  onPrimary = Color.White,
  primaryContainer = TealLightContainer,
  onPrimaryContainer = OnTealLightContainer,
  secondary = CobaltLightSecondary,
  onSecondary = Color.White,
  secondaryContainer = CobaltLightContainer,
  onSecondaryContainer = OnCobaltLightContainer,
  tertiary = AmberLightTertiary,
  onTertiary = Color.White,
  tertiaryContainer = AmberLightContainer,
  onTertiaryContainer = OnAmberLightContainer,
  background = PorcelainBg,
  onBackground = TextPrimaryLight,
  surface = PorcelainSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = PorcelainSurfaceHigh,
  onSurfaceVariant = TextSecondaryLight,
  surfaceContainerLow = PorcelainSurface,
  surfaceContainer = PorcelainSurfaceHigh,
  surfaceContainerHigh = Color(0xFFDCE6F2),
  outline = PorcelainOutline,
  outlineVariant = PorcelainOutline.copy(alpha = 0.6f),
  error = ErrorRedLight,
)

@Immutable
data class ExitPulseStatusColors(
  val vpnSecure: Color,
  val vpnSecureBg: Color,
  val directWarning: Color,
  val directWarningBg: Color,
  val radarGrid: Color,
)

val LocalExitPulseStatusColors = staticCompositionLocalOf {
  ExitPulseStatusColors(
    vpnSecure = PulseTeal,
    vpnSecureBg = PulseTealContainer,
    directWarning = AmberSignal,
    directWarningBg = AmberContainer,
    radarGrid = ObsidianOutline,
  )
}

private val ExitPulseShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ExitPulseTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> ExitPulseDarkColorScheme
    else -> ExitPulseLightColorScheme
  }

  val statusColors = if (darkTheme) {
    ExitPulseStatusColors(
      vpnSecure = PulseTeal,
      vpnSecureBg = PulseTealContainer,
      directWarning = AmberSignal,
      directWarningBg = AmberContainer,
      radarGrid = ObsidianOutline,
    )
  } else {
    ExitPulseStatusColors(
      vpnSecure = TealLightPrimary,
      vpnSecureBg = TealLightContainer,
      directWarning = AmberLightTertiary,
      directWarningBg = AmberLightContainer,
      radarGrid = PorcelainOutline,
    )
  }

  CompositionLocalProvider(LocalExitPulseStatusColors provides statusColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = ExitPulseTypography,
      shapes = ExitPulseShapes,
      content = content,
    )
  }
}
