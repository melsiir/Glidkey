// Appearance studio screen for browsing themes, Liquid Glass blur, wallpaper tinting, and custom palettes.
package com.example.studio

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.TrailStyle
import com.example.keyboard.theme.rememberDynamicKeyboardPalette
import com.example.keyboard.theme.rememberKeyboardFontFamily
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleReturnIcon
import com.example.keyboard.ui.LocalKeyboardFontFamily
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleIndigo
import com.example.ui.theme.ApplePink
import kotlin.math.roundToInt

private enum class AppearanceSection(@StringRes val labelRes: Int) {
  THEMES(R.string.appearance_tab_themes),
  GLASS_BLUR(R.string.appearance_tab_glass_blur),
  CUSTOM(R.string.appearance_tab_custom),
}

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
fun AppearanceScreen(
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
  val fontFamily = rememberKeyboardFontFamily(settings)
  var selectedSection by rememberSaveable { mutableStateOf(AppearanceSection.THEMES) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        IosTopBar(
          title = stringResource(R.string.appearance_title),
          subtitle = stringResource(R.string.appearance_subtitle),
        )
      }

      // Live Miniature Keyboard Preview Banner
      item {
        LiveThemePreviewCard(
          theme = activeTheme,
          trailStyle = settings.gestureTrailStyle,
          transparency = settings.keyboardTransparency,
          frostedBlurEnabled = settings.frostedBlurEnabled,
          topCurveEnabled = settings.keyboardTopCurveEnabled,
          fontFamily = fontFamily,
          charScale = settings.characterSizeScale,
        )
      }

      // Clean iOS Segmented Picker separating Themes / Glass & Blur / Custom
      item {
        val sectionLabels = AppearanceSection.entries.associateWith { stringResource(it.labelRes) }
        IosSegmentedControl(
          items = AppearanceSection.entries,
          selectedItem = selectedSection,
          onSelect = { selectedSection = it },
          labelProvider = { sectionLabels[it].orEmpty() },
          itemTestTag = { "appearance_tab_${it.name.lowercase()}" },
        )
      }

      when (selectedSection) {
        AppearanceSection.THEMES -> {
          item {
            Column {
              IosSectionHeader(stringResource(R.string.appearance_section_mode))
              IosGroupedCard {
                val modeLabels = ThemeAppearanceMode.entries.associateWith { it.localizedLabel() }
                IosSegmentedControl(
                  items = ThemeAppearanceMode.entries,
                  selectedItem = settings.appearanceMode,
                  onSelect = { viewModel.setAppearanceMode(it) },
                  labelProvider = { modeLabels[it].orEmpty() },
                  itemTestTag = { "appearance_${it.name.lowercase()}" },
                )
              }
            }
          }

          item {
            Column {
              IosSectionHeader(stringResource(R.string.appearance_section_dynamic))
              MaterialYouThemeCard(
                previewSpec = materialYouSpec,
                selected = settings.selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID,
                onClick = { viewModel.selectTheme(KeyboardThemePresets.MATERIAL_YOU_ID) },
              )
            }
          }

          item {
            IosSectionHeader(stringResource(R.string.appearance_section_curated))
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
        }

        AppearanceSection.GLASS_BLUR -> {
          item {
            FrostedGlassAndWallpaperSection(
              settings = settings,
              viewModel = viewModel,
            )
          }
        }

        AppearanceSection.CUSTOM -> {
          item {
            Column {
              IosSectionHeader(stringResource(R.string.appearance_section_geometry))
              IosGroupedCard {
                IosSliderRow(
                  title = stringResource(R.string.appearance_corner_radius),
                  valueLabel = stringResource(R.string.common_dp_value, settings.keyCornerRadiusDp.roundToInt()),
                  value = settings.keyCornerRadiusDp,
                  onValueChange = {
                    viewModel.updateKeyStyling(it, settings.showKeyShadows, settings.showKeyBorders)
                  },
                  valueRange = 3f..14f,
                )
                IosInsetDivider()
                IosToggleRow(
                  title = stringResource(R.string.appearance_key_shadows),
                  subtitle = stringResource(R.string.appearance_key_shadows_subtitle),
                  checked = settings.showKeyShadows,
                  onCheckedChange = {
                    viewModel.updateKeyStyling(settings.keyCornerRadiusDp, it, settings.showKeyBorders)
                  },
                )
                IosInsetDivider()
                IosToggleRow(
                  title = stringResource(R.string.appearance_key_borders),
                  subtitle = stringResource(R.string.appearance_key_borders_subtitle),
                  checked = settings.showKeyBorders,
                  onCheckedChange = {
                    viewModel.updateKeyStyling(settings.keyCornerRadiusDp, settings.showKeyShadows, it)
                  },
                )
                IosInsetDivider()
                IosToggleRow(
                  title = stringResource(R.string.appearance_top_curve),
                  subtitle = stringResource(R.string.appearance_top_curve_subtitle),
                  checked = settings.keyboardTopCurveEnabled,
                  onCheckedChange = { viewModel.setKeyboardTopCurveEnabled(it) },
                  testTag = "toggle_keyboard_top_curve",
                )
              }
            }
          }

          item {
            Column {
              IosSectionHeader(stringResource(R.string.appearance_section_custom_palette))
              CustomThemeBuilderCard(
                settings = settings,
                onSelectCustom = { viewModel.selectTheme(KeyboardThemePresets.CUSTOM_ID) },
                onUpdatePalette = { dark, bg, key, special, text, accent ->
                  viewModel.updateCustomPalette(dark, bg, key, special, text, accent)
                },
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(14.dp)) }
    }
  }
}

@Composable
private fun FrostedGlassAndWallpaperSection(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
) {
  val context = LocalContext.current
  val wm = remember(context) { context.getSystemService(WindowManager::class.java) }
  var systemBlurEnabled by remember(wm) {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) wm?.isCrossWindowBlurEnabled == true
      else false
    )
  }

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm != null) {
    DisposableEffect(wm) {
      val listener = java.util.function.Consumer<Boolean> { enabled ->
        systemBlurEnabled = enabled
      }
      wm.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
      onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
    }
  }

  var wallpaperStatusMessageRes by remember { mutableStateOf<Int?>(null) }
  var wallpaperStatusError by remember { mutableStateOf(false) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.importWallpaperFromUri(uri) { success ->
        if (success) {
          wallpaperStatusMessageRes = R.string.wallpaper_status_imported
          wallpaperStatusError = false
        } else {
          wallpaperStatusMessageRes = R.string.wallpaper_status_failed
          wallpaperStatusError = true
        }
      }
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column {
      IosSectionHeader(stringResource(R.string.glass_section_frosted))
      IosGroupedCard {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(vertical = 2.dp),
        ) {
          IosSquircleIcon(
            icon = if (systemBlurEnabled) Icons.Outlined.AutoAwesome else Icons.Outlined.BlurOn,
            containerColor = if (systemBlurEnabled) AppleBlue else AppleIndigo,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(
                if (systemBlurEnabled) R.string.glass_hw_blur_supported
                else R.string.glass_hw_blur_restricted
              ),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(
                if (systemBlurEnabled) R.string.glass_hw_blur_supported_subtitle
                else R.string.glass_hw_blur_restricted_subtitle
              ),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        IosInsetDivider()

        IosToggleRow(
          title = stringResource(R.string.glass_frosted_title),
          subtitle = stringResource(
            if (systemBlurEnabled) R.string.glass_frosted_supported_subtitle
            else R.string.glass_frosted_restricted_subtitle
          ),
          checked = settings.frostedBlurEnabled,
          onCheckedChange = { viewModel.setFrostedBlurEnabled(it) },
          testTag = "toggle_frosted_blur",
        )

        IosInsetDivider()

        IosSliderRow(
          title = stringResource(R.string.glass_transparency_title),
          valueLabel = stringResource(
            R.string.common_percent_value,
            (settings.keyboardTransparency * 100f).roundToInt(),
          ),
          value = settings.keyboardTransparency,
          onValueChange = { viewModel.setKeyboardTransparency(it) },
          valueRange = 0f..0.70f,
          helperText = stringResource(
            when {
              settings.keyboardTransparency <= 0.01f && !settings.useWallpaperBackground ->
                R.string.glass_transparency_solid
              settings.useWallpaperBackground ->
                R.string.glass_transparency_wallpaper
              settings.frostedBlurEnabled && systemBlurEnabled ->
                R.string.glass_transparency_native
              else ->
                R.string.glass_transparency_tinted
            }
          ),
          sliderTestTag = "slider_keyboard_transparency",
        )
      }
    }

    Column {
      IosSectionHeader(stringResource(R.string.wallpaper_section))
      IosGroupedCard {
        IosToggleRow(
          title = stringResource(R.string.wallpaper_toggle_title),
          subtitle = stringResource(R.string.wallpaper_toggle_subtitle),
          checked = settings.useWallpaperBackground,
          onCheckedChange = { enabled ->
            viewModel.setUseWallpaperBackground(enabled)
            if (enabled && settings.wallpaperImagePath == null) {
              viewModel.detectAndSetSystemWallpaper { success ->
                wallpaperStatusMessageRes =
                  if (success) R.string.wallpaper_status_synced
                  else R.string.wallpaper_status_pick_hint
                wallpaperStatusError = false
              }
            }
          },
          testTag = "toggle_wallpaper_blur",
        )

        AnimatedVisibility(visible = settings.useWallpaperBackground) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IosInsetDivider()

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  viewModel.detectAndSetSystemWallpaper { success ->
                    if (success) {
                      wallpaperStatusMessageRes = R.string.wallpaper_status_detected
                      wallpaperStatusError = false
                    } else {
                      wallpaperStatusMessageRes = R.string.wallpaper_status_restricted
                      wallpaperStatusError = true
                    }
                  }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  contentColor = MaterialTheme.colorScheme.primary,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("button_detect_wallpaper"),
              ) {
                Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.wallpaper_auto_detect), fontSize = 13.sp, maxLines = 1)
              }

              OutlinedButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("button_pick_wallpaper_photo"),
              ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.wallpaper_choose_photo), fontSize = 13.sp, maxLines = 1)
              }
            }

            wallpaperStatusMessageRes?.let { msgRes ->
              Text(
                text = stringResource(msgRes),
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
                Text(
                  text = stringResource(R.string.wallpaper_source_active),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                  onClick = {
                    viewModel.clearWallpaper()
                    wallpaperStatusMessageRes = null
                  },
                  modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                  Text(stringResource(R.string.common_reset), fontSize = 13.sp)
                }
              }
            }

            IosInsetDivider()

            IosSliderRow(
              title = stringResource(R.string.wallpaper_blur_radius),
              valueLabel = stringResource(
                R.string.common_dp_value,
                settings.wallpaperBlurRadiusDp.roundToInt(),
              ),
              value = settings.wallpaperBlurRadiusDp.coerceIn(8f, 50f),
              onValueChange = { viewModel.setWallpaperBlurRadiusDp(it.roundToInt().toFloat()) },
              valueRange = 8f..50f,
              steps = 20,
              sliderTestTag = "slider_wallpaper_blur_radius",
            )

            IosInsetDivider()

            IosSliderRow(
              title = stringResource(R.string.wallpaper_scrim_tint),
              valueLabel = stringResource(
                R.string.common_percent_value,
                (settings.wallpaperDimAmount * 100f).roundToInt(),
              ),
              value = settings.wallpaperDimAmount.coerceIn(0f, 0.60f),
              onValueChange = {
                viewModel.setWallpaperDimAmount(((it * 20f).roundToInt() / 20f).coerceIn(0f, 0.60f))
              },
              valueRange = 0f..0.60f,
              steps = 11,
              helperText = stringResource(R.string.wallpaper_scrim_helper),
              sliderTestTag = "slider_wallpaper_dim_amount",
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LiveThemePreviewCard(
  theme: KeyboardThemeSpec,
  trailStyle: TrailStyle,
  transparency: Float,
  frostedBlurEnabled: Boolean,
  topCurveEnabled: Boolean,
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
  val isStudioDark = isStudioDarkSurface()
  val previewShape =
    if (topCurveEnabled) {
      RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
      RoundedCornerShape(22.dp)
    }

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalKeyboardFontFamily provides fontFamily,
  ) {
    Surface(
      shape = previewShape,
      tonalElevation = 0.dp,
      shadowElevation = if (isStudioDark) 0.dp else 2.dp,
      modifier = Modifier
        .fillMaxWidth()
        .border(
          width = 0.5.dp,
          color = MaterialTheme.colorScheme.outline.copy(alpha = if (isStudioDark) 0.55f else 0.35f),
          shape = previewShape,
        ),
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
                text = theme.localizedName(),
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
                  text = trailStyle.localizedLabel(),
                  color = Color(theme.onAccentColor),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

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
                  MiniKeycap("123", true, theme, keyAlpha, charScale, Modifier.weight(2.45f))
                  MiniKeycap("space", false, theme, keyAlpha, charScale, Modifier.weight(5.0f))
                  Box(
                    modifier = Modifier
                      .weight(2.45f)
                      .height(30.dp)
                      .clip(RoundedCornerShape(theme.keyCornerRadiusDp.dp))
                      .background(Color(theme.accentColor)),
                    contentAlignment = Alignment.Center,
                  ) {
                    AppleReturnIcon(
                      tint = Color(theme.onAccentColor),
                      modifier = Modifier.size(width = 16.dp, height = 14.dp),
                    )
                  }
                }
              }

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
        if (topCurveEnabled) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .clip(previewShape)
              .drawBehind {
                val r = 28.dp.toPx().coerceAtMost(size.width * 0.45f)
                val strokeW = 0.5.dp.toPx()
                val inset = strokeW * 0.5f + 0.1.dp.toPx()
                if (size.width <= strokeW * 2f || size.height <= strokeW * 2f || r <= inset + 1f) {
                  return@drawBehind
                }
                val topAlpha = if (theme.isDark) 0.24f else 0.52f
                val cornerAlpha = if (theme.isDark) 0.14f else 0.30f
                val path = Path().apply {
                  arcTo(
                    rect = Rect(inset, inset, 2f * r - inset, 2f * r - inset),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = true,
                  )
                  lineTo(size.width - r, inset)
                  arcTo(
                    rect = Rect(size.width - 2f * r + inset, inset, size.width - inset, 2f * r - inset),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                  )
                }
                drawPath(
                  path = path,
                  brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = topAlpha),
                    0.55f to Color.White.copy(alpha = cornerAlpha),
                    1f to Color.Transparent,
                    startY = inset,
                    endY = r,
                  ),
                  style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
              },
          )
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
  val isStudioDark = isStudioDarkSurface()
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .border(
        width = if (selected) 1.dp else 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (isStudioDark) 0.55f else 0.35f),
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
              contentDescription = stringResource(R.string.common_selected),
              tint = Color.White,
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }

      Text(
        text = preset.localizedName(),
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = preset.localizedSubtitle(),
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
  val isStudioDark = isStudioDarkSurface()
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .border(
        width = if (selected) 1.dp else 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (isStudioDark) 0.55f else 0.35f),
        shape = RoundedCornerShape(20.dp),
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
          .width(86.dp)
          .height(52.dp)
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
        Text(
          text = stringResource(R.string.theme_material_you_name),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = stringResource(R.string.theme_material_you_subtitle),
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
            contentDescription = stringResource(R.string.common_selected),
            tint = Color.White,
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

  IosGroupedCard {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .clickable { onSelectCustom() },
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IosSquircleIcon(icon = Icons.Outlined.ColorLens, containerColor = ApplePink)
        Column {
          Text(stringResource(R.string.custom_palette_title), style = MaterialTheme.typography.titleMedium)
          Text(
            stringResource(R.string.custom_palette_subtitle),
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
            stringResource(R.string.common_active),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }

    IosInsetDivider()

    IosToggleRow(
      title = stringResource(R.string.custom_dark_base),
      subtitle = stringResource(R.string.custom_dark_base_subtitle),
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
      label = stringResource(R.string.custom_bg_label),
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
      label = stringResource(R.string.custom_key_label),
      swatches = KEYCAP_SWATCHES,
      selectedColor = settings.customKeyColor,
      onPick = { key ->
        onUpdatePalette(
          settings.customUseDarkBase,
          settings.customBackgroundColor,
          key,
          settings.customSpecialKeyColor,
          0L,
          settings.customAccentColor,
        )
      },
    )

    SwatchPickerRow(
      label = stringResource(R.string.custom_modifier_label),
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
      label = stringResource(R.string.custom_accent_label),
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
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(colorHex))
            .border(
              width = 1.dp,
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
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
