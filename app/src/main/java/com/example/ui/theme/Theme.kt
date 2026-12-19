package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val DarkColorScheme =
  darkColorScheme(
    primary = AppleBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF123057),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = AppleIndigoDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF232242),
    onSecondaryContainer = Color(0xFFE2E1FF),
    tertiary = AppleEmeraldDark,
    background = StudioDarkBackground,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkSurface,
    onSurface = StudioDarkOnSurface,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkOnSurfaceVariant,
    outline = StudioDarkSeparator,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = AppleBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1F0FF),
    onPrimaryContainer = Color(0xFF002B5C),
    secondary = AppleIndigo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE9FC),
    onSecondaryContainer = Color(0xFF1E1B5E),
    tertiary = AppleEmerald,
    background = StudioLightBackground,
    onBackground = StudioLightOnSurface,
    surface = StudioLightSurface,
    onSurface = StudioLightOnSurface,
    surfaceVariant = StudioLightSurfaceVariant,
    onSurfaceVariant = StudioLightOnSurfaceVariant,
    outline = StudioLightSeparator,
  )

@Composable
fun GlideKeyStudioTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val activity = view.context as? Activity
      if (activity != null) {
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          window.isNavigationBarContrastEnforced = false
        }
      }
    }
  }

  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val effectiveTypography =
    if (isRtl) {
      Typography.copy(
        displaySmall = Typography.displaySmall.copy(letterSpacing = 0.sp),
        headlineSmall = Typography.headlineSmall.copy(letterSpacing = 0.sp),
        titleLarge = Typography.titleLarge.copy(letterSpacing = 0.sp),
        titleMedium = Typography.titleMedium.copy(letterSpacing = 0.sp),
        bodyLarge = Typography.bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = Typography.bodyMedium.copy(letterSpacing = 0.sp),
        labelLarge = Typography.labelLarge.copy(letterSpacing = 0.sp),
        labelMedium = Typography.labelMedium.copy(letterSpacing = 0.sp),
      )
    } else {
      Typography
    }

  MaterialTheme(colorScheme = colorScheme, typography = effectiveTypography, content = content)
}
