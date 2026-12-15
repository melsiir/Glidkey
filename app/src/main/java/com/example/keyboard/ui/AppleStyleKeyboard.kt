package com.example.keyboard.ui

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.ShiftState
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.ui.theme.InterFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class LetterRowsSpec(
  val row1: List<String>,
  val row2: List<String>,
  val row3: List<String>,
  val hasShiftKey: Boolean,
  val row2SidePaddingDp: Int,
  val keyFontSizeSp: Float,
)

private fun layoutForLanguage(language: KeyboardLanguage): LetterRowsSpec {
  return when (language) {
    KeyboardLanguage.ENGLISH ->
      LetterRowsSpec(
        row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        row3 = listOf("z", "x", "c", "v", "b", "n", "m"),
        hasShiftKey = true,
        row2SidePaddingDp = 16,
        keyFontSizeSp = 22f,
      )
    KeyboardLanguage.ARABIC ->
      LetterRowsSpec(
        row1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
        row2 = listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
        row3 = listOf("ذ", "ئ", "ء", "ؤ", "ر", "ى", "ة", "و", "ز", "ظ"),
        hasShiftKey = false,
        row2SidePaddingDp = 8,
        keyFontSizeSp = 19f,
      )
    KeyboardLanguage.FRENCH ->
      LetterRowsSpec(
        row1 = listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
        row2 = listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
        row3 = listOf("w", "x", "c", "v", "b", "n"),
        hasShiftKey = true,
        row2SidePaddingDp = 0,
        keyFontSizeSp = 22f,
      )
    KeyboardLanguage.SPANISH ->
      LetterRowsSpec(
        row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"),
        row3 = listOf("z", "x", "c", "v", "b", "n", "m"),
        hasShiftKey = true,
        row2SidePaddingDp = 0,
        keyFontSizeSp = 22f,
      )
    KeyboardLanguage.GERMAN ->
      LetterRowsSpec(
        row1 = listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
        row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        row3 = listOf("y", "x", "c", "v", "b", "n", "m"),
        hasShiftKey = true,
        row2SidePaddingDp = 16,
        keyFontSizeSp = 22f,
      )
  }
}

private val NUMBER_ROW = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

private val SYMBOLS_123_ROW_1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SYMBOLS_123_ROW_2_LATIN = listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"")
private val SYMBOLS_123_ROW_3_LATIN = listOf(".", ",", "?", "!", "'")

private val SYMBOLS_123_ROW_2_ARABIC = listOf("-", "/", ":", "؛", "(", ")", "ريال", "&", "@", "\"")
private val SYMBOLS_123_ROW_3_ARABIC = listOf(".", "،", "؟", "!", "'")

private val SYMBOLS_EXT_ROW_1 = listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "=")
private val SYMBOLS_EXT_ROW_2 = listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•")
private val SYMBOLS_EXT_ROW_3 = listOf(".", ",", "?", "!", "'")

private val ACCENT_ALTERNATES = mapOf(
  "a" to listOf("a", "à", "á", "â", "ä", "æ", "@"),
  "e" to listOf("e", "è", "é", "ê", "ë", "3"),
  "i" to listOf("i", "ì", "í", "î", "ï", "8"),
  "o" to listOf("o", "ò", "ó", "ô", "ö", "ø", "0"),
  "u" to listOf("u", "ù", "ú", "û", "ü", "7"),
  "c" to listOf("c", "ç", "ć", "č"),
  "n" to listOf("n", "ñ", "ń"),
  "s" to listOf("s", "ß", "ś", "š", "$"),
  "y" to listOf("y", "ÿ", "6"),
  "z" to listOf("z", "ž", "ź", "ż"),
  "q" to listOf("q", "1"),
  "w" to listOf("w", "2"),
  "r" to listOf("r", "4"),
  "t" to listOf("t", "5"),
  "p" to listOf("p", "0"),
  "ا" to listOf("ا", "أ", "إ", "آ", "ٱ"),
  "ل" to listOf("ل", "لا", "لأ", "لإ", "لآ"),
  "و" to listOf("و", "ؤ"),
  "ي" to listOf("ي", "ى", "ئ"),
  "ه" to listOf("ه", "ة"),
  "ت" to listOf("ت", "ة"),
  "ك" to listOf("ك", "گ"),
  "ف" to listOf("ف", "ڤ"),
  "ج" to listOf("ج", "چ"),
  "ء" to listOf("ء", "أ", "إ", "ؤ", "ئ"),
  "ذ" to listOf("ذ", "َ", "ُ", "ِ", "ّ", "ْ", "ً", "ٌ", "ٍ"),
)

