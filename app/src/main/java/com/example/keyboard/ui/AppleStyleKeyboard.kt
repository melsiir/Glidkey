package com.example.keyboard.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.KeyboardCapslock
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.ShiftState
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.ui.theme.InterFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val QWERTY_ROW_1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val QWERTY_ROW_2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val QWERTY_ROW_3 = listOf("z", "x", "c", "v", "b", "n", "m")
private val NUMBER_ROW = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

private val SYMBOLS_123_ROW_1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SYMBOLS_123_ROW_2 = listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"")
private val SYMBOLS_123_ROW_3 = listOf(".", ",", "?", "!", "'")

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
)

private const val KEY_SHIFT = "__shift__"
private const val KEY_BACKSPACE = "__backspace__"

@Composable
fun AppleStyleKeyboard(
  controller: GlideKeyController,
  settings: KeyboardSettings,
  isSystemDark: Boolean,
  onGlobeClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val uiState by controller.uiState.collectAsState()
  val theme = remember(settings, isSystemDark) { settings.resolveActiveTheme(isSystemDark) }
  val view = LocalView.current

  fun performHaptic() {
    if (settings.hapticFeedbackEnabled) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(theme.backgroundColor), Color(theme.backgroundSecondaryColor))
        )
      )
      .padding(bottom = 6.dp),
  ) {
    if (settings.showSuggestionStrip && uiState.layer != KeyboardLayer.EMOJI) {
      SuggestionStrip(
        suggestions = uiState.suggestions,
        liveSwipeWord = uiState.liveSwipeCandidate,
        theme = theme,
        onSuggestionClick = { word ->
          performHaptic()
          controller.onSuggestionTapped(word, settings)
        },
      )
    } else {
      Spacer(modifier = Modifier.height(6.dp))
    }

    when (uiState.layer) {
      KeyboardLayer.QWERTY -> {
        QwertyLayer(
          controller = controller,
          uiStateShift = uiState.shiftState,
          settings = settings,
          theme = theme,
          onHaptic = ::performHaptic,
          onGlobeClick = onGlobeClick,
        )
      }
      KeyboardLayer.SYMBOLS_123, KeyboardLayer.SYMBOLS_EXT -> {
        SymbolsLayer(
          isExtended = uiState.layer == KeyboardLayer.SYMBOLS_EXT,
          controller = controller,
          settings = settings,
          theme = theme,
          onHaptic = ::performHaptic,
          onGlobeClick = onGlobeClick,
        )
      }
      KeyboardLayer.EMOJI -> {
        EmojiKeyboardLayer(
          theme = theme,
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
    }
  }
}

@Composable
private fun QwertyLayer(
  controller: GlideKeyController,
  uiStateShift: ShiftState,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  onHaptic: () -> Unit,
  onGlobeClick: (() -> Unit)?,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var gridWidthPx by remember { mutableFloatStateOf(0f) }
  val keyRects = remember { mutableStateMapOf<String, Rect>() }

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

  fun displayLabel(lower: String): String =
    if (currentShift == ShiftState.OFF) lower else lower.uppercase()

  fun buildMeasuredLayout(): KeyLayoutCoords {
    val centers = HashMap<Char, KeyPoint>(26)
    var sumW = 0f
    var sumH = 0f
    var count = 0
    for (ch in 'a'..'z') {
      val rect = keyRects[ch.toString()]
      if (rect != null) {
        centers[ch] = KeyPoint(rect.center.x, rect.center.y)
        sumW += rect.width
        sumH += rect.height
        count++
      }
    }
    if (centers.isEmpty()) return KeyLayoutCoords.appleQwertyNormalized()
    return KeyLayoutCoords(
      centers = centers,
      keyWidth = (sumW / count.coerceAtLeast(1)).coerceAtLeast(24f),
      keyHeight = (sumH / count.coerceAtLeast(1)).coerceAtLeast(24f),
    )
  }

  fun findKeyAt(pos: Offset): String? {
    keyRects.entries.forEach { (id, rect) ->
      if (rect.contains(pos)) return id
    }
    // Nearest key fallback within forgiving margin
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
      .padding(horizontal = 4.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (settings.showNumberRow) {
      NumberRowStrip(
        theme = theme,
        onDigitTap = { digit ->
          onHaptic()
          controller.onCharacterTap(digit, settings)
        },
      )
    }

    // 3-row interactive QWERTY grid with unified gesture + tap + long-press overlay
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { coords ->
          gridCoords = coords
          gridWidthPx = coords.size.width.toFloat()
        }
        .pointerInput(settings.gestureTypingEnabled) {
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

            val isLetterKey = startKey.length == 1 && startKey[0] in 'a'..'z'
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
                        if (currentShift == ShiftState.OFF) alts else alts.map { it.uppercase() }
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
                          if (releaseKey.length == 1 && releaseKey[0] in 'a'..'z') releaseKey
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
                hoveredLetterId = if (over != null && over.length == 1 && over[0] in 'a'..'z') over else null

                if (now - lastDecodeTime > 55L && trailPoints.size >= 4) {
                  lastDecodeTime = now
                  val keyPts = trailPoints.map { KeyPoint(it.offset.x, it.offset.y) }
                  controller.onGestureUpdate(keyPts, buildMeasuredLayout(), currentSettings)
                }
              } else if (!longPressTriggered && isLetterKey) {
                val over = findKeyAt(currPos)
                if (over != null && over.length == 1 && over[0] in 'a'..'z') {
                  pressedKeyId = over
                  popupKeyId = over
                }
              }
            }
          }
        },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Row 1: Q W E R T Y U I O P
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          QWERTY_ROW_1.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(key)
                .testTag("key_$key"),
            )
          }
        }

        // Row 2: A S D F G H J K L (classic Apple 0.5 key side indent)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          QWERTY_ROW_2.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(key)
                .testTag("key_$key"),
            )
          }
        }

        // Row 3: [Shift] Z X C V B N M [Backspace]
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          val shiftActive = uiStateShift != ShiftState.OFF
          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = pressedKeyId == KEY_SHIFT,
            isHighlighted = uiStateShift == ShiftState.CAPS_LOCK,
            theme = theme,
            modifier = Modifier
              .weight(1.38f)
              .fillMaxHeight()
              .trackKeyBounds(KEY_SHIFT)
              .testTag("key_shift"),
          ) {
            Icon(
              imageVector =
                if (shiftActive) Icons.Filled.KeyboardCapslock
                else Icons.Outlined.KeyboardCapslock,
              contentDescription = "Shift",
              tint =
                when {
                  uiStateShift == ShiftState.CAPS_LOCK -> Color.White
                  shiftActive -> Color(theme.accentColor)
                  else -> Color(theme.specialKeyTextColor)
                },
              modifier = Modifier.size(21.dp),
            )
          }

          QWERTY_ROW_3.forEach { key ->
            val isActive = pressedKeyId == key || hoveredLetterId == key
            AppleKeycap(
              label = displayLabel(key),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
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
            modifier = Modifier
              .weight(1.38f)
              .fillMaxHeight()
              .trackKeyBounds(KEY_BACKSPACE)
              .testTag("key_backspace"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Backspace,
              contentDescription = "Delete",
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Visual gesture trail overlay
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

      // Floating key popup bubble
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

      // Long-press accent selector bar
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

    // Bottom Action Row: [123] [Emoji / Globe] [Space (Trackpad)] [Return]
    BottomControlRow(
      leftLabel = "123",
      onLeftSwitch = {
        onHaptic()
        controller.setLayer(KeyboardLayer.SYMBOLS_123)
      },
      onEmojiClick = {
        onHaptic()
        controller.setLayer(KeyboardLayer.EMOJI)
      },
      onGlobeClick = onGlobeClick,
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
  onDigitTap: (String) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(38.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    NUMBER_ROW.forEach { digit ->
      var pressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .pointerInput(digit) {
            detectTapGestures(
              onPress = {
                pressed = true
                tryAwaitRelease()
                pressed = false
              },
              onTap = { onDigitTap(digit) },
            )
          }
          .testTag("key_num_$digit"),
      ) {
        AppleKeycap(
          label = digit,
          isSpecial = false,
          isPressed = pressed,
          theme = theme,
          fontSizeSp = 18f,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun SymbolsLayer(
  isExtended: Boolean,
  controller: GlideKeyController,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  onHaptic: () -> Unit,
  onGlobeClick: (() -> Unit)?,
) {
  val row1 = if (isExtended) SYMBOLS_EXT_ROW_1 else SYMBOLS_123_ROW_1
  val row2 = if (isExtended) SYMBOLS_EXT_ROW_2 else SYMBOLS_123_ROW_2
  val row3 = if (isExtended) SYMBOLS_EXT_ROW_3 else SYMBOLS_123_ROW_3

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SymbolKeyRow(keys = row1, theme = theme) { ch ->
      onHaptic()
      controller.onCharacterTap(ch, settings)
    }
    SymbolKeyRow(keys = row2, theme = theme) { ch ->
      onHaptic()
      controller.onCharacterTap(ch, settings)
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(46.dp),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      var modePressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.45f)
          .fillMaxHeight()
          .pointerInput(isExtended) {
            detectTapGestures(
              onPress = {
                modePressed = true
                tryAwaitRelease()
                modePressed = false
              },
              onTap = {
                onHaptic()
                controller.setLayer(
                  if (isExtended) KeyboardLayer.SYMBOLS_123 else KeyboardLayer.SYMBOLS_EXT
                )
              },
            )
          }
          .testTag("key_sym_toggle"),
      ) {
        AppleKeycap(
          label = if (isExtended) "123" else "#+=",
          isSpecial = true,
          isPressed = modePressed,
          theme = theme,
          fontSizeSp = 15f,
          modifier = Modifier.fillMaxSize(),
        )
      }

      row3.forEach { ch ->
        var pressed by remember { mutableStateOf(false) }
        Box(
          modifier = Modifier
            .weight(1.35f)
            .fillMaxHeight()
            .pointerInput(ch) {
              detectTapGestures(
                onPress = {
                  pressed = true
                  tryAwaitRelease()
                  pressed = false
                },
                onTap = {
                  onHaptic()
                  controller.onCharacterTap(ch, settings)
                },
              )
            },
        ) {
          AppleKeycap(
            label = ch,
            isSpecial = false,
            isPressed = pressed,
            theme = theme,
            fontSizeSp = 21f,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      var delPressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.45f)
          .fillMaxHeight()
          .pointerInput(Unit) {
            detectTapGestures(
              onPress = {
                delPressed = true
                tryAwaitRelease()
                delPressed = false
              },
              onTap = {
                onHaptic()
                controller.onBackspaceTap(settings)
              },
            )
          }
          .testTag("key_sym_backspace"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = delPressed,
          theme = theme,
          modifier = Modifier.fillMaxSize(),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Delete",
            tint = Color(theme.specialKeyTextColor),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    BottomControlRow(
      leftLabel = "ABC",
      onLeftSwitch = {
        onHaptic()
        controller.setLayer(KeyboardLayer.QWERTY)
      },
      onEmojiClick = {
        onHaptic()
        controller.setLayer(KeyboardLayer.EMOJI)
      },
      onGlobeClick = onGlobeClick,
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
  onTap: (String) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(46.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    keys.forEach { ch ->
      var pressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .pointerInput(ch) {
            detectTapGestures(
              onPress = {
                pressed = true
                tryAwaitRelease()
                pressed = false
              },
              onTap = { onTap(ch) },
            )
          },
      ) {
        AppleKeycap(
          label = ch,
          isSpecial = false,
          isPressed = pressed,
          theme = theme,
          fontSizeSp = 20f,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun BottomControlRow(
  leftLabel: String,
  onLeftSwitch: () -> Unit,
  onEmojiClick: () -> Unit,
  onGlobeClick: (() -> Unit)?,
  onSpaceTap: () -> Unit,
  onSpaceTrackpadStep: (Int) -> Unit,
  onEnterTap: () -> Unit,
  theme: KeyboardThemeSpec,
) {
  val density = LocalDensity.current
  val stepPx = with(density) { 14.dp.toPx() }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(46.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    // 123 / ABC switch
    var leftPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.35f)
        .fillMaxHeight()
        .pointerInput(leftLabel) {
          detectTapGestures(
            onPress = {
              leftPressed = true
              tryAwaitRelease()
              leftPressed = false
            },
            onTap = { onLeftSwitch() },
          )
        }
        .testTag("key_layer_switch"),
    ) {
      AppleKeycap(
        label = leftLabel,
        isSpecial = true,
        isPressed = leftPressed,
        theme = theme,
        fontSizeSp = 15f,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Emoji button (long-press or globe if IME)
    var emojiPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.1f)
        .fillMaxHeight()
        .pointerInput(onGlobeClick) {
          detectTapGestures(
            onPress = {
              emojiPressed = true
              tryAwaitRelease()
              emojiPressed = false
            },
            onTap = { onEmojiClick() },
            onLongPress = { onGlobeClick?.invoke() },
          )
        }
        .testTag("key_emoji"),
    ) {
      AppleKeycap(
        label = "",
        isSpecial = true,
        isPressed = emojiPressed,
        theme = theme,
        modifier = Modifier.fillMaxSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.EmojiEmotions,
          contentDescription = "Emoji",
          tint = Color(theme.specialKeyTextColor),
          modifier = Modifier.size(21.dp),
        )
      }
    }

    if (onGlobeClick != null) {
      var globePressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .weight(1.0f)
          .fillMaxHeight()
          .pointerInput(Unit) {
            detectTapGestures(
              onPress = {
                globePressed = true
                tryAwaitRelease()
                globePressed = false
              },
              onTap = { onGlobeClick() },
            )
          }
          .testTag("key_globe"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = globePressed,
          theme = theme,
          modifier = Modifier.fillMaxSize(),
        ) {
          Icon(
            imageVector = Icons.Outlined.Language,
            contentDescription = "Switch keyboard",
            tint = Color(theme.specialKeyTextColor),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    // Spacebar with trackpad horizontal cursor glide
    var spacePressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(if (onGlobeClick != null) 4.0f else 4.9f)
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
                  onSpaceTap()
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
                  onSpaceTrackpadStep(steps)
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
        modifier = Modifier.fillMaxSize(),
      ) {
        Text(
          text = "space",
          color = Color(theme.keyTextColor).copy(alpha = 0.55f),
          fontFamily = InterFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 14.sp,
        )
      }
    }

    // Return / Enter button
    var enterPressed by remember { mutableStateOf(false) }
    Box(
      modifier = Modifier
        .weight(1.75f)
        .fillMaxHeight()
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              enterPressed = true
              tryAwaitRelease()
              enterPressed = false
            },
            onTap = { onEnterTap() },
          )
        }
        .testTag("key_return"),
    ) {
      AppleKeycap(
        label = "",
        isSpecial = true,
        isPressed = enterPressed,
        isHighlighted = true,
        theme = theme,
        modifier = Modifier.fillMaxSize(),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
          contentDescription = "Return",
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
