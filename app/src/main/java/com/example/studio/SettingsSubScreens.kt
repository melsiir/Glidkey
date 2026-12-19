// Settings sub-screens for app/keyboard languages, switching, gestures, sound, layout, typography, and clipboard.
package com.example.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.keyboard.audio.KeyClickKind
import com.example.keyboard.audio.KeyClickSoundPlayer
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.theme.AppLanguage
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardFontManager
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.TrailStyle
import com.example.keyboard.theme.rememberKeyboardFontFamily
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleIosPinIcon
import com.example.keyboard.ui.AppleIosTrashIcon
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun SettingsSubScreenScaffold(
  title: String,
  subtitle: String,
  onBack: () -> Unit,
  content: LazyListScope.() -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        IosTopBar(
          title = title,
          subtitle = subtitle,
          backLabel = stringResource(R.string.settings_title),
          onBack = onBack,
        )
      }
      content()
      item { Spacer(modifier = Modifier.height(14.dp)) }
    }
  }
}

@Composable
fun LanguagesSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val currentAppLanguage = AppLanguage.fromCode(settings.appLanguageCode)

  SettingsSubScreenScaffold(
    title = stringResource(R.string.settings_nav_languages_title),
    subtitle = stringResource(R.string.languages_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.app_language_section))
        IosGroupedCard {
          val appLangLabels = AppLanguage.entries.associateWith { it.localizedLabel() }
          IosSegmentedControl(
            items = AppLanguage.entries,
            selectedItem = currentAppLanguage,
            onSelect = { selected ->
              viewModel.setAppLanguage(selected)
              applySystemPerAppLocale(context, selected)
            },
            labelProvider = { appLangLabels[it].orEmpty() },
            itemTestTag = { "app_language_${it.code}" },
          )
        }
        IosSectionFooter(stringResource(R.string.app_language_footer))
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.languages_section_enabled))
        IosGroupedCard {
          KeyboardLanguage.entries.forEachIndexed { idx, lang ->
            if (idx > 0) {
              IosInsetDivider()
            }
            val isEnabled = lang.code in settings.enabledLanguageCodes
            val isActive = lang.code == settings.activeLanguageCode
            val localizedName = lang.localizedDisplayName()
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { viewModel.setActiveLanguage(lang.code) },
                )
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text =
                      if (localizedName == lang.nativeName) localizedName
                      else "$localizedName (${lang.nativeName})",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  if (isActive) {
                    Box(
                      modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                      Text(
                        text = stringResource(R.string.common_active),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
                Text(
                  text = stringResource(
                    if (isActive) R.string.languages_active_subtitle
                    else R.string.languages_inactive_subtitle
                  ),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IosSwitch(
                checked = isEnabled,
                onCheckedChange = { viewModel.toggleLanguageEnabled(lang.code) },
                enabled = !(isEnabled && settings.enabledLanguageCodes.size <= 1),
                modifier = Modifier.testTag("toggle_lang_${lang.code}"),
              )
            }
          }
        }
        IosSectionFooter(stringResource(R.string.languages_enabled_footer))
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.languages_section_arabic))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.languages_tashkeel_title),
            subtitle = stringResource(R.string.languages_tashkeel_subtitle),
            checked = settings.arabicTashkeelKeyEnabled,
            onCheckedChange = { viewModel.setArabicTashkeelKeyEnabled(it) },
            testTag = "toggle_arabic_tashkeel_key",
          )
        }
        IosSectionFooter(stringResource(R.string.languages_tashkeel_footer))
      }
    }
  }
}