private const val KEY_SHIFT = "__shift__"
private const val KEY_BACKSPACE = "__backspace__"

@Composable
fun AppleStyleKeyboard(
  controller: GlideKeyController,
  settings: KeyboardSettings,
  isSystemDark: Boolean,
  onCycleLanguage: (() -> Unit)? = null,
  onGlobeLongPress: (() -> Unit)? = null,
  bottomInsetsModifier: Modifier = Modifier,
  modifier: Modifier = Modifier,
) {
  val uiState by controller.uiState.collectAsState()
  val activeLanguage = remember(settings.activeLanguageCode) {
    KeyboardLanguage.fromCode(settings.activeLanguageCode)
  }

  LaunchedEffect(activeLanguage) {
    controller.syncLanguage(activeLanguage, settings)
  }

  val theme = remember(settings, isSystemDark) { settings.resolveActiveTheme(isSystemDark) }
  val view = LocalView.current
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

  val keyHeight = if (isLandscape) 32.dp else 46.dp
  val rowGap = if (isLandscape) 4.dp else 8.dp
  val stripHeight = if (isLandscape) 30.dp else 40.dp
  val numRowHeight = if (isLandscape) 28.dp else 38.dp
  val emojiHeight = if (isLandscape) 144.dp else 220.dp
  val numPadKeyHeight = if (isLandscape) 34.dp else 48.dp

  val transparency = settings.keyboardTransparency
  val trayAlpha = (1f - transparency * 0.78f).coerceIn(0.22f, 1f)

  fun performHaptic() {
    if (settings.hapticFeedbackEnabled) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color(theme.backgroundColor).copy(alpha = trayAlpha),
              Color(theme.backgroundSecondaryColor).copy(alpha = trayAlpha),
            )
          )
        )
        .then(bottomInsetsModifier)
        .padding(bottom = if (isLandscape) 4.dp else 6.dp),
    ) {
      if (settings.showSuggestionStrip &&
        uiState.layer != KeyboardLayer.EMOJI &&
        uiState.layer != KeyboardLayer.NUMBER_PAD
      ) {
        SuggestionStrip(
          suggestions = uiState.suggestions,
          liveSwipeWord = uiState.liveSwipeCandidate,
          theme = theme,
          stripHeight = stripHeight,
          transparency = transparency,
          onSuggestionClick = { word ->
            performHaptic()
            controller.onSuggestionTapped(word, settings)
          },
        )
      } else if (uiState.layer != KeyboardLayer.EMOJI) {
        Spacer(modifier = Modifier.height(4.dp))
      }

      when (uiState.layer) {
        KeyboardLayer.QWERTY -> {
          QwertyLayer(
            language = activeLanguage,
            controller = controller,
            uiStateShift = uiState.shiftState,
            actionType = uiState.imeActionType,
            settings = settings,
            theme = theme,
            keyHeight = keyHeight,
            rowGap = rowGap,
            numRowHeight = numRowHeight,
            transparency = transparency,
            onHaptic = ::performHaptic,
            onCycleLanguage = onCycleLanguage,
            onGlobeLongPress = onGlobeLongPress,
          )
        }
        KeyboardLayer.SYMBOLS_123, KeyboardLayer.SYMBOLS_EXT -> {
          SymbolsLayer(
            language = activeLanguage,
            isExtended = uiState.layer == KeyboardLayer.SYMBOLS_EXT,
            actionType = uiState.imeActionType,
            controller = controller,
            settings = settings,
            theme = theme,
            keyHeight = keyHeight,
            rowGap = rowGap,
            transparency = transparency,
            onHaptic = ::performHaptic,
            onCycleLanguage = onCycleLanguage,
            onGlobeLongPress = onGlobeLongPress,
          )
        }
        KeyboardLayer.EMOJI -> {
          EmojiKeyboardLayer(
            theme = theme,
            totalHeight = emojiHeight,
            transparency = transparency,
            onEmojiClick = { emoji ->
              performHaptic()
              controller.onEmojiSelected(emoji)
            },
            onBackToAbc = {
              performHaptic()
              controller.setLayer(KeyboardLayer.QWERTY)
            },
            onBackspace = {
              performHaptic()
              controller.onBackspaceTap(settings)
            },
          )
        }
        KeyboardLayer.NUMBER_PAD -> {
          NumberPadLayer(
            theme = theme,
            actionType = uiState.imeActionType,
            keyHeight = numPadKeyHeight,
            rowGap = rowGap,
            transparency = transparency,
            onCharacterTap = { ch ->
              performHaptic()
              controller.onCharacterTap(ch, settings)
            },
            onBackspaceTap = {
              performHaptic()
              controller.onBackspaceTap(settings)
            },
            onActionTap = {
              performHaptic()
              controller.onEnterTap(settings)
            },
            onSwitchToAbc = {
              performHaptic()
              controller.setLayer(KeyboardLayer.QWERTY)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun QwertyLayer(
  language: KeyboardLanguage,
  controller: GlideKeyController,
  uiStateShift: ShiftState,
  actionType: ImeActionType,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  rowGap: Dp,
  numRowHeight: Dp,
  transparency: Float,
  onHaptic: () -> Unit,
  onCycleLanguage: (() -> Unit)?,
  onGlobeLongPress: (() -> Unit)?,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val layoutSpec = remember(language) { layoutForLanguage(language) }

  var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var gridWidthPx by remember { mutableFloatStateOf(0f) }
  val keyRects = remember { mutableStateMapOf<String, Rect>() }

  LaunchedEffect(language) {
    keyRects.clear()
  }

  var pressedKeyId by remember { mutableStateOf<String?>(null) }
  var hoveredLetterId by remember { mutableStateOf<String?>(null) }
  var popupKeyId by remember { mutableStateOf<String?>(null) }

  var accentOptions by remember { mutableStateOf<List<String>?>(null) }
  var accentBaseRect by remember { mutableStateOf<Rect?>(null) }
  var accentSelectedIndex by remember { mutableIntStateOf(0) }

  val trailPoints = remember { mutableStateListOf<TrailSample>() }
  val trailFadeAlpha = remember { Animatable(1f) }
  var fadeJob by remember { mutableStateOf<Job?>(null) }

  val currentSettings by rememberUpdatedState(settings)
  val currentShift by rememberUpdatedState(uiStateShift)
  val currentLanguage by rememberUpdatedState(language)

  fun displayLabel(key: String): String =
    if (!currentLanguage.hasShiftCase || currentShift == ShiftState.OFF) key else key.uppercase()

  fun effectiveKeyFontSize(): Float =
    if (keyHeight < 38.dp) (layoutSpec.keyFontSizeSp - 3.5f)
    else if (currentLanguage.hasShiftCase && currentShift != ShiftState.OFF) (layoutSpec.keyFontSizeSp - 1.5f)
    else layoutSpec.keyFontSizeSp

  fun isLetterKeyId(keyId: String): Boolean =
    keyId.length == 1 && keyId[0].isLetter()

  fun buildMeasuredLayout(): KeyLayoutCoords {
    val centers = HashMap<Char, KeyPoint>(36)
    var sumW = 0f
    var sumH = 0f
    var count = 0
    keyRects.entries.forEach { (id, rect) ->
      if (id.length == 1 && id[0].isLetter()) {
        centers[id[0]] = KeyPoint(rect.center.x, rect.center.y)
        sumW += rect.width
        sumH += rect.height
        count++
      }
    }
    if (centers.isEmpty()) return KeyLayoutCoords.appleQwertyNormalized()
    return KeyLayoutCoords(
      centers = centers,
      keyWidth = (sumW / count.coerceAtLeast(1)).coerceAtLeast(20f),
      keyHeight = (sumH / count.coerceAtLeast(1)).coerceAtLeast(24f),
    )
  }

  fun findKeyAt(pos: Offset): String? {
    keyRects.entries.forEach { (id, rect) ->
      if (rect.contains(pos)) return id
    }
    var bestId: String? = null
    var bestDist = Float.MAX_VALUE
    keyRects.entries.forEach { (id, rect) ->
      val dx = pos.x - rect.center.x
      val dy = pos.y - rect.center.y
      val d = dx * dx + dy * dy
      if (d < bestDist) {
        bestDist = d
        bestId = id
      }
    }
    return if (bestDist < (with(density) { 44.dp.toPx() }).let { it * it }) bestId else null
  }

  fun Modifier.trackKeyBounds(keyId: String): Modifier =
    this.onGloballyPositioned { coords ->
      val root = gridCoords
      if (root != null && root.isAttached && coords.isAttached) {
        val pos = root.localPositionOf(coords, Offset.Zero)
        keyRects[keyId] = Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
      }
    }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp, vertical = 3.dp),
    verticalArrangement = Arrangement.spacedBy(rowGap),
  ) {
    if (settings.showNumberRow) {
      NumberRowStrip(
        theme = theme,
        keyHeight = numRowHeight,
        transparency = transparency,
        onDigitTap = { digit ->
          onHaptic()
          controller.onCharacterTap(digit, settings)
        },
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { coords ->
          gridCoords = coords
          gridWidthPx = coords.size.width.toFloat()
        }
        .pointerInput(settings.gestureTypingEnabled, language) {
          val touchSlopPx = with(density) { 14.dp.toPx() }
          val accentCellPx = with(density) { 38.dp.toPx() }

          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startPos = down.position
            val startKey = findKeyAt(startPos) ?: return@awaitEachGesture

            fadeJob?.cancel()
            trailPoints.clear()
            scope.launch { trailFadeAlpha.snapTo(1f) }

            pressedKeyId = startKey
            hoveredLetterId = null
            accentOptions = null

            val isLetterKey = isLetterKeyId(startKey)
            if (isLetterKey) {
              popupKeyId = startKey
              onHaptic()
            } else {
              popupKeyId = null
            }

            var isSwiping = false
            var longPressTriggered = false
            var lastDecodeTime = 0L

            val longPressJob =
              scope.launch {
                delay(380L)
                if (!isSwiping) {
                  longPressTriggered = true
                  if (startKey == KEY_BACKSPACE) {
                    while (true) {
                      onHaptic()
                      controller.onBackspaceTap(currentSettings)
                      delay(70L)
                    }
                  } else if (isLetterKey) {
                    val alts = ACCENT_ALTERNATES[startKey]
                    if (alts != null) {
                      val formatted =
                        if (!currentLanguage.hasShiftCase || currentShift == ShiftState.OFF) alts
                        else alts.map { it.uppercase() }
                      accentOptions = formatted
                      accentBaseRect = keyRects[startKey]
                      accentSelectedIndex = 0
                      popupKeyId = null
                      onHaptic()
                    }
                  }
                }
              }

            if (isLetterKey && currentSettings.gestureTypingEnabled) {
              trailPoints.add(TrailSample(startPos, System.currentTimeMillis()))
            }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break

              if (!change.pressed) {
                longPressJob.cancel()
                change.consume()

                when {
                  isSwiping -> {
                    val keyPts = trailPoints.map { KeyPoint(it.offset.x, it.offset.y) }
                    val committed =
                      controller.onGestureComplete(
                        path = keyPts,
                        layout = buildMeasuredLayout(),
                        settings = currentSettings,
                      )
                    if (committed != null) onHaptic()
                    fadeJob =
                      scope.launch {
                        trailFadeAlpha.animateTo(0f, tween(durationMillis = 260))
                        trailPoints.clear()
                      }
                  }
                  accentOptions != null -> {
                    val picked = accentOptions?.getOrNull(accentSelectedIndex)
                    if (picked != null) {
                      controller.onCharacterTap(picked, currentSettings)
                    }
                  }
                  longPressTriggered && startKey == KEY_BACKSPACE -> {
                    // Already repeated deletions while held
                  }
                  else -> {
                    val releaseKey = findKeyAt(change.position) ?: startKey
                    when (releaseKey) {
                      KEY_SHIFT -> {
                        onHaptic()
                        controller.onShiftTapped()
                      }
                      KEY_BACKSPACE -> {
                        onHaptic()
                        controller.onBackspaceTap(currentSettings)
                      }
                      else -> {
                        val charToCommit =
                          if (isLetterKeyId(releaseKey)) releaseKey
                          else if (isLetterKey) startKey
                          else null
                        if (charToCommit != null) {
                          controller.onCharacterTap(charToCommit, currentSettings)
                        }
                      }
                    }
                  }
                }

                pressedKeyId = null
                hoveredLetterId = null
                popupKeyId = null
                accentOptions = null
                accentBaseRect = null
                break
              }

              val currPos = change.position
              if (accentOptions != null) {
                val base = accentBaseRect
                val opts = accentOptions
                if (base != null && opts != null) {
                  val barWidth = opts.size * accentCellPx
                  val barLeft =
                    (base.center.x - barWidth / 2f)
                      .coerceIn(6f, (gridWidthPx - barWidth - 6f).coerceAtLeast(6f))
                  val idx = ((currPos.x - barLeft) / accentCellPx).toInt().coerceIn(0, opts.lastIndex)
                  accentSelectedIndex = idx
                }
                change.consume()
                continue
              }

              val distFromStart = (currPos - startPos).getDistance()
              if (!isSwiping &&
                isLetterKey &&
                currentSettings.gestureTypingEnabled &&
                !longPressTriggered &&
                distFromStart > touchSlopPx
              ) {
                isSwiping = true
                longPressJob.cancel()
                popupKeyId = null
                pressedKeyId = null
              }

              if (isSwiping) {
                change.consume()
                val now = System.currentTimeMillis()
                val lastOffset = trailPoints.lastOrNull()?.offset
                if (lastOffset == null || (currPos - lastOffset).getDistance() >= 4f) {
                  trailPoints.add(TrailSample(currPos, now))
                }
                val over = findKeyAt(currPos)
                hoveredLetterId = if (over != null && isLetterKeyId(over)) over else null

                if (now - lastDecodeTime > 55L && trailPoints.size >= 4) {
                  lastDecodeTime = now
                  val keyPts = trailPoints.map { KeyPoint(it.offset.x, it.offset.y) }
                  controller.onGestureUpdate(keyPts, buildMeasuredLayout(), currentSettings)
                }
              } else if (!longPressTriggered && isLetterKey) {
                val over = findKeyAt(currPos)
                if (over != null && isLetterKeyId(over)) {
                  pressedKeyId = over
                  popupKeyId = over
                }
              }
            }
          }
        },
    ) {
      val horizGap = if (layoutSpec.row1.size > 10) 3.5.dp else 5.dp
      val fontSp = effectiveKeyFontSize()

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowGap),
      ) {
        // Row 1
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(keyHeight),
          horizontalArrangement = Arrangement.spacedBy(horizGap),
        ) {
          layoutSpec.row1.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(key)
                .testTag("key_$key"),
            )
          }
        }

        // Row 2
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(keyHeight)
            .padding(horizontal = layoutSpec.row2SidePaddingDp.dp),
          horizontalArrangement = Arrangement.spacedBy(horizGap),
        ) {
          layoutSpec.row2.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(key)
                .testTag("key_$key"),
            )
          }
        }

        // Row 3: [Apple Shift] + row3 letters + [Backspace]
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(keyHeight),
          horizontalArrangement = Arrangement.spacedBy(horizGap),
        ) {
          if (layoutSpec.hasShiftKey) {
            val shiftActive = uiStateShift != ShiftState.OFF
            val shiftBg =
              if (shiftActive) {
                if (theme.isDark) Color(theme.keyPressedColor) else Color(theme.keyColor)
              } else {
                null
              }
            val shiftTint =
              if (shiftActive) Color(theme.keyTextColor)
              else Color(theme.specialKeyTextColor)

            AppleKeycap(
              label = "",
              isSpecial = !shiftActive,
              isPressed = pressedKeyId == KEY_SHIFT,
              customBgColor = shiftBg,
              customTextColor = shiftTint,
              theme = theme,
              transparency = transparency,
              modifier = Modifier
                .weight(1.38f)
                .fillMaxHeight()
                .trackKeyBounds(KEY_SHIFT)
                .testTag("key_shift"),
            ) {
              AppleShiftIcon(shiftState = uiStateShift, tint = shiftTint)
            }
          }

          layoutSpec.row3.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(key)
                .testTag("key_$key"),
            )
          }

          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = pressedKeyId == KEY_BACKSPACE,
            theme = theme,
            transparency = transparency,
            modifier = Modifier
              .weight(if (layoutSpec.hasShiftKey) 1.38f else 1.45f)
              .fillMaxHeight()
              .trackKeyBounds(KEY_BACKSPACE)
              .testTag("key_backspace"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Backspace,
              contentDescription = "Delete",
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(if (keyHeight < 38.dp) 17.dp else 20.dp),
            )
          }
        }
      }

      if (trailPoints.size >= 2) {
        GestureTrailOverlay(
          trailPoints = trailPoints.toList(),
          fadeAlpha = trailFadeAlpha.value,
          trailStyle = settings.gestureTrailStyle,
          trailWidthDp = settings.gestureTrailWidthDp,
          accentColor = Color(theme.accentColor),
          modifier = Modifier
            .matchParentSize()
            .zIndex(5f),
        )
      }

      val activePopup = popupKeyId
      val popupRect = activePopup?.let { keyRects[it] }
      if (settings.keyPopupEnabled && activePopup != null && popupRect != null && accentOptions == null) {
        Box(modifier = Modifier.zIndex(10f)) {
          KeyPopupBubble(
            label = displayLabel(activePopup),
            keyRect = popupRect,
            theme = theme,
            animation = settings.keyPopupAnimation,
            containerWidthPx = gridWidthPx,
          )
        }
      }

      val alts = accentOptions
      val altRect = accentBaseRect
      if (alts != null && altRect != null) {
        Box(modifier = Modifier.zIndex(12f)) {
          AccentSelectorBar(
            alternates = alts,
            selectedIndex = accentSelectedIndex,
            keyRect = altRect,
            theme = theme,
            containerWidthPx = gridWidthPx,
          )
        }
      }
    }

    BottomControlRow(
      language = language,
      actionType = actionType,
      leftLabel = if (language == KeyboardLanguage.ARABIC) "١٢٣" else "123",
      showGlobe = settings.enabledLanguageCodes.size > 1 || onGlobeLongPress != null,
      keyHeight = keyHeight,
      transparency = transparency,
      onLeftSwitch = {
        onHaptic()
        controller.setLayer(KeyboardLayer.SYMBOLS_123)
      },
      onEmojiClick = {
        onHaptic()
        controller.setLayer(KeyboardLayer.EMOJI)
      },
      onGlobeClick = {
        onHaptic()
        onCycleLanguage?.invoke()
      },
      onGlobeLongPress = onGlobeLongPress,
      onSpaceTap = {
        onHaptic()
        controller.onSpaceTap(settings)
      },
      onSpaceTrackpadStep = { delta ->
        onHaptic()
        controller.onSpaceTrackpadMove(delta)
      },
      onEnterTap = {
        onHaptic()
        controller.onEnterTap(settings)
      },
      theme = theme,
    )
  }
}

