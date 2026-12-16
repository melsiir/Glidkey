package com.example.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.VoiceImeAvailability
import com.example.keyboard.engine.VoiceTypingStatus
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleEmerald
import com.example.ui.theme.AppleIndigo
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.ApplePink
import com.example.ui.theme.ApplePurple
import com.example.ui.theme.AppleTeal
import kotlin.math.roundToInt

enum class SettingsDestination {
  ROOT,
  LANGUAGES,
  KEY_SWITCHING,
  TYPING_GESTURES,
  VOICE_TYPING,
  CLIPBOARD,
  SOUND_FEEDBACK,
  LAYOUT_ERGONOMICS,
  TYPOGRAPHY,
}

@Composable
fun SettingsScreen(
  viewModel: StudioViewModel,
  resetTrigger: Int = 0,
  onOpenAppearance: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsState()
  val imeStatus by viewModel.imeStatus.collectAsState()
  val voiceTypingStatus by viewModel.voiceTypingStatus.collectAsState()
  val clipboardSnippets by viewModel.clipboardSnippets.collectAsState()
  var destination by rememberSaveable { mutableStateOf(SettingsDestination.ROOT) }

  LaunchedEffect(resetTrigger) {
    if (resetTrigger > 0) {
      destination = SettingsDestination.ROOT
    }
  }

  BackHandler(enabled = destination != SettingsDestination.ROOT) {
    destination = SettingsDestination.ROOT
  }

  AnimatedContent(
    targetState = destination,
    transitionSpec = {
      if (targetState != SettingsDestination.ROOT) {
        (slideInHorizontally(animationSpec = tween(220)) { it / 3 } + fadeIn(tween(180))) togetherWith
          (slideOutHorizontally(animationSpec = tween(200)) { -it / 6 } + fadeOut(tween(150)))
      } else {
        (slideInHorizontally(animationSpec = tween(220)) { -it / 3 } + fadeIn(tween(180))) togetherWith
          (slideOutHorizontally(animationSpec = tween(200)) { it / 6 } + fadeOut(tween(150)))
      }
    },
    label = "ios_settings_nav",
    modifier = modifier.fillMaxSize(),
  ) { current ->
    val goBack = { destination = SettingsDestination.ROOT }
    when (current) {
      SettingsDestination.ROOT ->
        SettingsRootHub(
          settings = settings,
          imeStatus = imeStatus,
          voiceTypingStatus = voiceTypingStatus,
          pinnedSnippetCount = clipboardSnippets.count { it.isPinned },
          onNavigate = { destination = it },
          onOpenAppearance = onOpenAppearance,
        )
      SettingsDestination.LANGUAGES ->
        LanguagesSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.KEY_SWITCHING ->
        KeySwitchingSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.TYPING_GESTURES ->
        TypingGesturesSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.VOICE_TYPING ->
        VoiceTypingSubScreen(
          settings = settings,
          voiceStatus = voiceTypingStatus,
          viewModel = viewModel,
          onBack = goBack,
        )
      SettingsDestination.CLIPBOARD ->
        ClipboardSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.SOUND_FEEDBACK ->
        SoundFeedbackSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.LAYOUT_ERGONOMICS ->
        LayoutErgonomicsSubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
      SettingsDestination.TYPOGRAPHY ->
        TypographySubScreen(settings = settings, viewModel = viewModel, onBack = goBack)
    }
  }
}

