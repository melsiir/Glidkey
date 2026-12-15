package com.example.keyboard.theme

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberDynamicKeyboardPalette(isDark: Boolean): DynamicKeyboardPalette? {
  val context = LocalContext.current
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
  return remember(context, isDark) {
    val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    DynamicKeyboardPalette(
      isDark = isDark,
      primary = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL,
      onPrimary = scheme.onPrimary.toArgb().toLong() and 0xFFFFFFFFL,
      primaryContainer = scheme.primaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
      onPrimaryContainer = scheme.onPrimaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
      secondaryContainer = scheme.secondaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
      onSecondaryContainer = scheme.onSecondaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
      surface = scheme.surface.toArgb().toLong() and 0xFFFFFFFFL,
      onSurface = scheme.onSurface.toArgb().toLong() and 0xFFFFFFFFL,
      surfaceVariant = scheme.surfaceVariant.toArgb().toLong() and 0xFFFFFFFFL,
      onSurfaceVariant = scheme.onSurfaceVariant.toArgb().toLong() and 0xFFFFFFFFL,
      surfaceContainer = scheme.surfaceContainer.toArgb().toLong() and 0xFFFFFFFFL,
      surfaceContainerHigh = scheme.surfaceContainerHigh.toArgb().toLong() and 0xFFFFFFFFL,
    )
  }
}

@Composable
fun rememberResolvedKeyboardTheme(
  settings: KeyboardSettings,
  isSystemDark: Boolean,
): KeyboardThemeSpec {
  val wantDark = settings.resolveEffectiveDark(isSystemDark)
  val dynamicPalette = rememberDynamicKeyboardPalette(isDark = wantDark)
  return remember(settings, isSystemDark, dynamicPalette) {
    settings.resolveActiveTheme(systemDark = isSystemDark, dynamicPalette = dynamicPalette)
  }
}