@Composable
fun KeySwitchingSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  SettingsSubScreenScaffold(
    title = stringResource(R.string.settings_nav_switching_title),
    subtitle = stringResource(R.string.switching_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.switching_section_globe))
        IosGroupedCard {
          val globeLabels = GlobeKeyAction.entries.associateWith { it.localizedLabel() }
          IosSegmentedControl(
            items = GlobeKeyAction.entries,
            selectedItem = settings.globeKeyAction,
            onSelect = { viewModel.setGlobeKeyAction(it) },
            labelProvider = { globeLabels[it].orEmpty() },
            itemTestTag = { "globe_action_${it.name.lowercase()}" },
          )
          Text(
            text = settings.globeKeyAction.localizedSubtitle(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.switching_section_space))
        IosGroupedCard {
          val spaceLabels = SpaceSwipeAction.entries.associateWith { it.localizedLabel() }
          IosSegmentedControl(
            items = SpaceSwipeAction.entries,
            selectedItem = settings.spaceSwipeAction,
            onSelect = { viewModel.setSpaceSwipeAction(it) },
            labelProvider = { spaceLabels[it].orEmpty() },
            itemTestTag = { "space_swipe_${it.name.lowercase()}" },
          )
          Text(
            text = settings.spaceSwipeAction.localizedSubtitle(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          AnimatedVisibility(
            visible = settings.spaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosSliderRow(
                title = stringResource(R.string.switching_cursor_hold_delay),
                valueLabel = stringResource(R.string.common_ms_value, settings.spaceCursorHoldDelayMs),
                value = settings.spaceCursorHoldDelayMs.toFloat().coerceIn(100f, 500f),
                onValueChange = { raw ->
                  val snapped = ((raw / 25f).roundToInt() * 25).coerceIn(100, 500)
                  viewModel.setSpaceCursorHoldDelayMs(snapped)
                },
                valueRange = 100f..500f,
                steps = 15,
                helperText = stringResource(
                  R.string.switching_cursor_hold_helper,
                  settings.spaceCursorHoldDelayMs,
                ),
                sliderTestTag = "slider_space_cursor_hold_delay",
              )
            }
          }

          AnimatedVisibility(
            visible = settings.spaceSwipeAction != SpaceSwipeAction.CURSOR_CONTROL
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosToggleRow(
                title = stringResource(R.string.switching_hide_globe_title),
                subtitle = stringResource(R.string.switching_hide_globe_subtitle),
                checked = settings.hideGlobeWhenSpaceSwipe,
                onCheckedChange = { viewModel.setHideGlobeWhenSpaceSwipe(it) },
                testTag = "toggle_hide_globe",
              )
            }
          }

          AnimatedVisibility(
            visible = settings.enabledLanguageCodes.size > 1
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosToggleRow(
                title = stringResource(R.string.switching_minimal_space_title),
                subtitle = stringResource(R.string.switching_minimal_space_subtitle),
                checked = settings.minimalSpaceBar,
                onCheckedChange = { viewModel.setMinimalSpaceBar(it) },
                testTag = "toggle_minimal_space_bar",
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun TypingGesturesSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  SettingsSubScreenScaffold(
    title = stringResource(R.string.typing_title),
    subtitle = stringResource(R.string.typing_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.typing_section_glide))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.typing_swipe_title),
            subtitle = stringResource(R.string.typing_swipe_subtitle),
            checked = settings.gestureTypingEnabled,
            onCheckedChange = { viewModel.setGestureTypingEnabled(it) },
            testTag = "toggle_gesture_typing",
          )

          AnimatedVisibility(visible = settings.gestureTypingEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              IosInsetDivider()
              Text(
                text = stringResource(R.string.typing_trail_style),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val trailLabels = TrailStyle.entries.associateWith { it.localizedLabel() }
              IosSegmentedControl(
                items = TrailStyle.entries,
                selectedItem = settings.gestureTrailStyle,
                onSelect = { viewModel.setGestureTrailStyle(it) },
                labelProvider = { trailLabels[it].orEmpty() },
              )
              IosInsetDivider()
              IosSliderRow(
                title = stringResource(R.string.typing_trail_width),
                valueLabel = stringResource(
                  R.string.common_dp_value,
                  settings.gestureTrailWidthDp.roundToInt(),
                ),
                value = settings.gestureTrailWidthDp.coerceIn(4f, 14f),
                onValueChange = { viewModel.setGestureTrailWidth(it) },
                valueRange = 4f..14f,
              )
            }
          }
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.typing_section_smart))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.typing_number_row_title),
            subtitle = stringResource(R.string.typing_number_row_subtitle),
            checked = settings.showNumberRow,
            onCheckedChange = { viewModel.setShowNumberRow(it) },
            testTag = "toggle_number_row",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_suggestions_title),
            subtitle = stringResource(R.string.typing_suggestions_subtitle),
            checked = settings.showSuggestionStrip,
            onCheckedChange = { viewModel.setShowSuggestionStrip(it) },
            testTag = "toggle_suggestion_strip",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_autocap_title),
            subtitle = stringResource(R.string.typing_autocap_subtitle),
            checked = settings.autoCapitalizeEnabled,
            onCheckedChange = { viewModel.setAutoCapitalize(it) },
            testTag = "toggle_auto_cap",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_double_space_title),
            subtitle = stringResource(R.string.typing_double_space_subtitle),
            checked = settings.doubleSpacePeriodEnabled,
            onCheckedChange = { viewModel.setDoubleSpacePeriod(it) },
            testTag = "toggle_double_space",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_voice_icon_title),
            subtitle = stringResource(R.string.typing_voice_icon_subtitle),
            checked = settings.showVoiceTypingKey,
            onCheckedChange = { viewModel.setShowVoiceTypingKey(it) },
            testTag = "toggle_show_voice_key",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_emoji_key_title),
            subtitle = stringResource(R.string.typing_emoji_key_subtitle),
            checked = settings.showEmojiKey,
            onCheckedChange = { viewModel.setShowEmojiKey(it) },
            testTag = "toggle_show_emoji_key",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.typing_emoji_title),
            subtitle = stringResource(R.string.typing_emoji_subtitle),
            checked = settings.showContextualEmojiSuggestions,
            onCheckedChange = { viewModel.setShowContextualEmojiSuggestions(it) },
            testTag = "toggle_contextual_emoji",
          )

          AnimatedVisibility(visible = settings.showContextualEmojiSuggestions) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              Text(
                text = stringResource(R.string.typing_emoji_min_chars),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IosSegmentedControl(
                items = listOf(3, 4, 5, 6),
                selectedItem = settings.emojiSuggestionMinChars.coerceIn(3, 6),
                onSelect = { viewModel.setEmojiSuggestionMinChars(it) },
                labelProvider = { "${it}+" },
                itemTestTag = { "emoji_min_chars_$it" },
              )
              Text(
                text = stringResource(
                  R.string.typing_emoji_min_chars_helper,
                  settings.emojiSuggestionMinChars.coerceIn(3, 6),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun SoundFeedbackSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val soundPlayer = remember(context) { KeyClickSoundPlayer.getInstance(context) }

  SettingsSubScreenScaffold(
    title = stringResource(R.string.sound_title),
    subtitle = stringResource(R.string.sound_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.sound_section_audio))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.sound_click_title),
            subtitle = stringResource(R.string.sound_click_subtitle),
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosSliderRow(
                title = stringResource(R.string.sound_volume_title),
                valueLabel = stringResource(
                  R.string.common_percent_value,
                  (settings.soundFeedbackVolume * 100f).roundToInt(),
                ),
                value = settings.soundFeedbackVolume.coerceIn(0.10f, 1.0f),
                onValueChange = { viewModel.setSoundFeedbackVolume(it) },
                onValueChangeFinished = {
                  soundPlayer.play(KeyClickKind.STANDARD, settings.soundFeedbackVolume)
                },
                valueRange = 0.10f..1.0f,
                sliderTestTag = "slider_sound_volume",
              )
            }
          }

          IosInsetDivider()

          IosToggleRow(
            title = stringResource(R.string.sound_haptic_title),
            subtitle = stringResource(R.string.sound_haptic_subtitle),
            checked = settings.hapticFeedbackEnabled,
            onCheckedChange = { viewModel.setHapticFeedback(it) },
            testTag = "toggle_haptic",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.sound_section_popups))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.sound_popup_title),
            subtitle = stringResource(R.string.sound_popup_subtitle),
            checked = settings.keyPopupEnabled,
            onCheckedChange = { viewModel.setKeyPopupEnabled(it) },
            testTag = "toggle_key_popup",
          )

          AnimatedVisibility(visible = settings.keyPopupEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              Text(
                text = stringResource(R.string.sound_popup_animation),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val animLabels = KeyPopupAnimation.entries.associateWith { it.localizedLabel() }
              IosSegmentedControl(
                items = KeyPopupAnimation.entries,
                selectedItem = settings.keyPopupAnimation,
                onSelect = { viewModel.setKeyPopupAnimation(it) },
                labelProvider = { animLabels[it].orEmpty() },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun LayoutErgonomicsSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  val heightPct = (settings.keyboardHeightScale * 100f).roundToInt()
  val paddingDpInt = settings.keyPaddingDp.roundToInt()
  val rowSpacingDpInt = settings.rowSpacingDp.roundToInt()
  val marginDpInt = settings.sideMarginDp.roundToInt()
  val bottomMarginDpInt = settings.bottomMarginDp.roundToInt()

  SettingsSubScreenScaffold(
    title = stringResource(R.string.layout_title),
    subtitle = stringResource(R.string.layout_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.layout_section_dimensions))
        IosGroupedCard {
          val heightText = stringResource(R.string.common_percent_value, heightPct)
          IosSliderRow(
            title = stringResource(R.string.layout_height_title),
            valueLabel =
              if (abs(settings.keyboardHeightScale - 1.0f) < 0.01f)
                stringResource(R.string.common_default_value, heightText)
              else heightText,
            value = settings.keyboardHeightScale.coerceIn(0.75f, 1.35f),
            onValueChange = { raw ->
              val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.35f)
              viewModel.setKeyboardHeightScale(snapped)
            },
            valueRange = 0.75f..1.35f,
            steps = 11,
            helperText = stringResource(R.string.layout_height_helper),
            onReset =
              if (abs(settings.keyboardHeightScale - 1.0f) >= 0.01f) {
                { viewModel.setKeyboardHeightScale(1.0f) }
              } else {
                null
              },
            sliderTestTag = "slider_keyboard_height",
          )

          IosInsetDivider()

          IosToggleRow(
            title = stringResource(R.string.appearance_top_curve),
            subtitle = stringResource(R.string.appearance_top_curve_layout_subtitle),
            checked = settings.keyboardTopCurveEnabled,
            onCheckedChange = { viewModel.setKeyboardTopCurveEnabled(it) },
            testTag = "toggle_keyboard_top_curve_layout",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.layout_section_margins))
        IosGroupedCard {
          val paddingText = stringResource(R.string.common_dp_value, paddingDpInt)
          IosSliderRow(
            title = stringResource(R.string.layout_horizontal_margin_title),
            valueLabel =
              if (paddingDpInt == 6) stringResource(R.string.common_default_value, paddingText)
              else paddingText,
            value = settings.keyPaddingDp.coerceIn(2f, 12f),
            onValueChange = { raw ->
              viewModel.setKeyPaddingDp(raw.roundToInt().toFloat().coerceIn(2f, 12f))
            },
            valueRange = 2f..12f,
            steps = 9,
            helperText = stringResource(R.string.layout_horizontal_margin_helper),
            onReset =
              if (paddingDpInt != 6) {
                { viewModel.setKeyPaddingDp(6f) }
              } else {
                null
              },
            sliderTestTag = "slider_key_padding",
          )

          IosInsetDivider()

          val rowSpacingText = stringResource(R.string.common_dp_value, rowSpacingDpInt)
          IosSliderRow(
            title = stringResource(R.string.layout_vertical_margin_title),
            valueLabel =
              if (rowSpacingDpInt == 10) stringResource(R.string.common_default_value, rowSpacingText)
              else rowSpacingText,
            value = settings.rowSpacingDp.coerceIn(3f, 16f),
            onValueChange = { raw ->
              viewModel.setRowSpacingDp(raw.roundToInt().toFloat().coerceIn(3f, 16f))
            },
            valueRange = 3f..16f,
            steps = 12,
            helperText = stringResource(R.string.layout_vertical_margin_helper),
            onReset =
              if (rowSpacingDpInt != 10) {
                { viewModel.setRowSpacingDp(10f) }
              } else {
                null
              },
            sliderTestTag = "slider_row_spacing",
          )

          IosInsetDivider()

          val sideMarginText = stringResource(R.string.common_dp_value, marginDpInt)
          IosSliderRow(
            title = stringResource(R.string.layout_side_margin_title),
            valueLabel =
              if (settings.sideMarginDp <= 0.5f)
                stringResource(R.string.common_off_value, stringResource(R.string.common_dp_value, 0))
              else sideMarginText,
            value = settings.sideMarginDp.coerceIn(0f, 24f),
            onValueChange = { raw ->
              viewModel.setSideMarginDp(raw.roundToInt().toFloat().coerceIn(0f, 24f))
            },
            valueRange = 0f..24f,
            steps = 23,
            helperText = stringResource(R.string.layout_side_margin_helper),
            onReset =
              if (settings.sideMarginDp > 0.5f) {
                { viewModel.setSideMarginDp(0f) }
              } else {
                null
              },
            sliderTestTag = "slider_side_margin",
          )

          IosInsetDivider()

          val bottomMarginText = stringResource(R.string.common_dp_value, bottomMarginDpInt)
          IosSliderRow(
            title = stringResource(R.string.layout_bottom_margin_title),
            valueLabel =
              if (bottomMarginDpInt == 8) stringResource(R.string.common_default_value, bottomMarginText)
              else bottomMarginText,
            value = settings.bottomMarginDp.coerceIn(0f, 28f),
            onValueChange = { raw ->
              viewModel.setBottomMarginDp(raw.roundToInt().toFloat().coerceIn(0f, 28f))
            },
            valueRange = 0f..28f,
            steps = 27,
            helperText = stringResource(R.string.layout_bottom_margin_helper),
            onReset =
              if (bottomMarginDpInt != 8) {
                { viewModel.setBottomMarginDp(8f) }
              } else {
                null
              },
            sliderTestTag = "slider_bottom_margin",
          )
        }
      }
    }

    item {
      val widthPct =
        (settings.oneHandedWidthFraction
          .coerceIn(KeyboardSettings.ONE_HANDED_WIDTH_MIN, KeyboardSettings.ONE_HANDED_WIDTH_MAX) * 100f)
          .roundToInt()
      Column {
        IosSectionHeader(stringResource(R.string.layout_section_one_handed))
        IosGroupedCard {
          val modeLabels = OneHandedMode.entries.associateWith { it.localizedLabel() }
          IosSegmentedControl(
            items = OneHandedMode.entries,
            selectedItem = settings.oneHandedMode,
            onSelect = { viewModel.setOneHandedMode(it) },
            labelProvider = { modeLabels[it].orEmpty() },
            itemTestTag = { "setting_one_handed_${it.name.lowercase()}" },
          )
          Text(
            text = stringResource(R.string.layout_one_handed_helper),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          AnimatedVisibility(visible = settings.oneHandedMode != OneHandedMode.OFF) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              val widthText = stringResource(R.string.common_percent_value, widthPct)
              IosSliderRow(
                title = stringResource(R.string.layout_one_handed_width_title),
                valueLabel =
                  if (widthPct == 78) stringResource(R.string.common_default_value, widthText)
                  else widthText,
                value =
                  settings.oneHandedWidthFraction.coerceIn(
                    KeyboardSettings.ONE_HANDED_WIDTH_MIN,
                    KeyboardSettings.ONE_HANDED_WIDTH_MAX,
                  ),
                onValueChange = { raw ->
                  val snappedPct = ((raw * 100f) / 2f).roundToInt() * 2
                  viewModel.setOneHandedWidthFraction(
                    (snappedPct / 100f).coerceIn(
                      KeyboardSettings.ONE_HANDED_WIDTH_MIN,
                      KeyboardSettings.ONE_HANDED_WIDTH_MAX,
                    )
                  )
                },
                valueRange = KeyboardSettings.ONE_HANDED_WIDTH_MIN..KeyboardSettings.ONE_HANDED_WIDTH_MAX,
                steps = 15,
                helperText = stringResource(R.string.layout_one_handed_width_helper),
                onReset =
                  if (widthPct != 78) {
                    { viewModel.setOneHandedWidthFraction(KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH) }
                  } else {
                    null
                  },
                sliderTestTag = "slider_one_handed_width",
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun TypographySubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
  val activeFontFamily = rememberKeyboardFontFamily(settings)
  var fontStatusMessage by remember { mutableStateOf<String?>(null) }
  var fontStatusError by remember { mutableStateOf(false) }
  val loadedFmt = stringResource(R.string.typography_status_loaded)
  val loadErrorText = stringResource(R.string.typography_status_error)

  val fontPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importCustomFont(uri) { result ->
          result.onSuccess { name ->
            fontStatusError = false
            fontStatusMessage = String.format(loadedFmt, name)
          }.onFailure { err ->
            fontStatusError = true
            fontStatusMessage = err.message ?: loadErrorText
          }
        }
      }
    }

  val pct = (settings.characterSizeScale * 100f).roundToInt()

  SettingsSubScreenScaffold(
    title = stringResource(R.string.settings_nav_typography_title),
    subtitle = stringResource(R.string.typography_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.typography_section_preview))
        IosGroupedCard {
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
                  isSpecial ->
                    14f * (1f + (settings.characterSizeScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
                  isArabic ->
                    24f * settings.characterSizeScale.coerceIn(0.75f, 1.35f)
                  else ->
                    22f * settings.characterSizeScale.coerceIn(0.75f, 1.35f)
                }
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(46.dp)
                  .clip(RoundedCornerShape(activeTheme.keyCornerRadiusDp.dp))
                  .background(
                    Color(if (isSpecial) activeTheme.specialKeyColor else activeTheme.keyColor)
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = sample,
                  color = Color(
                    if (isSpecial) activeTheme.specialKeyTextColor else activeTheme.keyTextColor
                  ),
                  fontFamily = activeFontFamily,
                  fontSize = baseSp.sp,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.typography_section_size))
        IosGroupedCard {
          val pctText = stringResource(R.string.common_percent_value, pct)
          IosSliderRow(
            title = stringResource(R.string.typography_section_size),
            valueLabel =
              if (pct == 100) stringResource(R.string.common_default_value, pctText)
              else pctText,
            value = settings.characterSizeScale.coerceIn(0.75f, 1.35f),
            onValueChange = { raw ->
              val snappedPct = ((raw * 100f) / 5f).roundToInt() * 5
              viewModel.setCharacterSizeScale((snappedPct / 100f).coerceIn(0.75f, 1.35f))
            },
            valueRange = 0.75f..1.35f,
            steps = 11,
            helperText = stringResource(R.string.typography_size_helper),
            onReset = if (pct != 100) { { viewModel.setCharacterSizeScale(1.0f) } } else null,
            sliderTestTag = "slider_character_size",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.typography_section_typeface))
        IosGroupedCard {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(KeyboardFontOption.entries) { option ->
              val selected = settings.keyboardFontId == option.id
              val previewFamily = remember(option.id) {
                KeyboardFontManager.resolveFontFamily(option.id, null)
              }
              IosFontPillChip(
                label = option.localizedLabel(),
                selected = selected,
                fontFamily = previewFamily,
                onClick = { viewModel.setKeyboardFontId(option.id) },
                testTag = "font_chip_${option.id}",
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
                  (settings.customFontName ?: stringResource(R.string.typography_custom_font_fallback))
                    .substringBeforeLast('.')
                    .take(18)
                IosFontPillChip(
                  label = shortName,
                  selected = settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID,
                  fontFamily = customPreview,
                  onClick = { viewModel.setKeyboardFontId(KeyboardFontOption.CUSTOM_FILE_ID) },
                  testTag = "font_chip_custom_file",
                )
              }
            }
          }

          IosInsetDivider()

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
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .testTag("button_import_custom_font"),
          ) {
            Icon(
              imageVector = Icons.Outlined.UploadFile,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.typography_import_button), fontWeight = FontWeight.Medium)
          }

          val statusText =
            fontStatusMessage
              ?: if (
                settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID &&
                !settings.customFontName.isNullOrBlank()
              ) {
                stringResource(R.string.typography_status_active, settings.customFontName)
              } else {
                stringResource(R.string.typography_status_hint)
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
  }
}

@Composable
private fun IosFontPillChip(
  label: String,
  selected: Boolean,
  fontFamily: androidx.compose.ui.text.font.FontFamily,
  onClick: () -> Unit,
  testTag: String,
) {
  val bgColor =
    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.surfaceVariant
  val textColor =
    if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurface

  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bgColor)
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      fontFamily = fontFamily,
      fontSize = 14.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      color = textColor,
      maxLines = 1,
    )
  }
}

