// Interactive iMessage-style sandbox screen for testing GlideKey typing, trails, and setup status.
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
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.theme.OneHandedMode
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
  val composer by viewModel.sandboxTarget.state.collectAsState()
  val keyboardUiState by viewModel.keyboardController.uiState.collectAsState()
  val clipboardSnippets by viewModel.clipboardSnippets.collectAsState()
  val quickPasteText by viewModel.quickPasteText.collectAsState()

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

  val isFloatingKeyboard = settings.oneHandedMode == OneHandedMode.FLOATING

  Box(modifier = modifier.fillMaxSize()) {
  Column(
    modifier = Modifier.fillMaxSize(),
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
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 32.sp),
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.testTag("playground_header_title"),
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          GlassHeaderPill(
            icon = Icons.Outlined.Language,
            label = activeLanguage.shortBadge,
            contentDescription = stringResource(R.string.playground_switch_language_cd),
            onClick = { viewModel.cycleActiveLanguage() },
            testTag = "quick_language_toggle",
          )
          GlassHeaderPill(
            icon =
              if (activeTheme.isDark) Icons.Outlined.LightMode
              else Icons.Outlined.DarkMode,
            label = stringResource(
              if (activeTheme.isDark) R.string.playground_mode_light
              else R.string.playground_mode_dark
            ),
            contentDescription = stringResource(R.string.playground_switch_theme_cd),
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
                  text = stringResource(R.string.playground_empty_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.playground_empty_subtitle),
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
              label = stringResource(
                if (keyboardUiState.layer == KeyboardLayer.NUMBER_PAD) R.string.playground_chip_abc
                else R.string.playground_chip_123
              ),
              highlighted = keyboardUiState.layer == KeyboardLayer.NUMBER_PAD,
              onClick = {
                val nextNumeric = keyboardUiState.layer != KeyboardLayer.NUMBER_PAD
                viewModel.setPlaygroundEditorMode(nextNumeric, keyboardUiState.imeActionType)
              },
            )
            SandboxPillChip(
              icon = Icons.Outlined.SwapHoriz,
              label = stringResource(
                R.string.playground_chip_return,
                keyboardUiState.imeActionType.localizedLabel(),
              ),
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
                  text = stringResource(R.string.playground_composer_placeholder),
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
                  contentDescription = stringResource(R.string.playground_clear_text_cd),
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
                  contentDescription = stringResource(R.string.playground_send_message_cd),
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

    if (!isFloatingKeyboard) {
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
          onTriggerVoiceTyping = {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
          },
          onSetOneHandedMode = { mode -> viewModel.setOneHandedMode(mode) },
          onSetOneHandedWidthFraction = { fraction -> viewModel.setOneHandedWidthFraction(fraction) },
          onSetOneHandedHeightScale = { scale -> viewModel.setOneHandedHeightScale(scale) },
          onSetOneHandedVerticalOffsetDp = { offsetDp -> viewModel.setOneHandedVerticalOffsetDp(offsetDp) },
          onSetFloatingPosition = { x, y -> viewModel.setFloatingPosition(x, y) },
          onSetTranslateLanguages = { src, dst -> viewModel.setTranslateLanguages(src, dst) },
        )
      }
    }
  }

  if (isFloatingKeyboard) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .align(Alignment.BottomCenter),
    ) {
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
        onTriggerVoiceTyping = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
        onSetOneHandedMode = { mode -> viewModel.setOneHandedMode(mode) },
        onSetOneHandedWidthFraction = { fraction -> viewModel.setOneHandedWidthFraction(fraction) },
        onSetOneHandedHeightScale = { scale -> viewModel.setOneHandedHeightScale(scale) },
        onSetOneHandedVerticalOffsetDp = { offsetDp -> viewModel.setOneHandedVerticalOffsetDp(offsetDp) },
        onSetFloatingPosition = { x, y -> viewModel.setFloatingPosition(x, y) },
        onSetTranslateLanguages = { src, dst -> viewModel.setTranslateLanguages(src, dst) },
      )
    }
  }
  }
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
            text = stringResource(
              when {
                imeStatus.isSelected -> R.string.ime_banner_active_title
                imeStatus.isEnabled -> R.string.ime_banner_select_title
                else -> R.string.ime_banner_enable_title
              }
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(
              when {
                imeStatus.isSelected -> R.string.ime_banner_active_subtitle
                imeStatus.isEnabled -> R.string.ime_banner_select_subtitle
                else -> R.string.ime_banner_enable_subtitle
              }
            ),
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
            Text(stringResource(R.string.common_enable), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
            Text(stringResource(R.string.common_switch), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
