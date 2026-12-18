// Root iOS Settings hub and RTL-aware navigation host for GlideKey Studio preferences.
package com.example.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.OneHandedMode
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

  val dirSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
  AnimatedContent(
    targetState = destination,
    transitionSpec = {
      if (targetState != SettingsDestination.ROOT) {
        (slideInHorizontally(animationSpec = tween(220)) { dirSign * it / 3 } + fadeIn(tween(180))) togetherWith
          (slideOutHorizontally(animationSpec = tween(200)) { -dirSign * it / 6 } + fadeOut(tween(150)))
      } else {
        (slideInHorizontally(animationSpec = tween(220)) { -dirSign * it / 3 } + fadeIn(tween(180))) togetherWith
          (slideOutHorizontally(animationSpec = tween(200)) { dirSign * it / 6 } + fadeOut(tween(150)))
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
  pinnedSnippetCount: Int,
  onNavigate: (SettingsDestination) -> Unit,
  onOpenAppearance: () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
  val uriHandler = LocalUriHandler.current
  val githubUrl = stringResource(R.string.about_github_url)
  val authorLine = stringResource(R.string.about_author_line)
  val aboutSummary = stringResource(R.string.about_summary)
  val activeLang = KeyboardLanguage.fromCode(settings.activeLanguageCode)
  val activeFontLabel =
    if (settings.keyboardFontId == KeyboardFontOption.CUSTOM_FILE_ID && !settings.customFontName.isNullOrBlank()) {
      settings.customFontName.substringBeforeLast('.').take(12)
    } else {
      (KeyboardFontOption.fromId(settings.keyboardFontId) ?: KeyboardFontOption.IOS_CLEAN).localizedLabel()
    }
  val feedbackSummary = stringResource(
    when {
      settings.soundFeedbackEnabled && settings.hapticFeedbackEnabled -> R.string.settings_feedback_audio_haptic
      settings.soundFeedbackEnabled -> R.string.settings_feedback_audio
      settings.hapticFeedbackEnabled -> R.string.settings_feedback_haptic
      else -> R.string.settings_feedback_silent
    }
  )

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("settings_root_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        IosTopBar(
          title = stringResource(R.string.settings_title),
          subtitle = stringResource(R.string.settings_subtitle),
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
                  text = stringResource(
                    if (imeStatus.isEnabled) R.string.settings_setup_inactive_title
                    else R.string.settings_setup_disabled_title
                  ),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.settings_setup_body),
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
          IosSectionHeader(stringResource(R.string.settings_section_languages_switching))
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Language,
              iconBg = AppleBlue,
              title = stringResource(R.string.settings_nav_languages_title),
              subtitle = stringResource(R.string.settings_nav_languages_subtitle),
              valueSummary = "${activeLang.shortBadge} (${settings.enabledLanguageCodes.size})",
              onClick = { onNavigate(SettingsDestination.LANGUAGES) },
              modifier = Modifier.testTag("settings_nav_languages"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.SwapHoriz,
              iconBg = AppleIndigo,
              title = stringResource(R.string.settings_nav_switching_title),
              subtitle = stringResource(R.string.settings_nav_switching_subtitle),
              valueSummary = settings.spaceSwipeAction.localizedLabel(),
              onClick = { onNavigate(SettingsDestination.KEY_SWITCHING) },
              modifier = Modifier.testTag("settings_nav_key_switching"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader(stringResource(R.string.settings_section_typing_feedback))
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Gesture,
              iconBg = AppleEmerald,
              title = stringResource(R.string.settings_nav_typing_title),
              subtitle = stringResource(R.string.settings_nav_typing_subtitle),
              valueSummary = stringResource(
                if (settings.gestureTypingEnabled) R.string.settings_swipe_on
                else R.string.settings_tap_only
              ),
              onClick = { onNavigate(SettingsDestination.TYPING_GESTURES) },
              modifier = Modifier.testTag("settings_nav_typing_gestures"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.ContentPaste,
              iconBg = AppleBlue,
              title = stringResource(R.string.settings_nav_clipboard_title),
              subtitle = stringResource(R.string.settings_nav_clipboard_subtitle),
              valueSummary =
                when {
                  pinnedSnippetCount > 0 ->
                    stringResource(R.string.settings_clipboard_pinned_count, pinnedSnippetCount)
                  settings.clipboardEnabled ->
                    stringResource(R.string.common_active)
                  else ->
                    stringResource(R.string.common_off)
                },
              onClick = { onNavigate(SettingsDestination.CLIPBOARD) },
              modifier = Modifier.testTag("settings_nav_clipboard"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.AutoAwesome,
              iconBg = AppleOrange,
              title = stringResource(R.string.settings_nav_sound_title),
              subtitle = stringResource(R.string.settings_nav_sound_subtitle),
              valueSummary = feedbackSummary,
              onClick = { onNavigate(SettingsDestination.SOUND_FEEDBACK) },
              modifier = Modifier.testTag("settings_nav_sound_feedback"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader(stringResource(R.string.settings_section_layout_text))
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.Tune,
              iconBg = AppleTeal,
              title = stringResource(R.string.settings_nav_layout_title),
              subtitle = stringResource(R.string.settings_nav_layout_subtitle),
              valueSummary =
                if (settings.oneHandedMode == OneHandedMode.OFF) {
                  stringResource(R.string.common_percent_value, (settings.keyboardHeightScale * 100f).roundToInt())
                } else {
                  "${settings.oneHandedMode.localizedLabel()} · ${(settings.oneHandedWidthFraction * 100f).roundToInt()}%"
                },
              onClick = { onNavigate(SettingsDestination.LAYOUT_ERGONOMICS) },
              modifier = Modifier.testTag("settings_nav_layout_ergonomics"),
            )
            IosInsetDivider(insetStartDp = 58)
            IosSettingsNavRow(
              icon = Icons.Outlined.TextFields,
              iconBg = ApplePurple,
              title = stringResource(R.string.settings_nav_typography_title),
              subtitle = stringResource(R.string.settings_nav_typography_subtitle),
              valueSummary = "$activeFontLabel · ${(settings.characterSizeScale * 100f).roundToInt()}%",
              onClick = { onNavigate(SettingsDestination.TYPOGRAPHY) },
              modifier = Modifier.testTag("settings_nav_typography"),
            )
          }
        }
      }

      item {
        Column {
          IosSectionHeader(stringResource(R.string.settings_section_personalization))
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            IosSettingsNavRow(
              icon = Icons.Outlined.ColorLens,
              iconBg = ApplePink,
              title = stringResource(R.string.settings_nav_appearance_title),
              subtitle = stringResource(R.string.settings_nav_appearance_subtitle),
              valueSummary = activeTheme.localizedName(),
              onClick = onOpenAppearance,
              modifier = Modifier.testTag("settings_nav_appearance"),
            )
          }
          IosSectionFooter(stringResource(R.string.settings_personalization_footer))
        }
      }

      item {
        Column(modifier = Modifier.testTag("settings_about_section")) {
          IosSectionHeader(stringResource(R.string.settings_section_about))
          IosGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                IosSquircleIcon(
                  icon = Icons.Outlined.Favorite,
                  containerColor = ApplePink,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = stringResource(R.string.app_name),
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "v${BuildConfig.VERSION_NAME}",
                      style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  Text(
                    text = authorLine,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("settings_about_author"),
                  )
                }
              }
              Text(
                text = aboutSummary,
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IosInsetDivider(insetStartDp = 58)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clickable { runCatching { uriHandler.openUri(githubUrl) } }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("settings_about_github_row"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              IosSquircleIcon(
                icon = Icons.Outlined.Code,
                containerColor = AppleIndigo,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.about_github_label),
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = githubUrl.removePrefix("https://").trimEnd('/'),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.about_github_open_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
          IosSectionFooter(stringResource(R.string.about_footer))
        }
      }

      item { Spacer(modifier = Modifier.height(14.dp)) }
    }
  }
}
