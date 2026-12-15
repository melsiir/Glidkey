package com.example.studio

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.audio.KeyClickKind
import com.example.keyboard.audio.KeyClickSoundPlayer
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardFontManager
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.TrailStyle
import com.example.keyboard.theme.rememberDynamicKeyboardPalette
import com.example.keyboard.theme.rememberKeyboardFontFamily
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleReturnIcon
import com.example.keyboard.ui.LocalKeyboardFontFamily
import kotlin.math.roundToInt

private val BACKGROUND_SWATCHES = listOf(
  0xFFD1D3D9L,
  0xFF1C1C1EL,
  0xFF000000L,
  0xFFDCE7DFL,
  0xFFF4DDD4L,
  0xFF0F172AL,
  0xFFEDE9FEL,
  0xFFFEF3C7L,
  0xFF1E1B4BL,
)

private val KEYCAP_SWATCHES = listOf(
  0xFFFFFFFFL,
  0xFF3A3A3CL,
  0xFF18181CL,
  0xFFFAFDF9L,
  0xFFFFF8F5L,
  0xFF1E293BL,
  0xFFF5F3FFL,
  0xFFFFFBEBL,
  0xFF312E81L,
)

private val SPECIAL_SWATCHES = listOf(
  0xFFAEB3BEL,
  0xFF2C2C2EL,
  0xFF111115L,
  0xFFB8CEBFL,
  0xFFE1BFB3L,
  0xFF162032L,
  0xFFDDD6FEL,
  0xFFFDE68AL,
)

private val ACCENT_SWATCHES = listOf(
  0xFF007AFFL,
  0xFF0A84FFL,
  0xFF5E5CE6L,
  0xFF2E7D52L,
  0xFFE0523CL,
  0xFF10B981L,
  0xFFEC4899L,
  0xFFF59E0BL,
)