@Composable
private fun NumberRowStrip(
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  transparency: Float,
  onDigitTap: (String) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    NUMBER_ROW.forEach { digit ->
      var pressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = digit,
            onPressChange = { pressed = it },
            onTap = { onDigitTap(digit) },
          )
          .testTag("key_num_$digit"),
      ) {
        AppleKeycap(
          label = digit,
          isSpecial = false,
          isPressed = pressed,
          theme = theme,
          fontSizeSp = if (keyHeight < 32.dp) 15f else 18f,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun SymbolsLayer(
  language: KeyboardLanguage,
  isExtended: Boolean,
  actionType: ImeActionType,
  controller: GlideKeyController,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  rowGap: Dp,
  transparency: Float,
  onHaptic: () -> Unit,
  onCycleLanguage: (() -> Unit)?,
  onGlobeLongPress: (() -> Unit)?,
) {
  val row1 = if (isExtended) SYMBOLS_EXT_ROW_1 else SYMBOLS_123_ROW_1
  val row2 =
    when {
      isExtended -> SYMBOLS_EXT_ROW_2
      language == KeyboardLanguage.ARABIC -> SYMBOLS_123_ROW_2_ARABIC
      else -> SYMBOLS_123_ROW_2_LATIN
    }
  val row3 =
    when {
      isExtended -> SYMBOLS_EXT_ROW_3
      language == KeyboardLanguage.ARABIC -> SYMBOLS_123_ROW_3_ARABIC
      else -> SYMBOLS_123_ROW_3_LATIN
    }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp, vertical = 3.dp),
    verticalArrangement = Arrangement.spacedBy(rowGap),
  ) {
    SymbolKeyRow(keys = row1, theme = theme, keyHeight = keyHeight, transparency = transparency) { ch ->
      onHaptic()
      controller.onCharacterTap(ch, settings)
    }
    SymbolKeyRow(keys = row2, theme = theme, keyHeight = keyHeight, transparency = transparency) { ch ->
      onHaptic()
      controller.onCharacterTap(ch, settings)
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(keyHeight),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      var modePressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.45f)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "sym_mode_$isExtended",
            onPressChange = { modePressed = it },
            onTap = {
              onHaptic()
              controller.setLayer(
                if (isExtended) KeyboardLayer.SYMBOLS_123 else KeyboardLayer.SYMBOLS_EXT
              )
            },
          )
          .testTag("key_sym_toggle"),
      ) {
        AppleKeycap(
          label = if (isExtended) "123" else "#+=",
          isSpecial = true,
          isPressed = modePressed,
          theme = theme,
          fontSizeSp = 15f,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        )
      }

      row3.forEach { ch ->
        var pressed by remember { mutableStateOf(false) }
        Box(
          modifier = Modifier
            .weight(1.35f)
            .fillMaxHeight()
            .keyboardTapGesture(
              key1 = "sym_r3_${language.code}_${isExtended}_$ch",
              onPressChange = { pressed = it },
              onTap = {
                onHaptic()
                controller.onCharacterTap(ch, settings)
              },
            ),
        ) {
          AppleKeycap(
            label = ch,
            isSpecial = false,
            isPressed = pressed,
            theme = theme,
            fontSizeSp = if (keyHeight < 38.dp) 18f else 21f,
            transparency = transparency,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      var delPressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.45f)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "sym_del",
            onPressChange = { delPressed = it },
            onTap = {
              onHaptic()
              controller.onBackspaceTap(settings)
            },
            onLongPressRepeat = {
              onHaptic()
              controller.onBackspaceTap(settings)
            },
          )
          .testTag("key_sym_backspace"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = delPressed,
          theme = theme,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Delete",
            tint = Color(theme.specialKeyTextColor),
            modifier = Modifier.size(if (keyHeight < 38.dp) 17.dp else 20.dp),
          )
        }
      }
    }

    BottomControlRow(
      language = language,
      actionType = actionType,
      leftLabel = if (language == KeyboardLanguage.ARABIC) "أ ب ج" else "ABC",
      showGlobe = settings.enabledLanguageCodes.size > 1 || onGlobeLongPress != null,
      keyHeight = keyHeight,
      transparency = transparency,
      onLeftSwitch = {
        onHaptic()
        controller.setLayer(KeyboardLayer.QWERTY)
      },
      onEmojiClick = {
        onHaptic()
        controller.setLayer(KeyboardLayer.EMOJI)
      },
      onGlobeClick = {
        onHaptic()
        onCycleLanguage?.invoke()
      },
      onGlobeLongPress = onGlobeLongPress,
      onSpaceTap = {
        onHaptic()
        controller.onSpaceTap(settings)
      },
      onSpaceTrackpadStep = { delta ->
        onHaptic()
        controller.onSpaceTrackpadMove(delta)
      },
      onEnterTap = {
        onHaptic()
        controller.onEnterTap(settings)
      },
      theme = theme,
    )
  }
}

