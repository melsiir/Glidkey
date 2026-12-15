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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleStyleKeyboard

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
  val systemDark = isSystemInDarkTheme()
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
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "GlideKey",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = activeTheme.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Quick Language Switcher Pill
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .clip(CircleShape)
              .clickable { viewModel.cycleActiveLanguage() }
              .testTag("quick_language_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = "Switch language",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
              )
              Text(
                text = activeLanguage.nativeName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          // Quick Light / Dark Toggle Pill (fixes Bug 1)
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .clip(CircleShape)
              .clickable { viewModel.toggleLightDark(activeTheme.isDark) }
              .testTag("quick_theme_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector =
                  if (activeTheme.isDark) Icons.Outlined.LightMode
                  else Icons.Outlined.DarkMode,
                contentDescription = "Switch keyboard light or dark theme",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (activeTheme.isDark) "Light" else "Dark",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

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

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          LazyColumn(
            state = listState,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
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
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(
                      Brush.linearGradient(
                        listOf(
                          Color(activeTheme.accentColor),
                          Color(activeTheme.accentColor).copy(alpha = 0.86f),
                        )
                      )
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                  Text(
                    text = msg,
                    color = Color(activeTheme.onAccentColor),
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            HintChip(
              icon = Icons.Outlined.Gesture,
              label =
                if (activeLanguage == KeyboardLanguage.ARABIC) "اسحب على الأحرف للكتابة السريعة"
                else "Swipe across keys to glide",
            )
            HintChip(
              icon = Icons.Outlined.Dialpad,
              label =
                if (keyboardUiState.layer == KeyboardLayer.NUMBER_PAD) "ABC"
                else "123 Pad",
              highlighted = keyboardUiState.layer == KeyboardLayer.NUMBER_PAD,
              onClick = {
                val nextNumeric = keyboardUiState.layer != KeyboardLayer.NUMBER_PAD
                viewModel.setPlaygroundEditorMode(nextNumeric, keyboardUiState.imeActionType)
              },
            )
            HintChip(
              icon = Icons.Outlined.SwapHoriz,
              label = "Action: ${keyboardUiState.imeActionType.name.lowercase().replaceFirstChar { it.uppercase() }}",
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

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
              .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val pos = composer.selection.coerceIn(0, composer.text.length)
            val beforeCursor = composer.text.substring(0, pos)
            val afterCursor = composer.text.substring(pos)

            Box(modifier = Modifier.weight(1f)) {
              if (composer.text.isEmpty()) {
                Text(
                  text =
                    if (activeLanguage == KeyboardLanguage.ARABIC) "اكتب أو اسحب هنا..."
                    else "Tap or swipe on the keyboard below...",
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
                modifier = Modifier
                  .size(36.dp)
                  .testTag("clear_composer_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Clear text",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            IconButton(
              onClick = { viewModel.keyboardController.onEnterTap(settings) },
              enabled = composer.text.isNotBlank(),
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                  if (composer.text.isNotBlank()) Color(activeTheme.accentColor)
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
                .testTag("send_message_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Send message",
                tint = Color(activeTheme.onAccentColor),
                modifier = Modifier.size(18.dp),
              )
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
        onCycleLanguage = { delta -> viewModel.cycleActiveLanguage(delta) },
        onGlobeLongPress = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
        onSwitchSystemKeyboard = {
          val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        },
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
  Surface(
    shape = RoundedCornerShape(16.dp),
    color =
      if (imeStatus.isSelected) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
      else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
    modifier = Modifier.fillMaxWidth(),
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
        Icon(
          imageVector =
            if (imeStatus.isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.Keyboard,
          contentDescription = null,
          tint =
            if (imeStatus.isSelected) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(
            text =
              when {
                imeStatus.isSelected -> "System Keyboard Active"
                imeStatus.isEnabled -> "GlideKey Enabled — Select as Default"
                else -> "Use GlideKey Across All Apps"
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              when {
                imeStatus.isSelected -> "Ready in Messages, Search & all apps"
                imeStatus.isEnabled -> "Tap Switch to choose GlideKey Keyboard"
                else -> "Open Keyboard Settings -> Manage keyboards -> GlideKey"
              },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      when {
        !imeStatus.isEnabled -> {
          FilledTonalButton(
            onClick = onOpenSettings,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("enable_ime_button"),
          ) {
            Text("Enable", fontSize = 13.sp)
          }
        }
        !imeStatus.isSelected -> {
          FilledTonalButton(
            onClick = onSwitchPicker,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("switch_ime_button"),
          ) {
            Text("Switch", fontSize = 13.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun HintChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  highlighted: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(
        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
      )
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color =
        if (highlighted) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
