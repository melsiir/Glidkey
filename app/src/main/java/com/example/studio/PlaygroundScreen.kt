package com.example.studio

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.engine.GoogleVoiceTypingHelper
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.ui.theme.AppleEmerald

@Composable
fun PlaygroundScreen(
  viewModel: StudioViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsState()
  val imeStatus by viewModel.imeStatus.collectAsState()
  val voiceTypingStatus by viewModel.voiceTypingStatus.collectAsState()
  val composer by viewModel.sandboxTarget.state.collectAsState()
  val keyboardUiState by viewModel.keyboardController.uiState.collectAsState()
  val clipboardSnippets by viewModel.clipboardSnippets.collectAsState()
  val quickPasteText by viewModel.quickPasteText.collectAsState()
  var showLiveTestDialog by remember { mutableStateOf(false) }

  val systemDark = isSystemInDarkTheme()
  val isStudioDark = isStudioDarkSurface()
  val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
  val activeLanguage = remember(settings.activeLanguageCode) {
    KeyboardLanguage.fromCode(settings.activeLanguageCode)
  }

  val listState = rememberLazyListState()
  LaunchedEffect(composer.submittedMessages.size) {
    if (composer.submittedMessages.isNotEmpty()) {
      listState.animateScrollToItem(composer.submittedMessages.lastIndex)
    }
  }

  val cursorAlpha by rememberInfiniteTransition(label = "cursor_blink").animateFloat(
    initialValue = 1f,
    targetValue = 0.1f,
    animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
    label = "cursor_alpha",
  )

  Column(
    modifier = modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 640.dp)
        .padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(6.dp))

      // Clean iOS 27 Top Navigation Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "GlideKey",
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 32.sp),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "${activeTheme.name} • ${activeLanguage.nativeName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          GlassHeaderPill(
            icon = Icons.Outlined.Language,
            label = activeLanguage.shortBadge,
            contentDescription = "Switch language",
            onClick = { viewModel.cycleActiveLanguage() },
            testTag = "quick_language_toggle",
          )
          GlassHeaderPill(
            icon =
              if (activeTheme.isDark) Icons.Outlined.LightMode
              else Icons.Outlined.DarkMode,
            label = if (activeTheme.isDark) "Light" else "Dark",
            contentDescription = "Switch keyboard light or dark theme",
            onClick = { viewModel.toggleLightDark(activeTheme.isDark) },
            testTag = "quick_theme_toggle",
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Compact Apple-style Setup Banner
      ImeSetupBanner(
        imeStatus = imeStatus,
        onOpenSettings = {
          context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        },
        onSwitchPicker = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
      )

      Spacer(modifier = Modifier.height(10.dp))

      // iOS Messages-Style Sandbox Card
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = if (isStudioDark) 0.dp else 1.dp,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = if (isStudioDark) 0.55f else 0.35f),
            shape = RoundedCornerShape(24.dp),
          ),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) {
            if (composer.submittedMessages.isEmpty()) {
              Column(
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Gesture,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Text(
                  text =
                    if (activeLanguage == KeyboardLanguage.ARABIC) "جرّب الكتابة أو السحب هنا"
                    else "Test Typing & Glide Trails",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (activeLanguage == KeyboardLanguage.ARABIC) "اسحب بين الأحرف أو اضغط الإرسال للمعاينة"
                    else "Messages you send appear here as iMessage bubbles",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(composer.submittedMessages) { msg ->
                Box(
                  modifier = Modifier.fillMaxWidth(),
                  contentAlignment = Alignment.CenterEnd,
                ) {
                  Box(
                    modifier = Modifier
                      .widthIn(max = 280.dp)
                      .clip(RoundedCornerShape(19.dp, 19.dp, 5.dp, 19.dp))
                      .background(
                        Brush.verticalGradient(
                          listOf(
                            Color(activeTheme.accentColor),
                            Color(activeTheme.accentColor).copy(alpha = 0.88f),
                          )
                        )
                      )
                      .padding(horizontal = 14.dp, vertical = 9.dp),
                  ) {
                    Text(
                      text = msg,
                      color = Color(activeTheme.onAccentColor),
                      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    )
                  }
                }
              }
            }
          }

          IosInsetDivider()

          // Quick Sandbox Mode Controls
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SandboxPillChip(
              icon = Icons.Outlined.Dialpad,
              label =
                if (keyboardUiState.layer == KeyboardLayer.NUMBER_PAD) "ABC Keyboard"
                else "123 Keypad",
              highlighted = keyboardUiState.layer == KeyboardLayer.NUMBER_PAD,
              onClick = {
                val nextNumeric = keyboardUiState.layer != KeyboardLayer.NUMBER_PAD
                viewModel.setPlaygroundEditorMode(nextNumeric, keyboardUiState.imeActionType)
              },
            )
            SandboxPillChip(
              icon = Icons.Outlined.SwapHoriz,
              label = "Return: ${keyboardUiState.imeActionType.name.lowercase().replaceFirstChar { it.uppercase() }}",
              highlighted = false,
              onClick = {
                val modes = ImeActionType.entries
                val next = modes[(modes.indexOf(keyboardUiState.imeActionType) + 1) % modes.size]
                viewModel.setPlaygroundEditorMode(
                  isNumeric = keyboardUiState.isNumericField,
                  actionType = next,
                )
              },
            )
            SandboxPillChip(
              icon = Icons.Outlined.Mic,
              label =
                if (voiceTypingStatus.isReady) "Test Voice IME"
                else "Voice Setup",
              highlighted = showLiveTestDialog || !voiceTypingStatus.isReady,
              onClick = {
                viewModel.refreshVoiceTypingStatus()
                if (voiceTypingStatus.isReady) {
                  showLiveTestDialog = true
                } else {
                  viewModel.keyboardController.setLayer(KeyboardLayer.VOICE)
                }
              },
            )
          }

          // iMessage Pill Composer Bar
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 2.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isStudioDark) 0.85f else 0.65f))
              .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
                shape = CircleShape,
              )
              .padding(start = 16.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val pos = composer.selection.coerceIn(0, composer.text.length)
            val beforeCursor = composer.text.substring(0, pos)
            val afterCursor = composer.text.substring(pos)

            Box(modifier = Modifier.weight(1f)) {
              if (composer.text.isEmpty()) {
                Text(
                  text =
                    if (activeLanguage == KeyboardLanguage.ARABIC) "iMessage • اكتب أو اسحب..."
                    else "iMessage",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = buildAnnotatedString {
                  append(beforeCursor)
                  withStyle(
                    SpanStyle(
                      color = Color(activeTheme.accentColor).copy(alpha = cursorAlpha),
                      fontWeight = FontWeight.Bold,
                    )
                  ) {
                    append("|")
                  }
                  append(afterCursor)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("sandbox_composer_text"),
              )
            }

            AnimatedVisibility(visible = composer.text.isNotEmpty()) {
              IconButton(
                onClick = { viewModel.sandboxTarget.clearText() },
                modifier = Modifier.testTag("clear_composer_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Clear text",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            // Iconic iMessage Circular Arrow-Up Send Button
            val canSend = composer.text.isNotBlank()
            IconButton(
              onClick = { viewModel.keyboardController.onEnterTap(settings) },
              enabled = canSend,
              modifier = Modifier.testTag("send_message_button"),
            ) {
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(
                    if (canSend) Color(activeTheme.accentColor)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowUpward,
                  contentDescription = "Send message",
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 640.dp),
    ) {
      if (settings.keyboardTransparency > 0.01f) {
        Canvas(
          modifier = Modifier
            .matchParentSize()
            .then(if (settings.frostedBlurEnabled) Modifier.blur(22.dp) else Modifier),
        ) {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color(activeTheme.accentColor).copy(alpha = 0.24f),
                Color(0xFF5E5CE6).copy(alpha = 0.22f),
                Color(0xFF34D399).copy(alpha = 0.20f),
              )
            )
          )
          drawCircle(
            color = Color(activeTheme.accentColor).copy(alpha = 0.65f),
            radius = size.height * 0.34f,
            center = Offset(size.width * 0.18f, size.height * 0.32f),
          )
          drawCircle(
            color = Color(0xFFFF6B6B).copy(alpha = 0.55f),
            radius = size.height * 0.28f,
            center = Offset(size.width * 0.54f, size.height * 0.62f),
          )
          drawRoundRect(
            color = Color(0xFF34D399).copy(alpha = 0.55f),
            topLeft = Offset(size.width * 0.72f, size.height * 0.14f),
            size = Size(size.width * 0.22f, size.height * 0.68f),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
          )
        }
      }
      AppleStyleKeyboard(
        controller = viewModel.keyboardController,
        settings = settings,
        isSystemDark = systemDark,
        clipboardSnippets = clipboardSnippets,
        quickPasteText = quickPasteText,
        onCycleLanguage = { delta -> viewModel.cycleActiveLanguage(delta) },
        onGlobeLongPress = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
        onSwitchSystemKeyboard = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
        onRecordRecentEmoji = { emoji -> viewModel.recordRecentEmoji(emoji) },
        onPasteClipboardSnippet = { clip -> viewModel.pasteClipboardSnippet(clip) },
        onDismissQuickPaste = { viewModel.dismissQuickPaste() },
        onTogglePinSnippet = { id -> viewModel.togglePinSnippet(id) },
        onDeleteClipboardSnippet = { id -> viewModel.deleteClipboardSnippet(id) },
        onClearUnpinnedClipboard = { viewModel.clearUnpinnedClipboard() },
        onSyncSystemClipboard = { viewModel.syncSystemClipboard() },
        onToggleClipboardEnabled = { enabled -> viewModel.setClipboardEnabled(enabled) },
        onOpenAppSettings = {},
        voiceTypingStatus = voiceTypingStatus,
        isInAppPreview = true,
        onTriggerVoiceTyping = {
          viewModel.refreshVoiceTypingStatus()
          viewModel.keyboardController.setLayer(KeyboardLayer.VOICE)
        },
        onOpenVoiceImeSettings = { GoogleVoiceTypingHelper.openInputMethodSettings(context) },
        onOpenGoogleSpeechStore = { GoogleVoiceTypingHelper.openGoogleSpeechPlayStore(context) },
        onRefreshVoiceStatus = { viewModel.refreshVoiceTypingStatus() },
        onOpenLiveTestInput = {
          viewModel.keyboardController.setLayer(KeyboardLayer.QWERTY)
          showLiveTestDialog = true
        },
      )
    }
  }

  if (showLiveTestDialog) {
    LiveImeTestDialog(
      imeStatus = imeStatus,
      voiceReady = voiceTypingStatus.isReady,
      onSwitchKeyboard = {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
      },
      onOpenVoiceSettings = { GoogleVoiceTypingHelper.openInputMethodSettings(context) },
      onInsertIntoSandbox = { text ->
        if (text.isNotBlank()) {
          viewModel.sandboxTarget.commitText(text)
        }
        showLiveTestDialog = false
      },
      onDismiss = { showLiveTestDialog = false },
    )
  }
}

@Composable
private fun LiveImeTestDialog(
  imeStatus: ImeStatus,
  voiceReady: Boolean,
  onSwitchKeyboard: () -> Unit,
  onOpenVoiceSettings: () -> Unit,
  onInsertIntoSandbox: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var liveDraft by remember { mutableStateOf("") }
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
    keyboardController?.show()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Test Live System Keyboard",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            when {
              !imeStatus.isSelected ->
                "Select GlideKey as your active keyboard below, then tap the mic icon on GlideKey to switch into Google Voice Typing."
              !voiceReady ->
                "Enable Google Voice Typing in Android Keyboard Settings to use the mic key."
              else ->
                "Tap the mic icon on the GlideKey keyboard below to launch Google Voice Typing."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = liveDraft,
          onValueChange = { liveDraft = it },
          label = { Text("Dictate or type here") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("live_ime_test_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!imeStatus.isSelected) {
            OutlinedButton(
              onClick = onSwitchKeyboard,
              shape = CircleShape,
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("live_test_switch_ime_button"),
            ) {
              Text("Select GlideKey", maxLines = 1)
            }
          }
          if (!voiceReady) {
            OutlinedButton(
              onClick = onOpenVoiceSettings,
              shape = CircleShape,
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp),
            ) {
              Text("Voice Settings", maxLines = 1)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onInsertIntoSandbox(liveDraft) },
        enabled = liveDraft.isNotBlank(),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
      ) {
        Text("Use Text")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
      ) {
        Text("Close")
      }
    },
  )
}

