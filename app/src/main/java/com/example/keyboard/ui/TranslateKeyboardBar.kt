// Inline iOS-style on-device Translate header strip, vector toolbar icon, and language picker panel powered by ML Kit.
package com.example.keyboard.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
// Temporarily disabled while Translation feature is turned off:
// import com.example.keyboard.engine.SupportedTranslationLanguages
// import com.example.keyboard.engine.TranslationLanguage
// import com.example.keyboard.engine.TranslationResultState
// import com.example.keyboard.theme.KeyboardThemeSpec

enum class TranslatePickerTarget {
  NONE,
  SOURCE,
  TARGET,
}

@Composable
fun AppleIosTranslateIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(19.dp)) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Left "文" style horizontal + vertical cross stroke and curve
    val leftPath = Path().apply {
      moveTo(w * 0.10f, h * 0.25f)
      lineTo(w * 0.56f, h * 0.25f)
      moveTo(w * 0.33f, h * 0.12f)
      lineTo(w * 0.33f, h * 0.25f)
      moveTo(w * 0.48f, h * 0.25f)
      cubicTo(w * 0.44f, h * 0.48f, w * 0.28f, h * 0.64f, w * 0.12f, h * 0.72f)
      moveTo(w * 0.20f, h * 0.36f)
      cubicTo(w * 0.26f, h * 0.50f, w * 0.38f, h * 0.60f, w * 0.50f, h * 0.66f)
    }
    drawPath(leftPath, color = tint, style = stroke)

    // Right "A" letter glyph representing Latin/target translation
    val aPath = Path().apply {
      moveTo(w * 0.54f, h * 0.88f)
      lineTo(w * 0.72f, h * 0.40f)
      lineTo(w * 0.90f, h * 0.88f)
      moveTo(w * 0.60f, h * 0.72f)
      lineTo(w * 0.84f, h * 0.72f)
    }
    drawPath(aPath, color = tint, style = stroke)
  }
}