@Composable
private fun SettingsRootHub(
  settings: KeyboardSettings,
  imeStatus: ImeStatus,
  voiceTypingStatus: VoiceTypingStatus,
  pinnedSnippetCount: Int,
  onNavigate: (SettingsDestination) -> Unit,
  onOpenAppearance: () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
  val activeLang = KeyboardLanguage.fromCode(settings.activeLanguageCode)
  val activeFontLabel =
    if (settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID && !settings.customFontName.isNullOrBlank()) {
      settings.customFontName.substringBeforeLast('.').take(12)
    } else {
      (KeyboardFontOption.fromId(settings.keyboardFontId) ?: KeyboardFontOption.IOS_CLEAN).label
    }
  val feedbackSummary =
    when {
      settings.soundFeedbackEnabled && settings.hapticFeedbackEnabled -> "Audio + Haptic"
      settings.soundFeedbackEnabled -> "Audio On"
      settings.hapticFeedbackEnabled -> "Haptic On"
      else -> "Silent"
    }

  Box(
    modifier = Modifier.fillMaxSize(),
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
          title = "Settings",
          subtitle = "Browse organized Apple keyboard preferences",
        )
      }

      if (!imeStatus.isSelected) {
        item {
          IosGroupedCard {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              IosSquircleIcon(
                icon = Icons.Outlined.Keyboard,
                containerColor = if (imeStatus.isEnabled) AppleBlue else AppleOrange,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (imeStatus.isEnabled) "GlideKey Enabled — Not Active"
                    else "GlideKey Keyboard Setup",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Open the Keyboard tab to enable or switch GlideKey as your active keyboard.",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        Column {
          IosSectionHeader("Languages & Switching")
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Language,
              iconBg = AppleBlue,
              title = "Languages",
              subtitle = "Active layouts & Globe key cycle",
              valueSummary = "${activeLang.shortBadge} (${settings.enabledLanguageCodes.size})",
              onClick = { onNavigate(SettingsDestination.LANGUAGES) },
              modifier = Modifier.testTag("settings_nav_languages"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.SwapHoriz,
              iconBg = AppleIndigo,
              title = "Globe & Spacebar",
              subtitle = "Key switching & cursor slide gestures",
              valueSummary = settings.spaceSwipeAction.label,
              onClick = { onNavigate(SettingsDestination.KEY_SWITCHING) },
              modifier = Modifier.testTag("settings_nav_key_switching"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader("Typing & Feedback")
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Gesture,
              iconBg = AppleEmerald,
              title = "Smart Typing & Gestures",
              subtitle = "Swipe-to-type, number row & predictions",
              valueSummary = if (settings.gestureTypingEnabled) "Swipe On" else "Tap Only",
              onClick = { onNavigate(SettingsDestination.TYPING_GESTURES) },
              modifier = Modifier.testTag("settings_nav_typing_gestures"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.Mic,
              iconBg = AppleTeal,
              title = "Google Voice Typing",
              subtitle = "Voice keyboard handoff & offline speech models",
              valueSummary =
                when {
                  !settings.showVoiceTypingKey -> "Key Hidden"
                  voiceTypingStatus.availability == VoiceImeAvailability.READY -> "Ready"
                  voiceTypingStatus.availability == VoiceImeAvailability.INSTALLED_DISABLED -> "Needs Setup"
                  else -> "Not Found"
                },
              onClick = { onNavigate(SettingsDestination.VOICE_TYPING) },
              modifier = Modifier.testTag("settings_nav_voice_typing"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.ContentPaste,
              iconBg = AppleBlue,
              title = "Clipboard",
              subtitle = "Pinned snippets & quick-paste bar",
              valueSummary =
                when {
                  pinnedSnippetCount > 0 -> "$pinnedSnippetCount pinned"
                  settings.clipboardEnabled -> "Active"
                  else -> "Off"
                },
              onClick = { onNavigate(SettingsDestination.CLIPBOARD) },
              modifier = Modifier.testTag("settings_nav_clipboard"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.AutoAwesome,
              iconBg = AppleOrange,
              title = "Sound, Haptics & Pop-Ups",
              subtitle = "iOS key click volume & key pop animation",
              valueSummary = feedbackSummary,
              onClick = { onNavigate(SettingsDestination.SOUND_FEEDBACK) },
              modifier = Modifier.testTag("settings_nav_sound_feedback"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader("Layout & Text")
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Tune,
              iconBg = AppleTeal,
              title = "Size & Key Spacing",
              subtitle = "Height scale, key padding & edge margin",
              valueSummary = "${(settings.keyboardHeightScale * 100f).roundToInt()}%",
              onClick = { onNavigate(SettingsDestination.LAYOUT_ERGONOMICS) },
              modifier = Modifier.testTag("settings_nav_layout_ergonomics"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.TextFields,
              iconBg = ApplePurple,
              title = "Font & Text Size",
              subtitle = "Typeface style, custom .ttf/.otf & size",
              valueSummary = "$activeFontLabel · ${(settings.characterSizeScale * 100f).roundToInt()}%",
              onClick = { onNavigate(SettingsDestination.TYPOGRAPHY) },
              modifier = Modifier.testTag("settings_nav_typography"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader("Personalization")
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.ColorLens,
              iconBg = ApplePink,
              title = "Themes, Glass & Wallpaper",
              subtitle = "Apple presets, frosted blur & custom palette",
              valueSummary = activeTheme.name,
              onClick = onOpenAppearance,
              modifier = Modifier.testTag("settings_nav_appearance"),
            )
          }
          IosSectionFooter("Changes sync live to both the in-app Keyboard sandbox and system keyboard.")
        }
      }

      item { Spacer(modifier = Modifier.height(14.dp)) }
    }
  }
}
