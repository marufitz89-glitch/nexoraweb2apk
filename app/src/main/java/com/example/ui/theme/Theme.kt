package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColorScheme =
  lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = CobaltOnPrimary,
    primaryContainer = CobaltPrimaryContainer,
    onPrimaryContainer = CobaltOnPrimaryContainer,
    secondary = SkySecondary,
    onSecondary = SkyOnSecondary,
    secondaryContainer = SkySecondaryContainer,
    onSecondaryContainer = SkyOnSecondaryContainer,
    tertiary = CyanTertiary,
    onTertiary = CyanOnTertiary,
    tertiaryContainer = CyanTertiaryContainer,
    onTertiaryContainer = CyanOnTertiaryContainer,
    background = IceBackground,
    onBackground = SlateOnSurface,
    surface = PureWhiteSurface,
    onSurface = SlateOnSurface,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = SlateOnSurfaceVariant,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = ColorTokens.SurfaceLowLight,
    surfaceContainer = ColorTokens.SurfaceContainerLight,
    surfaceContainerHigh = IceSurfaceVariant,
    outline = IceOutline,
    outlineVariant = IceOutlineVariant,
    error = CrimsonError,
    errorContainer = CrimsonErrorContainer,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkCobaltPrimary,
    onPrimary = DarkCobaltOnPrimary,
    primaryContainer = DarkCobaltPrimaryContainer,
    onPrimaryContainer = DarkCobaltOnPrimaryContainer,
    secondary = DarkSkySecondary,
    onSecondary = DarkSkyOnSecondary,
    secondaryContainer = DarkSkySecondaryContainer,
    onSecondaryContainer = DarkSkyOnSecondaryContainer,
    tertiary = DarkCyanTertiary,
    onTertiary = DarkCyanOnTertiary,
    tertiaryContainer = DarkCyanTertiaryContainer,
    onTertiaryContainer = DarkCyanOnTertiaryContainer,
    background = MidnightBackground,
    onBackground = LightSlateOnSurface,
    surface = MidnightSurface,
    onSurface = LightSlateOnSurface,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = MutedSlateOnSurfaceVariant,
    surfaceContainerLowest = MidnightBackground,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ColorTokens.SurfaceContainerDark,
    surfaceContainerHigh = MidnightSurfaceVariant,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = CrimsonError,
    errorContainer = ColorTokens.ErrorContainerDark,
  )

private object ColorTokens {
  val SurfaceLowLight = androidx.compose.ui.graphics.Color(0xFFFAFCFF)
  val SurfaceContainerLight = androidx.compose.ui.graphics.Color(0xFFF1F5FD)
  val SurfaceContainerDark = androidx.compose.ui.graphics.Color(0xFF162033)
  val ErrorContainerDark = androidx.compose.ui.graphics.Color(0xFF7F1D1D)
}

val AppShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun Web2ApkProTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