@Composable
private fun GlassHeaderPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val isDark = isStudioDarkSurface()
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(CircleShape)
      .border(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.55f else 0.35f),
        shape = CircleShape,
      )
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ImeSetupBanner(
  imeStatus: ImeStatus,
  onOpenSettings: () -> Unit,
  onSwitchPicker: () -> Unit,
) {
  val isDark = isStudioDarkSurface()
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.55f else 0.35f),
        shape = RoundedCornerShape(18.dp),
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IosSquircleIcon(
          icon =
            if (imeStatus.isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.Keyboard,
          containerColor =
            if (imeStatus.isSelected) AppleEmerald else MaterialTheme.colorScheme.primary,
        )
        Column {
          Text(
            text =
              when {
                imeStatus.isSelected -> "System Keyboard Active"
                imeStatus.isEnabled -> "Select GlideKey Keyboard"
                else -> "Enable GlideKey"
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              when {
                imeStatus.isSelected -> "Ready across Messages, Search & all apps"
                imeStatus.isEnabled -> "Tap Switch to set GlideKey as active"
                else -> "Allow GlideKey in System Keyboard Settings"
              },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      when {
        !imeStatus.isEnabled -> {
          Button(
            onClick = onOpenSettings,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color.White,
            ),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("enable_ime_button"),
          ) {
            Text("Enable", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
        !imeStatus.isSelected -> {
          Button(
            onClick = onSwitchPicker,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color.White,
            ),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("switch_ime_button"),
          ) {
            Text("Switch", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
private fun SandboxPillChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  highlighted: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(CircleShape)
      .background(
        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
      color =
        if (highlighted) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