@Composable
fun ThemesScreen(
  viewModel: StudioViewModel,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsState()
  val systemDark = isSystemInDarkTheme()
  val wantDark = settings.resolveEffectiveDark(systemDark)
  val dynamicPalette = rememberDynamicKeyboardPalette(isDark = wantDark)
  val materialYouSpec = remember(wantDark, dynamicPalette) {
    if (dynamicPalette != null) KeyboardThemePresets.fromDynamicPalette(dynamicPalette)
    else if (wantDark) KeyboardThemePresets.materialYouFallbackDark
    else KeyboardThemePresets.materialYouFallbackLight
  }
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Column {
          Text(
            text = "Theme Engine",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Customize Apple-style light, dark, and personal palettes",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Live Miniature Keyboard Preview Banner
      item {
        val fontFamily = rememberKeyboardFontFamily(settings)
        LiveThemePreviewCard(
          theme = activeTheme,
          trailStyle = settings.gestureTrailStyle,
          transparency = settings.keyboardTransparency,
          frostedBlurEnabled = settings.frostedBlurEnabled,
          fontFamily = fontFamily,
          charScale = settings.characterSizeScale,
        )
      }

      // Light / Dark Appearance Mode
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Light & Dark Mode",
              style = MaterialTheme.typography.titleMedium,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ThemeAppearanceMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.appearanceMode == mode,
                  onClick = { viewModel.setAppearanceMode(mode) },
                  label = {
                    Text(
                      text = mode.label,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      fontSize = 12.sp,
                    )
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("appearance_${mode.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      // Frosted Glass & Blur Card
      item {
        FrostedBlurCard(
          settings = settings,
          viewModel = viewModel,
        )
      }

      // Material You (Dynamic System Colors) Card
      item {
        MaterialYouThemeCard(
          previewSpec = materialYouSpec,
          selected = settings.selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID,
          onClick = { viewModel.selectTheme(KeyboardThemePresets.MATERIAL_YOU_ID) },
        )
      }

      // Curated Presets Grid
      item {
        Text(
          text = "Curated Themes",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      val pairs = KeyboardThemePresets.presets.chunked(2)
      items(pairs) { rowThemes ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          rowThemes.forEach { preset ->
            val selected = activeTheme.id == preset.id
            ThemePresetCard(
              preset = preset,
              selected = selected,
              onClick = { viewModel.selectTheme(preset.id) },
              modifier = Modifier.weight(1f),
            )
          }
          if (rowThemes.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }

      // Custom Color Studio Card
      item {
        CustomThemeBuilderCard(
          settings = settings,
          onSelectCustom = { viewModel.selectTheme(KeyboardThemePresets.CUSTOM_ID) },
          onUpdatePalette = { dark, bg, key, special, text, accent ->
            viewModel.updateCustomPalette(dark, bg, key, special, text, accent)
          },
        )
      }

      // Keycap Geometry & Depth Card
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Keycap Shape & Depth",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Corner Radius", style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${settings.keyCornerRadiusDp.roundToInt()} dp",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Slider(
                value = settings.keyCornerRadiusDp,
                onValueChange = {
                  viewModel.updateKeyStyling(it, settings.showKeyShadows, settings.showKeyBorders)
                },
                valueRange = 3f..14f,
              )
            }

            ToggleRow(
              title = "Key Drop-Shadows",
              subtitle = "Classic tactile iOS 1.5dp shadow lip",
              checked = settings.showKeyShadows,
              onCheckedChange = {
                viewModel.updateKeyStyling(settings.keyCornerRadiusDp, it, settings.showKeyBorders)
              },
            )

            ToggleRow(
              title = "Keycap Border Outline",
              subtitle = "Crisp hairline border around keys",
              checked = settings.showKeyBorders,
              onCheckedChange = {
                viewModel.updateKeyStyling(settings.keyCornerRadiusDp, settings.showKeyShadows, it)
              },
            )
          }
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun LiveThemePreviewCard(
  theme: KeyboardThemeSpec,
  trailStyle: TrailStyle,
  transparency: Float,
  frostedBlurEnabled: Boolean,
  fontFamily: FontFamily,
  charScale: Float,
) {
  val progress by rememberInfiniteTransition(label = "preview_swipe").animateFloat(
    initialValue = 0.1f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Restart),
    label = "trail_progress",
  )

  val trayAlpha = (1f - transparency * 0.84f).coerceIn(0.18f, 1f)
  val keyAlpha = (1f - transparency * 0.34f).coerceIn(0.64f, 1f)

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalKeyboardFontFamily provides fontFamily,
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      tonalElevation = 2.dp,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(22.dp)),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        if (transparency > 0.01f) {
          Canvas(
            modifier = Modifier
              .matchParentSize()
              .then(if (frostedBlurEnabled) Modifier.blur(20.dp) else Modifier),
          ) {
            drawRect(
              brush = Brush.linearGradient(
                listOf(
                  Color(theme.accentColor).copy(alpha = 0.36f),
                  Color(0xFF5E5CE6).copy(alpha = 0.30f),
                  Color(0xFF34D399).copy(alpha = 0.28f),
                )
              )
            )
            drawCircle(
              color = Color(theme.accentColor).copy(alpha = 0.72f),
              radius = size.height * 0.36f,
              center = Offset(size.width * 0.20f, size.height * 0.32f),
            )
            drawCircle(
              color = Color(0xFFFF6B6B).copy(alpha = 0.62f),
              radius = size.height * 0.30f,
              center = Offset(size.width * 0.56f, size.height * 0.66f),
            )
            drawRoundRect(
              color = Color(0xFF34D399).copy(alpha = 0.62f),
              topLeft = Offset(size.width * 0.74f, size.height * 0.14f),
              size = Size(size.width * 0.20f, size.height * 0.70f),
              cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            )
          }
        }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color(theme.backgroundColor).copy(alpha = trayAlpha),
                  Color(theme.backgroundSecondaryColor).copy(alpha = trayAlpha),
                )
              )
            )
            .padding(14.dp),
        ) {
      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = theme.name,
            style = MaterialTheme.typography.titleMedium,
            color = Color(theme.suggestionTextColor),
          )
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color(theme.accentColor))
              .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = trailStyle.label,
              color = Color(theme.onAccentColor),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        // Miniature 2-row keycap preview + animated gesture ribbon
        Box(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").forEach { k ->
                MiniKeycap(k, false, theme, keyAlpha, charScale, Modifier.weight(1f))
              }
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").forEach { k ->
                MiniKeycap(k, false, theme, keyAlpha, charScale, Modifier.weight(1f))
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              MiniKeycap("123", true, theme, keyAlpha, charScale, Modifier.weight(1.3f))
              MiniKeycap("space", false, theme, keyAlpha, charScale, Modifier.weight(4f))
              Box(
                modifier = Modifier
                  .weight(1.6f)
                  .height(30.dp)
                  .clip(RoundedCornerShape(theme.keyCornerRadiusDp.dp))
                  .background(Color(theme.accentColor)),
                contentAlignment = Alignment.Center,
              ) {
                AppleReturnIcon(
                  tint = Color(theme.onAccentColor),
                  modifier = Modifier.size(width = 16.dp, height = 12.dp),
                )
              }
            }
          }

          // Animated sample swipe ribbon across keys
          Canvas(modifier = Modifier.matchParentSize()) {
            val pts = listOf(
              Offset(size.width * 0.14f, size.height * 0.18f),
              Offset(size.width * 0.36f, size.height * 0.50f),
              Offset(size.width * 0.62f, size.height * 0.22f),
              Offset(size.width * 0.80f, size.height * 0.48f),
            )
            val path = Path().apply {
              moveTo(pts[0].x, pts[0].y)
              cubicTo(
                pts[1].x,
                pts[1].y,
                pts[2].x,
                pts[2].y,
                pts[3].x,
                pts[3].y,
              )
            }
            drawPath(
              path = path,
              color = Color(theme.accentColor).copy(alpha = (0.35f + 0.5f * progress).coerceIn(0f, 1f)),
              style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
            )
            val tipX = pts[0].x + (pts[3].x - pts[0].x) * progress
            val tipY = pts[0].y + (pts[3].y - pts[0].y) * progress * 0.65f
            drawCircle(
              color = Color(theme.accentColor),
              radius = 5.dp.toPx(),
              center = Offset(tipX, tipY),
            )
          }
        }
      }
        }
      }
    }
  }
}

