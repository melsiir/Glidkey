package com.example.keyboard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ContentPasteOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.VoiceImeAvailability
import com.example.keyboard.engine.VoiceTypingStatus
import com.example.keyboard.theme.KeyboardThemeSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun ClipboardKeyboardPanel(
  snippets: List<ClipboardSnippet>,
  clipboardEnabled: Boolean,
  onToggleClipboardEnabled: (Boolean) -> Unit,
  theme: KeyboardThemeSpec,
  panelHeight: Dp,
  transparency: Float,
  onPasteSnippet: (String) -> Unit,
  onTogglePin: (String) -> Unit,
  onDeleteSnippet: (String) -> Unit,
  onClearUnpinned: () -> Unit,
  onPruneExpired: () -> Unit = {},
  onBackToAbc: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(clipboardEnabled) {
    if (clipboardEnabled) {
      while (isActive) {
        onPruneExpired()
        delay(15_000L)
      }
    }
  }

  val pinned = snippets.filter { it.isPinned }
  val recent = snippets.filterNot { it.isPinned }
  val hasUnpinned = recent.isNotEmpty()
  val cardAlpha = (0.94f - transparency * 0.25f).coerceIn(0.65f, 0.98f)
  val fnColor = Color(theme.specialKeyTextColor)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(panelHeight)
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    // Clean iOS Top Header: ABC back action | Title | Clear + Security Switch
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(36.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBackToAbc,
          )
          .padding(horizontal = 6.dp, vertical = 6.dp)
          .testTag("clipboard_back_abc"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Keyboard,
          contentDescription = "Back to keyboard",
          tint = fnColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "ABC",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = fnColor,
        )
      }

      Text(
        text =
          if (clipboardEnabled && snippets.isNotEmpty()) "Clipboard · ${snippets.size}"
          else "Clipboard",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(theme.keyTextColor).copy(alpha = 0.90f),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (clipboardEnabled && hasUnpinned) {
          Box(
            modifier = Modifier
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClearUnpinned,
              )
              .padding(horizontal = 4.dp, vertical = 6.dp)
              .testTag("clipboard_clear_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Clear",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              color = Color(0xFFFF3B30),
            )
          }
        }

        CompactIosPanelSwitch(
          checked = clipboardEnabled,
          onCheckedChange = onToggleClipboardEnabled,
          isDarkTheme = theme.isDark,
          modifier = Modifier.testTag("clipboard_panel_toggle"),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    if (!clipboardEnabled) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color(theme.keyColor).copy(alpha = cardAlpha * 0.72f))
          .testTag("clipboard_disabled_state"),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 28.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentPasteOff,
            contentDescription = null,
            tint = fnColor.copy(alpha = 0.75f),
            modifier = Modifier.size(28.dp),
          )
          Text(
            text = "Clipboard is Off",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(theme.keyTextColor),
          )
          Text(
            text = "Turn on the switch above to save copied items for quick pasting.",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            color = Color(theme.keyTextColor).copy(alpha = 0.62f),
          )
        }
      }
    } else if (snippets.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color(theme.keyColor).copy(alpha = cardAlpha * 0.72f)),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 24.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentPaste,
            contentDescription = null,
            tint = fnColor.copy(alpha = 0.80f),
            modifier = Modifier.size(26.dp),
          )
          Text(
            text = "Clipboard History Empty",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(theme.keyTextColor),
          )
          Text(
            text = "Copy text anywhere to save it here, or pin favorite snippets from Settings.",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            color = Color(theme.keyTextColor).copy(alpha = 0.62f),
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("clipboard_list"),
        contentPadding = PaddingValues(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (pinned.isNotEmpty()) {
          item(key = "header_pinned") {
            Text(
              text = "PINNED",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 0.6.sp,
              color = Color(theme.accentColor),
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
          }
          items(pinned, key = { "pin_${it.id}" }) { item ->
            ClipboardSnippetCard(
              snippet = item,
              theme = theme,
              cardAlpha = cardAlpha,
              onPaste = { onPasteSnippet(item.text) },
              onTogglePin = { onTogglePin(item.id) },
              onDelete = { onDeleteSnippet(item.id) },
            )
          }
        }

        if (recent.isNotEmpty()) {
          item(key = "header_recent") {
            Text(
              text = "RECENT",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 0.6.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.55f),
              modifier = Modifier.padding(
                start = 6.dp,
                end = 6.dp,
                top = if (pinned.isNotEmpty()) 4.dp else 1.dp,
                bottom = 1.dp,
              ),
            )
          }
          items(recent, key = { "rec_${it.id}" }) { item ->
            ClipboardSnippetCard(
              snippet = item,
              theme = theme,
              cardAlpha = cardAlpha,
              onPaste = { onPasteSnippet(item.text) },
              onTogglePin = { onTogglePin(item.id) },
              onDelete = { onDeleteSnippet(item.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CompactIosPanelSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val onColor = if (isDarkTheme) Color(0xFF30D158) else Color(0xFF34C759)
  val offColor = if (isDarkTheme) Color(0xFF39393D) else Color(0xFFD5D5DC)
  val trackColor by animateColorAsState(
    targetValue = if (checked) onColor else offColor,
    animationSpec = tween(durationMillis = 160),
    label = "clipboard_panel_switch_track",
  )
  val thumbOffset by animateDpAsState(
    targetValue = if (checked) 18.dp else 0.dp,
    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
    label = "clipboard_panel_switch_thumb",
  )

  Box(
    modifier = modifier
      .size(width = 44.dp, height = 26.dp)
      .clip(CircleShape)
      .background(trackColor)
      .toggleable(
        value = checked,
        role = Role.Switch,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onValueChange = onCheckedChange,
      )
      .padding(2.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier = Modifier
        .offset(x = thumbOffset)
        .size(22.dp)
        .shadow(2.dp, CircleShape, clip = false)
        .clip(CircleShape)
        .background(Color.White),
    )
  }
}

@Composable
private fun ClipboardSnippetCard(
  snippet: ClipboardSnippet,
  theme: KeyboardThemeSpec,
  cardAlpha: Float,
  onPaste: () -> Unit,
  onTogglePin: () -> Unit,
  onDelete: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(13.dp))
      .background(Color(theme.keyColor).copy(alpha = cardAlpha))
      .clickable(onClick = onPaste)
      .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
      .testTag("clipboard_item_${snippet.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (snippet.isSensitive) {
      Icon(
        imageVector = Icons.Outlined.Lock,
        contentDescription = "Protected password entry",
        tint = Color(theme.keyTextColor).copy(alpha = 0.56f),
        modifier = Modifier.size(15.dp),
      )
    }

    Text(
      text = snippet.displayText(),
      fontFamily = LocalKeyboardFontFamily.current,
      fontSize = 13.5.sp,
      lineHeight = 17.5.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      color = Color(theme.keyTextColor),
      modifier = Modifier.weight(1f),
    )

    if (!snippet.isSensitive) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(
            if (snippet.isPinned) Color(theme.accentColor).copy(alpha = 0.14f)
            else Color.Transparent
          )
          .clickable(onClick = onTogglePin)
          .testTag("clipboard_pin_${snippet.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (snippet.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
          contentDescription = if (snippet.isPinned) "Unpin snippet" else "Pin snippet",
          tint =
            if (snippet.isPinned) Color(theme.accentColor)
            else Color(theme.keyTextColor).copy(alpha = 0.52f),
          modifier = Modifier.size(16.dp),
        )
      }
    }

    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .clickable(onClick = onDelete)
        .testTag("clipboard_delete_${snippet.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.DeleteOutline,
        contentDescription = "Delete snippet",
        tint = Color(theme.keyTextColor).copy(alpha = 0.45f),
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
fun VoiceTypingSetupPanel(
  voiceStatus: VoiceTypingStatus,
  theme: KeyboardThemeSpec,
  panelHeight: Dp,
  transparency: Float,
  isInAppPreview: Boolean = false,
  onOpenInputMethodSettings: () -> Unit,
  onOpenGoogleSpeechStore: () -> Unit,
  onShowKeyboardPicker: () -> Unit,
  onRetrySwitch: () -> Unit,
  onOpenLiveTestInput: (() -> Unit)? = null,
  onBackToAbc: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardAlpha = (0.94f - transparency * 0.25f).coerceIn(0.65f, 0.98f)
  val fnColor = Color(theme.specialKeyTextColor)
  val accentColor = Color(theme.accentColor)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(panelHeight)
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .testTag("voice_setup_panel"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(40.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBackToAbc,
          )
          .padding(horizontal = 6.dp, vertical = 6.dp)
          .testTag("voice_back_abc"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Keyboard,
          contentDescription = "Back to keyboard",
          tint = fnColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "ABC",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = fnColor,
        )
      }

      Text(
        text = "Google Voice Typing",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(theme.keyTextColor).copy(alpha = 0.90f),
      )

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onRetrySwitch,
          )
          .padding(horizontal = 6.dp, vertical = 6.dp)
          .testTag("voice_refresh_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Refresh,
          contentDescription = "Refresh Google Voice Typing status",
          tint = fnColor,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(Color(theme.keyColor).copy(alpha = cardAlpha * 0.84f))
        .padding(horizontal = 18.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp),
          )
        }

        when {
          isInAppPreview && voiceStatus.isReady -> {
            Text(
              text = "Google Voice Typing Ready",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Tap the mic while using GlideKey in any text field to switch straight into ${voiceStatus.activeCandidate?.displayLabel ?: "Google Voice Typing"}.",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              lineHeight = 16.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.68f),
              textAlign = TextAlign.Center,
            )
            if (onOpenLiveTestInput != null) {
              Button(
                onClick = onOpenLiveTestInput,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                  containerColor = accentColor,
                  contentColor = Color(theme.onAccentColor),
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_test_live_input_button"),
              ) {
                Text(
                  text = "Test in Live Input Box",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }

          voiceStatus.availability == VoiceImeAvailability.INSTALLED_DISABLED -> {
            Text(
              text = "Enable Google Voice Typing",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Turn on Google Voice Typing in Android Keyboard Settings so GlideKey can open Google's offline & online voice keyboard.",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              lineHeight = 16.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.68f),
              textAlign = TextAlign.Center,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = onOpenInputMethodSettings,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                  containerColor = accentColor,
                  contentColor = Color(theme.onAccentColor),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_open_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Settings,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Keyboard Settings",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              OutlinedButton(
                onClick = onShowKeyboardPicker,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_picker_button"),
              ) {
                Text(
                  text = "Picker",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  color = Color(theme.keyTextColor),
                )
              }
            }
          }

          voiceStatus.availability == VoiceImeAvailability.READY -> {
            Text(
              text = "Switch to Google Voice Typing",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "If Google Voice Typing didn't open automatically, pick it from the keyboard switcher or retry.",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              lineHeight = 16.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.68f),
              textAlign = TextAlign.Center,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = onRetrySwitch,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                  containerColor = accentColor,
                  contentColor = Color(theme.onAccentColor),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_retry_switch_button"),
              ) {
                Text(
                  text = "Open Voice Typing",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              OutlinedButton(
                onClick = onShowKeyboardPicker,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_picker_button"),
              ) {
                Text(
                  text = "Picker",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  color = Color(theme.keyTextColor),
                )
              }
            }
          }

          else -> {
            Text(
              text = "Google Voice Typing Not Found",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Install or enable Speech Recognition & Synthesis from Google to use Google Voice Typing.",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              lineHeight = 16.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.68f),
              textAlign = TextAlign.Center,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = onOpenGoogleSpeechStore,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                  containerColor = accentColor,
                  contentColor = Color(theme.onAccentColor),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_install_google_speech_button"),
              ) {
                Text(
                  text = "Get Google Speech",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              OutlinedButton(
                onClick = onOpenInputMethodSettings,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("voice_open_settings_button"),
              ) {
                Text(
                  text = "Settings",
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 12.5.sp,
                  color = Color(theme.keyTextColor),
                )
              }
            }
          }
        }
      }
    }
  }
}
