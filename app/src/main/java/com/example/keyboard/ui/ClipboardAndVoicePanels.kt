// Clipboard history grid panel for the iOS-style keyboard, featuring a unified top header bar
// with back chevron, title, clear action, privacy toggle, and multi-column snippet cards.
package com.example.keyboard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ContentPasteOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.data.ClipboardSnippet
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
  headerHeight: Dp = 40.dp,
  horizontalInset: Dp = 6.dp,
  modifier: Modifier = Modifier,
) {
  val enterProgress = remember { androidx.compose.animation.core.Animatable(0f) }
  LaunchedEffect(Unit) {
    enterProgress.animateTo(
      targetValue = 1f,
      animationSpec =
        tween(
          durationMillis = 120,
          easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
    )
  }

  LaunchedEffect(clipboardEnabled) {
    if (clipboardEnabled) {
      while (isActive) {
        delay(15_000L)
        onPruneExpired()
      }
    }
  }

  val pinned = remember(snippets) { snippets.filter { it.isPinned } }
  val recent = remember(snippets) { snippets.filterNot { it.isPinned } }
  val hasUnpinned = recent.isNotEmpty()
  val cardAlpha = (0.94f - transparency * 0.25f).coerceIn(0.65f, 0.98f)
  val fnColor = Color(theme.specialKeyTextColor)
  val chevronColor = Color(theme.chevronTintArgb())

  val isArabicLocale =
    LocalConfiguration.current.locales.let { !it.isEmpty && it[0].language == "ar" }
  val backCd = stringResource(R.string.clipboard_panel_back_cd)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(panelHeight)
      .graphicsLayer {
        val p = enterProgress.value
        alpha = p
        translationY = (1f - p) * 6.dp.toPx()
      },
  ) {
    // Unified top bar occupying the toolbar slot: bigger '<' Chevron | Clipboard label | Clear + Switch
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(headerHeight.coerceAtLeast(36.dp))
        .padding(horizontal = horizontalInset, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .width(34.dp)
          .fillMaxHeight()
          .semantics { contentDescription = backCd }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBackToAbc,
          )
          .testTag("clipboard_back_chevron"),
        contentAlignment = Alignment.Center,
      ) {
        AppleStripChevronIcon(
          tint = chevronColor,
          modifier = Modifier
            .size(21.dp)
            .graphicsLayer { rotationZ = 180f },
        )
      }

      Text(
        text =
          if (clipboardEnabled && snippets.isNotEmpty()) {
            stringResource(R.string.clipboard_panel_title_count, snippets.size)
          } else {
            stringResource(R.string.settings_nav_clipboard_title)
          },
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        color = Color(theme.keyTextColor).copy(alpha = 0.92f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .weight(1f)
          .testTag("clipboard_title"),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (clipboardEnabled && hasUnpinned) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onClearUnpinned)
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("clipboard_clear_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.clipboard_panel_clear),
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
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

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      if (!clipboardEnabled) {
        Box(
          modifier = Modifier
            .fillMaxSize()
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
              text = stringResource(R.string.clipboard_panel_off_title),
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
            )
            Text(
              text = stringResource(R.string.clipboard_panel_off_body),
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
            .fillMaxSize()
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
              text = stringResource(R.string.clipboard_panel_empty_title),
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(theme.keyTextColor),
            )
            Text(
              text = stringResource(R.string.clipboard_panel_empty_body),
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              textAlign = TextAlign.Center,
              color = Color(theme.keyTextColor).copy(alpha = 0.62f),
            )
          }
        }
      } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val columnCount = (maxWidth / 168.dp).toInt().coerceIn(2, 4)

          LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            modifier = Modifier
              .fillMaxSize()
              .testTag("clipboard_list"),
            contentPadding = PaddingValues(top = 2.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (pinned.isNotEmpty()) {
              item(
                key = "header_pinned",
                span = { GridItemSpan(maxLineSpan) },
              ) {
                val pinnedLabel = stringResource(R.string.clipboard_label_pinned)
                Text(
                  text = if (isArabicLocale) pinnedLabel else pinnedLabel.uppercase(),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = if (isArabicLocale) 0.sp else 0.6.sp,
                  color = Color(theme.accentColor),
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
              items(
                items = pinned,
                key = { "pin_${it.id}" },
              ) { item ->
                ClipboardGridCard(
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
              item(
                key = "header_recent",
                span = { GridItemSpan(maxLineSpan) },
              ) {
                val recentLabel = stringResource(R.string.clipboard_label_recent)
                Text(
                  text = if (isArabicLocale) recentLabel else recentLabel.uppercase(),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = if (isArabicLocale) 0.sp else 0.6.sp,
                  color = Color(theme.keyTextColor).copy(alpha = 0.55f),
                  modifier = Modifier.padding(
                    start = 4.dp,
                    end = 4.dp,
                    top = if (pinned.isNotEmpty()) 4.dp else 1.dp,
                    bottom = 1.dp,
                  ),
                )
              }
              items(
                items = recent,
                key = { "rec_${it.id}" },
              ) { item ->
                ClipboardGridCard(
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
private fun ClipboardGridCard(
  snippet: ClipboardSnippet,
  theme: KeyboardThemeSpec,
  cardAlpha: Float,
  onPaste: () -> Unit,
  onTogglePin: () -> Unit,
  onDelete: () -> Unit,
) {
  val shape = RoundedCornerShape(14.dp)
  val borderColor =
    when {
      snippet.isPinned -> Color(theme.accentColor).copy(alpha = if (theme.isDark) 0.42f else 0.30f)
      theme.showKeyBorder -> Color(theme.keyBorderColor)
      else -> Color(theme.keyTextColor).copy(alpha = if (theme.isDark) 0.08f else 0.06f)
    }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(106.dp)
      .then(
        if (theme.showKeyShadow) {
          Modifier.shadow(
            elevation = 1.5.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(theme.keyShadowColor),
            spotColor = Color(theme.keyShadowColor),
          )
        } else {
          Modifier
        }
      )
      .clip(shape)
      .background(Color(theme.keyColor).copy(alpha = cardAlpha))
      .border(width = if (snippet.isPinned) 1.dp else 0.75.dp, color = borderColor, shape = shape)
      .clickable(onClick = onPaste)
      .testTag("clipboard_item_${snippet.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(start = 11.dp, end = 10.dp, top = 10.dp, bottom = 36.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (snippet.isSensitive) {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = "Protected password entry",
          tint = Color(theme.keyTextColor).copy(alpha = 0.56f),
          modifier = Modifier
            .padding(top = 2.dp)
            .size(14.dp),
        )
      }

      Text(
        text = snippet.displayText(),
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 13.sp,
        lineHeight = 16.5.sp,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        color = Color(theme.keyTextColor),
        modifier = Modifier.weight(1f),
      )
    }

    if (snippet.isPinned) {
      Text(
        text = "Pinned",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(theme.accentColor),
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 11.dp, bottom = 10.dp),
      )
    } else if (snippet.isSensitive) {
      Text(
        text = "Protected",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(theme.keyTextColor).copy(alpha = 0.48f),
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 11.dp, bottom = 10.dp),
      )
    }

    Row(
      modifier = Modifier.align(Alignment.BottomEnd),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (!snippet.isSensitive) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(CircleShape)
            .background(
              if (snippet.isPinned) Color(theme.accentColor).copy(alpha = 0.14f)
              else Color.Transparent
            )
            .semantics {
              contentDescription = if (snippet.isPinned) "Unpin snippet" else "Pin snippet"
            }
            .clickable(onClick = onTogglePin)
            .testTag("clipboard_pin_${snippet.id}"),
          contentAlignment = Alignment.Center,
        ) {
          AppleIosPinIcon(
            tint =
              if (snippet.isPinned) Color(theme.accentColor)
              else Color(theme.keyTextColor).copy(alpha = 0.52f),
            isPinned = snippet.isPinned,
            isDark = theme.isDark,
            modifier = Modifier.size(15.dp),
          )
        }
      }

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(30.dp)
          .clip(CircleShape)
          .semantics { contentDescription = "Delete snippet" }
          .clickable(onClick = onDelete)
          .testTag("clipboard_delete_${snippet.id}"),
        contentAlignment = Alignment.Center,
      ) {
        AppleIosTrashIcon(
          tint = Color(theme.keyTextColor).copy(alpha = 0.46f),
          isDark = theme.isDark,
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}