@Composable
private fun MiniKeycap(
  label: String,
  isSpecial: Boolean,
  theme: KeyboardThemeSpec,
  keyAlpha: Float,
  charScale: Float = 1f,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(theme.keyCornerRadiusDp.dp)
  val scaledSize =
    if (label.length > 1) 10f * (1f + (charScale - 1f) * 0.3f).coerceIn(0.85f, 1.12f)
    else 13f * charScale.coerceIn(0.75f, 1.28f)
  Box(
    modifier = modifier
      .height(30.dp)
      .clip(shape)
      .background(Color(if (isSpecial) theme.specialKeyColor else theme.keyColor).copy(alpha = keyAlpha))
      .then(
        if (theme.showKeyBorder) Modifier.border(0.5.dp, Color(theme.keyBorderColor), shape)
        else Modifier
      ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = Color(if (isSpecial) theme.specialKeyTextColor else theme.keyTextColor),
      fontFamily = LocalKeyboardFontFamily.current,
      fontSize = scaledSize.sp,
      fontWeight = FontWeight.Normal,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@Composable
private fun ThemePresetCard(
  preset: KeyboardThemeSpec,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = if (selected) 3.dp else 1.dp,
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .border(
        width = if (selected) 2.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        shape = RoundedCornerShape(18.dp),
      )
      .clickable(onClick = onClick)
      .testTag("theme_card_${preset.id}"),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color(preset.backgroundColor))
          .padding(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(preset.keyColor)),
          )
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(preset.specialKeyColor)),
          )
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(preset.accentColor)),
          )
        }
        if (selected) {
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .size(20.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Check,
              contentDescription = "Selected",
              tint = Color.White,
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }

      Text(
        text = preset.name,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = preset.subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MaterialYouThemeCard(
  previewSpec: KeyboardThemeSpec,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = if (selected) 3.dp else 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .border(
        width = if (selected) 2.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
      )
      .clickable(onClick = onClick)
      .testTag("theme_card_material_you"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .width(88.dp)
          .height(54.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color(previewSpec.backgroundColor))
          .padding(7.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(previewSpec.keyColor)),
          )
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(previewSpec.specialKeyColor)),
          )
          Box(
            modifier = Modifier
              .weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(previewSpec.accentColor)),
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Wallpaper,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp),
          )
          Text(
            text = "Material You (Dynamic)",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Text(
          text = "Adapts keycaps, tray, and accents from your Android system theme like Gboard",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (selected) {
        Box(
          modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = "Selected",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CustomThemeBuilderCard(
  settings: KeyboardSettings,
  onSelectCustom: () -> Unit,
  onUpdatePalette: (Boolean, Long, Long, Long, Long, Long) -> Unit,
) {
  val isCustomActive = settings.selectedThemeId == KeyboardThemePresets.CUSTOM_ID

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCustomActive) 2.dp else 1.dp,
        color =
          if (isCustomActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        shape = RoundedCornerShape(18.dp),
      ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onSelectCustom() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.ColorLens,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text("Custom Studio Palette", style = MaterialTheme.typography.titleMedium)
            Text(
              "Design your own background, keys & swipe trail",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (isCustomActive) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
              .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              "Active",
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      ToggleRow(
        title = "Dark Mode Shadow Base",
        subtitle = "Optimizes key depth & contrast for dark backgrounds",
        checked = settings.customUseDarkBase,
        onCheckedChange = { dark ->
          onUpdatePalette(
            dark,
            settings.customBackgroundColor,
            settings.customKeyColor,
            settings.customSpecialKeyColor,
            settings.customTextColor,
            settings.customAccentColor,
          )
        },
      )

      SwatchPickerRow(
        label = "Keyboard Background",
        swatches = BACKGROUND_SWATCHES,
        selectedColor = settings.customBackgroundColor,
        onPick = { bg ->
          onUpdatePalette(
            settings.customUseDarkBase,
            bg,
            settings.customKeyColor,
            settings.customSpecialKeyColor,
            settings.customTextColor,
            settings.customAccentColor,
          )
        },
      )

      SwatchPickerRow(
        label = "Keycap Color",
        swatches = KEYCAP_SWATCHES,
        selectedColor = settings.customKeyColor,
        onPick = { key ->
          onUpdatePalette(
            settings.customUseDarkBase,
            settings.customBackgroundColor,
            key,
            settings.customSpecialKeyColor,
            0L, // Auto-contrast text
            settings.customAccentColor,
          )
        },
      )

      SwatchPickerRow(
        label = "Modifier Keys",
        swatches = SPECIAL_SWATCHES,
        selectedColor = settings.customSpecialKeyColor,
        onPick = { sp ->
          onUpdatePalette(
            settings.customUseDarkBase,
            settings.customBackgroundColor,
            settings.customKeyColor,
            sp,
            settings.customTextColor,
            settings.customAccentColor,
          )
        },
      )

      SwatchPickerRow(
        label = "Gesture Trail & Accent",
        swatches = ACCENT_SWATCHES,
        selectedColor = settings.customAccentColor,
        onPick = { ac ->
          onUpdatePalette(
            settings.customUseDarkBase,
            settings.customBackgroundColor,
            settings.customKeyColor,
            settings.customSpecialKeyColor,
            settings.customTextColor,
            ac,
          )
        },
      )
    }
  }
}

@Composable
private fun SwatchPickerRow(
  label: String,
  swatches: List<Long>,
  selectedColor: Long,
  onPick: (Long) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(text = label, style = MaterialTheme.typography.labelLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      items(swatches) { colorHex ->
        val isSelected = colorHex == selectedColor
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(colorHex))
            .border(
              width = if (isSelected) 2.5.dp else 1.dp,
              color =
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              shape = CircleShape,
            )
            .clickable { onPick(colorHex) },
          contentAlignment = Alignment.Center,
        ) {
          if (isSelected) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(
                  if (colorHex == 0xFFFFFFFFL || colorHex == 0xFFFAFDF9L) Color.Black
                  else Color.White
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(
  viewModel: StudioViewModel,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsState()

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(
            text = "Typing & Gestures",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Fine-tune swipe trails, key pop-ups, and smart typing behavior",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Languages Section
      item {
        SettingsCard(title = "Keyboard Languages", icon = Icons.Outlined.Language) {
          Text(
            text = "Enable languages to cycle with the 🌐 Globe key",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          KeyboardLanguage.entries.forEachIndexed { idx, lang ->
            if (idx > 0) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }
            val isEnabled = lang.code in settings.enabledLanguageCodes
            val isActive = lang.code == settings.activeLanguageCode
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.setActiveLanguage(lang.code) }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "${lang.displayName} (${lang.nativeName})",
                    style = MaterialTheme.typography.bodyLarge,
                  )
                  if (isActive) {
                    Box(
                      modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                      Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
                Text(
                  text = if (isActive) "Currently active keyboard layout" else "Tap row to switch now",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = isEnabled,
                onCheckedChange = { viewModel.toggleLanguageEnabled(lang.code) },
                enabled = !(isEnabled && settings.enabledLanguageCodes.size <= 1),
                modifier = Modifier.testTag("toggle_lang_${lang.code}"),
              )
            }
          }
        }
      }

      // Keyboard & Language Switching Section
      item {
        SettingsCard(title = "Keyboard & Language Switching", icon = Icons.Outlined.SwapHoriz) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Globe Button (🌐) Tap", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              GlobeKeyAction.entries.forEach { action ->
                FilterChip(
                  selected = settings.globeKeyAction == action,
                  onClick = { viewModel.setGlobeKeyAction(action) },
                  label = {
                    Text(
                      text = action.label,
                      fontSize = 12.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("globe_action_${action.name.lowercase()}"),
                )
              }
            }
            Text(
              text = settings.globeKeyAction.subtitle,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Swipe on Spacebar", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SpaceSwipeAction.entries.forEach { action ->
                FilterChip(
                  selected = settings.spaceSwipeAction == action,
                  onClick = { viewModel.setSpaceSwipeAction(action) },
                  label = {
                    Text(
                      text = action.label,
                      fontSize = 11.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("space_swipe_${action.name.lowercase()}"),
                )
              }
            }
            Text(
              text = settings.spaceSwipeAction.subtitle,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AnimatedVisibility(
              visible = settings.spaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                  modifier = Modifier.padding(vertical = 4.dp),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Cursor Hold Delay", style = MaterialTheme.typography.bodyMedium)
                  Text(
                    text = "${settings.spaceCursorHoldDelayMs} ms",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Slider(
                  value = settings.spaceCursorHoldDelayMs.toFloat().coerceIn(100f, 500f),
                  onValueChange = { raw ->
                    val snapped = ((raw / 25f).roundToInt() * 25).coerceIn(100, 500)
                    viewModel.setSpaceCursorHoldDelayMs(snapped)
                  },
                  valueRange = 100f..500f,
                  steps = 15,
                  modifier = Modifier.testTag("slider_space_cursor_hold_delay"),
                )
                Text(
                  text = "Quick swipe switches language; hold ${settings.spaceCursorHoldDelayMs} ms then slide to move cursor",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            AnimatedVisibility(
              visible = settings.spaceSwipeAction != SpaceSwipeAction.CURSOR_CONTROL
            ) {
              Column {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                  modifier = Modifier.padding(vertical = 6.dp),
                )
                ToggleRow(
                  title = "Hide Globe Icon (🌐)",
                  subtitle = "Expand Spacebar since Spacebar swiping already switches languages",
                  checked = settings.hideGlobeWhenSpaceSwipe,
                  onCheckedChange = { viewModel.setHideGlobeWhenSpaceSwipe(it) },
                  testTag = "toggle_hide_globe",
                )
              }
            }

            AnimatedVisibility(
              visible = settings.enabledLanguageCodes.size > 1
            ) {
              Column {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                  modifier = Modifier.padding(vertical = 6.dp),
                )
                ToggleRow(
                  title = "Minimal Space Bar",
                  subtitle = "Show compact language badge (EN, ع) in the bottom-right corner",
                  checked = settings.minimalSpaceBar,
                  onCheckedChange = { viewModel.setMinimalSpaceBar(it) },
                  testTag = "toggle_minimal_space_bar",
                )
              }
            }
          }
        }
      }

      // Gesture Typing Section
      item {
        SettingsCard(title = "Gesture Typing", icon = Icons.Outlined.Gesture) {
          ToggleRow(
            title = "Swipe to Type",
            subtitle = "Glide across letters to form words smoothly",
            checked = settings.gestureTypingEnabled,
            onCheckedChange = { viewModel.setGestureTypingEnabled(it) },
            testTag = "toggle_gesture_typing",
          )

          AnimatedVisibility(visible = settings.gestureTypingEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

              Text("Visual Trail Style", style = MaterialTheme.typography.labelLarge)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TrailStyle.entries.forEach { style ->
                  FilterChip(
                    selected = settings.gestureTrailStyle == style,
                    onClick = { viewModel.setGestureTrailStyle(style) },
                    label = { Text(style.label, fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Column {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Trail Thickness", style = MaterialTheme.typography.bodyMedium)
                  Text(
                    text = "${settings.gestureTrailWidthDp.roundToInt()} dp",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Slider(
                  value = settings.gestureTrailWidthDp,
                  onValueChange = { viewModel.setGestureTrailWidth(it) },
                  valueRange = 4f..14f,
                )
              }
            }
          }
        }
      }

      // Key Pop-ups, Sound & Haptics
      item {
        val context = LocalContext.current
        val soundPlayer = remember(context) { KeyClickSoundPlayer.getInstance(context) }

        SettingsCard(title = "Sound, Haptics & Pop-Ups", icon = Icons.Outlined.AutoAwesome) {
          ToggleRow(
            title = "iOS Key Click Sound",
            subtitle = "Soft, low-noise tactile tap (respects Silent mode)",
            checked = settings.soundFeedbackEnabled,
            onCheckedChange = { enabled ->
              viewModel.setSoundFeedbackEnabled(enabled)
              if (enabled) {
                soundPlayer.play(KeyClickKind.STANDARD, settings.soundFeedbackVolume)
              }
            },
            testTag = "toggle_sound_feedback",
          )

          AnimatedVisibility(visible = settings.soundFeedbackEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                modifier = Modifier.padding(vertical = 4.dp),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Click Volume", style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${(settings.soundFeedbackVolume * 100f).roundToInt()}%",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Slider(
                value = settings.soundFeedbackVolume.coerceIn(0.10f, 1.0f),
                onValueChange = { viewModel.setSoundFeedbackVolume(it) },
                onValueChangeFinished = {
                  soundPlayer.play(KeyClickKind.STANDARD, settings.soundFeedbackVolume)
                },
                valueRange = 0.10f..1.0f,
                modifier = Modifier.testTag("slider_sound_volume"),
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

          ToggleRow(
            title = "Haptic Key Feedback",
            subtitle = "Subtle tactile click on taps and swipes",
            checked = settings.hapticFeedbackEnabled,
            onCheckedChange = { viewModel.setHapticFeedback(it) },
            testTag = "toggle_haptic",
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

          ToggleRow(
            title = "Key Pop-Up Bubble",
            subtitle = "Magnify character above key when tapping",
            checked = settings.keyPopupEnabled,
            onCheckedChange = { viewModel.setKeyPopupEnabled(it) },
            testTag = "toggle_key_popup",
          )

          AnimatedVisibility(visible = settings.keyPopupEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
              Text("Pop-Up Animation", style = MaterialTheme.typography.labelLarge)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                KeyPopupAnimation.entries.forEach { anim ->
                  FilterChip(
                    selected = settings.keyPopupAnimation == anim,
                    onClick = { viewModel.setKeyPopupAnimation(anim) },
                    label = {
                      Text(
                        anim.label,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }

      // Font & Character Size
      item {
        FontAndCharacterSizeCard(
          settings = settings,
          onScaleChange = { viewModel.setCharacterSizeScale(it) },
          onSelectFont = { viewModel.setKeyboardFontId(it) },
          onImportCustomFont = { uri, onResult -> viewModel.importCustomFont(uri, onResult) },
        )
      }

      // Layout & Smart Assist
      item {
        SettingsCard(title = "Layout & Smart Typing", icon = Icons.Outlined.Keyboard) {
          ToggleRow(
            title = "Show Number Row",
            subtitle = "Pin digits 1–0 above top letter row",
            checked = settings.showNumberRow,
            onCheckedChange = { viewModel.setShowNumberRow(it) },
            testTag = "toggle_number_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          ToggleRow(
            title = "Predictive Suggestion Bar",
            subtitle = "Show top 3 word predictions above keys",
            checked = settings.showSuggestionStrip,
            onCheckedChange = { viewModel.setShowSuggestionStrip(it) },
            testTag = "toggle_suggestion_strip",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          ToggleRow(
            title = "Auto-Capitalization",
            subtitle = "Capitalize first letter of each sentence",
            checked = settings.autoCapitalizeEnabled,
            onCheckedChange = { viewModel.setAutoCapitalize(it) },
            testTag = "toggle_auto_cap",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          ToggleRow(
            title = "Double-Space Period",
            subtitle = "Double-tap Spacebar to insert '. '",
            checked = settings.doubleSpacePeriodEnabled,
            onCheckedChange = { viewModel.setDoubleSpacePeriod(it) },
            testTag = "toggle_double_space",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Side Edge Margin", style = MaterialTheme.typography.bodyLarge)
              Text(
                text =
                  if (settings.sideMarginDp <= 0.5f) "Off (0 dp)"
                  else "${settings.sideMarginDp.roundToInt()} dp",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = settings.sideMarginDp.coerceIn(0f, 24f),
              onValueChange = { raw ->
                viewModel.setSideMarginDp(raw.roundToInt().toFloat().coerceIn(0f, 24f))
              },
              valueRange = 0f..24f,
              steps = 23,
              modifier = Modifier.testTag("slider_side_margin"),
            )
            Text(
              text = "Add left & right inset so screen protectors or cases don't cover edge keys",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Keyboard Height", style = MaterialTheme.typography.bodyLarge)
              Text(
                text =
                  if (kotlin.math.abs(settings.keyboardHeightScale - 1.0f) < 0.01f) {
                    "Default (100%)"
                  } else {
                    "${(settings.keyboardHeightScale * 100f).roundToInt()}%"
                  },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = settings.keyboardHeightScale.coerceIn(0.75f, 1.35f),
              onValueChange = { raw ->
                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.35f)
                viewModel.setKeyboardHeightScale(snapped)
              },
              valueRange = 0.75f..1.35f,
              steps = 11,
              modifier = Modifier.testTag("slider_keyboard_height"),
            )
            Text(
              text = "Adjust overall keyboard height from compact (75%) to tall (135%)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Key Padding", style = MaterialTheme.typography.bodyLarge)
              Text(
                text =
                  if (settings.keyPaddingDp.roundToInt() == 5) {
                    "Default (5 dp)"
                  } else {
                    "${settings.keyPaddingDp.roundToInt()} dp"
                  },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = settings.keyPaddingDp.coerceIn(2f, 10f),
              onValueChange = { raw ->
                viewModel.setKeyPaddingDp(raw.roundToInt().toFloat().coerceIn(2f, 10f))
              },
              valueRange = 2f..10f,
              steps = 7,
              modifier = Modifier.testTag("slider_key_padding"),
            )
            Text(
              text = "Adjust spacing between keys for tighter or more separated keycaps",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Frosted Glass & Blur Section
      item {
        FrostedBlurCard(
          settings = settings,
          viewModel = viewModel,
        )
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun FrostedBlurCard(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
) {
  val context = LocalContext.current
  val wm = remember(context) {
    context.getSystemService(WindowManager::class.java)
  }
  var systemBlurEnabled by remember(wm) {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        wm?.isCrossWindowBlurEnabled == true
      } else {
        false
      }
    )
  }

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm != null) {
    DisposableEffect(wm) {
      val listener = java.util.function.Consumer<Boolean> { enabled ->
        systemBlurEnabled = enabled
      }
      wm.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
      onDispose {
        wm.removeCrossWindowBlurEnabledListener(listener)
      }
    }
  }

  var wallpaperStatusMessage by remember { mutableStateOf<String?>(null) }
  var wallpaperStatusError by remember { mutableStateOf(false) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.importWallpaperFromUri(uri) { success ->
        if (success) {
          wallpaperStatusMessage = "Wallpaper photo imported and blurred successfully!"
          wallpaperStatusError = false
        } else {
          wallpaperStatusMessage = "Failed to load image. Please select a valid photo."
          wallpaperStatusError = true
        }
      }
    }
  }

  SettingsCard(title = "Frosted Glass & Wallpaper Blur", icon = Icons.Outlined.BlurOn) {
    // Hardware Status Banner
    Surface(
      shape = RoundedCornerShape(12.dp),
      color =
        if (systemBlurEnabled) {
          MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
          MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector =
            if (systemBlurEnabled) Icons.Outlined.AutoAwesome else Icons.Outlined.Wallpaper,
          contentDescription = null,
          tint =
            if (systemBlurEnabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(
            text =
              if (systemBlurEnabled) "Hardware Blur: Supported by GPU"
              else "Cross-Window Blur: Restricted by System",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (systemBlurEnabled) "Live cross-window blur runs natively over open apps"
              else "Use 'Blurred Wallpaper Background' below to simulate live frosted blur from your phone wallpaper",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    ToggleRow(
      title = "iOS Frosted Blur",
      subtitle =
        if (systemBlurEnabled) "Blur content behind keyboard when transparency is active"
        else "Native cross-window blur restricted by device OS",
      checked = settings.frostedBlurEnabled,
      onCheckedChange = { viewModel.setFrostedBlurEnabled(it) },
      testTag = "toggle_frosted_blur",
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

    // Blurred Wallpaper Glass Section
    ToggleRow(
      title = "Blurred Wallpaper Background",
      subtitle = "Renders your home screen wallpaper with genuine Gaussian blur behind the keys",
      checked = settings.useWallpaperBackground,
      onCheckedChange = { enabled ->
        viewModel.setUseWallpaperBackground(enabled)
        if (enabled && settings.wallpaperImagePath == null) {
          viewModel.detectAndSetSystemWallpaper { success ->
            if (success) {
              wallpaperStatusMessage = "Auto-synced from system wallpaper!"
              wallpaperStatusError = false
            } else {
              wallpaperStatusMessage = "Tap 'Choose Photo' to select your home wallpaper"
              wallpaperStatusError = false
            }
          }
        }
      },
      testTag = "toggle_wallpaper_blur",
    )

    AnimatedVisibility(visible = settings.useWallpaperBackground) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              viewModel.detectAndSetSystemWallpaper { success ->
                if (success) {
                  wallpaperStatusMessage = "System wallpaper successfully detected and blurred!"
                  wallpaperStatusError = false
                } else {
                  wallpaperStatusMessage = "OS restricted wallpaper access. Tap 'Choose Photo' below."
                  wallpaperStatusError = true
                }
              }
            },
            modifier = Modifier.weight(1f).testTag("button_detect_wallpaper"),
          ) {
            Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Auto-Detect", fontSize = 12.sp, maxLines = 1)
          }

          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                androidx.activity.result.PickVisualMediaRequest(
                  ActivityResultContracts.PickVisualMedia.ImageOnly
                )
              )
            },
            modifier = Modifier.weight(1f).testTag("button_pick_wallpaper_photo"),
          ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Choose Photo", fontSize = 12.sp, maxLines = 1)
          }
        }

        if (wallpaperStatusMessage != null) {
          Text(
            text = wallpaperStatusMessage!!,
            style = MaterialTheme.typography.labelMedium,
            color =
              if (wallpaperStatusError) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          )
        }

        if (settings.wallpaperImagePath != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Wallpaper Source: Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = {
              viewModel.clearWallpaper()
              wallpaperStatusMessage = null
            }) {
              Text("Reset Wallpaper", fontSize = 12.sp)
            }
          }
        }

        // Blur Radius Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Wallpaper Blur Radius", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "${settings.wallpaperBlurRadiusDp.roundToInt()} dp",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = settings.wallpaperBlurRadiusDp.coerceIn(8f, 50f),
            onValueChange = { viewModel.setWallpaperBlurRadiusDp(it.roundToInt().toFloat()) },
            valueRange = 8f..50f,
            steps = 20,
            modifier = Modifier.testTag("slider_wallpaper_blur_radius"),
          )
          Text(
            text = "Higher values create softer, more diffused frosted glass",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Wallpaper Dimming Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Wallpaper Scrim Tint", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "${(settings.wallpaperDimAmount * 100f).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = settings.wallpaperDimAmount.coerceIn(0f, 0.60f),
            onValueChange = { viewModel.setWallpaperDimAmount(((it * 20f).roundToInt() / 20f).coerceIn(0f, 0.60f)) },
            valueRange = 0f..0.60f,
            steps = 11,
            modifier = Modifier.testTag("slider_wallpaper_dim_amount"),
          )
          Text(
            text = "Darkens the wallpaper slightly so key characters stand out clearly",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

    // Keyboard Transparency Slider
    Column {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Keyboard Transparency", style = MaterialTheme.typography.bodyMedium)
        Text(
          text = "${(settings.keyboardTransparency * 100f).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Slider(
        value = settings.keyboardTransparency,
        onValueChange = { viewModel.setKeyboardTransparency(it) },
        valueRange = 0f..0.70f,
        modifier = Modifier.testTag("slider_keyboard_transparency"),
      )
      Text(
        text =
          when {
            settings.keyboardTransparency <= 0.01f && !settings.useWallpaperBackground ->
              "Solid iOS tray (0% transparency)"
            settings.useWallpaperBackground ->
              "Blurred wallpaper visible beneath keys (${(settings.keyboardTransparency * 100f).roundToInt()}% transparency)"
            settings.frostedBlurEnabled && systemBlurEnabled ->
              "Native cross-window Gaussian blur active"
            else ->
              "Clear tinted transparency"
          },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SettingsCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(text = title, style = MaterialTheme.typography.titleMedium)
      }
      content()
    }
  }
}

@Composable
private fun FontAndCharacterSizeCard(
  settings: KeyboardSettings,
  onScaleChange: (Float) -> Unit,
  onSelectFont: (String) -> Unit,
  onImportCustomFont: (android.net.Uri, (Result<String>) -> Unit) -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
  val activeFontFamily = rememberKeyboardFontFamily(settings)
  var fontStatusMessage by remember { mutableStateOf<String?>(null) }
  var fontStatusError by remember { mutableStateOf(false) }

  val fontPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportCustomFont(uri) { result ->
          result.onSuccess { name ->
            fontStatusError = false
            fontStatusMessage = "Loaded custom font: $name"
          }.onFailure { err ->
            fontStatusError = true
            fontStatusMessage = err.message ?: "Could not load selected font file"
          }
        }
      }
    }

  SettingsCard(title = "Font & Character Size", icon = Icons.Outlined.TextFields) {
    // Live Character Size & Font Preview Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(Color(activeTheme.backgroundColor))
        .padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val sampleKeys = listOf("Q", "A", "ض", "ع", "123")
      sampleKeys.forEach { sample ->
        val isArabic = sample == "ض" || sample == "ع"
        val isSpecial = sample == "123"
        val baseSp =
          when {
            isSpecial -> 14f * (1f + (settings.characterSizeScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
            isArabic -> 24f * settings.characterSizeScale.coerceIn(0.75f, 1.35f)
            else -> 22f * settings.characterSizeScale.coerceIn(0.75f, 1.35f)
          }
        Box(
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(activeTheme.keyCornerRadiusDp.dp))
            .background(Color(if (isSpecial) activeTheme.specialKeyColor else activeTheme.keyColor)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = sample,
            color = Color(if (isSpecial) activeTheme.specialKeyTextColor else activeTheme.keyTextColor),
            fontFamily = activeFontFamily,
            fontSize = baseSp.sp,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }

    // Character Size Slider
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Character Size", style = MaterialTheme.typography.bodyLarge)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val pct = (settings.characterSizeScale * 100f).roundToInt()
          if (pct != 100) {
            TextButton(
              onClick = { onScaleChange(1.0f) },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
              Text("Reset", fontSize = 12.sp)
            }
          }
          Text(
            text = if (pct == 100) "Default (100%)" else "$pct%",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Slider(
        value = settings.characterSizeScale.coerceIn(0.75f, 1.35f),
        onValueChange = { raw ->
          val snappedPct = ((raw * 100f) / 5f).roundToInt() * 5
          onScaleChange((snappedPct / 100f).coerceIn(0.75f, 1.35f))
        },
        valueRange = 0.75f..1.35f,
        steps = 11,
        modifier = Modifier.testTag("slider_character_size"),
      )
      Text(
        text = "Scale letters, numbers, symbols, and key pop-ups (75%–135%)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

    // Keyboard Font Presets + Custom File Import
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Keyboard Font", style = MaterialTheme.typography.labelLarge)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(KeyboardFontOption.entries) { option ->
          val previewFamily = remember(option.id) {
            KeyboardFontManager.resolveFontFamily(option.id, null)
          }
          FilterChip(
            selected = settings.keyboardFontId == option.id,
            onClick = { onSelectFont(option.id) },
            label = {
              Text(
                text = option.label,
                fontFamily = previewFamily,
                fontSize = 13.sp,
                maxLines = 1,
              )
            },
            modifier = Modifier.testTag("font_chip_${option.id}"),
          )
        }
        if (!settings.customFontPath.isNullOrBlank()) {
          item {
            val customPreview = remember(settings.customFontPath) {
              KeyboardFontManager.resolveFontFamily(
                KeyboardFontOption.CUSTOM_FILE_ID,
                settings.customFontPath,
              )
            }
            val shortName =
              (settings.customFontName ?: "Custom Font")
                .substringBeforeLast('.')
                .take(18)
            FilterChip(
              selected = settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID,
              onClick = { onSelectFont(KeyboardFontOption.CUSTOM_FILE_ID) },
              label = {
                Text(
                  text = shortName,
                  fontFamily = customPreview,
                  fontSize = 13.sp,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("font_chip_custom_file"),
            )
          }
        }
      }

      OutlinedButton(
        onClick = {
          fontPickerLauncher.launch(
            arrayOf(
              "font/*",
              "application/x-font-ttf",
              "application/x-font-opentype",
              "application/octet-stream",
            )
          )
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("button_import_custom_font"),
      ) {
        Icon(
          imageVector = Icons.Outlined.UploadFile,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Import Custom Font (.ttf / .otf)")
      }

      val statusText =
        fontStatusMessage
          ?: if (settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID && !settings.customFontName.isNullOrBlank()) {
            "Active custom font: ${settings.customFontName}"
          } else {
            "Choose a built-in style or pick any .ttf / .otf font file from your device"
          }
      Text(
        text = statusText,
        style = MaterialTheme.typography.labelMedium,
        color =
          if (fontStatusError) MaterialTheme.colorScheme.error
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.bodyLarge)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}