@Composable
private fun SymbolKeyRow(
  keys: List<String>,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  transparency: Float,
  onTap: (String) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    keys.forEach { ch ->
      var pressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "sym_key_$ch",
            onPressChange = { pressed = it },
            onTap = { onTap(ch) },
          ),
      ) {
        AppleKeycap(
          label = ch,
          isSpecial = false,
          isPressed = pressed,
          theme = theme,
          fontSizeSp = if (ch.length > 1) 12.5f else if (keyHeight < 38.dp) 17f else 20f,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun BottomControlRow(
  language: KeyboardLanguage,
  actionType: ImeActionType,
  leftLabel: String,
  showGlobe: Boolean,
  keyHeight: Dp,
  transparency: Float,
  onLeftSwitch: () -> Unit,
  onEmojiClick: () -> Unit,
  onGlobeClick: () -> Unit,
  onGlobeLongPress: (() -> Unit)?,
  onSpaceTap: () -> Unit,
  onSpaceTrackpadStep: (Int) -> Unit,
  onEnterTap: () -> Unit,
  theme: KeyboardThemeSpec,
) {
  val density = LocalDensity.current
  val stepPx = with(density) { 14.dp.toPx() }
  val isActionHighlighted = actionType != ImeActionType.RETURN

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    var leftPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.3f)
        .fillMaxHeight()
        .keyboardTapGesture(
          key1 = "bottom_left_$leftLabel",
          onPressChange = { leftPressed = it },
          onTap = onLeftSwitch,
        )
        .testTag("key_layer_switch"),
    ) {
      AppleKeycap(
        label = leftLabel,
        isSpecial = true,
        isPressed = leftPressed,
        theme = theme,
        fontSizeSp = 14f,
        transparency = transparency,
        modifier = Modifier.fillMaxSize(),
      )
    }

    var emojiPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.05f)
        .fillMaxHeight()
        .keyboardTapGesture(
          key1 = "bottom_emoji",
          onPressChange = { emojiPressed = it },
          onTap = onEmojiClick,
        )
        .testTag("key_emoji"),
    ) {
      AppleKeycap(
        label = "",
        isSpecial = true,
        isPressed = emojiPressed,
        theme = theme,
        transparency = transparency,
        modifier = Modifier.fillMaxSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.EmojiEmotions,
          contentDescription = "Emoji",
          tint = Color(theme.specialKeyTextColor),
          modifier = Modifier.size(if (keyHeight < 38.dp) 18.dp else 21.dp),
        )
      }
    }

    if (showGlobe) {
      var globePressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.05f)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "bottom_globe",
            onPressChange = { globePressed = it },
            onTap = onGlobeClick,
            onLongPressOnce = onGlobeLongPress,
          )
          .testTag("key_globe"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = globePressed,
          theme = theme,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        ) {
          Icon(
            imageVector = Icons.Outlined.Language,
            contentDescription = "Switch language",
            tint = Color(theme.specialKeyTextColor),
            modifier = Modifier.size(if (keyHeight < 38.dp) 17.dp else 20.dp),
          )
        }
      }
    }

    // Spacebar with trackpad horizontal cursor glide + active language indicator
    var spacePressed by remember { mutableStateOf(false) }
    val currentSpaceTap by rememberUpdatedState(onSpaceTap)
    val currentTrackpadStep by rememberUpdatedState(onSpaceTrackpadStep)
    Box(
      modifier = Modifier
        .weight(if (showGlobe) 4.0f else 4.9f)
        .fillMaxHeight()
        .pointerInput(Unit) {
          val touchSlopPx = with(density) { 10.dp.toPx() }
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            spacePressed = true
            val startX = down.position.x
            var lastStepX = startX
            var isDragging = false

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                change.consume()
                spacePressed = false
                if (!isDragging) {
                  currentSpaceTap()
                }
                break
              }
              val currX = change.position.x
              if (!isDragging && abs(currX - startX) > touchSlopPx) {
                isDragging = true
                lastStepX = currX
              }
              if (isDragging) {
                change.consume()
                val delta = currX - lastStepX
                if (abs(delta) >= stepPx) {
                  val steps = (delta / stepPx).toInt()
                  lastStepX += steps * stepPx
                  currentTrackpadStep(steps)
                }
              }
            }
          }
        }
        .testTag("key_space"),
    ) {
      AppleKeycap(
        label = "",
        isSpecial = false,
        isPressed = spacePressed,
        theme = theme,
        transparency = transparency,
        modifier = Modifier.fillMaxSize(),
      ) {
        Text(
          text = language.nativeName,
          color = Color(theme.keyTextColor).copy(alpha = 0.58f),
          fontFamily = InterFamily,
          fontWeight = FontWeight.Normal,
          fontSize = if (keyHeight < 38.dp) 11.5.sp else 13.sp,
        )
      }
    }

    var enterPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.7f)
        .fillMaxHeight()
        .keyboardTapGesture(
          key1 = "bottom_enter_$actionType",
          onPressChange = { enterPressed = it },
          onTap = onEnterTap,
        )
        .testTag("key_return"),
    ) {
      AppleKeycap(
        label = "",
        isSpecial = !isActionHighlighted,
        isPressed = enterPressed,
        isHighlighted = isActionHighlighted,
        theme = theme,
        transparency = transparency,
        modifier = Modifier.fillMaxSize(),
      ) {
        DynamicEnterKeyContent(
          actionType = actionType,
          tint =
            if (isActionHighlighted) Color.White
            else Color(theme.specialKeyTextColor),
        )
      }
    }
  }
}
