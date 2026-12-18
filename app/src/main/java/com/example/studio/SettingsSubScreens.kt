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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
          backLabel = "Settings",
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
  SettingsSubScreenScaffold(
    title = "Languages",
    subtitle = "Enable layouts and cycle them from the 🌐 Globe key",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Enabled Keyboards")
        IosGroupedCard {
          KeyboardLanguage.entries.forEachIndexed { idx, lang ->
            if (idx > 0) {
              IosInsetDivider()
            }
            val isEnabled = lang.code in settings.enabledLanguageCodes
            val isActive = lang.code == settings.activeLanguageCode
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
                    text = "${lang.displayName} (${lang.nativeName})",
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
                        text = "Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
                Text(
                  text =
                    if (isActive) "Currently active keyboard layout"
                    else "Tap row to switch now",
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
        IosSectionFooter("At least one language stays enabled. Enabling or toggling immediately updates the keyboard switcher.")
      }
    }

    item {
      Column {
        IosSectionHeader("Arabic Keyboard")
        IosGroupedCard {
          IosToggleRow(
            title = "Arabic Tashkeel Key (\u25CC\u064B)",
            subtitle = "Show quick diacritics key beside Return; tap for Tanween Fath (\u25CC\u064B) or hold for all Tashkeel marks",
            checked = settings.arabicTashkeelKeyEnabled,
            onCheckedChange = { viewModel.setArabicTashkeelKeyEnabled(it) },
            testTag = "toggle_arabic_tashkeel_key",
          )
        }
        IosSectionFooter("When disabled, the Tashkeel key is hidden and the Arabic Return button matches iOS compact spacing.")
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
    title = "Globe & Spacebar",
    subtitle = "Configure language switching and precision cursor sliding",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Globe Button (🌐) Tap")
        IosGroupedCard {
          IosSegmentedControl(
            items = GlobeKeyAction.entries,
            selectedItem = settings.globeKeyAction,
            onSelect = { viewModel.setGlobeKeyAction(it) },
            labelProvider = { it.label },
            itemTestTag = { "globe_action_${it.name.lowercase()}" },
          )
          Text(
            text = settings.globeKeyAction.subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader("Swipe on Spacebar")
        IosGroupedCard {
          IosSegmentedControl(
            items = SpaceSwipeAction.entries,
            selectedItem = settings.spaceSwipeAction,
            onSelect = { viewModel.setSpaceSwipeAction(it) },
            labelProvider = { it.label },
            itemTestTag = { "space_swipe_${it.name.lowercase()}" },
          )
          Text(
            text = settings.spaceSwipeAction.subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          AnimatedVisibility(
            visible = settings.spaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosSliderRow(
                title = "Cursor Hold Delay",
                valueLabel = "${settings.spaceCursorHoldDelayMs} ms",
                value = settings.spaceCursorHoldDelayMs.toFloat().coerceIn(100f, 500f),
                onValueChange = { raw ->
                  val snapped = ((raw / 25f).roundToInt() * 25).coerceIn(100, 500)
                  viewModel.setSpaceCursorHoldDelayMs(snapped)
                },
                valueRange = 100f..500f,
                steps = 15,
                helperText =
                  "Quick swipe switches language; hold ${settings.spaceCursorHoldDelayMs} ms then slide to move cursor",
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosToggleRow(
                title = "Minimal Space Bar",
                subtitle = "Show condensed language badge (EN, ع) in the bottom-right corner",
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
    title = "Typing & Gestures",
    subtitle = "Swipe-to-type trails, number row, and smart text helpers",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Glide Typing")
        IosGroupedCard {
          IosToggleRow(
            title = "Swipe to Type",
            subtitle = "Glide smoothly across letters to form words",
            checked = settings.gestureTypingEnabled,
            onCheckedChange = { viewModel.setGestureTypingEnabled(it) },
            testTag = "toggle_gesture_typing",
          )

          AnimatedVisibility(visible = settings.gestureTypingEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              IosInsetDivider()
              Text(
                text = "Visual Trail Style",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IosSegmentedControl(
                items = TrailStyle.entries,
                selectedItem = settings.gestureTrailStyle,
                onSelect = { viewModel.setGestureTrailStyle(it) },
                labelProvider = { it.label },
              )
              IosInsetDivider()
              IosSliderRow(
                title = "Trail Thickness",
                valueLabel = "${settings.gestureTrailWidthDp.roundToInt()} dp",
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
        IosSectionHeader("Smart Assist & Rows")
        IosGroupedCard {
          IosToggleRow(
            title = "Show Number Row",
            subtitle = "Pin digits 1–0 above the top letter row",
            checked = settings.showNumberRow,
            onCheckedChange = { viewModel.setShowNumberRow(it) },
            testTag = "toggle_number_row",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Predictive Suggestion Bar",
            subtitle = "Show top 3 word predictions above keys",
            checked = settings.showSuggestionStrip,
            onCheckedChange = { viewModel.setShowSuggestionStrip(it) },
            testTag = "toggle_suggestion_strip",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Auto-Capitalization",
            subtitle = "Capitalize the first letter of each sentence",
            checked = settings.autoCapitalizeEnabled,
            onCheckedChange = { viewModel.setAutoCapitalize(it) },
            testTag = "toggle_auto_cap",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Double-Space Period",
            subtitle = "Double-tap Spacebar to insert '. '",
            checked = settings.doubleSpacePeriodEnabled,
            onCheckedChange = { viewModel.setDoubleSpacePeriod(it) },
            testTag = "toggle_double_space",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Speech Recognition Icon",
            subtitle = "Show microphone icon on the suggestion bar",
            checked = settings.showVoiceTypingKey,
            onCheckedChange = { viewModel.setShowVoiceTypingKey(it) },
            testTag = "toggle_show_voice_key",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Emoji Suggestions",
            subtitle = "Suggest relevant emojis in the word prediction bar",
            checked = settings.showContextualEmojiSuggestions,
            onCheckedChange = { viewModel.setShowContextualEmojiSuggestions(it) },
            testTag = "toggle_contextual_emoji",
          )

          AnimatedVisibility(visible = settings.showContextualEmojiSuggestions) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              Text(
                text = "Minimum Letters to Trigger",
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
                text = "Require at least ${settings.emojiSuggestionMinChars.coerceIn(3, 6)} letters before showing emoji suggestions",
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
    title = "Sound & Haptics",
    subtitle = "Tune key click acoustics, haptic pulses, and pop-up bubbles",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Audio & Tactile")
        IosGroupedCard {
          IosToggleRow(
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosSliderRow(
                title = "Click Volume",
                valueLabel = "${(settings.soundFeedbackVolume * 100f).roundToInt()}%",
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
            title = "Haptic Key Feedback",
            subtitle = "Crisp micro-vibration on key taps and swipes",
            checked = settings.hapticFeedbackEnabled,
            onCheckedChange = { viewModel.setHapticFeedback(it) },
            testTag = "toggle_haptic",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader("Key Pop-Ups")
        IosGroupedCard {
          IosToggleRow(
            title = "Key Pop-Up Bubble",
            subtitle = "Magnify character above key when tapping",
            checked = settings.keyPopupEnabled,
            onCheckedChange = { viewModel.setKeyPopupEnabled(it) },
            testTag = "toggle_key_popup",
          )

          AnimatedVisibility(visible = settings.keyPopupEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              Text(
                text = "Pop-Up Animation",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IosSegmentedControl(
                items = KeyPopupAnimation.entries,
                selectedItem = settings.keyPopupAnimation,
                onSelect = { viewModel.setKeyPopupAnimation(it) },
                labelProvider = { it.label },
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
    title = "Size & Keys Margin",
    subtitle = "Adjust keyboard height, spacing between keys, and outer margins",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Keyboard Dimensions")
        IosGroupedCard {
          IosSliderRow(
            title = "Keyboard Height",
            valueLabel =
              if (abs(settings.keyboardHeightScale - 1.0f) < 0.01f) "Default (100%)"
              else "$heightPct%",
            value = settings.keyboardHeightScale.coerceIn(0.75f, 1.35f),
            onValueChange = { raw ->
              val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.35f)
              viewModel.setKeyboardHeightScale(snapped)
            },
            valueRange = 0.75f..1.35f,
            steps = 11,
            helperText = "Scale overall keyboard height from compact (75%) to tall (135%)",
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
            title = "Curved Top Corners",
            subtitle = "Round the top-left and top-right corners like iOS 27",
            checked = settings.keyboardTopCurveEnabled,
            onCheckedChange = { viewModel.setKeyboardTopCurveEnabled(it) },
            testTag = "toggle_keyboard_top_curve_layout",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader("Keys Margin")
        IosGroupedCard {
          IosSliderRow(
            title = "Horizontal Keys Margin",
            valueLabel = if (paddingDpInt == 6) "Default (6 dp)" else "$paddingDpInt dp",
            value = settings.keyPaddingDp.coerceIn(2f, 12f),
            onValueChange = { raw ->
              viewModel.setKeyPaddingDp(raw.roundToInt().toFloat().coerceIn(2f, 12f))
            },
            valueRange = 2f..12f,
            steps = 9,
            helperText = "Control horizontal gap between keycaps across each row",
            onReset =
              if (paddingDpInt != 6) {
                { viewModel.setKeyPaddingDp(6f) }
              } else {
                null
              },
            sliderTestTag = "slider_key_padding",
          )

          IosInsetDivider()

          IosSliderRow(
            title = "Vertical Row Margin",
            valueLabel = if (rowSpacingDpInt == 10) "Default (10 dp)" else "$rowSpacingDpInt dp",
            value = settings.rowSpacingDp.coerceIn(3f, 16f),
            onValueChange = { raw ->
              viewModel.setRowSpacingDp(raw.roundToInt().toFloat().coerceIn(3f, 16f))
            },
            valueRange = 3f..16f,
            steps = 12,
            helperText = "Control vertical spacing between keyboard rows",
            onReset =
              if (rowSpacingDpInt != 10) {
                { viewModel.setRowSpacingDp(10f) }
              } else {
                null
              },
            sliderTestTag = "slider_row_spacing",
          )

          IosInsetDivider()

          IosSliderRow(
            title = "Left & Right Margin",
            valueLabel = if (settings.sideMarginDp <= 0.5f) "Off (0 dp)" else "$marginDpInt dp",
            value = settings.sideMarginDp.coerceIn(0f, 24f),
            onValueChange = { raw ->
              viewModel.setSideMarginDp(raw.roundToInt().toFloat().coerceIn(0f, 24f))
            },
            valueRange = 0f..24f,
            steps = 23,
            helperText = "Add outer left & right margin for screen edges or cases",
            onReset =
              if (settings.sideMarginDp > 0.5f) {
                { viewModel.setSideMarginDp(0f) }
              } else {
                null
              },
            sliderTestTag = "slider_side_margin",
          )

          IosInsetDivider()

          IosSliderRow(
            title = "Bottom Margin",
            valueLabel = if (bottomMarginDpInt == 8) "Default (8 dp)" else "$bottomMarginDpInt dp",
            value = settings.bottomMarginDp.coerceIn(0f, 28f),
            onValueChange = { raw ->
              viewModel.setBottomMarginDp(raw.roundToInt().toFloat().coerceIn(0f, 28f))
            },
            valueRange = 0f..28f,
            steps = 27,
            helperText = "Raise the bottom key row comfortably above gesture navigation",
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
        IosSectionHeader("One-Handed Keyboard")
        IosGroupedCard {
          IosSegmentedControl(
            items = OneHandedMode.entries,
            selectedItem = settings.oneHandedMode,
            onSelect = { viewModel.setOneHandedMode(it) },
            labelProvider = { it.label },
            itemTestTag = { "setting_one_handed_${it.name.lowercase()}" },
          )
          Text(
            text = "Dock keys left or right for effortless thumb reach, or switch to Floating to drag and resize anywhere.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          AnimatedVisibility(visible = settings.oneHandedMode != OneHandedMode.OFF) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              IosInsetDivider()
              IosSliderRow(
                title = "One-Handed Width",
                valueLabel = if (widthPct == 78) "Default (78%)" else "$widthPct%",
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
                helperText = "Adjust thumb reach width (62%–94%), or use the outer edge and corner resizers directly on the keyboard",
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

  val fontPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importCustomFont(uri) { result ->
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

  val pct = (settings.characterSizeScale * 100f).roundToInt()

  SettingsSubScreenScaffold(
    title = "Font & Text Size",
    subtitle = "Preview key labels, resize characters, or import a custom font",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Live Preview")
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
        IosSectionHeader("Character Size")
        IosGroupedCard {
          IosSliderRow(
            title = "Character Size",
            valueLabel = if (pct == 100) "Default (100%)" else "$pct%",
            value = settings.characterSizeScale.coerceIn(0.75f, 1.35f),
            onValueChange = { raw ->
              val snappedPct = ((raw * 100f) / 5f).roundToInt() * 5
              viewModel.setCharacterSizeScale((snappedPct / 100f).coerceIn(0.75f, 1.35f))
            },
            valueRange = 0.75f..1.35f,
            steps = 11,
            helperText = "Scale letters, numbers, symbols, and key pop-ups (75%–135%)",
            onReset = if (pct != 100) { { viewModel.setCharacterSizeScale(1.0f) } } else null,
            sliderTestTag = "slider_character_size",
          )
        }
      }
    }

    item {
      Column {
        IosSectionHeader("Keyboard Typeface")
        IosGroupedCard {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(KeyboardFontOption.entries) { option ->
              val selected = settings.keyboardFontId == option.id
              val previewFamily = remember(option.id) {
                KeyboardFontManager.resolveFontFamily(option.id, null)
              }
              IosFontPillChip(
                label = option.label,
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
                  (settings.customFontName ?: "Custom Font")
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
            Text("Import Custom Font (.ttf / .otf)", fontWeight = FontWeight.Medium)
          }

          val statusText =
            fontStatusMessage
              ?: if (
                settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID &&
                !settings.customFontName.isNullOrBlank()
              ) {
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
    title = "Clipboard",
    subtitle = "Manage pinned snippets and quick-paste chips",
    onBack = onBack,
  ) {
    item {
      Column {
        IosSectionHeader("Clipboard History")
        IosGroupedCard {
          IosToggleRow(
            title = "Save Clipboard History",
            subtitle = "Keep recent non-sensitive copied items ready in the keyboard",
            checked = settings.clipboardEnabled,
            onCheckedChange = { viewModel.setClipboardEnabled(it) },
            testTag = "toggle_clipboard_enabled",
          )
          IosInsetDivider()
          IosToggleRow(
            title = "Quick-Paste in Suggestion Bar",
            subtitle = "Show copied text & top pinned snippet as a one-tap pill",
            checked = settings.showQuickPasteSuggestion,
            onCheckedChange = { viewModel.setShowQuickPasteSuggestion(it) },
            enabled = settings.clipboardEnabled,
            testTag = "toggle_quick_paste_suggestion",
          )
        }
        IosSectionFooter("Tap the > arrow on the left of the suggestion bar anytime to switch between suggestions and Clipboard / Settings tools.")
      }
    }

    item {
      Column {
        IosSectionHeader("Pin Custom Snippet")
        IosGroupedCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = newPinnedDraft,
              onValueChange = { newPinnedDraft = it },
              placeholder = { Text("Email, address, or frequent reply…") },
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
              Text("Pin", fontWeight = FontWeight.SemiBold)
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
          IosSectionHeader("Saved & Pinned (${snippets.size})")
          if (snippets.any { !it.isPinned }) {
            TextButton(
              onClick = { viewModel.clearUnpinnedClipboard() },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
              Text("Clear Unpinned", color = Color(0xFFFF3B30), fontSize = 13.sp)
            }
          }
        }
        IosGroupedCard {
          if (snippets.isEmpty()) {
            Text(
              text = "No snippets saved yet. Copy text in any app or pin a snippet above.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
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
                    text =
                      when {
                        item.isSensitive -> "Password (temporary · 5 min)"
                        item.isPinned -> "Pinned"
                        else -> "Recent"
                      },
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
                        contentDescription = if (item.isPinned) "Unpin snippet" else "Pin snippet"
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
                    .semantics { contentDescription = "Delete snippet" }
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