// Translation UI components temporarily disabled while ML Kit dependencies are commented out.
/*
@Composable
fun TranslateHeaderStrip(
  theme: KeyboardThemeSpec,
  transparency: Float,
  sourceCode: String,
  targetCode: String,
  inputText: String,
  resultState: TranslationResultState,
  compactHeight: Boolean,
  quickPasteText: String? = null,
  onBack: () -> Unit,
  onOpenSourcePicker: () -> Unit,
  onOpenTargetPicker: () -> Unit,
  onSwapLanguages: () -> Unit,
  onClearInput: () -> Unit,
  onPasteInput: (String) -> Unit,
  onDownloadMissingModels: (List<String>) -> Unit,
  onCancelDownload: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = Color(theme.accentColor)
  val keyText = Color(theme.keyTextColor)
  val chevronColor = Color(theme.chevronTintArgb())
  val pillAlpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f)
  val fieldBg =
    if (theme.isDark) Color(0xFF3A3A3C).copy(alpha = pillAlpha)
    else Color(0xFFE5E5EA).copy(alpha = pillAlpha)
  val chipBg = Color(theme.keyColor).copy(alpha = pillAlpha)

  val cursorAlpha by rememberInfiniteTransition(label = "translate_cursor_blink").animateFloat(
    initialValue = 1f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = keyframes {
        durationMillis = 1000
        1f at 0
        1f at 480
        0f at 530
        0f at 950
      },
      repeatMode = RepeatMode.Restart,
    ),
    label = "translate_cursor_alpha",
  )

  val sourceLang = SupportedTranslationLanguages.find(sourceCode)
  val targetLang = SupportedTranslationLanguages.find(targetCode)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 3.dp)
      .testTag("translate_header_strip"),
    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 3.dp else 4.dp),
  ) {
    // Row 1: Back chevron | Source Picker | Swap | Target Picker | optional Paste chip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 30.dp else 34.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .width(30.dp)
          .fillMaxHeight()
          .semantics { contentDescription = "Exit translate mode" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBack,
          )
          .testTag("translate_back_chevron"),
        contentAlignment = Alignment.Center,
      ) {
        AppleStripChevronIcon(
          tint = chevronColor,
          modifier = Modifier
            .size(19.dp)
            .graphicsLayer { rotationZ = 180f },
        )
      }

      LanguagePillButton(
        label = sourceLang.displayName,
        contentDescription = "Source language ${sourceLang.displayName}",
        bgColor = chipBg,
        textColor = keyText,
        compact = compactHeight,
        onClick = onOpenSourcePicker,
        modifier = Modifier
          .weight(1f)
          .testTag("translate_source_picker"),
      )

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(if (compactHeight) 28.dp else 32.dp)
          .clip(CircleShape)
          .background(fieldBg)
          .semantics { contentDescription = "Swap translation languages" }
          .clickable(onClick = onSwapLanguages)
          .testTag("translate_swap_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.SwapHoriz,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
      }

      LanguagePillButton(
        label = targetLang.displayName,
        contentDescription = "Target language ${targetLang.displayName}",
        bgColor = chipBg,
        textColor = keyText,
        compact = compactHeight,
        onClick = onOpenTargetPicker,
        modifier = Modifier
          .weight(1f)
          .testTag("translate_target_picker"),
      )

      if (inputText.isEmpty() && !quickPasteText.isNullOrBlank()) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(if (compactHeight) 26.dp else 28.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.14f))
            .clickable { onPasteInput(quickPasteText) }
            .padding(horizontal = 8.dp)
            .testTag("translate_paste_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Paste",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
          )
        }
      }
    }

    // Row 2: Live draft input pill + on-demand model download / progress / retry
    val rowHeight = if (compactHeight) 36.dp else 40.dp
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(rowHeight),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      // Source draft input pill (type on keyboard below; translated text streams into target field)
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .clip(RoundedCornerShape(14.dp))
          .background(fieldBg)
          .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (inputText.isEmpty()) {
            Box(
              modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(accentColor.copy(alpha = cursorAlpha))
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = "Type to translate…",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = if (compactHeight) 12.5.sp else 13.5.sp,
              color = keyText.copy(alpha = 0.48f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("translate_input_placeholder"),
            )
          } else {
            val draftScrollState = rememberScrollState()
            LaunchedEffect(inputText) {
              draftScrollState.scrollTo(draftScrollState.maxValue)
            }
            Row(
              modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(draftScrollState),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = inputText,
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = if (compactHeight) 12.5.sp else 13.5.sp,
                color = keyText,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("translate_input_text"),
              )
            }
            Spacer(modifier = Modifier.width(1.dp))
            Box(
              modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(accentColor.copy(alpha = cursorAlpha))
            )
          }
        }

        if (resultState is TranslationResultState.Translating) {
          CircularProgressIndicator(
            modifier = Modifier
              .padding(end = if (inputText.isNotEmpty()) 4.dp else 6.dp)
              .size(13.dp)
              .testTag("translate_translating_spinner"),
            strokeWidth = 1.8.dp,
            color = accentColor,
          )
        }

        if (inputText.isNotEmpty()) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(28.dp)
              .clip(CircleShape)
              .semantics { contentDescription = "Clear translation input" }
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClearInput,
              )
              .testTag("translate_clear_button"),
            contentAlignment = Alignment.Center,
          ) {
            AppleIosXmarkCircleIcon(
              tint = keyText.copy(alpha = 0.40f),
              filled = true,
              contentDescription = "Clear",
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // Right action slot only when offline pack download, progress, or retry is needed
      when (resultState) {
        is TranslationResultState.ModelMissing -> {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .fillMaxHeight()
              .widthIn(max = 186.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(accentColor)
              .clickable { onDownloadMissingModels(resultState.missingCodes) }
              .padding(horizontal = 10.dp)
              .testTag("translate_download_button"),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CloudDownload,
                contentDescription = null,
                tint = Color(theme.onAccentColor),
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "Get ${resultState.missingLabel} · ${resultState.packSizeLabel}",
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(theme.onAccentColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        is TranslationResultState.Downloading -> {
          val packTitle =
            if (resultState.totalCount > 1) {
              "${resultState.languageLabel} (${resultState.currentIndex}/${resultState.totalCount}) · ${resultState.packSizeLabel}"
            } else {
              "${resultState.languageLabel} · ${resultState.packSizeLabel}"
            }
          Row(
            modifier = Modifier
              .fillMaxHeight()
              .widthIn(min = 138.dp, max = 186.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(accentColor.copy(alpha = 0.14f))
              .padding(start = 10.dp, end = 4.dp)
              .testTag("translate_downloading_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = packTitle,
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = if (compactHeight) 10.5.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("translate_download_pack_info"),
              )
              LinearProgressIndicator(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(3.5.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .testTag("translate_download_progress"),
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.22f),
              )
            }
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(28.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "Cancel download" }
                .clickable(onClick = onCancelDownload)
                .testTag("translate_cancel_download_button"),
              contentAlignment = Alignment.Center,
            ) {
              AppleIosXmarkCircleIcon(
                tint = accentColor.copy(alpha = 0.82f),
                filled = true,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
            }
          }
        }
        is TranslationResultState.Error -> {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .fillMaxHeight()
              .clip(RoundedCornerShape(14.dp))
              .background(Color(0xFFFF3B30).copy(alpha = 0.14f))
              .clickable(onClick = onRetry)
              .padding(horizontal = 10.dp)
              .testTag("translate_retry_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Retry",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(0xFFFF3B30),
              maxLines = 1,
            )
          }
        }
        is TranslationResultState.Ready,
        TranslationResultState.Translating,
        TranslationResultState.Idle -> Unit
      }
    }
  }
}

@Composable
private fun LanguagePillButton(
  label: String,
  contentDescription: String,
  bgColor: Color,
  textColor: Color,
  compact: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(if (compact) 28.dp else 31.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(bgColor)
      .semantics { this.contentDescription = contentDescription }
      .clickable(onClick = onClick)
      .padding(start = 10.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Text(
      text = label,
      fontFamily = LocalKeyboardFontFamily.current,
      fontSize = if (compact) 11.5.sp else 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    Icon(
      imageVector = Icons.Rounded.ArrowDropDown,
      contentDescription = null,
      tint = textColor.copy(alpha = 0.62f),
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
fun TranslateLanguagePickerPanel(
  pickerTarget: TranslatePickerTarget,
  selectedCode: String,
  downloadedCodes: Set<String>,
  theme: KeyboardThemeSpec,
  panelHeight: Dp,
  transparency: Float,
  headerHeight: Dp = 40.dp,
  horizontalInset: Dp = 6.dp,
  onSelectLanguage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = Color(theme.accentColor)
  val keyText = Color(theme.keyTextColor)
  val chevronColor = Color(theme.chevronTintArgb())
  val cardAlpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f)
  val languages = remember(pickerTarget) {
    if (pickerTarget == TranslatePickerTarget.SOURCE) SupportedTranslationLanguages.sourceOptions()
    else SupportedTranslationLanguages.targetOptions()
  }
  val title =
    if (pickerTarget == TranslatePickerTarget.SOURCE) "Translate From"
    else "Translate To"

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(panelHeight)
      .testTag("translate_language_picker_panel"),
  ) {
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
          .semantics { contentDescription = "Back to translate" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBack,
          )
          .testTag("translate_picker_back"),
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
        text = title,
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = keyText.copy(alpha = 0.92f),
        maxLines = 1,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = "On-device",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 11.5.sp,
        color = keyText.copy(alpha = 0.52f),
        modifier = Modifier.padding(end = 6.dp),
      )
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(items = languages, key = { it.code }) { lang ->
        val isSelected = lang.code == selectedCode
        val isDownloaded =
          lang.code == TranslationLanguage.AUTO_CODE || lang.code in downloadedCodes
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (isSelected) accentColor.copy(alpha = if (theme.isDark) 0.24f else 0.14f)
              else Color(theme.keyColor).copy(alpha = cardAlpha)
            )
            .border(
              width = if (isSelected) 1.dp else 0.dp,
              color = if (isSelected) accentColor.copy(alpha = 0.55f) else Color.Transparent,
              shape = RoundedCornerShape(12.dp),
            )
            .clickable { onSelectLanguage(lang.code) }
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("translate_lang_${lang.code}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = lang.displayName,
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 13.sp,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (isSelected) accentColor else keyText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (lang.nativeName != lang.displayName) {
              Text(
                text = lang.nativeName,
                fontFamily = LocalKeyboardFontFamily.current,
                fontSize = 11.sp,
                color = keyText.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (isSelected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Selected",
              tint = accentColor,
              modifier = Modifier.size(16.dp),
            )
          } else if (lang.code != TranslationLanguage.AUTO_CODE) {
            Icon(
              imageVector =
                if (isDownloaded) Icons.Rounded.DownloadDone
                else Icons.Rounded.CloudDownload,
              contentDescription = if (isDownloaded) "Downloaded offline" else "Needs download",
              tint = if (isDownloaded) accentColor.copy(alpha = 0.72f) else keyText.copy(alpha = 0.36f),
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }
    }
  }
}
*/