@Composable
fun ClipboardSubScreen(
  settings: KeyboardSettings,
  viewModel: StudioViewModel,
  onBack: () -> Unit,
) {
  val snippets by viewModel.clipboardSnippets.collectAsState()
  var newPinnedDraft by remember { mutableStateOf("") }

  SettingsSubScreenScaffold(
    title = stringResource(R.string.settings_nav_clipboard_title),
    subtitle = stringResource(R.string.clipboard_subtitle),
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader(stringResource(R.string.clipboard_section_history))
        IosGroupedCard {
          IosToggleRow(
            title = stringResource(R.string.clipboard_save_title),
            subtitle = stringResource(R.string.clipboard_save_subtitle),
            checked = settings.clipboardEnabled,
            onCheckedChange = { viewModel.setClipboardEnabled(it) },
            testTag = "toggle_clipboard_enabled",
          )
          IosInsetDivider()
          IosToggleRow(
            title = stringResource(R.string.clipboard_quick_paste_title),
            subtitle = stringResource(R.string.clipboard_quick_paste_subtitle),
            checked = settings.showQuickPasteSuggestion,
            onCheckedChange = { viewModel.setShowQuickPasteSuggestion(it) },
            enabled = settings.clipboardEnabled,
            testTag = "toggle_quick_paste_suggestion",
          )
        }
        IosSectionFooter(stringResource(R.string.clipboard_history_footer))
      }
    }

    item {
      Column {
        IosSectionHeader(stringResource(R.string.clipboard_section_pin))
        IosGroupedCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = newPinnedDraft,
              onValueChange = { newPinnedDraft = it },
              placeholder = { Text(stringResource(R.string.clipboard_input_placeholder)) },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("input_pinned_snippet"),
            )
            Button(
              onClick = {
                viewModel.addPinnedSnippet(newPinnedDraft)
                newPinnedDraft = ""
              },
              enabled = newPinnedDraft.isNotBlank(),
              shape = CircleShape,
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("button_add_pinned_snippet"),
            ) {
              Text(stringResource(R.string.clipboard_pin_button), fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    item {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IosSectionHeader(stringResource(R.string.clipboard_section_saved, snippets.size))
          if (snippets.any { !it.isPinned }) {
            TextButton(
              onClick = { viewModel.clearUnpinnedClipboard() },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
              Text(stringResource(R.string.clipboard_clear_unpinned), color = Color(0xFFFF3B30), fontSize = 13.sp)
            }
          }
        }
        IosGroupedCard {
          if (snippets.isEmpty()) {
            Text(
              text = stringResource(R.string.clipboard_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            val unpinCd = stringResource(R.string.clipboard_unpin_cd)
            val pinCd = stringResource(R.string.clipboard_pin_cd)
            val deleteCd = stringResource(R.string.clipboard_delete_cd)
            snippets.forEachIndexed { idx, item ->
              if (idx > 0) {
                IosInsetDivider()
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.displayText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = stringResource(
                      when {
                        item.isSensitive -> R.string.clipboard_label_sensitive
                        item.isPinned -> R.string.clipboard_label_pinned
                        else -> R.string.clipboard_label_recent
                      }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color =
                      if (item.isPinned) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
                if (!item.isSensitive) {
                  IconButton(
                    onClick = { viewModel.togglePinSnippet(item.id) },
                    modifier = Modifier
                      .semantics {
                        contentDescription = if (item.isPinned) unpinCd else pinCd
                      }
                      .testTag("settings_pin_snippet_${item.id}"),
                  ) {
                    AppleIosPinIcon(
                      tint =
                        if (item.isPinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      isPinned = item.isPinned,
                      isDark = isDarkSurface,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                }
                IconButton(
                  onClick = { viewModel.deleteClipboardSnippet(item.id) },
                  modifier = Modifier
                    .semantics { contentDescription = deleteCd }
                    .testTag("settings_delete_snippet_${item.id}"),
                ) {
                  AppleIosTrashIcon(
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    isDark = isDarkSurface,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

