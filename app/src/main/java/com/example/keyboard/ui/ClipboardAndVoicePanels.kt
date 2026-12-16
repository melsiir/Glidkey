package com.example.keyboard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ContentPasteOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.VoiceDictationState
import com.example.keyboard.engine.VoiceRecognitionStatus
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.ui.theme.AppleEmerald

import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
fun VoiceDictationPanel(
  voiceState: VoiceDictationState,
  language: KeyboardLanguage,
  theme: KeyboardThemeSpec,
  panelHeight: Dp,
  transparency: Float,
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onOpenImeSettings: () -> Unit = {},
  onSwitchSystemKeyboard: () -> Unit = {},
  onOpenSpeechSettings: () -> Unit,
  onBackspaceTap: () -> Unit,
  onBackspaceRepeatStart: () -> Unit = {},
  onBackspaceRepeatStep: () -> Unit = { onBackspaceTap() },
  onBackspaceRepeatEnd: () -> Unit = {},
  onDoneToKeyboard: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val isConnecting = voiceState.status == VoiceRecognitionStatus.CONNECTING

  val idlePulse by rememberInfiniteTransition(label = "voice_idle_pulse").animateFloat(
    initialValue = 1f,
    targetValue = 1.07f,
    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
    label = "voice_pulse_scale",
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(panelHeight)
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    // Clean iOS Header: ABC back | Voice Input Method Label | Gear (Google Speech Settings) + Backspace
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
            onClick = onDoneToKeyboard,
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

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.CloudOff,
          contentDescription = null,
          tint =
            if (voiceState.status == VoiceRecognitionStatus.IDLE && voiceState.activeVoiceImeLabel != null) {
              AppleEmerald
            } else {
              fnColor.copy(alpha = 0.78f)
            },
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = "${voiceState.activeVoiceImeLabel ?: "Voice IME"} · ${language.displayName}",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          color = Color(theme.keyTextColor).copy(alpha = 0.80f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier
            .size(width = 36.dp, height = 36.dp)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onOpenSpeechSettings,
            )
            .testTag("voice_settings_gear"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "Google Speech & Offline Pack Settings",
            tint = fnColor,
            modifier = Modifier.size(19.dp),
          )
        }

        val voiceScope = rememberCoroutineScope()
        val currentTap by rememberUpdatedState(onBackspaceTap)
        val currentStart by rememberUpdatedState(onBackspaceRepeatStart)
        val currentStep by rememberUpdatedState(onBackspaceRepeatStep)
        val currentEnd by rememberUpdatedState(onBackspaceRepeatEnd)
        Box(
          modifier = Modifier
            .size(width = 36.dp, height = 36.dp)
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var repeated = false
                val job =
                  voiceScope.launch {
                    delay(320L)
                    repeated = true
                    currentStart()
                    while (isActive) {
                      currentStep()
                      delay(110L)
                    }
                  }
                try {
                  while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Main)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                      ch.consume()
                      break
                    }
                  }
                } finally {
                  job.cancel()
                  if (repeated) {
                    currentEnd()
                  } else {
                    currentTap()
                  }
                }
              }
            }
            .testTag("voice_backspace"),
          contentAlignment = Alignment.Center,
        ) {
          AppleDeleteIcon(
            tint = fnColor,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    // Centered Status + Action Controls
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      val headlineText =
        when {
          voiceState.status == VoiceRecognitionStatus.VOICE_IME_DISABLED ->
            voiceState.errorMessage ?: "Enable Google Voice Typing in Keyboard Settings"
          voiceState.status == VoiceRecognitionStatus.UNAVAILABLE ->
            voiceState.errorMessage ?: "No Voice Input Method installed"
          voiceState.status == VoiceRecognitionStatus.ERROR ->
            voiceState.errorMessage ?: "Could not switch to Voice Input — tap mic to retry"
          voiceState.status == VoiceRecognitionStatus.CONNECTING ->
            "Opening Google Voice…"
          voiceState.lastCommittedText.isNotEmpty() ->
            "\"${voiceState.lastCommittedText}\""
          else -> "Tap mic for Google Voice Typing"
        }

      Text(
        text = headlineText,
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color =
          if (voiceState.status == VoiceRecognitionStatus.ERROR ||
            voiceState.status == VoiceRecognitionStatus.VOICE_IME_DISABLED
          ) {
            Color(0xFFFF3B30)
          } else {
            Color(theme.keyTextColor).copy(alpha = 0.78f)
          },
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .padding(horizontal = 20.dp)
          .testTag("voice_status_text"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      when (voiceState.status) {
        VoiceRecognitionStatus.VOICE_IME_DISABLED -> {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color(theme.accentColor))
                .clickable { onOpenImeSettings() }
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("voice_enable_ime_button"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Enable Voice Typing",
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(theme.onAccentColor),
              )
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color(theme.specialKeyColor).copy(alpha = 0.85f))
                .clickable { onSwitchSystemKeyboard() }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("voice_picker_fallback_button"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "IME Picker",
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color(theme.specialKeyTextColor),
              )
            }
          }
        }
        VoiceRecognitionStatus.UNAVAILABLE -> {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color(theme.accentColor))
              .clickable { onOpenSpeechSettings() }
              .padding(horizontal = 20.dp, vertical = 10.dp)
              .testTag("voice_install_speech_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Install Google Speech",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.onAccentColor),
            )
          }
        }
        else -> {
          Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (isConnecting) {
              Box(
                modifier = Modifier
                  .size(72.dp)
                  .graphicsLayer {
                    scaleX = 1.15f * idlePulse
                    scaleY = 1.15f * idlePulse
                  }
                  .clip(CircleShape)
                  .background(Color(theme.accentColor).copy(alpha = 0.22f)),
              )
            }

            Box(
              modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      Color(theme.accentColor),
                      Color(theme.accentColor).copy(alpha = 0.85f),
                    )
                  )
                )
                .clickable {
                  if (isConnecting) onStopListening() else onStartListening()
                }
                .testTag("voice_mic_orb"),
              contentAlignment = Alignment.Center,
            ) {
              if (isConnecting) {
                Icon(
                  imageVector = Icons.Rounded.Stop,
                  contentDescription = "Cancel voice switch",
                  tint = Color(theme.onAccentColor),
                  modifier = Modifier.size(28.dp),
                )
              } else {
                AppleIosMicIcon(
                  tint = Color(theme.onAccentColor),
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
