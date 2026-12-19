// Feature: Main Apple iOS-style Jetpack Compose keyboard container, gesture typing grid, bottom control row, and adaptive one-handed/floating layouts.
package com.example.keyboard.ui

import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import com.example.keyboard.theme.WallpaperManagerHelper
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.hypot
import kotlin.math.roundToInt
import com.example.keyboard.audio.KeyClickKind
import com.example.keyboard.audio.KeyClickSoundPlayer
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.EmojiCategory
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
// Temporarily disabled while Translation feature is turned off:
// import com.example.keyboard.engine.MlKitTranslateBackend
import com.example.keyboard.engine.ShiftState
// import com.example.keyboard.engine.SupportedTranslationLanguages
import com.example.keyboard.engine.TranslateBackend
import com.example.keyboard.engine.TranslationLanguage
import com.example.keyboard.engine.TranslationResultState
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.rememberKeyboardFontFamily
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
        row2SidePaddingDp = 18,
        keyFontSizeSp = 22f,
      )
    KeyboardLanguage.ARABIC ->
      // Gboard Arabic mobile layout (11 / 11 / 11 + Backspace):
      // Row 1 (R->L): ج..ض | Row 2 (R->L): ط..ش | Row 3 (R->L): د..ذ
      LetterRowsSpec(
        row1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
        row2 = listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
        row3 = listOf("ذ", "ئ", "ء", "ؤ", "ر", "ى", "ة", "و", "ز", "ظ", "د"),
        hasShiftKey = false,
        row2SidePaddingDp = 0,
        keyFontSizeSp = 24f,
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
        row2SidePaddingDp = 18,
        keyFontSizeSp = 22f,
      )
  }
}

private val NUMBER_ROW = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

object GboardSymbolsLayout {
  val page1Row1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
  val page1Row2 = listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
  val page1Row3Latin = listOf("*", "\"", "'", ":", ";", "!", "?")
  val page1Row3Arabic = listOf("*", "\"", "'", ":", "؛", "!", "؟")

  val page2Row1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆")
  val page2Row2 = listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\")
  val page2Row3 = listOf("%", "©", "®", "™", "✓", "[", "]")
}

private val SYMBOL_ALTERNATES = mapOf(
  "1" to listOf("1", "١", "¹", "½", "⅓", "¼"),
  "2" to listOf("2", "٢", "²", "⅔"),
  "3" to listOf("3", "٣", "³", "¾"),
  "4" to listOf("4", "٤", "⁴"),
  "5" to listOf("5", "٥", "⁵"),
  "6" to listOf("6", "٦", "⁶"),
  "7" to listOf("7", "٧", "⁷"),
  "8" to listOf("8", "٨", "⁸"),
  "9" to listOf("9", "٩", "⁹"),
  "0" to listOf("0", "٠", "⁰", "ⁿ"),
  "$" to listOf("$", "€", "£", "¥", "¢", "ريال"),
  "-" to listOf("-", "–", "—", "•"),
  "+" to listOf("+", "±"),
  "(" to listOf("(", "<", "{", "["),
  ")" to listOf(")", ">", "}", "]"),
  "{" to listOf("{", "<"),
  "}" to listOf("}", ">"),
  "[" to listOf("[", "<"),
  "]" to listOf("]", ">"),
  "\"" to listOf("\"", "«", "»", "“", "”"),
  "'" to listOf("'", "`", "‘", "’"),
  "=" to listOf("=", "≠", "≈", "∞"),
  "?" to listOf("?", "¿", "؟"),
  "؟" to listOf("؟", "?", "¿"),
  "!" to listOf("!", "¡"),
  "%" to listOf("%", "‰"),
  "*" to listOf("*", "†", "‡", "★"),
)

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
  "د" to listOf("د", "ذ"),
  "ذ" to listOf("ذ", "د"),
  "و" to listOf("و", "ؤ"),
  "ي" to listOf("ي", "ى", "ئ"),
  "ه" to listOf("ه", "ة"),
  "ت" to listOf("ت", "ة"),
  "ط" to listOf("ط", "ظ"),
  "ك" to listOf("ك", "گ"),
  "ف" to listOf("ف", "ڤ"),
  "ج" to listOf("ج", "چ"),
  "ء" to listOf("ء", "أ", "إ", "ؤ", "ئ"),
  "ض" to listOf("ض", "َ", "ُ", "ِ", "ّ", "ْ"),
)

internal fun resolveLetterAlternates(keyChar: String, uppercase: Boolean): List<String> {
  val raw = ACCENT_ALTERNATES[keyChar].orEmpty()
  if (raw.isEmpty()) return emptyList()
  val formatted = if (uppercase) raw.map { it.uppercase() } else raw
  val displayedBase = if (uppercase) keyChar.uppercase() else keyChar
  return formatted.filter { candidate ->
    !candidate.equals(keyChar, ignoreCase = true) && candidate != displayedBase
  }.distinct()
}

internal fun resolveSymbolAlternates(symbol: String): List<String> {
  val raw = SYMBOL_ALTERNATES[symbol].orEmpty()
  if (raw.isEmpty()) return emptyList()
  return raw.filter { it != symbol }.distinct()
}

internal fun shouldCancelHoldForMovement(
  startX: Float,
  startY: Float,
  currX: Float,
  currY: Float,
  startKeyId: String,
  hoveredKeyId: String?,
  cancelRadiusPx: Float,
  crossKeyRadiusPx: Float,
): Boolean {
  val dist = hypot(currX - startX, currY - startY)
  if (dist >= cancelRadiusPx) return true
  if (hoveredKeyId != null && hoveredKeyId != startKeyId && dist >= crossKeyRadiusPx) return true
  return false
}

internal data class TashkeelOption(
  val diacritic: String,
  val displayLabel: String,
)

internal const val TASHKEEL_DEFAULT_CHAR = "\u064B"
internal const val TASHKEEL_KEY_LABEL = "\u25CC\u064B"

internal val ARABIC_TASHKEEL_OPTIONS =
  listOf(
    TashkeelOption("\u0651", "\u25CC\u0651"),
    TashkeelOption("\u0652", "\u25CC\u0652"),
    TashkeelOption("\u064D", "\u25CC\u064D"),
    TashkeelOption("\u0650", "\u25CC\u0650"),
    TashkeelOption("\u064C", "\u25CC\u064C"),
    TashkeelOption("\u064F", "\u25CC\u064F"),
    TashkeelOption("\u064E", "\u25CC\u064E"),
    TashkeelOption(TASHKEEL_DEFAULT_CHAR, TASHKEEL_KEY_LABEL),
  )

internal data class LeftClusterWeights(
  val switchWeight: Float,
  val commaWeight: Float,
  val emojiWeight: Float,
  val globeWeight: Float,
)

internal fun computeLeftClusterWeights(
  showPunctuation: Boolean,
  showEmoji: Boolean,
  showGlobe: Boolean,
): LeftClusterWeights {
  if (showPunctuation) {
    return if (showEmoji) {
      LeftClusterWeights(switchWeight = 1.24f, commaWeight = 1.00f, emojiWeight = 1.14f, globeWeight = 0f)
    } else {
      LeftClusterWeights(switchWeight = 1.38f, commaWeight = 1.00f, emojiWeight = 0f, globeWeight = 0f)
    }
  }
  return when {
    showEmoji && showGlobe ->
      LeftClusterWeights(switchWeight = 1.22f, commaWeight = 0f, emojiWeight = 1.14f, globeWeight = 1.02f)
    showEmoji ->
      LeftClusterWeights(switchWeight = 1.20f, commaWeight = 0f, emojiWeight = 1.18f, globeWeight = 0f)
    showGlobe ->
      LeftClusterWeights(switchWeight = 1.38f, commaWeight = 0f, emojiWeight = 0f, globeWeight = 1.00f)
    else ->
      LeftClusterWeights(switchWeight = 1.00f, commaWeight = 0f, emojiWeight = 0f, globeWeight = 0f)
  }
}

internal data class BottomControlWeights(
  val leftSwitch: Float,
  val comma: Float,
  val emoji: Float,
  val globe: Float,
  val space: Float,
  val period: Float,
  val tashkeel: Float = 0f,
  val enter: Float,
) {
  fun totalWeight(
    showPunctuation: Boolean,
    showEmoji: Boolean,
    showGlobe: Boolean,
    showTashkeel: Boolean = false,
  ): Float {
    var sum = leftSwitch + space + enter
    if (showPunctuation) sum += comma + period
    if (showEmoji) sum += emoji
    if (showGlobe && !showPunctuation) sum += globe
    if (showTashkeel && !showPunctuation) sum += tashkeel
    return sum
  }

  fun spaceFraction(
    showPunctuation: Boolean,
    showEmoji: Boolean,
    showGlobe: Boolean,
    showTashkeel: Boolean = false,
  ): Float {
    val total = totalWeight(showPunctuation, showEmoji, showGlobe, showTashkeel).coerceAtLeast(1f)
    return space / total
  }
}

/**
 * Computes iOS-proportioned bottom row weights so Spacebar maximum width covers
 * the span from 'x' to 'n' inclusive (columns x, c, v, b, n, ~45%–51% of row width),
 * allocating the remaining width to flanking side function keys (123, return, emoji, globe).
 */
internal data class IosBottomRowGeometry(
  val unitKeyWidth: Float,
  val leftClusterWidth: Float,
  val spaceLeft: Float,
  val spaceWidth: Float,
  val spaceRight: Float,
  val rightClusterStart: Float,
  val rightClusterWidth: Float,
  val xLeftInRow3: Float,
  val nRightInRow3: Float,
  val maxSpaceWidth: Float,
  val isAtMaximumLimit: Boolean,
)

/**
 * Computes pixel-perfect iOS bottom control row geometry.
 * Always anchors onto the canonical 10-column iOS control grid (9.76u + 8 gaps)
 * so both Latin and Arabic bottom rows maintain consistent iOS control sizing.
 * When extraRightWeightUnits > 0 (e.g. Arabic Return + Tashkeel), Spacebar shifts
 * those exact units to the right cluster while keeping total width exact.
 */
internal fun computeIosBottomRowGeometry(
  totalWidthPx: Float,
  keyGapPx: Float,
  @Suppress("UNUSED_PARAMETER") isLatin: Boolean = true,
  extraItemsCount: Int = 0,
  extraLeftItems: Int = extraItemsCount,
  @Suppress("UNUSED_PARAMETER") extraRightItems: Int = 0,
  extraRightWeightUnits: Float = 0f,
): IosBottomRowGeometry {
  val controlGridGaps = 8
  val controlGridWeight = 9.76f
  val unitKeyWidth = ((totalWidthPx - (keyGapPx * controlGridGaps)).coerceAtLeast(0f)) / controlGridWeight
  val shiftWeight = 1.38f
  val xLeft = (shiftWeight + 1.0f) * unitKeyWidth + (2f * keyGapPx)
  val maxSpaceWidth = 5.0f * unitKeyWidth + (4f * keyGapPx)
  val nRight = xLeft + maxSpaceWidth

  val extraSlot = unitKeyWidth + keyGapPx
  val rightBoostPx = extraRightWeightUnits.coerceAtLeast(0f) * unitKeyWidth
  val shrinkAmount = extraItemsCount * extraSlot + rightBoostPx
  val spaceWidth = (maxSpaceWidth - shrinkAmount).coerceAtLeast(2.5f * unitKeyWidth + keyGapPx)

  val baseLeftCluster = (shiftWeight + 1.0f) * unitKeyWidth + keyGapPx
  val leftClusterWidth = (baseLeftCluster + (extraLeftItems * extraSlot)).coerceAtLeast(0f)

  val spaceLeft = leftClusterWidth + keyGapPx
  val spaceRight = spaceLeft + spaceWidth
  val rightClusterStart = spaceRight + keyGapPx
  val rightClusterWidth = (totalWidthPx - leftClusterWidth - spaceWidth - (keyGapPx * 2f)).coerceAtLeast(0f)

  return IosBottomRowGeometry(
    unitKeyWidth = unitKeyWidth,
    leftClusterWidth = leftClusterWidth,
    spaceLeft = spaceLeft,
    spaceWidth = spaceWidth,
    spaceRight = spaceRight,
    rightClusterStart = rightClusterStart,
    rightClusterWidth = rightClusterWidth,
    xLeftInRow3 = xLeft,
    nRightInRow3 = nRight,
    maxSpaceWidth = maxSpaceWidth,
    isAtMaximumLimit = extraItemsCount == 0 && extraRightWeightUnits <= 0.001f,
  )
}

/**
 * Computes iOS-proportioned bottom row weights so Spacebar maximum width covers
 * the span from 'x' to 'n' inclusive (columns x, c, v, b, n, ~45%–51% of row width)
 * at maximum limit, and shrinks cleanly when additional side items or Tashkeel + enlarged
 * Arabic Enter are active.
 */
internal fun computeBottomControlWeights(
  showPunctuation: Boolean,
  showEmoji: Boolean,
  showGlobe: Boolean,
  showTashkeel: Boolean = false,
): BottomControlWeights {
  val maxSpaceWeight = 5.00f
  if (showPunctuation) {
    val leftWeights = computeLeftClusterWeights(showPunctuation = true, showEmoji = showEmoji, showGlobe = false)
    val emoji = if (showEmoji) leftWeights.emojiWeight else 0f
    val spaceWeight = if (showEmoji) 4.00f else maxSpaceWeight
    val enterWeight = if (showEmoji) 1.70f else 2.38f
    return BottomControlWeights(
      leftSwitch = leftWeights.switchWeight,
      comma = leftWeights.commaWeight,
      emoji = emoji,
      globe = 0f,
      space = spaceWeight,
      period = 1.00f,
      tashkeel = 0f,
      enter = enterWeight,
    )
  }

  val globeVisible = showGlobe
  val leftWeights = computeLeftClusterWeights(showPunctuation = false, showEmoji = showEmoji, showGlobe = globeVisible)
  val tashkeelWeight = if (showTashkeel) 1.00f else 0f
  val spaceBoostShift = if (showTashkeel) 0.85f else 0f
  val enterWeight = if (showTashkeel) 2.30f else 2.45f

  return when {
    showEmoji && globeVisible ->
      BottomControlWeights(
        leftSwitch = leftWeights.switchWeight,
        comma = 0f,
        emoji = leftWeights.emojiWeight,
        globe = leftWeights.globeWeight,
        space = 4.00f - spaceBoostShift,
        period = 0f,
        tashkeel = tashkeelWeight,
        enter = enterWeight,
      )
    showEmoji ->
      BottomControlWeights(
        leftSwitch = leftWeights.switchWeight,
        comma = 0f,
        emoji = leftWeights.emojiWeight,
        globe = 0f,
        space = maxSpaceWeight - spaceBoostShift,
        period = 0f,
        tashkeel = tashkeelWeight,
        enter = enterWeight,
      )
    globeVisible ->
      BottomControlWeights(
        leftSwitch = leftWeights.switchWeight,
        comma = 0f,
        emoji = 0f,
        globe = leftWeights.globeWeight,
        space = maxSpaceWeight - spaceBoostShift,
        period = 0f,
        tashkeel = tashkeelWeight,
        enter = enterWeight,
      )
    else ->
      BottomControlWeights(
        leftSwitch = 2.45f,
        comma = 0f,
        emoji = 0f,
        globe = 0f,
        space = maxSpaceWeight - spaceBoostShift,
        period = 0f,
        tashkeel = tashkeelWeight,
        enter = enterWeight,
      )
  }
}

private const val KEY_SHIFT = "__shift__"
private const val KEY_BACKSPACE = "__backspace__"
private const val KEY_SYM_MODE = "__sym_mode__"

private const val CTRL_LEFT_SWITCH = "__ctrl_left__"
private const val CTRL_COMMA = "__ctrl_comma__"
private const val CTRL_EMOJI = "__ctrl_emoji__"
private const val CTRL_GLOBE = "__ctrl_globe__"
private const val CTRL_SPACE = "__ctrl_space__"
private const val CTRL_PERIOD = "__ctrl_period__"
private const val CTRL_TASHKEEL = "__ctrl_tashkeel__"
private const val CTRL_ENTER = "__ctrl_enter__"

private enum class KeyboardVisualSurface {
  MAIN_TYPING,
  EMOJI_GRID,
  NUMBER_PAD,
  CLIPBOARD,
  TRANSLATE_PICKER,
}

private enum class HeaderStripMode {
  SUGGESTIONS,
  EMOJI_SEARCH,
  TRANSLATE,
  HIDDEN,
}

@Composable
fun AppleStyleKeyboard(
  controller: GlideKeyController,
  settings: KeyboardSettings,
  isSystemDark: Boolean,
  clipboardSnippets: List<ClipboardSnippet> = emptyList(),
  quickPasteText: String? = null,
  inlineAutofillViews: List<View> = emptyList(),
  onCycleLanguage: ((Int) -> Unit)? = null,
  onGlobeLongPress: (() -> Unit)? = null,
  onSwitchSystemKeyboard: (() -> Unit)? = null,
  onRecordRecentEmoji: ((String) -> Unit)? = null,
  onPasteClipboardSnippet: ((String) -> Unit)? = null,
  onDismissQuickPaste: (() -> Unit)? = null,
  onTogglePinSnippet: ((String) -> Unit)? = null,
  onDeleteClipboardSnippet: ((String) -> Unit)? = null,
  onClearUnpinnedClipboard: (() -> Unit)? = null,
  onSyncSystemClipboard: (() -> Unit)? = null,
  onToggleClipboardEnabled: ((Boolean) -> Unit)? = null,
  onOpenAppSettings: (() -> Unit)? = null,
  onTriggerVoiceTyping: (() -> Unit)? = null,
  onSetOneHandedMode: ((OneHandedMode) -> Unit)? = null,
  onSetOneHandedWidthFraction: ((Float) -> Unit)? = null,
  onSetOneHandedHeightScale: ((Float) -> Unit)? = null,
  onSetOneHandedVerticalOffsetDp: ((Float) -> Unit)? = null,
  onSetFloatingPosition: ((Float, Float) -> Unit)? = null,
  onFloatingBoundsChanged: ((android.graphics.Rect?) -> Unit)? = null,
  onSetTranslateLanguages: ((String, String) -> Unit)? = null,
  translateBackend: TranslateBackend? = null,
  bottomInsetsModifier: Modifier = Modifier,
  floatingTopInsetsModifier: Modifier = Modifier,
  modifier: Modifier = Modifier,
) {
  val uiState by controller.uiState.collectAsState()
  val cancelToken by controller.gestureCancelToken.collectAsState()
  val activeLanguage = remember(settings.activeLanguageCode) {
    KeyboardLanguage.fromCode(settings.activeLanguageCode)
  }

  var isStripToolsExpanded by rememberSaveable { mutableStateOf(false) }
  var isEmojiSearching by rememberSaveable { mutableStateOf(false) }
  var emojiSearchQuery by rememberSaveable { mutableStateOf("") }
  var emojiSearchLayer by remember { mutableStateOf(KeyboardLayer.QWERTY) }
  var emojiSearchShift by remember { mutableStateOf(ShiftState.OFF) }
  var isTranslatingMode by rememberSaveable { mutableStateOf(false) }
  var translateInputText by rememberSaveable { mutableStateOf("") }
  var translatePickerTarget by remember { mutableStateOf(TranslatePickerTarget.NONE) }
  var localTranslateSource by remember(settings.translateSourceLangCode) {
    mutableStateOf(settings.translateSourceLangCode)
  }
  var localTranslateTarget by remember(settings.translateTargetLangCode) {
    mutableStateOf(settings.translateTargetLangCode)
  }
  var translateResultState by remember {
    mutableStateOf<TranslationResultState>(TranslationResultState.Idle)
  }
  var liveTranslatedText by remember { mutableStateOf("") }
  var liveTranslatedLength by remember { mutableIntStateOf(0) }
  var downloadedTranslateModels by remember { mutableStateOf<Set<String>>(emptySet()) }
  var lastDetectedSourceCode by remember { mutableStateOf("en") }
  var translateRetryNonce by remember { mutableIntStateOf(0) }
  var ownedTranslateBackend by remember { mutableStateOf<TranslateBackend?>(null) }
  var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
  val translateScope = rememberCoroutineScope()
  val syncLiveTranslationToTarget: (String) -> Unit = { nextText ->
    if (nextText != liveTranslatedText) {
      controller.replaceLiveTranslation(liveTranslatedLength, nextText)
      liveTranslatedText = nextText
      liveTranslatedLength = nextText.length
    }
  }
  val finalizeLiveTranslation: () -> Unit = {
    liveTranslatedText = ""
    liveTranslatedLength = 0
    translateInputText = ""
    translateResultState = TranslationResultState.Idle
    controller.syncAutoCapitalization(settings)
  }
  DisposableEffect(Unit) {
    onDispose {
      activeDownloadJob?.cancel()
      activeDownloadJob = null
      ownedTranslateBackend?.close()
    }
  }
  var selectedEmojiCategory by remember {
    mutableStateOf(
      if (settings.recentEmojis.isNotEmpty()) EmojiCategory.RECENT else EmojiCategory.SMILEYS
    )
  }
  val emojiGridState = rememberLazyGridState()
  var localOneHandedMode by remember(settings.oneHandedMode) { mutableStateOf(settings.oneHandedMode) }
  var localOneHandedWidth by remember(settings.oneHandedWidthFraction) {
    mutableFloatStateOf(
      settings.oneHandedWidthFraction.coerceIn(
        KeyboardSettings.ONE_HANDED_WIDTH_MIN,
        KeyboardSettings.ONE_HANDED_WIDTH_MAX,
      )
    )
  }
  var localOneHandedHeightScale by remember(settings.oneHandedHeightScale) {
    mutableFloatStateOf(
      settings.oneHandedHeightScale.coerceIn(
        KeyboardSettings.ONE_HANDED_HEIGHT_MIN,
        KeyboardSettings.ONE_HANDED_HEIGHT_MAX,
      )
    )
  }
  var localOneHandedVerticalOffsetDp by remember(settings.oneHandedVerticalOffsetDp) {
    mutableFloatStateOf(
      settings.oneHandedVerticalOffsetDp.coerceIn(0f, KeyboardSettings.ONE_HANDED_VERTICAL_OFFSET_MAX_DP)
    )
  }
  var localFloatingXFraction by remember(settings.floatingOffsetXFraction) {
    mutableFloatStateOf(settings.floatingOffsetXFraction.coerceIn(0f, 1f))
  }
  var localFloatingYDp by remember(settings.floatingOffsetYDp) {
    mutableFloatStateOf(
      settings.floatingOffsetYDp.coerceIn(0f, KeyboardSettings.FLOATING_OFFSET_Y_MAX_DP)
    )
  }
  var isDraggingFloating by remember { mutableStateOf(false) }
  var isResizingOneHanded by remember { mutableStateOf(false) }
  var isResizingFloating by remember { mutableStateOf(false) }
  var isOneHandedResizeActive by rememberSaveable { mutableStateOf(false) }
  var isFloatingResizeActive by rememberSaveable { mutableStateOf(false) }
  var floatingInteractionTick by remember { mutableIntStateOf(0) }
  var dockDropRect by remember { mutableStateOf<Rect?>(null) }
  var isOverDockBubble by remember { mutableStateOf(false) }
  var dockedMoveAccumDxPx by remember { mutableFloatStateOf(0f) }
  var resizeStartWidth by remember { mutableFloatStateOf(settings.oneHandedWidthFraction) }
  var resizeStartHeight by remember { mutableFloatStateOf(settings.oneHandedHeightScale) }
  var resizeStartFloatingX by remember { mutableFloatStateOf(settings.floatingOffsetXFraction) }
  var resizeStartOffsetY by remember { mutableFloatStateOf(0f) }
  var moveStartOffsetY by remember { mutableFloatStateOf(0f) }
  var lastMoveTotalDxPx by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(activeLanguage) {
    controller.syncLanguage(activeLanguage, settings)
    if (!activeLanguage.hasShiftCase) {
      emojiSearchShift = ShiftState.OFF
    }
  }

  LaunchedEffect(uiState.layer) {
    if (uiState.layer == KeyboardLayer.CLIPBOARD) {
      isStripToolsExpanded = false
      if (isTranslatingMode) {
        finalizeLiveTranslation()
        isTranslatingMode = false
        translatePickerTarget = TranslatePickerTarget.NONE
      }
      onSyncSystemClipboard?.invoke()
    }
    if (uiState.layer == KeyboardLayer.EMOJI || uiState.layer == KeyboardLayer.NUMBER_PAD) {
      if (isTranslatingMode) {
        finalizeLiveTranslation()
        isTranslatingMode = false
        translatePickerTarget = TranslatePickerTarget.NONE
      }
    }
    if (uiState.layer != KeyboardLayer.EMOJI) {
      isEmojiSearching = false
      emojiSearchQuery = ""
      emojiSearchLayer = KeyboardLayer.QWERTY
      emojiSearchShift = ShiftState.OFF
    }
  }

  // Temporarily disabled while ML Kit translation dependencies are commented out:
  /*
  LaunchedEffect(isTranslatingMode, translateBackend) {
    if (isTranslatingMode) {
      val backend =
        translateBackend ?: ownedTranslateBackend ?: MlKitTranslateBackend().also {
          ownedTranslateBackend = it
        }
      downloadedTranslateModels = backend.getDownloadedLanguageCodes()
    } else {
      activeDownloadJob?.cancel()
      activeDownloadJob = null
      translatePickerTarget = TranslatePickerTarget.NONE
      translateResultState = TranslationResultState.Idle
    }
  }

  LaunchedEffect(
    isTranslatingMode,
    translateInputText,
    localTranslateSource,
    localTranslateTarget,
    downloadedTranslateModels,
    translateRetryNonce,
    translateBackend,
  ) {
    if (!isTranslatingMode) return@LaunchedEffect
    val trimmed = translateInputText.trim()
    if (trimmed.isEmpty()) {
      // Immediately delete live translated text from the target field when draft is cleared
      if (liveTranslatedLength > 0) {
        syncLiveTranslationToTarget("")
      }
      if (activeDownloadJob?.isActive != true) {
        translateResultState = TranslationResultState.Idle
      }
      return@LaunchedEffect
    }
    val backend = translateBackend ?: ownedTranslateBackend ?: return@LaunchedEffect
    delay(260L)
    val resolvedSource =
      if (localTranslateSource == TranslationLanguage.AUTO_CODE) {
        val detected = backend.identifyLanguage(trimmed)
        if (detected != null) {
          lastDetectedSourceCode = detected
          detected
        } else {
          lastDetectedSourceCode
        }
      } else {
        lastDetectedSourceCode = localTranslateSource
        localTranslateSource
      }
    if (resolvedSource == localTranslateTarget) {
      syncLiveTranslationToTarget(trimmed)
      translateResultState = TranslationResultState.Ready(trimmed, resolvedSource)
      return@LaunchedEffect
    }
    val missing = buildList {
      if (resolvedSource !in downloadedTranslateModels) add(resolvedSource)
      if (localTranslateTarget !in downloadedTranslateModels) add(localTranslateTarget)
    }
    if (missing.isNotEmpty()) {
      if (activeDownloadJob?.isActive == true) return@LaunchedEffect
      val label = SupportedTranslationLanguages.displayName(missing.first())
      val packSize = SupportedTranslationLanguages.totalPackSizeLabel(missing)
      translateResultState = TranslationResultState.ModelMissing(missing, label, packSize)
      return@LaunchedEffect
    }
    translateResultState = TranslationResultState.Translating
    val result = backend.translate(trimmed, resolvedSource, localTranslateTarget)
    translateResultState = result.fold(
      onSuccess = { translated ->
        syncLiveTranslationToTarget(translated)
        TranslationResultState.Ready(translated, resolvedSource)
      },
      onFailure = { error -> TranslationResultState.Error(error.message ?: "Translation failed") },
    )
  }
  */

  val context = LocalContext.current
  val baseTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = isSystemDark)

  val wallpaperBitmap = remember(settings.wallpaperImagePath, settings.useWallpaperBackground) {
    if (settings.useWallpaperBackground) {
      val path =
        settings.wallpaperImagePath
          ?: WallpaperManagerHelper.tryDetectAndCacheSystemWallpaper(context)
      if (path != null) {
        WallpaperManagerHelper.loadBitmap(path)?.asImageBitmap()
      } else {
        null
      }
    } else {
      null
    }
  }

  val hasWallpaper = wallpaperBitmap != null
  val theme =
    if (hasWallpaper) {
      baseTheme.copy(
        showKeyBorder = true,
        keyBorderColor =
          if (baseTheme.showKeyBorder) baseTheme.keyBorderColor
          else (if (baseTheme.isDark) 0x33FFFFFF else 0x22000000),
        showKeyShadow = true,
      )
    } else {
      baseTheme
    }

  val keyboardFontFamily = rememberKeyboardFontFamily(settings)
  val soundPlayer = remember(context) { KeyClickSoundPlayer.getInstance(context) }
  val currentSettings by rememberUpdatedState(settings)
  val view = LocalView.current
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

  val isOneHanded = localOneHandedMode != OneHandedMode.OFF
  val isFloating = localOneHandedMode == OneHandedMode.FLOATING
  val oneHandedHeightMult =
    if (isOneHanded) {
      localOneHandedHeightScale.coerceIn(
        KeyboardSettings.ONE_HANDED_HEIGHT_MIN,
        KeyboardSettings.ONE_HANDED_HEIGHT_MAX,
      )
    } else {
      1.0f
    }
  val heightScale = (settings.keyboardHeightScale.coerceIn(0.75f, 1.35f) * oneHandedHeightMult).coerceIn(0.65f, 1.65f)
  val padDp = settings.keyPaddingDp.coerceIn(2f, 12f)
  val vGapDp = settings.rowSpacingDp.coerceIn(3f, 16f)

  val keyHeight = ((if (isLandscape) 32f else 46f) * heightScale).dp
  val keyGap = if (isOneHanded) minOf(padDp, 4f).dp else padDp.dp
  val rowGap = if (isLandscape) (vGapDp * 0.65f).coerceAtLeast(2.5f).dp else vGapDp.dp
  val stripHeight = ((if (isLandscape) 30f else 40f) * (1f + (heightScale - 1f) * 0.45f)).dp
  val numRowHeight = ((if (isLandscape) 28f else 38f) * heightScale).dp

  val extraNumRowHeight = if (settings.showNumberRow) numRowHeight + rowGap else 0.dp
  val mainLayerHeight =
    keyHeight * 4 + rowGap * 3 + 10.dp + extraNumRowHeight + (if (settings.showSuggestionStrip) stripHeight else 4.dp)

  val transparency = settings.keyboardTransparency
  val effectiveAlpha =
    if (hasWallpaper) {
      val effectiveTrans = if (transparency <= 0.01f) 0.38f else transparency
      (1f - effectiveTrans * 0.75f).coerceIn(0.18f, 0.75f)
    } else {
      (1f - transparency * 0.90f).coerceIn(0.15f, 1f)
    }
  val widthSpan = KeyboardSettings.ONE_HANDED_WIDTH_MAX - KeyboardSettings.ONE_HANDED_WIDTH_MIN
  val oneHandedCharFactor =
    if (isOneHanded) {
      (0.84f + 0.16f * ((localOneHandedWidth - KeyboardSettings.ONE_HANDED_WIDTH_MIN) / widthSpan))
        .coerceIn(0.84f, 1.0f)
    } else {
      1.0f
    }
  val charScale = (settings.characterSizeScale * oneHandedCharFactor).coerceIn(0.70f, 1.35f)

  fun dismissResizeOverlays() {
    if (isResizingOneHanded || isResizingFloating || isDraggingFloating) return
    if (isOneHandedResizeActive) isOneHandedResizeActive = false
    if (isFloatingResizeActive) isFloatingResizeActive = false
  }

  fun performTapFeedback(
    soundKind: KeyClickKind = KeyClickKind.STANDARD,
    playSound: Boolean = true,
    isRepeat: Boolean = false,
    triggerHaptic: Boolean = true,
    dismissResize: Boolean = true,
  ) {
    if (dismissResize) {
      dismissResizeOverlays()
    }
    val active = currentSettings
    if (triggerHaptic && active.hapticFeedbackEnabled) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val hapticConstant =
          if (soundKind == KeyClickKind.STANDARD) HapticFeedbackConstants.CONFIRM
          else HapticFeedbackConstants.KEYBOARD_TAP
        view.performHapticFeedback(hapticConstant)
      } else {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
      }
    }
    if (playSound && active.soundFeedbackEnabled) {
      soundPlayer.play(
        kind = soundKind,
        volume = active.soundFeedbackVolume,
        isRepeat = isRepeat,
      )
    }
  }

  val sideMargin = settings.sideMarginDp.coerceIn(0f, 24f).dp
  val bottomMargin =
    if (isLandscape) (settings.bottomMarginDp.coerceIn(0f, 28f) * 0.65f).dp
    else settings.bottomMarginDp.coerceIn(0f, 28f).dp

  val visualSurface =
    when {
      isTranslatingMode && translatePickerTarget != TranslatePickerTarget.NONE ->
        KeyboardVisualSurface.TRANSLATE_PICKER
      uiState.layer == KeyboardLayer.EMOJI ->
        if (isEmojiSearching) KeyboardVisualSurface.MAIN_TYPING
        else KeyboardVisualSurface.EMOJI_GRID
      uiState.layer == KeyboardLayer.NUMBER_PAD -> KeyboardVisualSurface.NUMBER_PAD
      uiState.layer == KeyboardLayer.CLIPBOARD -> KeyboardVisualSurface.CLIPBOARD
      else -> KeyboardVisualSurface.MAIN_TYPING
    }

  var settledVisualSurface by remember { mutableStateOf(visualSurface) }
  LaunchedEffect(visualSurface) {
    settledVisualSurface = visualSurface
  }

  val setOneHandedModeState: (OneHandedMode) -> Unit = { next ->
    localOneHandedMode = next
    if (next != OneHandedMode.LEFT && next != OneHandedMode.RIGHT) {
      isOneHandedResizeActive = false
    }
    if (next != OneHandedMode.FLOATING) {
      isFloatingResizeActive = false
      isDraggingFloating = false
      isOverDockBubble = false
      dockDropRect = null
    }
    onSetOneHandedMode?.invoke(next)
  }

  val setOneHandedWidthState: (Float, Boolean) -> Unit = { nextFraction, persist ->
    val clamped =
      nextFraction.coerceIn(
        KeyboardSettings.ONE_HANDED_WIDTH_MIN,
        KeyboardSettings.ONE_HANDED_WIDTH_MAX,
      )
    localOneHandedWidth = clamped
    if (persist) {
      onSetOneHandedWidthFraction?.invoke(clamped)
    }
  }

  val setOneHandedHeightState: (Float, Boolean) -> Unit = { nextScale, persist ->
    val clamped =
      nextScale.coerceIn(
        KeyboardSettings.ONE_HANDED_HEIGHT_MIN,
        KeyboardSettings.ONE_HANDED_HEIGHT_MAX,
      )
    localOneHandedHeightScale = clamped
    if (persist) {
      onSetOneHandedHeightScale?.invoke(clamped)
    }
  }

  val setOneHandedVerticalOffsetState: (Float, Boolean) -> Unit = { nextDp, persist ->
    val clamped = nextDp.coerceIn(0f, KeyboardSettings.ONE_HANDED_VERTICAL_OFFSET_MAX_DP)
    localOneHandedVerticalOffsetDp = clamped
    if (persist) {
      onSetOneHandedVerticalOffsetDp?.invoke(clamped)
    }
  }

  val toggleOneHandedFromToolbar: () -> Unit = {
    performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
    val next =
      if (localOneHandedMode == OneHandedMode.OFF) OneHandedMode.RIGHT
      else OneHandedMode.OFF
    setOneHandedModeState(next)
  }

  val density = LocalDensity.current
  val topCurveActive = !isFloating && settings.keyboardTopCurveEnabled
  val topCurveRadiusDp = if (topCurveActive) 24.dp else 0.dp
  val trayOuterShape =
    RoundedCornerShape(
      topStart = topCurveRadiusDp,
      topEnd = topCurveRadiusDp,
      bottomStart = 0.dp,
      bottomEnd = 0.dp,
    )
  val stripHorizontalInset = if (topCurveActive) 10.dp else 6.dp

  LaunchedEffect(isFloating) {
    if (!isFloating) {
      onFloatingBoundsChanged?.invoke(null)
    }
  }

  LaunchedEffect(
    isFloating,
    isFloatingResizeActive,
    isDraggingFloating,
    isResizingFloating,
    floatingInteractionTick,
  ) {
    if (isFloating && isFloatingResizeActive && !isDraggingFloating && !isResizingFloating) {
      delay(3_000L)
      isFloatingResizeActive = false
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      onFloatingBoundsChanged?.invoke(null)
    }
  }

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalKeyboardFontFamily provides keyboardFontFamily,
  ) {
    Box(modifier = if (isFloating) modifier.fillMaxSize() else modifier.fillMaxWidth()) {
      if (!isFloating) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .then(if (topCurveActive) Modifier.clip(trayOuterShape) else Modifier)
        ) {
          if (wallpaperBitmap != null) {
            // Blurred wallpaper background layer aligned to bottom of screen
            Box(
              modifier = Modifier
                .matchParentSize()
                .clipToBounds()
                .blur(settings.wallpaperBlurRadiusDp.dp)
            ) {
              Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.BottomCenter,
                modifier = Modifier.fillMaxSize(),
              )
            }
            if (settings.wallpaperDimAmount > 0.01f) {
              Box(
                modifier = Modifier
                  .matchParentSize()
                  .background(Color.Black.copy(alpha = settings.wallpaperDimAmount))
              )
            }
          }
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color(theme.backgroundColor).copy(alpha = effectiveAlpha),
                    Color(theme.backgroundSecondaryColor).copy(alpha = effectiveAlpha),
                  )
                )
              )
          )
        }
        if (topCurveActive) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .clip(trayOuterShape)
              .zIndex(2f)
              .drawBehind {
                val r = topCurveRadiusDp.toPx().coerceAtMost(size.width * 0.45f)
                val strokeW = 0.5.dp.toPx()
                val inset = strokeW * 0.5f + 0.1.dp.toPx()
                if (size.width <= strokeW * 2f || size.height <= strokeW * 2f || r <= inset + 1f) {
                  return@drawBehind
                }
                val topAlpha = if (theme.isDark) 0.24f else 0.52f
                val cornerAlpha = if (theme.isDark) 0.14f else 0.30f
                val path = Path().apply {
                  arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                      left = inset,
                      top = inset,
                      right = 2f * r - inset,
                      bottom = 2f * r - inset,
                    ),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = true,
                  )
                  lineTo(size.width - r, inset)
                  arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                      left = size.width - 2f * r + inset,
                      top = inset,
                      right = size.width - inset,
                      bottom = 2f * r - inset,
                    ),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                  )
                }
                val rimBrush = Brush.verticalGradient(
                  0f to Color.White.copy(alpha = topAlpha),
                  0.55f to Color.White.copy(alpha = cornerAlpha),
                  1f to Color.Transparent,
                  startY = inset,
                  endY = r,
                )
                drawPath(
                  path = path,
                  brush = rimBrush,
                  style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
              }
          )
        }
      }

      val dockedVerticalOffsetDp =
        if (isOneHanded && !isFloating) localOneHandedVerticalOffsetDp.dp else 0.dp
      val arenaTopPadding =
        when {
          isOneHanded && !isFloating && isOneHandedResizeActive ->
            if (topCurveActive) 8.dp else 4.dp
          topCurveActive -> 4.dp
          else -> 0.dp
        }
      val arenaModifier =
        if (isFloating) {
          Modifier
            .fillMaxSize()
            .then(floatingTopInsetsModifier)
            .then(bottomInsetsModifier)
            .padding(
              start = sideMargin,
              end = sideMargin,
              top = 8.dp,
              bottom = bottomMargin,
            )
        } else {
          Modifier
            .fillMaxWidth()
            .then(bottomInsetsModifier)
            .padding(
              start = sideMargin,
              end = sideMargin,
              top = arenaTopPadding,
              bottom = bottomMargin + dockedVerticalOffsetDp,
            )
        }

      BoxWithConstraints(modifier = arenaModifier) {
        val targetWidthFraction =
          if (localOneHandedMode == OneHandedMode.OFF) 1f
          else localOneHandedWidth.coerceIn(
            KeyboardSettings.ONE_HANDED_WIDTH_MIN,
            KeyboardSettings.ONE_HANDED_WIDTH_MAX,
          )
        val rawKeyboardWidth =
          if (isLandscape && localOneHandedMode == OneHandedMode.OFF) {
            // Compact centered iOS-style landscape keyboard width with balanced breathing room.
            minOf(maxWidth * 0.78f, 640.dp).coerceAtLeast(minOf(maxWidth, 420.dp))
          } else {
            (maxWidth * targetWidthFraction).coerceAtLeast(180.dp.coerceAtMost(maxWidth))
          }
        val animatedKeyboardWidth by animateDpAsState(
          targetValue = rawKeyboardWidth,
          animationSpec =
            if (isResizingOneHanded || isResizingFloating) snap()
            else spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
          label = "one_handed_keyboard_width",
        )

        // Normalized docked side fraction (0f = Left, 1f = Right):
        // - LEFT <-> RIGHT slides smoothly across with spring physics.
        // - Restoring to OFF keeps the last side pinned so the keyboard expands from its side
        //   into the free screen area instead of jumping to center.
        // - Entering one-handed from OFF snaps immediately to the target side.
        var previousOneHandedMode by remember { mutableStateOf(localOneHandedMode) }
        val sideFraction = remember {
          Animatable(if (localOneHandedMode == OneHandedMode.LEFT) 0f else 1f)
        }
        LaunchedEffect(localOneHandedMode) {
          val prev = previousOneHandedMode
          previousOneHandedMode = localOneHandedMode
          when (localOneHandedMode) {
            OneHandedMode.LEFT -> {
              if (prev == OneHandedMode.RIGHT) {
                sideFraction.animateTo(
                  targetValue = 0f,
                  animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                )
              } else {
                sideFraction.snapTo(0f)
              }
            }
            OneHandedMode.RIGHT -> {
              if (prev == OneHandedMode.LEFT) {
                sideFraction.animateTo(
                  targetValue = 1f,
                  animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                )
              } else {
                sideFraction.snapTo(1f)
              }
            }
            OneHandedMode.OFF,
            OneHandedMode.FLOATING -> {
              // Keep last sideFraction so expansion back to OFF stays anchored to the keyboard's side.
            }
          }
        }

        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val cardWidthPx = with(density) { animatedKeyboardWidth.toPx() }
        val gutterWidth = (maxWidth - animatedKeyboardWidth).coerceAtLeast(0.dp)
        val gutterWidthPx = (maxWidthPx - cardWidthPx).coerceAtLeast(0f)
        var dockedHeightPx by remember { mutableIntStateOf(0) }

        if (
          (localOneHandedMode == OneHandedMode.LEFT || localOneHandedMode == OneHandedMode.RIGHT) &&
            gutterWidth >= 32.dp
        ) {
          OneHandedSideGutter(
            mode = localOneHandedMode,
            theme = theme,
            transparency = transparency,
            isResizeEditorOpen = isOneHandedResizeActive,
            onToggleSide = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
              val flipped =
                if (localOneHandedMode == OneHandedMode.LEFT) OneHandedMode.RIGHT
                else OneHandedMode.LEFT
              setOneHandedModeState(flipped)
            },
            onSwitchToFloating = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
              setOneHandedModeState(OneHandedMode.FLOATING)
            },
            onExitOneHanded = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
              setOneHandedModeState(OneHandedMode.OFF)
            },
            onToggleResizeEditor = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false, dismissResize = false)
              isOneHandedResizeActive = !isOneHandedResizeActive
            },
            modifier = Modifier
              .width(gutterWidth)
              .then(
                if (visualSurface == KeyboardVisualSurface.MAIN_TYPING) {
                  Modifier.height(mainLayerHeight)
                } else if (dockedHeightPx > 0) {
                  Modifier.height(with(density) { dockedHeightPx.toDp() })
                } else {
                  Modifier
                }
              )
              .align(Alignment.BottomStart)
              .offset {
                val sf = sideFraction.value
                val x = if (sf <= 0.5f) (cardWidthPx + gutterWidthPx * sf).roundToInt() else 0
                IntOffset(x, 0)
              }
              .graphicsLayer {
                alpha = (abs(sideFraction.value - 0.5f) * 2f).coerceIn(0f, 1f)
              },
          )
        }

        val floatingOuterPad = 6.dp
        val floatingOuterPadPx = with(density) { floatingOuterPad.toPx() }.roundToInt()
        val effectiveFloatingCardHeightPx =
          if (dockedHeightPx > 0) dockedHeightPx + floatingOuterPadPx * 2
          else with(density) { 290.dp.toPx() }.roundToInt()
        val maxYTravelPx = (maxHeightPx - effectiveFloatingCardHeightPx).coerceAtLeast(0f)
        val maxFloatingYTravelDp = with(density) { maxYTravelPx.toDp().value }
        val maxXTravelPx = (maxWidthPx - (cardWidthPx + floatingOuterPadPx * 2)).coerceAtLeast(1f)
        val floatingXPx =
          ((maxWidthPx - (cardWidthPx + floatingOuterPadPx * 2)).coerceAtLeast(0f) *
            localFloatingXFraction.coerceIn(0f, 1f))
            .roundToInt()
        val floatingYPx =
          with(density) {
            localFloatingYDp.coerceIn(0f, maxFloatingYTravelDp).dp.toPx()
          }.roundToInt()
        val floatingShape = RoundedCornerShape(20.dp)
        val floatingBgAlpha = effectiveAlpha.coerceAtLeast(0.84f)

        val baseKeyDp = if (isLandscape) 32f else 46f
        val baseStripDp = if (isLandscape) 30f else 40f
        val baseNumRowDp = if (isLandscape) 28f else 38f
        val baseHeightScale = settings.keyboardHeightScale.coerceIn(0.75f, 1.35f)
        val trueHeightPerScaleDp =
          baseHeightScale * (
            baseKeyDp * 4f +
              (if (settings.showNumberRow) baseNumRowDp else 0f) +
              (if (settings.showSuggestionStrip) baseStripDp * 0.45f else 0f)
            )
        val currentBaseHeightPx =
          with(density) { trueHeightPerScaleDp.dp.toPx() }.coerceAtLeast(120f)

        val handleResizerDelta: (ResizeEdge, Float, Float) -> Unit = { edge, totalDxPx, totalDyPx ->
          val maxYDp =
            if (isFloating) maxFloatingYTravelDp
            else KeyboardSettings.ONE_HANDED_VERTICAL_OFFSET_MAX_DP
          val result =
            computeAnchoredResizeDelta(
              edge = edge,
              dxPx = totalDxPx,
              dyPx = totalDyPx,
              currentWidthFraction = resizeStartWidth,
              currentHeightScale = resizeStartHeight,
              currentOffsetXFraction = resizeStartFloatingX,
              currentOffsetYDp = resizeStartOffsetY,
              containerWidthPx = maxWidthPx,
              baseHeightPx = currentBaseHeightPx,
              densityPxPerDp = density.density,
              isFloating = isFloating,
              maxOffsetYDp = maxYDp,
              baseHeightScale = baseHeightScale,
            )
          setOneHandedWidthState(result.widthFraction, false)
          setOneHandedHeightState(result.heightScale, false)
          if (isFloating) {
            localFloatingXFraction = result.offsetXFraction
            localFloatingYDp = result.offsetYDp
            floatingInteractionTick++
          } else {
            setOneHandedVerticalOffsetState(result.offsetYDp, false)
          }
        }

        val outerWrapperModifier =
          if (isFloating) {
            val touchPadPx =
              if (isFloatingResizeActive && !isDraggingFloating) {
                with(density) { 16.dp.toPx() }.roundToInt()
              } else {
                0
              }
            Modifier
              .width(animatedKeyboardWidth + floatingOuterPad * 2)
              .align(Alignment.BottomStart)
              .offset { IntOffset(floatingXPx, -floatingYPx) }
              .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                onFloatingBoundsChanged?.invoke(
                  android.graphics.Rect(
                    b.left.roundToInt() - touchPadPx,
                    b.top.roundToInt() - touchPadPx,
                    b.right.roundToInt() + touchPadPx,
                    b.bottom.roundToInt() + touchPadPx,
                  )
                )
              }
          } else if (localOneHandedMode == OneHandedMode.OFF) {
            Modifier
              .width(animatedKeyboardWidth)
              .align(Alignment.BottomCenter)
          } else {
            Modifier
              .width(animatedKeyboardWidth)
              .align(Alignment.BottomStart)
              .offset { IntOffset((gutterWidthPx * sideFraction.value).roundToInt(), 0) }
          }

        val cardSurfaceModifier =
          if (isFloating) {
            Modifier
              .fillMaxWidth()
              .onSizeChanged { dockedHeightPx = it.height }
              .shadow(
                elevation = 8.dp,
                shape = floatingShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (theme.isDark) 0.45f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (theme.isDark) 0.50f else 0.20f),
              )
              .background(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color(theme.backgroundColor).copy(alpha = floatingBgAlpha),
                    Color(theme.backgroundSecondaryColor).copy(alpha = floatingBgAlpha),
                  )
                ),
                shape = floatingShape,
              )
              .border(
                width = 0.5.dp,
                color =
                  if (theme.isDark) Color.White.copy(alpha = 0.14f)
                  else Color.Black.copy(alpha = 0.10f),
                shape = floatingShape,
              )
              .testTag("keyboard_floating_card")
          } else {
            Modifier
              .fillMaxWidth()
              .onSizeChanged { dockedHeightPx = it.height }
              .testTag("keyboard_docked_container")
          }

        val isDockedLeft = localOneHandedMode == OneHandedMode.LEFT
        val isDockedRight = localOneHandedMode == OneHandedMode.RIGHT
        val dockedFrameCornerRadius =
          if (isOneHanded && !isFloating) {
            if (topCurveActive) topCurveRadiusDp else 16.dp
          } else {
            topCurveRadiusDp
          }
        Column(modifier = outerWrapperModifier) {
          // Rendered synchronously above the keyboard card so resize/move never causes 1-frame HUD lag
          if (isOneHanded && !isFloating && isOneHandedResizeActive) {
            OneHandedEditOverlay(
              widthFraction = localOneHandedWidth,
              heightScale = localOneHandedHeightScale,
              theme = theme,
              transparency = transparency,
              onMoveStart = {
                moveStartOffsetY = localOneHandedVerticalOffsetDp
                dockedMoveAccumDxPx = 0f
                lastMoveTotalDxPx = 0f
              },
              onMoveDelta = { totalDxPx, totalDyPx ->
                val dyDp = with(density) { (-totalDyPx).toDp().value }
                setOneHandedVerticalOffsetState(moveStartOffsetY + dyDp, false)

                val stepDxPx = totalDxPx - lastMoveTotalDxPx
                lastMoveTotalDxPx = totalDxPx
                dockedMoveAccumDxPx += stepDxPx
                val flipThresholdPx = with(density) { 52.dp.toPx() }
                if (localOneHandedMode == OneHandedMode.LEFT && dockedMoveAccumDxPx > flipThresholdPx) {
                  dockedMoveAccumDxPx = 0f
                  setOneHandedModeState(OneHandedMode.RIGHT)
                  if (currentSettings.hapticFeedbackEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                  }
                } else if (localOneHandedMode == OneHandedMode.RIGHT && dockedMoveAccumDxPx < -flipThresholdPx) {
                  dockedMoveAccumDxPx = 0f
                  setOneHandedModeState(OneHandedMode.LEFT)
                  if (currentSettings.hapticFeedbackEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                  }
                }
              },
              onMoveEnd = {
                dockedMoveAccumDxPx = 0f
                lastMoveTotalDxPx = 0f
                onSetOneHandedVerticalOffsetDp?.invoke(localOneHandedVerticalOffsetDp)
              },
              onReset = {
                performTapFeedback(KeyClickKind.MODIFIER, playSound = false, dismissResize = false)
                setOneHandedWidthState(KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH, true)
                setOneHandedHeightState(KeyboardSettings.DEFAULT_ONE_HANDED_HEIGHT_SCALE, true)
                setOneHandedVerticalOffsetState(KeyboardSettings.DEFAULT_ONE_HANDED_VERTICAL_OFFSET_DP, true)
              },
              onDone = {
                performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                isOneHandedResizeActive = false
              },
              modifier = Modifier
                .fillMaxWidth()
                .zIndex(8f),
            )
            Spacer(modifier = Modifier.height(12.dp))
          }
          ResizableKeyboardFrame(
            isResizeActive =
              if (isFloating) isFloatingResizeActive && !isDraggingFloating
              else isOneHanded && isOneHandedResizeActive,
            cornerRadius = if (isFloating) 20.dp else dockedFrameCornerRadius,
            topCornerRadius = if (isFloating) 20.dp else dockedFrameCornerRadius,
            bottomCornerRadius =
              if (isFloating) 20.dp
              else if (isOneHanded) dockedFrameCornerRadius
              else 0.dp,
            theme = theme,
            showBottomEdge = !isFloating,
            outerPadding = if (isFloating) floatingOuterPad else 0.dp,
            leftOutsideOffset = if (isFloating || isDockedRight) 5.dp else if (isDockedLeft) 1.dp else 5.dp,
            rightOutsideOffset = if (isFloating || isDockedLeft) 5.dp else if (isDockedRight) 1.dp else 5.dp,
            topOutsideOffset = 5.dp,
            bottomOutsideOffset = if (isFloating || bottomMargin >= 6.dp) 5.dp else 1.dp,
            onResizeStart = {
              resizeStartWidth = localOneHandedWidth
              resizeStartHeight = localOneHandedHeightScale
              resizeStartFloatingX = localFloatingXFraction
              resizeStartOffsetY =
                if (isFloating) localFloatingYDp else localOneHandedVerticalOffsetDp
              if (isFloating) {
                isResizingFloating = true
                floatingInteractionTick++
              } else {
                isResizingOneHanded = true
              }
            },
            onResizeDelta = handleResizerDelta,
            onResizeEnd = {
              if (isFloating) {
                isResizingFloating = false
                floatingInteractionTick++
                onSetOneHandedWidthFraction?.invoke(localOneHandedWidth)
                onSetOneHandedHeightScale?.invoke(localOneHandedHeightScale)
                onSetFloatingPosition?.invoke(localFloatingXFraction, localFloatingYDp)
              } else {
                isResizingOneHanded = false
                onSetOneHandedWidthFraction?.invoke(localOneHandedWidth)
                onSetOneHandedHeightScale?.invoke(localOneHandedHeightScale)
                onSetOneHandedVerticalOffsetDp?.invoke(localOneHandedVerticalOffsetDp)
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
          Box(modifier = cardSurfaceModifier) {
            if (isFloating && wallpaperBitmap != null) {
              Box(
                modifier = Modifier
                  .matchParentSize()
                  .clip(floatingShape)
                  .blur(settings.wallpaperBlurRadiusDp.dp)
              ) {
                Image(
                  bitmap = wallpaperBitmap,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  alignment = Alignment.BottomCenter,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              if (settings.wallpaperDimAmount > 0.01f) {
                Box(
                  modifier = Modifier
                    .matchParentSize()
                    .background(
                      color = Color.Black.copy(alpha = settings.wallpaperDimAmount),
                      shape = floatingShape,
                    )
                )
              }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
          AnimatedContent(
          targetState = visualSurface,
          transitionSpec = {
            // All surfaces (MAIN_TYPING, EMOJI_GRID, CLIPBOARD, NUMBER_PAD) share the exact
            // keyboard height, so swap immediately without dual-tree overlap or SizeTransform
            // relayout shake in external apps with cross-window blur; incoming panels and the
            // returning keyboard run a GPU-only reveal.
            (EnterTransition.None togetherWith ExitTransition.None) using null
          },
          label = "ios_keyboard_layer_transition",
          modifier = Modifier.fillMaxWidth(),
        ) { surface ->
          when (surface) {
            KeyboardVisualSurface.EMOJI_GRID -> {
              EmojiKeyboardLayer(
                theme = theme,
                totalHeight = mainLayerHeight,
                transparency = transparency,
                recentEmojis = settings.recentEmojis,
                charScale = charScale,
                keyGap = keyGap,
                cancelToken = cancelToken,
                isInputActive = { controller.isInputActive },
                selectedCategory = selectedEmojiCategory,
                onSelectCategory = { selectedEmojiCategory = it },
                gridState = emojiGridState,
                onOpenSearch = {
                  emojiSearchQuery = ""
                  emojiSearchLayer = KeyboardLayer.QWERTY
                  emojiSearchShift = ShiftState.OFF
                  isEmojiSearching = true
                },
                onEmojiClick = { emoji ->
                  performTapFeedback(KeyClickKind.STANDARD)
                  controller.onEmojiSelected(emoji)
                  onRecordRecentEmoji?.invoke(emoji)
                },
                onBackToAbc = {
                  performTapFeedback(KeyClickKind.MODIFIER)
                  isEmojiSearching = false
                  controller.setLayer(KeyboardLayer.QWERTY)
                },
                onBackspaceDownFeedback = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = false, triggerHaptic = true)
                },
                onBackspaceTap = {
                  controller.onBackspaceTap(currentSettings)
                },
                onBackspaceRepeatStart = {
                  controller.onBackspaceRepeatStart(currentSettings)
                },
                onBackspaceRepeatStep = { deleteWord ->
                  controller.onBackspaceRepeatStep(deleteWord)
                },
                onBackspaceRepeatEnd = {
                  controller.onBackspaceRepeatEnd(currentSettings)
                },
                onBackspaceRepeatFeedback = { triggerHaptic ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = true, triggerHaptic = triggerHaptic)
                },
                onSearchKeyFeedback = {
                  performTapFeedback(KeyClickKind.STANDARD)
                },
              )
            }

            KeyboardVisualSurface.NUMBER_PAD -> {
              NumberPadLayer(
                theme = theme,
                actionType = uiState.imeActionType,
                keyHeight = keyHeight,
                rowGap = rowGap,
                keyGap = keyGap,
                totalHeight = mainLayerHeight,
                animateEnter = settledVisualSurface != KeyboardVisualSurface.NUMBER_PAD,
                transparency = transparency,
                charScale = charScale,
                cancelToken = cancelToken,
                isInputActive = { controller.isInputActive },
                onCharacterTap = { ch ->
                  performTapFeedback(KeyClickKind.STANDARD)
                  controller.onCharacterTap(ch, currentSettings)
                },
                onBackspaceDownFeedback = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = false, triggerHaptic = true)
                },
                onBackspaceTap = {
                  controller.onBackspaceTap(currentSettings)
                },
                onBackspaceRepeatStart = {
                  controller.onBackspaceRepeatStart(currentSettings)
                },
                onBackspaceRepeatStep = { deleteWord ->
                  controller.onBackspaceRepeatStep(deleteWord)
                },
                onBackspaceRepeatEnd = {
                  controller.onBackspaceRepeatEnd(currentSettings)
                },
                onBackspaceRepeatFeedback = { triggerHaptic ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = true, triggerHaptic = triggerHaptic)
                },
                onActionTap = {
                  performTapFeedback(KeyClickKind.MODIFIER)
                  controller.onEnterTap(currentSettings)
                },
                onSwitchToAbc = {
                  performTapFeedback(KeyClickKind.MODIFIER)
                  controller.setLayer(KeyboardLayer.QWERTY)
                },
              )
            }

            KeyboardVisualSurface.CLIPBOARD -> {
              val utilityPanelHeight = keyHeight * 4 + rowGap * 3 + 10.dp + extraNumRowHeight
              val totalClipboardHeight = stripHeight + utilityPanelHeight
              ClipboardKeyboardPanel(
                snippets = clipboardSnippets,
                clipboardEnabled = settings.clipboardEnabled,
                onToggleClipboardEnabled = { enabled ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  onToggleClipboardEnabled?.invoke(enabled)
                },
                theme = theme,
                panelHeight = totalClipboardHeight,
                transparency = transparency,
                onPasteSnippet = { snippetText ->
                  performTapFeedback(KeyClickKind.STANDARD)
                  if (onPasteClipboardSnippet != null) {
                    onPasteClipboardSnippet(snippetText)
                  } else {
                    controller.onClipboardSnippetSelected(snippetText, currentSettings)
                  }
                  isStripToolsExpanded = false
                  controller.setLayer(KeyboardLayer.QWERTY)
                },
                onTogglePin = { id ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  onTogglePinSnippet?.invoke(id)
                },
                onDeleteSnippet = { id ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  onDeleteClipboardSnippet?.invoke(id)
                },
                onClearUnpinned = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  onClearUnpinnedClipboard?.invoke()
                },
                onPruneExpired = {
                  onSyncSystemClipboard?.invoke()
                },
                onBackToAbc = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  isStripToolsExpanded = false
                  controller.setLayer(KeyboardLayer.QWERTY)
                },
                headerHeight = stripHeight,
                horizontalInset = stripHorizontalInset,
              )
            }

            KeyboardVisualSurface.TRANSLATE_PICKER -> {
              // Temporarily disabled while Translation feature is turned off:
              /*
              val utilityPanelHeight = keyHeight * 4 + rowGap * 3 + 10.dp + extraNumRowHeight
              val totalPickerHeight = stripHeight + utilityPanelHeight
              val activePickerCode =
                if (translatePickerTarget == TranslatePickerTarget.SOURCE) localTranslateSource
                else localTranslateTarget
              TranslateLanguagePickerPanel(
                pickerTarget = translatePickerTarget,
                selectedCode = activePickerCode,
                downloadedCodes = downloadedTranslateModels,
                theme = theme,
                panelHeight = totalPickerHeight,
                transparency = transparency,
                headerHeight = stripHeight,
                horizontalInset = stripHorizontalInset,
                onSelectLanguage = { code ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  if (translatePickerTarget == TranslatePickerTarget.SOURCE) {
                    localTranslateSource = code
                  } else {
                    localTranslateTarget = code
                  }
                  onSetTranslateLanguages?.invoke(localTranslateSource, localTranslateTarget)
                  translatePickerTarget = TranslatePickerTarget.NONE
                },
                onBack = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  translatePickerTarget = TranslatePickerTarget.NONE
                },
              )
              */
            }

            KeyboardVisualSurface.MAIN_TYPING -> {
              val isEmojiSearch = uiState.layer == KeyboardLayer.EMOJI && isEmojiSearching
              val isTranslateActive = isTranslatingMode && !isEmojiSearch
              val isInlineDraft = isEmojiSearch || isTranslateActive
              val activeLayer = if (isInlineDraft) emojiSearchLayer else uiState.layer
              val activeShift = if (isInlineDraft) emojiSearchShift else uiState.shiftState

              var isSpaceCursorMode by remember { mutableStateOf(false) }
              LaunchedEffect(isInlineDraft, visualSurface, cancelToken) {
                if (isInlineDraft || visualSurface != KeyboardVisualSurface.MAIN_TYPING) {
                  isSpaceCursorMode = false
                }
              }
              val keycapContentAlphaState =
                animateFloatAsState(
                  targetValue = if (isSpaceCursorMode) 0f else 1f,
                  animationSpec =
                    tween(
                      durationMillis = if (isSpaceCursorMode) 150 else 190,
                      easing = FastOutSlowInEasing,
                    ),
                  label = "ios_space_trackpad_fade",
                )

              var wasEmojiSearch by remember { mutableStateOf(false) }
              val stripRevealProgress = remember { Animatable(1f) }
              LaunchedEffect(isEmojiSearch) {
                if (isEmojiSearch) {
                  wasEmojiSearch = true
                  stripRevealProgress.snapTo(1f)
                } else if (wasEmojiSearch) {
                  wasEmojiSearch = false
                  stripRevealProgress.snapTo(0f)
                  stripRevealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                  )
                }
              }

              val enteredFromPanel = remember {
                !isInlineDraft &&
                  (settledVisualSurface == KeyboardVisualSurface.CLIPBOARD ||
                    settledVisualSurface == KeyboardVisualSurface.EMOJI_GRID ||
                    settledVisualSurface == KeyboardVisualSurface.NUMBER_PAD ||
                    settledVisualSurface == KeyboardVisualSurface.TRANSLATE_PICKER)
              }
              val panelReturnProgress = remember {
                Animatable(if (enteredFromPanel) 0f else 1f)
              }
              LaunchedEffect(enteredFromPanel) {
                if (enteredFromPanel) {
                  panelReturnProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                  )
                }
              }

              CompositionLocalProvider(
                LocalKeycapContentAlpha provides keycapContentAlphaState,
                LocalSpaceTrackpadActive provides isSpaceCursorMode,
              ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .graphicsLayer {
                    if (enteredFromPanel) {
                      val p = panelReturnProgress.value
                      alpha = p
                      translationY = (1f - p) * (-5.dp.toPx())
                    }
                  },
              ) {
                val headerStripMode =
                  when {
                    isTranslateActive -> HeaderStripMode.TRANSLATE
                    isEmojiSearch -> HeaderStripMode.EMOJI_SEARCH
                    settings.showSuggestionStrip -> HeaderStripMode.SUGGESTIONS
                    else -> HeaderStripMode.HIDDEN
                  }
                AnimatedContent(
                  targetState = headerStripMode,
                  transitionSpec = {
                    val involvesTranslate =
                      targetState == HeaderStripMode.TRANSLATE ||
                        initialState == HeaderStripMode.TRANSLATE
                    if (involvesTranslate) {
                      (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(190, easing = FastOutSlowInEasing)) { -it / 4 }) togetherWith
                        (fadeOut(tween(120, easing = FastOutSlowInEasing)) +
                          slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { -it / 5 }) using
                        SizeTransform(clip = true) { _, _ ->
                          tween(durationMillis = 190, easing = FastOutSlowInEasing)
                        }
                    } else {
                      (EnterTransition.None togetherWith ExitTransition.None) using null
                    }
                  },
                  label = "header_strip_mode_transition",
                  modifier = Modifier.fillMaxWidth(),
                ) { mode ->
                when (mode) {
                HeaderStripMode.TRANSLATE -> {
                  // Temporarily disabled while Translation feature is turned off:
                  /*
                  val pasteAvailable =
                    if (settings.clipboardEnabled && !quickPasteText.isNullOrBlank()) quickPasteText
                    else null
                  TranslateHeaderStrip(
                    theme = theme,
                    transparency = transparency,
                    sourceCode = localTranslateSource,
                    targetCode = localTranslateTarget,
                    inputText = translateInputText,
                    resultState = translateResultState,
                    compactHeight = isLandscape,
                    quickPasteText = pasteAvailable,
                    onBack = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      activeDownloadJob?.cancel()
                      activeDownloadJob = null
                      finalizeLiveTranslation()
                      isTranslatingMode = false
                      translatePickerTarget = TranslatePickerTarget.NONE
                      emojiSearchLayer = KeyboardLayer.QWERTY
                      emojiSearchShift = ShiftState.OFF
                    },
                    onOpenSourcePicker = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      translatePickerTarget = TranslatePickerTarget.SOURCE
                    },
                    onOpenTargetPicker = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      translatePickerTarget = TranslatePickerTarget.TARGET
                    },
                    onSwapLanguages = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      val prevSource =
                        if (localTranslateSource == TranslationLanguage.AUTO_CODE) lastDetectedSourceCode
                        else localTranslateSource
                      val prevTarget = localTranslateTarget
                      if (prevSource != prevTarget) {
                        activeDownloadJob?.cancel()
                        activeDownloadJob = null
                        localTranslateSource = prevTarget
                        localTranslateTarget = prevSource
                        onSetTranslateLanguages?.invoke(localTranslateSource, localTranslateTarget)
                        val currentReady = translateResultState as? TranslationResultState.Ready
                        if (currentReady != null) {
                          translateInputText = currentReady.translatedText
                        }
                      }
                    },
                    onClearInput = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      translateInputText = ""
                      if (liveTranslatedLength > 0) {
                        syncLiveTranslationToTarget("")
                      }
                      if (activeDownloadJob?.isActive != true) {
                        translateResultState = TranslationResultState.Idle
                      }
                    },
                    onPasteInput = { clip ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      translateInputText = clip
                    },
                    onDownloadMissingModels = { missingCodes ->
                      performTapFeedback(KeyClickKind.MODIFIER)
                      val backend =
                        translateBackend ?: ownedTranslateBackend ?: MlKitTranslateBackend().also {
                          ownedTranslateBackend = it
                        }
                      activeDownloadJob?.cancel()
                      activeDownloadJob = translateScope.launch {
                        try {
                          for ((index, code) in missingCodes.withIndex()) {
                            val label = SupportedTranslationLanguages.displayName(code)
                            val packSize = SupportedTranslationLanguages.packSizeLabel(code)
                            translateResultState = TranslationResultState.Downloading(
                              languageCode = code,
                              languageLabel = label,
                              packSizeLabel = packSize,
                              currentIndex = index + 1,
                              totalCount = missingCodes.size,
                            )
                            val res = backend.downloadLanguageModel(code)
                            val err = res.exceptionOrNull()
                            if (!isActive || err is CancellationException) {
                              return@launch
                            }
                            if (res.isFailure) {
                              translateResultState = TranslationResultState.Error(
                                err?.message ?: "Download failed"
                              )
                              return@launch
                            }
                          }
                          if (isActive) {
                            downloadedTranslateModels = backend.getDownloadedLanguageCodes()
                          }
                        } finally {
                          activeDownloadJob = null
                        }
                      }
                    },
                    onCancelDownload = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      activeDownloadJob?.cancel()
                      activeDownloadJob = null
                      val trimmed = translateInputText.trim()
                      if (trimmed.isEmpty()) {
                        translateResultState = TranslationResultState.Idle
                      } else {
                        val resolvedSource =
                          if (localTranslateSource == TranslationLanguage.AUTO_CODE) lastDetectedSourceCode
                          else localTranslateSource
                        val missing = buildList {
                          if (resolvedSource !in downloadedTranslateModels) add(resolvedSource)
                          if (localTranslateTarget !in downloadedTranslateModels) add(localTranslateTarget)
                        }
                        translateResultState =
                          if (missing.isNotEmpty()) {
                            TranslationResultState.ModelMissing(
                              missingCodes = missing,
                              missingLabel = SupportedTranslationLanguages.displayName(missing.first()),
                              packSizeLabel = SupportedTranslationLanguages.totalPackSizeLabel(missing),
                            )
                          } else {
                            TranslationResultState.Idle
                          }
                        translateRetryNonce++
                      }
                    },
                    onRetry = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      translateRetryNonce++
                    },
                  )
                  */
                }
                HeaderStripMode.EMOJI_SEARCH -> {
                  EmojiSearchHeaderStrip(
                    theme = theme,
                    transparency = transparency,
                    searchQuery = emojiSearchQuery,
                    recentEmojis = settings.recentEmojis,
                    compactHeight = isLandscape,
                    onQueryChange = { emojiSearchQuery = it },
                    onEmojiClick = { emoji ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      controller.onEmojiSelected(emoji)
                      onRecordRecentEmoji?.invoke(emoji)
                    },
                    onKeyFeedback = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                    },
                  )
                }
                HeaderStripMode.SUGGESTIONS -> {
                  val effectiveQuickPaste =
                    if (settings.clipboardEnabled && settings.showQuickPasteSuggestion) quickPasteText
                    else null
                  val pinnedQuickSnippet =
                    if (settings.clipboardEnabled && settings.showQuickPasteSuggestion && !uiState.hasActiveWordPrefix) {
                      clipboardSnippets.firstOrNull { it.isPinned && !it.isSensitive }?.text
                    } else {
                      null
                    }
                  SuggestionStrip(
                    suggestions = uiState.suggestions,
                    liveSwipeWord = uiState.liveSwipeCandidate,
                    theme = theme,
                    stripHeight = stripHeight,
                    transparency = transparency,
                    isToolsExpanded = isStripToolsExpanded,
                    isClipboardActive = false,
                    isTranslateActive = isTranslatingMode,
                    isOneHandedActive = isOneHanded,
                    showVoiceKey = settings.showVoiceTypingKey,
                    horizontalInset = stripHorizontalInset,
                    quickPasteText = effectiveQuickPaste,
                    pinnedQuickSnippet = pinnedQuickSnippet,
                    contextualEmojis =
                      if (settings.showContextualEmojiSuggestions) uiState.contextualEmojis
                      else emptyList(),
                    toolbarItemOrder = settings.toolbarItemOrder,
                    inlineAutofillViews = inlineAutofillViews,
                    onToggleTools = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      isStripToolsExpanded = !isStripToolsExpanded
                    },
                    onOpenClipboard = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      isStripToolsExpanded = false
                      finalizeLiveTranslation()
                      isTranslatingMode = false
                      controller.setLayer(KeyboardLayer.CLIPBOARD)
                    },
                    onOpenEmoji = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      isStripToolsExpanded = false
                      finalizeLiveTranslation()
                      isTranslatingMode = false
                      controller.setLayer(KeyboardLayer.EMOJI)
                    },
                    onGlobeClick = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      if (settings.globeKeyAction == GlobeKeyAction.SWITCH_KEYBOARD) {
                        (onSwitchSystemKeyboard ?: onGlobeLongPress)?.invoke()
                      } else {
                        onCycleLanguage?.invoke(1)
                      }
                    },
                    onOpenTranslate = {
                      // Temporarily disabled while Translation feature is turned off:
                      /*
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      isStripToolsExpanded = false
                      emojiSearchLayer = KeyboardLayer.QWERTY
                      emojiSearchShift = ShiftState.OFF
                      finalizeLiveTranslation()
                      translatePickerTarget = TranslatePickerTarget.NONE
                      isTranslatingMode = true
                      */
                    },
                    onToggleOneHanded = toggleOneHandedFromToolbar,
                    onOpenVoice =
                      if (onTriggerVoiceTyping != null) {
                        {
                          performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                          isStripToolsExpanded = false
                          onTriggerVoiceTyping()
                        }
                      } else {
                        null
                      },
                    onOpenSettings = {
                      performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      onOpenAppSettings?.invoke()
                    },
                    onQuickPasteClick = { clipText ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      if (onPasteClipboardSnippet != null) {
                        onPasteClipboardSnippet(clipText)
                      } else {
                        controller.onClipboardSnippetSelected(clipText, currentSettings)
                      }
                    },
                    onDismissQuickPaste = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      onDismissQuickPaste?.invoke()
                    },
                    onContextualEmojiClick = { emoji ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      controller.onContextualEmojiSelected(emoji, currentSettings)
                      onRecordRecentEmoji?.invoke(emoji)
                    },
                    onSuggestionClick = { word ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      controller.onSuggestionTapped(word, currentSettings)
                    },
                    modifier = Modifier.graphicsLayer {
                      val p = stripRevealProgress.value
                      alpha = p
                      translationY = (1f - p) * (-8.dp.toPx())
                    },
                  )
                }
                HeaderStripMode.HIDDEN -> {
                  Spacer(modifier = Modifier.height(4.dp))
                }
                }
                }

                // Shared main keyboard grid + bottom row preserving identical keycap dimensions
                // and spacing whether typing normally or searching emojis (only omitting the emoji
                // key next to Spacebar during emoji search).
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (padDp * 1.25f).dp, vertical = 5.dp),
                  verticalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                  val appendInlineRaw: (String) -> Unit = { ch ->
                    if (isTranslateActive) translateInputText += ch
                    else emojiSearchQuery += ch
                  }
                  val dropInlineLast: () -> Unit = {
                    if (isTranslateActive) {
                      if (translateInputText.isNotEmpty()) {
                        translateInputText = translateInputText.dropLast(1)
                      }
                    } else if (emojiSearchQuery.isNotEmpty()) {
                      emojiSearchQuery = emojiSearchQuery.dropLast(1)
                    }
                  }
                  val appendSearchChar: (String) -> Unit = { ch ->
                    val formatted =
                      if (activeLanguage.hasShiftCase && ch.length == 1 && ch[0].isLetter()) {
                        when (emojiSearchShift) {
                          ShiftState.OFF -> ch.lowercase()
                          ShiftState.SINGLE, ShiftState.CAPS_LOCK -> ch.uppercase()
                        }
                      } else {
                        ch
                      }
                    appendInlineRaw(formatted)
                    if (
                      activeLanguage.hasShiftCase &&
                      emojiSearchShift == ShiftState.SINGLE &&
                      formatted.firstOrNull()?.isLetter() == true
                    ) {
                      emojiSearchShift = ShiftState.OFF
                    }
                  }

                  when (activeLayer) {
                    KeyboardLayer.SYMBOLS_123, KeyboardLayer.SYMBOLS_EXT -> {
                      SymbolsGridOnly(
                        language = activeLanguage,
                        isExtended = activeLayer == KeyboardLayer.SYMBOLS_EXT,
                        controller = controller,
                        settings = settings,
                        theme = theme,
                        keyHeight = keyHeight,
                        rowGap = rowGap,
                        keyGap = keyGap,
                        transparency = transparency,
                        charScale = charScale,
                        cancelToken = cancelToken,
                        onCharacterTapOverride = if (isInlineDraft) appendInlineRaw else null,
                        onSwitchLayerOverride =
                          if (isInlineDraft) { next -> emojiSearchLayer = next } else null,
                        onBackspaceTapOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatStartOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatStepOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatEndOverride = if (isInlineDraft) { {} } else null,
                        onKeyFeedback = ::performTapFeedback,
                      )
                    }
                    else -> {
                      QwertyGridOnly(
                        language = activeLanguage,
                        controller = controller,
                        uiStateShift = activeShift,
                        settings = settings,
                        theme = theme,
                        keyHeight = keyHeight,
                        rowGap = rowGap,
                        keyGap = keyGap,
                        numRowHeight = numRowHeight,
                        transparency = transparency,
                        charScale = charScale,
                        cancelToken = cancelToken,
                        gestureEnabledOverride = if (isInlineDraft) false else null,
                        onCharacterTapOverride = if (isInlineDraft) appendSearchChar else null,
                        onShiftTapOverride =
                          if (isInlineDraft) {
                            {
                              if (activeLanguage.hasShiftCase) {
                                emojiSearchShift =
                                  when (emojiSearchShift) {
                                    ShiftState.OFF -> ShiftState.SINGLE
                                    ShiftState.SINGLE -> ShiftState.CAPS_LOCK
                                    ShiftState.CAPS_LOCK -> ShiftState.OFF
                                  }
                              }
                            }
                          } else {
                            null
                          },
                        onBackspaceTapOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatStartOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatStepOverride = if (isInlineDraft) dropInlineLast else null,
                        onBackspaceRepeatEndOverride = if (isInlineDraft) { {} } else null,
                        onKeyFeedback = ::performTapFeedback,
                      )
                    }
                  }

                  val isSymbols =
                    activeLayer == KeyboardLayer.SYMBOLS_123 || activeLayer == KeyboardLayer.SYMBOLS_EXT
                  val leftSwitchLabel =
                    if (isSymbols) {
                      if (activeLanguage == KeyboardLanguage.ARABIC) "أ ب ج" else "ABC"
                    } else {
                      if (activeLanguage == KeyboardLanguage.ARABIC) "١٢٣" else "123"
                    }
                  val globeHiddenBySpaceSwipe =
                    settings.hideGlobeWhenSpaceSwipe &&
                      settings.spaceSwipeAction != SpaceSwipeAction.CURSOR_CONTROL
                  val showGlobeButton =
                    !globeHiddenBySpaceSwipe &&
                      (settings.enabledLanguageCodes.size > 1 ||
                        settings.globeKeyAction == GlobeKeyAction.SWITCH_KEYBOARD ||
                        onGlobeLongPress != null ||
                        onSwitchSystemKeyboard != null)

                  BottomControlRow(
                    language = activeLanguage,
                    enabledLanguageCount = settings.enabledLanguageCodes.size,
                    actionType = if (isInlineDraft) ImeActionType.DONE else uiState.imeActionType,
                    leftLabel = leftSwitchLabel,
                    showEmoji = !isInlineDraft && settings.showEmojiKey,
                    showGlobe = showGlobeButton,
                    showPunctuation = isSymbols,
                    showTashkeel =
                      !isSymbols &&
                        activeLanguage == KeyboardLanguage.ARABIC &&
                        settings.arabicTashkeelKeyEnabled &&
                        !isInlineDraft,
                    keyPopupEnabled = settings.keyPopupEnabled,
                    keyPopupAnimation = settings.keyPopupAnimation,
                    spaceSwipeAction = settings.spaceSwipeAction,
                    spaceCursorHoldDelayMs = settings.spaceCursorHoldDelayMs,
                    allowSpaceCursorMode = !isInlineDraft,
                    minimalSpaceBar = settings.minimalSpaceBar,
                    globeKeyAction = settings.globeKeyAction,
                    keyHeight = keyHeight,
                    keyGap = keyGap,
                    transparency = transparency,
                    charScale = charScale,
                    cancelToken = cancelToken,
                    onLeftSwitch = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      if (isInlineDraft) {
                        emojiSearchLayer =
                          if (isSymbols) KeyboardLayer.QWERTY else KeyboardLayer.SYMBOLS_123
                      } else {
                        controller.setLayer(
                          if (isSymbols) KeyboardLayer.QWERTY else KeyboardLayer.SYMBOLS_123
                        )
                      }
                    },
                    onPunctuationTap = { ch ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      if (isInlineDraft) {
                        appendInlineRaw(ch)
                      } else {
                        controller.onCharacterTap(ch, settings)
                      }
                    },
                    onTashkeelTap = { ch ->
                      performTapFeedback(KeyClickKind.STANDARD)
                      if (isTranslateActive) {
                        translateInputText += ch
                      } else {
                        controller.onCharacterTap(ch, settings)
                      }
                    },
                    onEmojiClick = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      finalizeLiveTranslation()
                      isTranslatingMode = false
                      controller.setLayer(KeyboardLayer.EMOJI)
                    },
                    onGlobeClick = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      if (settings.globeKeyAction == GlobeKeyAction.SWITCH_KEYBOARD) {
                        (onSwitchSystemKeyboard ?: onGlobeLongPress)?.invoke()
                      } else {
                        onCycleLanguage?.invoke(1)
                      }
                    },
                    onGlobeLongPress = onGlobeLongPress ?: onSwitchSystemKeyboard,
                    onSpaceTap = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      if (isTranslateActive) {
                        if (translateInputText.isNotEmpty() && !translateInputText.endsWith(" ")) {
                          translateInputText += " "
                        }
                      } else if (isEmojiSearch) {
                        if (emojiSearchQuery.isNotEmpty() && !emojiSearchQuery.endsWith(" ")) {
                          emojiSearchQuery += " "
                        }
                      } else {
                        controller.onSpaceTap(settings)
                      }
                    },
                    onSpaceCursorArmed = {
                      if (!isInlineDraft) {
                        performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                      }
                    },
                    onSpaceCursorActiveChanged = { active ->
                      isSpaceCursorMode = active && !isInlineDraft
                    },
                    onSpaceTrackpadStep = { delta ->
                      if (!isInlineDraft) {
                        performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                        controller.onSpaceTrackpadMove(delta)
                      }
                    },
                    onSpaceSwipeLanguage = { delta ->
                      performTapFeedback(KeyClickKind.MODIFIER)
                      onCycleLanguage?.invoke(delta)
                    },
                    onSpaceSwipeKeyboard = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      (onSwitchSystemKeyboard ?: onGlobeLongPress)?.invoke()
                    },
                    onEnterTap = {
                      performTapFeedback(KeyClickKind.MODIFIER)
                      if (isTranslateActive) {
                        val ready = translateResultState as? TranslationResultState.Ready
                        if (ready != null && ready.translatedText.isNotBlank()) {
                          syncLiveTranslationToTarget(ready.translatedText)
                          finalizeLiveTranslation()
                        } else if (liveTranslatedLength > 0) {
                          finalizeLiveTranslation()
                        } else if (translateInputText.isNotBlank()) {
                          val pendingText = translateInputText.trim()
                          val backend = translateBackend ?: ownedTranslateBackend
                          if (backend != null) {
                            translateScope.launch {
                              val src =
                                if (localTranslateSource == TranslationLanguage.AUTO_CODE) {
                                  backend.identifyLanguage(pendingText) ?: lastDetectedSourceCode
                                } else {
                                  localTranslateSource
                                }
                              if (src == localTranslateTarget) {
                                syncLiveTranslationToTarget(pendingText)
                                finalizeLiveTranslation()
                              } else if (src in downloadedTranslateModels && localTranslateTarget in downloadedTranslateModels) {
                                val res = backend.translate(pendingText, src, localTranslateTarget)
                                res.onSuccess { translated ->
                                  syncLiveTranslationToTarget(translated)
                                  finalizeLiveTranslation()
                                }
                              }
                            }
                          }
                        } else {
                          isTranslatingMode = false
                          emojiSearchLayer = KeyboardLayer.QWERTY
                          emojiSearchShift = ShiftState.OFF
                        }
                      } else if (isEmojiSearch) {
                        isEmojiSearching = false
                        emojiSearchQuery = ""
                        emojiSearchLayer = KeyboardLayer.QWERTY
                        emojiSearchShift = ShiftState.OFF
                        controller.setLayer(KeyboardLayer.QWERTY)
                      } else {
                        controller.onEnterTap(settings)
                      }
                    },
                    theme = theme,
                  )
                }
              }
              }
            }
          }
        }

        if (isFloating) {
          FloatingKeyboardFooter(
            theme = theme,
            transparency = transparency,
            widthFraction = localOneHandedWidth,
            heightScale = localOneHandedHeightScale,
            isResizeControlsVisible = isFloatingResizeActive,
            isDragging = isDraggingFloating,
            onToggleResizers = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false, dismissResize = false)
              isFloatingResizeActive = !isFloatingResizeActive
              if (isFloatingResizeActive) {
                floatingInteractionTick++
              }
            },
            onReset = {
              performTapFeedback(KeyClickKind.MODIFIER, playSound = false, dismissResize = false)
              setOneHandedWidthState(KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH, true)
              setOneHandedHeightState(KeyboardSettings.DEFAULT_ONE_HANDED_HEIGHT_SCALE, true)
              localFloatingXFraction = KeyboardSettings.DEFAULT_FLOATING_X
              localFloatingYDp = KeyboardSettings.DEFAULT_FLOATING_Y_DP
              onSetFloatingPosition?.invoke(
                KeyboardSettings.DEFAULT_FLOATING_X,
                KeyboardSettings.DEFAULT_FLOATING_Y_DP,
              )
              floatingInteractionTick++
            },
            onDragStart = { pointerRoot ->
              isDraggingFloating = true
              val hitPad = with(density) { 14.dp.toPx() }
              isOverDockBubble = dockDropRect?.inflate(hitPad)?.contains(pointerRoot) == true
            },
            onDragMove = { dxPx, dyPx, pointerRoot ->
              val nextX = (localFloatingXFraction + dxPx / maxXTravelPx).coerceIn(0f, 1f)
              val dyDp = with(density) { (-dyPx).toDp().value }
              val nextY = (localFloatingYDp + dyDp).coerceIn(0f, maxFloatingYTravelDp)
              localFloatingXFraction = nextX
              localFloatingYDp = nextY
              val hitPad = with(density) { 14.dp.toPx() }
              val hovered = dockDropRect?.inflate(hitPad)?.contains(pointerRoot) == true
              if (hovered && !isOverDockBubble && currentSettings.hapticFeedbackEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
              }
              isOverDockBubble = hovered
            },
            onDragEnd = { pointerRoot ->
              val hitPad = with(density) { 14.dp.toPx() }
              val dropOnDock =
                isOverDockBubble || (dockDropRect?.inflate(hitPad)?.contains(pointerRoot) == true)
              isDraggingFloating = false
              isOverDockBubble = false
              if (dropOnDock) {
                if (currentSettings.hapticFeedbackEnabled) {
                  view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
                setOneHandedModeState(OneHandedMode.OFF)
              } else {
                onSetFloatingPosition?.invoke(localFloatingXFraction, localFloatingYDp)
                floatingInteractionTick++
              }
            },
          )
        }
      }
    }
    }
  }

  FloatingDockDropBubble(
    visible = isFloating && isDraggingFloating,
    isHovered = isOverDockBubble,
    theme = theme,
    onBoundsChanged = { dockDropRect = it },
    modifier = Modifier
      .align(Alignment.BottomCenter)
      .zIndex(10f),
  )
}
}
}
}



@Composable
private fun QwertyGridOnly(
  language: KeyboardLanguage,
  controller: GlideKeyController,
  uiStateShift: ShiftState,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  rowGap: Dp,
  keyGap: Dp,
  numRowHeight: Dp,
  transparency: Float,
  charScale: Float,
  cancelToken: Int,
  gestureEnabledOverride: Boolean? = null,
  onCharacterTapOverride: ((String) -> Unit)? = null,
  onShiftTapOverride: (() -> Unit)? = null,
  onBackspaceTapOverride: (() -> Unit)? = null,
  onBackspaceRepeatStartOverride: (() -> Unit)? = null,
  onBackspaceRepeatStepOverride: (() -> Unit)? = null,
  onBackspaceRepeatEndOverride: (() -> Unit)? = null,
  onKeyFeedback: (KeyClickKind, Boolean, Boolean, Boolean) -> Unit,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val layoutSpec = remember(language) { layoutForLanguage(language) }

  val bounds = remember { KeyBoundsTracker() }
  var gridWidthPx by remember { mutableFloatStateOf(0f) }
  var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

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
  val currentCharOverride by rememberUpdatedState(onCharacterTapOverride)
  val currentShiftOverride by rememberUpdatedState(onShiftTapOverride)
  val currentBackspaceOverride by rememberUpdatedState(onBackspaceTapOverride)
  val currentBackspaceRepeatStartOverride by rememberUpdatedState(onBackspaceRepeatStartOverride)
  val currentBackspaceRepeatStepOverride by rememberUpdatedState(onBackspaceRepeatStepOverride)
  val currentBackspaceRepeatEndOverride by rememberUpdatedState(onBackspaceRepeatEndOverride)
  val effectiveGestureEnabled = gestureEnabledOverride ?: settings.gestureTypingEnabled
  val currentGestureEnabled by rememberUpdatedState(effectiveGestureEnabled)

  fun displayLabel(key: String): String =
    if (!currentLanguage.hasShiftCase || currentShift == ShiftState.OFF) key else key.uppercase()

  fun effectiveKeyFontSize(): Float {
    val base =
      when {
        keyHeight < 30.dp -> layoutSpec.keyFontSizeSp - 5.5f
        keyHeight < 38.dp -> layoutSpec.keyFontSizeSp - 3.5f
        currentLanguage.hasShiftCase && currentShift != ShiftState.OFF -> layoutSpec.keyFontSizeSp - 1.5f
        else -> layoutSpec.keyFontSizeSp
      }
    return base * charScale.coerceIn(0.75f, 1.35f)
  }

  fun isLetterKeyId(keyId: String): Boolean =
    keyId.length == 1 && keyId[0].isLetter()

  fun isDigitKeyId(keyId: String): Boolean =
    keyId.length == 1 && keyId[0].isDigit()

  val activeLetterSet = remember(layoutSpec) {
    buildSet {
      layoutSpec.row1.forEach { add(it[0]) }
      layoutSpec.row2.forEach { add(it[0]) }
      layoutSpec.row3.forEach { add(it[0]) }
    }
  }
  val validActiveKeys = remember(layoutSpec, settings.showNumberRow) {
    buildSet {
      if (settings.showNumberRow) addAll(NUMBER_ROW)
      addAll(layoutSpec.row1)
      addAll(layoutSpec.row2)
      addAll(layoutSpec.row3)
      if (layoutSpec.hasShiftKey) add(KEY_SHIFT)
      add(KEY_BACKSPACE)
    }
  }
  val currentValidActiveKeys by rememberUpdatedState(validActiveKeys)

  fun buildMeasuredLayout(): KeyLayoutCoords {
    bounds.recomputeAll()
    val centers = HashMap<Char, KeyPoint>(36)
    var sumW = 0f
    var sumH = 0f
    var count = 0
    bounds.rects.entries.forEach { (id, rect) ->
      if (id.length == 1 && id[0] in activeLetterSet) {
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

  val maxHitDistPx = with(density) { 28.dp.toPx() }

  fun Modifier.trackKeyBounds(keyId: String): Modifier =
    this.onGloballyPositioned { coords -> bounds.updateChild(keyId, coords) }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords ->
        bounds.updateRoot(coords)
        gridCoords = coords
        gridWidthPx = coords.size.width.toFloat()
      }
      .pointerInput(effectiveGestureEnabled, language, cancelToken) {
        val touchSlopPx = with(density) { 14.dp.toPx() }
        val holdCancelSlopPx = with(density) { 12.dp.toPx() }
        val crossKeyCancelSlopPx = with(density) { 8.dp.toPx() }
        val accentCellPx = with(density) { 38.dp.toPx() }
        val accentBarPadPx = with(density) { 4.dp.toPx() }

        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startPos = down.position
          val rawStartKey = bounds.findKeyAt(startPos, maxHitDistPx) ?: return@awaitEachGesture
          val startKey = rawStartKey.takeIf { it in currentValidActiveKeys } ?: return@awaitEachGesture

          fadeJob?.cancel()
          trailPoints.clear()
          scope.launch { trailFadeAlpha.snapTo(1f) }

          pressedKeyId = startKey
          hoveredLetterId = null
          accentOptions = null

          val isLetterKey = isLetterKeyId(startKey)
          val isDigitKey = isDigitKeyId(startKey)
          if (isLetterKey || isDigitKey) {
            popupKeyId = startKey
            onKeyFeedback(KeyClickKind.STANDARD, true, false, true)
          } else {
            popupKeyId = null
            if (startKey == KEY_BACKSPACE) {
              onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
            }
          }

          var isSwiping = false
          var hasMovedFromStartKey = false
          var latestPos = startPos
          var longPressTriggered = false
          var backspaceRepeatStarted = false
          var lastDecodeTime = 0L
          var longPressJob: Job? = null

          try {
            longPressJob =
              scope.launch {
                if (startKey == KEY_BACKSPACE) {
                  delay(300L)
                  if (!isSwiping && isActive && controller.isInputActive) {
                    longPressTriggered = true
                    backspaceRepeatStarted = true
                    val startOv = currentBackspaceRepeatStartOverride
                    if (startOv != null) startOv() else controller.onBackspaceRepeatStart(currentSettings)
                    onKeyFeedback(KeyClickKind.MODIFIER, true, true, true)
                    delay(50L)
                    var tick = 1
                    while (isActive && controller.isInputActive) {
                      val stepOv = currentBackspaceRepeatStepOverride
                      if (stepOv != null) stepOv() else controller.onBackspaceRepeatStep(deleteWholeWord = false)
                      onKeyFeedback(KeyClickKind.MODIFIER, true, true, tick % 2 == 0)
                      tick++
                      delay(if (tick <= 8) 50L else 42L)
                    }
                  }
                } else {
                  delay(380L)
                  val hoveredNow =
                    bounds.findKeyAt(latestPos, maxHitDistPx)?.takeIf { it in currentValidActiveKeys }
                  val movedAway =
                    shouldCancelHoldForMovement(
                      startX = startPos.x,
                      startY = startPos.y,
                      currX = latestPos.x,
                      currY = latestPos.y,
                      startKeyId = startKey,
                      hoveredKeyId = hoveredNow,
                      cancelRadiusPx = holdCancelSlopPx,
                      crossKeyRadiusPx = crossKeyCancelSlopPx,
                    )
                  if (!isSwiping && !hasMovedFromStartKey && !movedAway && isActive && controller.isInputActive && isLetterKey) {
                    val formatted =
                      resolveLetterAlternates(
                        keyChar = startKey,
                        uppercase = currentLanguage.hasShiftCase && currentShift != ShiftState.OFF,
                      )
                    if (formatted.isNotEmpty()) {
                      longPressTriggered = true
                      val baseRect = bounds.rects[startKey]
                      accentOptions = formatted
                      accentBaseRect = baseRect
                      accentSelectedIndex =
                        if (baseRect != null) {
                          resolveAccentSelectionIndex(
                            pointerX = latestPos.x,
                            optionCount = formatted.size,
                            keyCenterX = baseRect.center.x,
                            containerWidthPx = gridWidthPx,
                            desiredCellPx = accentCellPx,
                            barPaddingPx = accentBarPadPx,
                          )
                        } else {
                          0
                        }
                      popupKeyId = null
                      onKeyFeedback(KeyClickKind.MODIFIER, false, false, true)
                    }
                  }
                }
              }

            if (isLetterKey && currentGestureEnabled) {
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
                    if (committed != null) {
                      onKeyFeedback(KeyClickKind.STANDARD, true, false, true)
                    }
                    fadeJob =
                      scope.launch {
                        trailFadeAlpha.animateTo(0f, tween(durationMillis = 260))
                        trailPoints.clear()
                      }
                  }
                  accentOptions != null -> {
                    val picked = accentOptions?.getOrNull(accentSelectedIndex)
                    if (picked != null) {
                      onKeyFeedback(KeyClickKind.STANDARD, true, false, true)
                      val charOv = currentCharOverride
                      if (charOv != null) charOv(picked) else controller.onCharacterTap(picked, currentSettings)
                    }
                  }
                  longPressTriggered && startKey == KEY_BACKSPACE -> Unit
                  else -> {
                    val releaseKey =
                      bounds.findKeyAt(change.position, maxHitDistPx)
                        ?.takeIf { it in currentValidActiveKeys }
                        ?: startKey
                    when (releaseKey) {
                      KEY_SHIFT -> {
                        onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        val shiftOv = currentShiftOverride
                        if (shiftOv != null) shiftOv() else controller.onShiftTapped()
                      }
                      KEY_BACKSPACE -> {
                        if (startKey != KEY_BACKSPACE) {
                          onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        }
                        val bsOv = currentBackspaceOverride
                        if (bsOv != null) bsOv() else controller.onBackspaceTap(currentSettings)
                      }
                      else -> {
                        val charToCommit =
                          if (isLetterKeyId(releaseKey) || isDigitKeyId(releaseKey)) releaseKey
                          else if (isLetterKey || isDigitKey) startKey
                          else null
                        if (charToCommit != null) {
                          val charOv = currentCharOverride
                          if (charOv != null) charOv(charToCommit) else controller.onCharacterTap(charToCommit, currentSettings)
                        }
                      }
                    }
                  }
                }
                break
              }

              val currPos = change.position
              latestPos = currPos
              if (accentOptions != null) {
                val base = accentBaseRect
                val opts = accentOptions
                if (base != null && opts != null) {
                  accentSelectedIndex =
                    resolveAccentSelectionIndex(
                      pointerX = currPos.x,
                      optionCount = opts.size,
                      keyCenterX = base.center.x,
                      containerWidthPx = gridWidthPx,
                      desiredCellPx = accentCellPx,
                      barPaddingPx = accentBarPadPx,
                    )
                }
                change.consume()
                continue
              }

              val hoveredNow =
                bounds.findKeyAt(currPos, maxHitDistPx)?.takeIf { it in currentValidActiveKeys }
              if (!longPressTriggered &&
                !hasMovedFromStartKey &&
                isLetterKey &&
                shouldCancelHoldForMovement(
                  startX = startPos.x,
                  startY = startPos.y,
                  currX = currPos.x,
                  currY = currPos.y,
                  startKeyId = startKey,
                  hoveredKeyId = hoveredNow,
                  cancelRadiusPx = holdCancelSlopPx,
                  crossKeyRadiusPx = crossKeyCancelSlopPx,
                )
              ) {
                hasMovedFromStartKey = true
                longPressJob.cancel()
              }

              val distFromStart = (currPos - startPos).getDistance()
              if (!isSwiping &&
                isLetterKey &&
                currentGestureEnabled &&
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
                val over = bounds.findKeyAt(currPos, maxHitDistPx)
                hoveredLetterId = if (over != null && isLetterKeyId(over)) over else null

                if (now - lastDecodeTime > 55L && trailPoints.size >= 4) {
                  lastDecodeTime = now
                  val keyPts = trailPoints.map { KeyPoint(it.offset.x, it.offset.y) }
                  controller.onGestureUpdate(keyPts, buildMeasuredLayout(), currentSettings)
                }
              } else if (!longPressTriggered && (isLetterKey || isDigitKey)) {
                val over =
                  bounds.findKeyAt(currPos, maxHitDistPx)
                    ?.takeIf { it in currentValidActiveKeys }
                if (over != null && (isLetterKeyId(over) || isDigitKeyId(over))) {
                  pressedKeyId = over
                  popupKeyId = over
                }
              }
            }
          } finally {
            longPressJob?.cancel()
            if (backspaceRepeatStarted) {
              val endOv = currentBackspaceRepeatEndOverride
              if (endOv != null) endOv() else controller.onBackspaceRepeatEnd(currentSettings)
            }
            pressedKeyId = null
            hoveredLetterId = null
            popupKeyId = null
            accentOptions = null
            accentBaseRect = null
          }
        }
      },
  ) {
    val horizGap =
      if (layoutSpec.row1.size > 10 || layoutSpec.row3.size > 10) {
        (keyGap.value * 0.45f).coerceAtLeast(1.5f).dp
      } else {
        keyGap
      }
    val fontSp = effectiveKeyFontSize()

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(rowGap),
    ) {
      if (settings.showNumberRow) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(numRowHeight),
          horizontalArrangement = Arrangement.spacedBy(horizGap),
        ) {
          NUMBER_ROW.forEach { digit ->
            key(digit) {
              TrackKeyBoundsEffect(digit, bounds)
              AppleKeycap(
                label = digit,
                isSpecial = false,
                isPressed = pressedKeyId == digit,
                theme = theme,
                fontSizeSp = (if (numRowHeight < 32.dp) 15f else 18f) * charScale.coerceIn(0.75f, 1.35f),
                transparency = transparency,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .trackKeyBounds(digit)
                  .testTag("key_num_$digit"),
              )
            }
          }
        }
      }

      // Row 1
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(keyHeight),
        horizontalArrangement = Arrangement.spacedBy(horizGap),
      ) {
        layoutSpec.row1.forEach { keyChar ->
          key(language, keyChar) {
            TrackKeyBoundsEffect(keyChar, bounds)
            val isActive = pressedKeyId == keyChar || hoveredLetterId == keyChar
            AppleKeycap(
              label = displayLabel(keyChar),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(keyChar)
                .testTag("key_$keyChar"),
            )
          }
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
        layoutSpec.row2.forEach { keyChar ->
          key(language, keyChar) {
            TrackKeyBoundsEffect(keyChar, bounds)
            val isActive = pressedKeyId == keyChar || hoveredLetterId == keyChar
            AppleKeycap(
              label = displayLabel(keyChar),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(keyChar)
                .testTag("key_$keyChar"),
            )
          }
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
          key(language, KEY_SHIFT) {
            TrackKeyBoundsEffect(KEY_SHIFT, bounds)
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
              AppleShiftIcon(
                shiftState = uiStateShift,
                tint = shiftTint,
                modifier = Modifier.size(if (keyHeight < 38.dp) 19.5.dp else 22.dp),
              )
            }
          }
        }

        layoutSpec.row3.forEach { keyChar ->
          key(language, keyChar) {
            TrackKeyBoundsEffect(keyChar, bounds)
            val isActive = pressedKeyId == keyChar || hoveredLetterId == keyChar
            AppleKeycap(
              label = displayLabel(keyChar),
              isSpecial = false,
              isPressed = isActive,
              theme = theme,
              fontSizeSp = fontSp,
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackKeyBounds(keyChar)
                .testTag("key_$keyChar"),
            )
          }
        }

        key(language, KEY_BACKSPACE) {
          TrackKeyBoundsEffect(KEY_BACKSPACE, bounds)
          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = pressedKeyId == KEY_BACKSPACE,
            theme = theme,
            transparency = transparency,
            modifier = Modifier
              .weight(if (layoutSpec.hasShiftKey || layoutSpec.row3.size > 10) 1.38f else 1.65f)
              .fillMaxHeight()
              .trackKeyBounds(KEY_BACKSPACE)
              .testTag("key_backspace"),
          ) {
            AppleDeleteIcon(
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(if (keyHeight < 38.dp) 20.dp else 23.dp),
            )
          }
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
    val popupRect = activePopup?.let { bounds.rects[it] }
    val showPopup = settings.keyPopupEnabled && activePopup != null && popupRect != null && accentOptions == null
    KeyboardOverlayPopupHost(
      popupLabel = if (showPopup) displayLabel(activePopup) else null,
      popupKeyRect = if (showPopup) popupRect else null,
      popupAnimation = settings.keyPopupAnimation,
      popupFontSizeSp = (if (language == KeyboardLanguage.ARABIC) 32f else 30f) * charScale.coerceIn(0.8f, 1.18f),
      accentAlternates = accentOptions,
      accentSelectedIndex = accentSelectedIndex,
      accentKeyRect = accentBaseRect,
      accentCharScale = charScale,
      theme = theme,
      containerWidthPx = gridWidthPx,
      gridCoordinates = gridCoords,
    )
  }
}

@Composable
private fun SymbolsGridOnly(
  language: KeyboardLanguage,
  isExtended: Boolean,
  controller: GlideKeyController,
  settings: KeyboardSettings,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  rowGap: Dp,
  keyGap: Dp,
  transparency: Float,
  charScale: Float,
  cancelToken: Int,
  onCharacterTapOverride: ((String) -> Unit)? = null,
  onSwitchLayerOverride: ((KeyboardLayer) -> Unit)? = null,
  onBackspaceTapOverride: (() -> Unit)? = null,
  onBackspaceRepeatStartOverride: (() -> Unit)? = null,
  onBackspaceRepeatStepOverride: (() -> Unit)? = null,
  onBackspaceRepeatEndOverride: (() -> Unit)? = null,
  onKeyFeedback: (KeyClickKind, Boolean, Boolean, Boolean) -> Unit,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val row1 = if (isExtended) GboardSymbolsLayout.page2Row1 else GboardSymbolsLayout.page1Row1
  val row2 = if (isExtended) GboardSymbolsLayout.page2Row2 else GboardSymbolsLayout.page1Row2
  val row3 =
    when {
      isExtended -> GboardSymbolsLayout.page2Row3
      language == KeyboardLanguage.ARABIC -> GboardSymbolsLayout.page1Row3Arabic
      else -> GboardSymbolsLayout.page1Row3Latin
    }

  val validKeys = remember(row1, row2, row3) {
    buildSet {
      addAll(row1)
      addAll(row2)
      addAll(row3)
      add(KEY_SYM_MODE)
      add(KEY_BACKSPACE)
    }
  }
  val currentValidKeys by rememberUpdatedState(validKeys)

  val bounds = remember { KeyBoundsTracker() }
  var gridWidthPx by remember { mutableFloatStateOf(0f) }
  var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var pressedKeyId by remember { mutableStateOf<String?>(null) }
  var popupKeyId by remember { mutableStateOf<String?>(null) }
  var symAlternates by remember { mutableStateOf<List<String>?>(null) }
  var symAltRect by remember { mutableStateOf<Rect?>(null) }
  var symAltIndex by remember { mutableIntStateOf(0) }

  val currentSettings by rememberUpdatedState(settings)
  val currentIsExtended by rememberUpdatedState(isExtended)
  val currentCharOverride by rememberUpdatedState(onCharacterTapOverride)
  val currentSwitchLayerOverride by rememberUpdatedState(onSwitchLayerOverride)
  val currentBackspaceOverride by rememberUpdatedState(onBackspaceTapOverride)
  val currentBackspaceRepeatStartOverride by rememberUpdatedState(onBackspaceRepeatStartOverride)
  val currentBackspaceRepeatStepOverride by rememberUpdatedState(onBackspaceRepeatStepOverride)
  val currentBackspaceRepeatEndOverride by rememberUpdatedState(onBackspaceRepeatEndOverride)
  val maxDistPx = with(density) { 26.dp.toPx() }
  val holdCancelSlopPx = with(density) { 12.dp.toPx() }
  val crossKeyCancelSlopPx = with(density) { 8.dp.toPx() }
  val accentCellPx = with(density) { 38.dp.toPx() }
  val accentBarPadPx = with(density) { 4.dp.toPx() }

  fun Modifier.trackSymHit(id: String): Modifier =
    this.onGloballyPositioned { coords -> bounds.updateChild(id, coords) }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords ->
        bounds.updateRoot(coords)
        gridCoords = coords
        gridWidthPx = coords.size.width.toFloat()
      }
      .pointerInput(cancelToken, isExtended, language) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startPos = down.position
          val rawStart = bounds.findKeyAt(startPos, maxDistPx) ?: return@awaitEachGesture
          val startKey = rawStart.takeIf { it in currentValidKeys } ?: return@awaitEachGesture
          down.consume()

          pressedKeyId = startKey
          val isCharKey = startKey != KEY_SYM_MODE && startKey != KEY_BACKSPACE
          popupKeyId = if (isCharKey) startKey else null
          symAlternates = null
          symAltRect = null
          if (isCharKey) {
            onKeyFeedback(KeyClickKind.STANDARD, true, false, true)
          } else if (startKey == KEY_BACKSPACE) {
            onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
          }

          var hasMovedFromStartKey = false
          var latestPos = startPos
          var longPressTriggered = false
          var backspaceRepeatStarted = false
          var longJob: Job? = null
          try {
            if (startKey == KEY_BACKSPACE) {
              longJob =
                scope.launch {
                  delay(300L)
                  if (isActive && controller.isInputActive) {
                    longPressTriggered = true
                    backspaceRepeatStarted = true
                    val bsRepeatStart = currentBackspaceRepeatStartOverride
                    if (bsRepeatStart != null) {
                      bsRepeatStart()
                    } else {
                      controller.onBackspaceRepeatStart(currentSettings)
                    }
                    onKeyFeedback(KeyClickKind.MODIFIER, true, true, true)
                    delay(50L)
                    var tick = 1
                    while (isActive && controller.isInputActive) {
                      val bsRepeatStep = currentBackspaceRepeatStepOverride
                      if (bsRepeatStep != null) {
                        bsRepeatStep()
                      } else {
                        controller.onBackspaceRepeatStep(deleteWholeWord = false)
                      }
                      onKeyFeedback(KeyClickKind.MODIFIER, true, true, tick % 2 == 0)
                      tick++
                      delay(if (tick <= 8) 50L else 42L)
                    }
                  }
                }
            } else if (isCharKey) {
              val alts = resolveSymbolAlternates(startKey)
              if (alts.isNotEmpty()) {
                longJob =
                  scope.launch {
                    delay(400L)
                    val hoveredNow =
                      bounds.findKeyAt(latestPos, maxDistPx)?.takeIf { it in currentValidKeys }
                    val movedAway =
                      shouldCancelHoldForMovement(
                        startX = startPos.x,
                        startY = startPos.y,
                        currX = latestPos.x,
                        currY = latestPos.y,
                        startKeyId = startKey,
                        hoveredKeyId = hoveredNow,
                        cancelRadiusPx = holdCancelSlopPx,
                        crossKeyRadiusPx = crossKeyCancelSlopPx,
                      )
                    if (!hasMovedFromStartKey && !movedAway && isActive && controller.isInputActive) {
                      longPressTriggered = true
                      val baseRect = bounds.rects[startKey]
                      symAlternates = alts
                      symAltRect = baseRect
                      symAltIndex =
                        if (baseRect != null) {
                          resolveAccentSelectionIndex(
                            pointerX = latestPos.x,
                            optionCount = alts.size,
                            keyCenterX = baseRect.center.x,
                            containerWidthPx = gridWidthPx,
                            desiredCellPx = accentCellPx,
                            barPaddingPx = accentBarPadPx,
                          )
                        } else {
                          0
                        }
                      popupKeyId = null
                      onKeyFeedback(KeyClickKind.MODIFIER, false, false, true)
                    }
                  }
              }
            }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                longJob?.cancel()
                change.consume()
                when {
                  symAlternates != null -> {
                    val picked = symAlternates?.getOrNull(symAltIndex)
                    if (picked != null) {
                      onKeyFeedback(KeyClickKind.STANDARD, true, false, true)
                      val charOverride = currentCharOverride
                      if (charOverride != null) {
                        charOverride(picked)
                      } else {
                        controller.onCharacterTap(picked, currentSettings)
                      }
                    }
                  }
                  !longPressTriggered -> {
                    val target =
                      bounds.findKeyAt(change.position, maxDistPx)
                        ?.takeIf { it in currentValidKeys }
                        ?: startKey
                    when (target) {
                      KEY_SYM_MODE -> {
                        onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        val nextLayer =
                          if (currentIsExtended) KeyboardLayer.SYMBOLS_123 else KeyboardLayer.SYMBOLS_EXT
                        val switchOverride = currentSwitchLayerOverride
                        if (switchOverride != null) {
                          switchOverride(nextLayer)
                        } else {
                          controller.setLayer(nextLayer)
                        }
                      }
                      KEY_BACKSPACE -> {
                        if (startKey != KEY_BACKSPACE) {
                          onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        }
                        val bsOverride = currentBackspaceOverride
                        if (bsOverride != null) {
                          bsOverride()
                        } else {
                          controller.onBackspaceTap(currentSettings)
                        }
                      }
                      else -> {
                        val charOverride = currentCharOverride
                        if (charOverride != null) {
                          charOverride(target)
                        } else {
                          controller.onCharacterTap(target, currentSettings)
                        }
                      }
                    }
                  }
                }
                break
              }

              val currPos = change.position
              latestPos = currPos
              if (symAlternates != null) {
                val base = symAltRect
                val opts = symAlternates
                if (base != null && opts != null) {
                  symAltIndex =
                    resolveAccentSelectionIndex(
                      pointerX = currPos.x,
                      optionCount = opts.size,
                      keyCenterX = base.center.x,
                      containerWidthPx = gridWidthPx,
                      desiredCellPx = accentCellPx,
                      barPaddingPx = accentBarPadPx,
                    )
                }
                change.consume()
              } else if (!longPressTriggered && !hasMovedFromStartKey && isCharKey) {
                val hoveredNow =
                  bounds.findKeyAt(currPos, maxDistPx)?.takeIf { it in currentValidKeys }
                if (shouldCancelHoldForMovement(
                    startX = startPos.x,
                    startY = startPos.y,
                    currX = currPos.x,
                    currY = currPos.y,
                    startKeyId = startKey,
                    hoveredKeyId = hoveredNow,
                    cancelRadiusPx = holdCancelSlopPx,
                    crossKeyRadiusPx = crossKeyCancelSlopPx,
                  )
                ) {
                  hasMovedFromStartKey = true
                  longJob?.cancel()
                }
              }
            }
          } finally {
            longJob?.cancel()
            if (backspaceRepeatStarted) {
              val bsRepeatEnd = currentBackspaceRepeatEndOverride
              if (bsRepeatEnd != null) {
                bsRepeatEnd()
              } else {
                controller.onBackspaceRepeatEnd(currentSettings)
              }
            }
            pressedKeyId = null
            popupKeyId = null
            symAlternates = null
            symAltRect = null
          }
        }
      },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(rowGap),
    ) {
      SymbolVisualRow(
        keys = row1,
        identitySalt = isExtended to language,
        pressedKeyId = pressedKeyId,
        theme = theme,
        keyHeight = keyHeight,
        keyGap = keyGap,
        transparency = transparency,
        charScale = charScale,
        bounds = bounds,
        trackHit = { ch -> Modifier.trackSymHit(ch) },
      )
      SymbolVisualRow(
        keys = row2,
        identitySalt = isExtended to language,
        pressedKeyId = pressedKeyId,
        theme = theme,
        keyHeight = keyHeight,
        keyGap = keyGap,
        transparency = transparency,
        charScale = charScale,
        bounds = bounds,
        trackHit = { ch -> Modifier.trackSymHit(ch) },
      )

      val symFunctionFontSp =
        (if (keyHeight < 38.dp) 13.5f else 15f) * (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(keyHeight),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
      ) {
        key(isExtended, KEY_SYM_MODE) {
          TrackKeyBoundsEffect(KEY_SYM_MODE, bounds)
          AppleKeycap(
            label =
              if (isExtended) {
                if (language == KeyboardLanguage.ARABIC) "١٢٣" else "123"
              } else {
                "=\\<"
              },
            isSpecial = true,
            isPressed = pressedKeyId == KEY_SYM_MODE,
            theme = theme,
            fontSizeSp = symFunctionFontSp,
            transparency = transparency,
            modifier = Modifier
              .weight(1.3f)
              .fillMaxHeight()
              .trackSymHit(KEY_SYM_MODE)
              .testTag("key_sym_toggle"),
          )
        }

        row3.forEach { ch ->
          key(isExtended, language, ch) {
            TrackKeyBoundsEffect(ch, bounds)
            AppleKeycap(
              label = ch,
              isSpecial = false,
              isPressed = pressedKeyId == ch,
              theme = theme,
              fontSizeSp = (if (keyHeight < 38.dp) 18f else 21f) * charScale.coerceIn(0.75f, 1.35f),
              transparency = transparency,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .trackSymHit(ch)
                .testTag("key_sym_$ch"),
            )
          }
        }

        key(isExtended, KEY_BACKSPACE) {
          TrackKeyBoundsEffect(KEY_BACKSPACE, bounds)
          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = pressedKeyId == KEY_BACKSPACE,
            theme = theme,
            transparency = transparency,
            modifier = Modifier
              .weight(1.3f)
              .fillMaxHeight()
              .trackSymHit(KEY_BACKSPACE)
              .testTag("key_sym_backspace"),
          ) {
            AppleDeleteIcon(
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(if (keyHeight < 38.dp) 20.dp else 23.dp),
            )
          }
        }
      }
    }

    val activePopup = popupKeyId
    val popupRect = activePopup?.let { bounds.rects[it] }
    val showPopup = settings.keyPopupEnabled && activePopup != null && popupRect != null && symAlternates == null
    KeyboardOverlayPopupHost(
      popupLabel = if (showPopup) activePopup else null,
      popupKeyRect = if (showPopup) popupRect else null,
      popupAnimation = settings.keyPopupAnimation,
      popupFontSizeSp = (if ((activePopup?.length ?: 0) > 1) 18f else 28f) * charScale.coerceIn(0.8f, 1.18f),
      accentAlternates = symAlternates,
      accentSelectedIndex = symAltIndex,
      accentKeyRect = symAltRect,
      accentCharScale = charScale,
      theme = theme,
      containerWidthPx = gridWidthPx,
      gridCoordinates = gridCoords,
    )
  }
}

@Composable
private fun SymbolVisualRow(
  keys: List<String>,
  identitySalt: Any,
  pressedKeyId: String?,
  theme: KeyboardThemeSpec,
  keyHeight: Dp,
  keyGap: Dp,
  transparency: Float,
  charScale: Float,
  bounds: KeyBoundsTracker,
  trackHit: (String) -> Modifier,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight),
    horizontalArrangement = Arrangement.spacedBy(keyGap),
  ) {
    keys.forEach { ch ->
      key(identitySalt, ch) {
        TrackKeyBoundsEffect(ch, bounds)
        AppleKeycap(
          label = ch,
          isSpecial = false,
          isPressed = pressedKeyId == ch,
          theme = theme,
          fontSizeSp = (if (ch.length > 1) 12.5f else if (keyHeight < 38.dp) 17f else 20f) * charScale.coerceIn(0.75f, 1.35f),
          transparency = transparency,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(trackHit(ch))
            .testTag("key_sym_$ch"),
        )
      }
    }
  }
}

@Composable
private fun BottomControlRow(
  language: KeyboardLanguage,
  enabledLanguageCount: Int,
  actionType: ImeActionType,
  leftLabel: String,
  showEmoji: Boolean = true,
  showGlobe: Boolean,
  showPunctuation: Boolean,
  showTashkeel: Boolean = false,
  keyPopupEnabled: Boolean = true,
  keyPopupAnimation: com.example.keyboard.theme.KeyPopupAnimation = com.example.keyboard.theme.KeyPopupAnimation.SPRING_BOUNCE,
  spaceSwipeAction: SpaceSwipeAction,
  spaceCursorHoldDelayMs: Int,
  allowSpaceCursorMode: Boolean = true,
  minimalSpaceBar: Boolean,
  globeKeyAction: GlobeKeyAction,
  keyHeight: Dp,
  keyGap: Dp,
  transparency: Float,
  charScale: Float,
  cancelToken: Int,
  onLeftSwitch: () -> Unit,
  onPunctuationTap: (String) -> Unit,
  onTashkeelTap: (String) -> Unit = {},
  onEmojiClick: () -> Unit,
  onGlobeClick: () -> Unit,
  onGlobeLongPress: (() -> Unit)?,
  onSpaceTap: () -> Unit,
  onSpaceCursorArmed: () -> Unit,
  onSpaceCursorActiveChanged: (Boolean) -> Unit = {},
  onSpaceTrackpadStep: (Int) -> Unit,
  onSpaceSwipeLanguage: (Int) -> Unit,
  onSpaceSwipeKeyboard: () -> Unit,
  onEnterTap: () -> Unit,
  theme: KeyboardThemeSpec,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val stepPx = with(density) { 8.dp.toPx() }
  val switchSwipeThresholdPx = with(density) { 26.dp.toPx() }
  val maxCtrlDistPx = with(density) { 24.dp.toPx() }
  val holdCancelSlopPx = with(density) { 12.dp.toPx() }
  val crossKeyCancelSlopPx = with(density) { 8.dp.toPx() }
  val accentCellPx = with(density) { 38.dp.toPx() }
  val accentBarPadPx = with(density) { 4.dp.toPx() }

  val isActionHighlighted = actionType != ImeActionType.RETURN
  val commaChar = if (language == KeyboardLanguage.ARABIC) "،" else ","

  val bounds = remember { KeyBoundsTracker() }
  var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var rowWidthPx by remember { mutableFloatStateOf(0f) }
  var pressedCtrl by remember { mutableStateOf<String?>(null) }
  var popupCtrlId by remember { mutableStateOf<String?>(null) }
  var tashkeelOptionsVisible by remember { mutableStateOf(false) }
  var tashkeelBaseRect by remember { mutableStateOf<Rect?>(null) }
  var tashkeelSelectedIndex by remember { mutableIntStateOf(ARABIC_TASHKEEL_OPTIONS.lastIndex) }

  val currentLeftSwitch by rememberUpdatedState(onLeftSwitch)
  val currentPunctuationTap by rememberUpdatedState(onPunctuationTap)
  val currentTashkeelTap by rememberUpdatedState(onTashkeelTap)
  val currentCommaChar by rememberUpdatedState(commaChar)
  val currentEmojiClick by rememberUpdatedState(onEmojiClick)
  val currentGlobeClick by rememberUpdatedState(onGlobeClick)
  val currentGlobeLong by rememberUpdatedState(onGlobeLongPress)
  val currentSpaceTap by rememberUpdatedState(onSpaceTap)
  val currentSpaceCursorArmed by rememberUpdatedState(onSpaceCursorArmed)
  val currentSpaceCursorActiveChanged by rememberUpdatedState(onSpaceCursorActiveChanged)
  val currentTrackpadStep by rememberUpdatedState(onSpaceTrackpadStep)
  val currentSwipeLang by rememberUpdatedState(onSpaceSwipeLanguage)
  val currentSwipeKeyboard by rememberUpdatedState(onSpaceSwipeKeyboard)
  val currentEnterTap by rememberUpdatedState(onEnterTap)
  val currentSpaceSwipeAction by rememberUpdatedState(spaceSwipeAction)
  val currentSpaceCursorHoldDelayMs by rememberUpdatedState(spaceCursorHoldDelayMs)
  val currentAllowSpaceCursorMode by rememberUpdatedState(allowSpaceCursorMode)
  val currentShowTashkeel by rememberUpdatedState(showTashkeel && !showPunctuation)

  fun Modifier.trackCtrl(id: String): Modifier =
    this.onGloballyPositioned { coords -> bounds.updateChild(id, coords) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight)
      .onGloballyPositioned { coords ->
        bounds.updateRoot(coords)
        rowCoords = coords
        rowWidthPx = coords.size.width.toFloat()
      }
      .pointerInput(
        cancelToken,
        spaceSwipeAction,
        spaceCursorHoldDelayMs,
        allowSpaceCursorMode,
        globeKeyAction,
        showEmoji,
        showGlobe,
        showPunctuation,
        showTashkeel,
      ) {
        val touchSlopPx = with(density) { 10.dp.toPx() }
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startPos = down.position
          val startCtrl = bounds.findKeyAt(startPos, maxCtrlDistPx) ?: return@awaitEachGesture
          down.consume()
          pressedCtrl = startCtrl
          tashkeelOptionsVisible = false
          tashkeelBaseRect = null
          if (startCtrl == CTRL_TASHKEEL) {
            popupCtrlId = CTRL_TASHKEEL
          } else {
            popupCtrlId = null
          }

          val startX = startPos.x
          var latestPos = startPos
          var latestSpaceX = startX
          var lastStepX = startX
          var isDraggingSpace = false
          var hasMovedFromTashkeel = false
          var hasTriggeredSpaceSwitch = false
          var cursorModeArmed = false
          var isCursorSliding = false
          var longGlobeTriggered = false
          var globeLongJob: Job? = null
          var cursorArmJob: Job? = null
          var tashkeelHoldJob: Job? = null

          try {
            if (startCtrl == CTRL_GLOBE && currentGlobeLong != null) {
              globeLongJob =
                scope.launch {
                  delay(420L)
                  longGlobeTriggered = true
                  pressedCtrl = null
                  currentGlobeLong?.invoke()
                }
            } else if (startCtrl == CTRL_TASHKEEL && currentShowTashkeel) {
              tashkeelHoldJob =
                scope.launch {
                  delay(380L)
                  val hoveredNow = bounds.findKeyAt(latestPos, maxCtrlDistPx)
                  val movedAway =
                    shouldCancelHoldForMovement(
                      startX = startPos.x,
                      startY = startPos.y,
                      currX = latestPos.x,
                      currY = latestPos.y,
                      startKeyId = CTRL_TASHKEEL,
                      hoveredKeyId = hoveredNow,
                      cancelRadiusPx = holdCancelSlopPx,
                      crossKeyRadiusPx = crossKeyCancelSlopPx,
                    )
                  if (!hasMovedFromTashkeel && !movedAway && isActive) {
                    val baseRect = bounds.rects[CTRL_TASHKEEL]
                    tashkeelOptionsVisible = true
                    tashkeelBaseRect = baseRect
                    tashkeelSelectedIndex =
                      if (baseRect != null) {
                        resolveAccentSelectionIndex(
                          pointerX = latestPos.x,
                          optionCount = ARABIC_TASHKEEL_OPTIONS.size,
                          keyCenterX = baseRect.center.x,
                          containerWidthPx = rowWidthPx,
                          desiredCellPx = accentCellPx,
                          barPaddingPx = accentBarPadPx,
                        )
                      } else {
                        ARABIC_TASHKEEL_OPTIONS.lastIndex
                      }
                    popupCtrlId = null
                  }
                }
            } else if (
              startCtrl == CTRL_SPACE &&
                currentAllowSpaceCursorMode &&
                (currentSpaceSwipeAction == SpaceSwipeAction.CURSOR_CONTROL ||
                  currentSpaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE)
            ) {
              cursorArmJob =
                scope.launch {
                  delay(currentSpaceCursorHoldDelayMs.toLong().coerceIn(80L, 800L))
                  if (!hasTriggeredSpaceSwitch && !isDraggingSpace) {
                    cursorModeArmed = true
                    lastStepX = latestSpaceX
                    currentSpaceCursorActiveChanged(true)
                    currentSpaceCursorArmed()
                  }
                }
            }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break

              if (!change.pressed) {
                globeLongJob?.cancel()
                cursorArmJob?.cancel()
                tashkeelHoldJob?.cancel()
                change.consume()
                if (tashkeelOptionsVisible) {
                  val picked = ARABIC_TASHKEEL_OPTIONS.getOrNull(tashkeelSelectedIndex)?.diacritic
                  if (picked != null) {
                    currentTashkeelTap(picked)
                  }
                } else if (!isDraggingSpace && !cursorModeArmed && !longGlobeTriggered) {
                  val target =
                    if (startCtrl == CTRL_SPACE) CTRL_SPACE
                    else (bounds.findKeyAt(change.position, maxCtrlDistPx) ?: startCtrl)
                  when (target) {
                    CTRL_LEFT_SWITCH -> currentLeftSwitch()
                    CTRL_COMMA -> currentPunctuationTap(currentCommaChar)
                    CTRL_EMOJI -> currentEmojiClick()
                    CTRL_GLOBE -> currentGlobeClick()
                    CTRL_SPACE -> currentSpaceTap()
                    CTRL_PERIOD -> currentPunctuationTap(".")
                    CTRL_TASHKEEL -> currentTashkeelTap(TASHKEEL_DEFAULT_CHAR)
                    CTRL_ENTER -> currentEnterTap()
                  }
                }
                break
              }

              val currPos = change.position
              latestPos = currPos

              if (tashkeelOptionsVisible) {
                val base = tashkeelBaseRect
                if (base != null) {
                  tashkeelSelectedIndex =
                    resolveAccentSelectionIndex(
                      pointerX = currPos.x,
                      optionCount = ARABIC_TASHKEEL_OPTIONS.size,
                      keyCenterX = base.center.x,
                      containerWidthPx = rowWidthPx,
                      desiredCellPx = accentCellPx,
                      barPaddingPx = accentBarPadPx,
                    )
                }
                change.consume()
                continue
              }

              if (startCtrl == CTRL_TASHKEEL && !hasMovedFromTashkeel) {
                val hoveredNow = bounds.findKeyAt(currPos, maxCtrlDistPx)
                if (shouldCancelHoldForMovement(
                    startX = startPos.x,
                    startY = startPos.y,
                    currX = currPos.x,
                    currY = currPos.y,
                    startKeyId = CTRL_TASHKEEL,
                    hoveredKeyId = hoveredNow,
                    cancelRadiusPx = holdCancelSlopPx,
                    crossKeyRadiusPx = crossKeyCancelSlopPx,
                  )
                ) {
                  hasMovedFromTashkeel = true
                  tashkeelHoldJob?.cancel()
                }
              }

              if (startCtrl == CTRL_SPACE) {
                val currX = currPos.x
                latestSpaceX = currX
                val totalDx = currX - startX
                when (currentSpaceSwipeAction) {
                  SpaceSwipeAction.CURSOR_CONTROL -> {
                    if (currentAllowSpaceCursorMode) {
                      if (!cursorModeArmed && !isDraggingSpace && abs(totalDx) > touchSlopPx) {
                        cursorArmJob?.cancel()
                        isDraggingSpace = true
                        cursorModeArmed = true
                        lastStepX = currX
                        currentSpaceCursorActiveChanged(true)
                        currentSpaceCursorArmed()
                      }
                      if (cursorModeArmed) {
                        isDraggingSpace = true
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
                  SpaceSwipeAction.SWITCH_LANGUAGE -> {
                    if (cursorModeArmed) {
                      if (!isCursorSliding) {
                        isCursorSliding = true
                        isDraggingSpace = true
                      }
                      change.consume()
                      val delta = currX - lastStepX
                      if (abs(delta) >= stepPx) {
                        val steps = (delta / stepPx).toInt()
                        lastStepX += steps * stepPx
                        currentTrackpadStep(steps)
                      }
                    } else if (!hasTriggeredSpaceSwitch) {
                      if (!isDraggingSpace && abs(totalDx) > touchSlopPx) {
                        isDraggingSpace = true
                      }
                      if (abs(totalDx) >= switchSwipeThresholdPx) {
                        hasTriggeredSpaceSwitch = true
                        cursorArmJob?.cancel()
                        currentSpaceCursorActiveChanged(false)
                        change.consume()
                        currentSwipeLang(if (totalDx > 0f) 1 else -1)
                      }
                    }
                  }
                  SpaceSwipeAction.SWITCH_KEYBOARD -> {
                    if (!isDraggingSpace && abs(totalDx) > touchSlopPx) {
                      isDraggingSpace = true
                    }
                    if (!hasTriggeredSpaceSwitch && abs(totalDx) >= switchSwipeThresholdPx) {
                      hasTriggeredSpaceSwitch = true
                      change.consume()
                      currentSwipeKeyboard()
                    }
                  }
                }
              }
            }
          } finally {
            globeLongJob?.cancel()
            cursorArmJob?.cancel()
            tashkeelHoldJob?.cancel()
            currentSpaceCursorActiveChanged(false)
            pressedCtrl = null
            popupCtrlId = null
            tashkeelOptionsVisible = false
            tashkeelBaseRect = null
          }
        }
      },
  ) {
    val totalWidth = maxWidth
    val totalWidthPx = with(density) { totalWidth.toPx() }
    val keyGapPx = with(density) { keyGap.toPx() }

    val hasComma = showPunctuation
    val hasEmoji = showEmoji
    val hasGlobe = showGlobe && !showPunctuation
    val hasPeriod = showPunctuation
    val hasTashkeel = showTashkeel && !showPunctuation
    val enterBoostUnits = if (hasTashkeel) 0.85f else 0f

    val leftItemCount = 1 + (if (hasComma) 1 else 0) + (if (hasEmoji) 1 else 0) + (if (hasGlobe) 1 else 0)
    val rightItemCount = 1 + (if (hasPeriod) 1 else 0) + (if (hasTashkeel) 1 else 0)

    val extraLeftItems = (leftItemCount - 2).coerceAtLeast(0)
    val extraRightItems = (rightItemCount - 2).coerceAtLeast(0)
    val totalExtraItems = extraLeftItems + extraRightItems

    val geometry =
      computeIosBottomRowGeometry(
        totalWidthPx = totalWidthPx,
        keyGapPx = keyGapPx,
        isLatin = language != KeyboardLanguage.ARABIC,
        extraItemsCount = totalExtraItems,
        extraLeftItems = extraLeftItems,
        extraRightItems = extraRightItems,
        extraRightWeightUnits = enterBoostUnits,
      )

    val leftClusterWidth = with(density) { geometry.leftClusterWidth.toDp() }
    val spaceWidth = with(density) { geometry.spaceWidth.toDp() }
    val rightClusterWidth = with(density) { geometry.rightClusterWidth.toDp() }

    val leftWeights =
      computeLeftClusterWeights(
        showPunctuation = showPunctuation,
        showEmoji = hasEmoji,
        showGlobe = hasGlobe,
      )

    Row(
      modifier = Modifier.fillMaxSize(),
      horizontalArrangement = Arrangement.spacedBy(keyGap),
    ) {
      val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
      val functionFontSp = (if (keyHeight < 38.dp) 13.5f else 15f) * modScale

      // 1. Left Cluster
      Box(
        modifier = Modifier
          .width(leftClusterWidth)
          .fillMaxHeight(),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(keyGap),
        ) {
          TrackKeyBoundsEffect(CTRL_LEFT_SWITCH, bounds)
          AppleKeycap(
            label = leftLabel,
            isSpecial = true,
            isPressed = pressedCtrl == CTRL_LEFT_SWITCH,
            theme = theme,
            fontSizeSp = functionFontSp,
            transparency = transparency,
            modifier = Modifier
              .weight(leftWeights.switchWeight)
              .fillMaxHeight()
              .trackCtrl(CTRL_LEFT_SWITCH)
              .testTag("key_layer_switch"),
          )

          if (showPunctuation) {
            key(CTRL_COMMA, commaChar) {
              TrackKeyBoundsEffect(CTRL_COMMA, bounds)
              AppleKeycap(
                label = commaChar,
                isSpecial = true,
                isPressed = pressedCtrl == CTRL_COMMA,
                theme = theme,
                fontSizeSp = (if (keyHeight < 38.dp) 18f else 21f) * charScale.coerceIn(0.75f, 1.35f),
                transparency = transparency,
                modifier = Modifier
                  .weight(leftWeights.commaWeight)
                  .fillMaxHeight()
                  .trackCtrl(CTRL_COMMA)
                  .testTag("key_comma"),
              )
            }
          }

          if (showEmoji) {
            key(CTRL_EMOJI) {
              TrackKeyBoundsEffect(CTRL_EMOJI, bounds)
              AppleKeycap(
                label = "",
                isSpecial = true,
                isPressed = pressedCtrl == CTRL_EMOJI,
                theme = theme,
                transparency = transparency,
                modifier = Modifier
                  .weight(leftWeights.emojiWeight)
                  .fillMaxHeight()
                  .trackCtrl(CTRL_EMOJI)
                  .testTag("key_emoji"),
              ) {
                AppleIosEmojiIcon(
                  tint = Color(theme.specialKeyTextColor),
                  isDark = theme.isDark,
                  modifier = Modifier.size(if (keyHeight < 38.dp) 19.5.dp else 22.dp),
                )
              }
            }
          }

          if (hasGlobe) {
            key(CTRL_GLOBE) {
              TrackKeyBoundsEffect(CTRL_GLOBE, bounds)
              AppleKeycap(
                label = "",
                isSpecial = true,
                isPressed = pressedCtrl == CTRL_GLOBE,
                theme = theme,
                transparency = transparency,
                modifier = Modifier
                  .weight(leftWeights.globeWeight)
                  .fillMaxHeight()
                  .trackCtrl(CTRL_GLOBE)
                  .testTag("key_globe"),
              ) {
                AppleIosGlobeIcon(
                  tint = Color(theme.specialKeyTextColor),
                  isDark = theme.isDark,
                  modifier = Modifier
                    .semantics { contentDescription = "Switch language or keyboard" }
                    .size(if (keyHeight < 38.dp) 19.5.dp else 22.dp),
                )
              }
            }
          }
        }
      }

      // 2. Spacebar (precisely bounded from left edge of 'x' to right edge of 'n')
      val useMinimalSpace = minimalSpaceBar && enabledLanguageCount > 1
      val spaceLabel =
        when {
          spaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE && enabledLanguageCount > 1 ->
            "‹ ${language.nativeName} ›"
          spaceSwipeAction == SpaceSwipeAction.SWITCH_KEYBOARD ->
            "‹ ${language.nativeName} ›"
          else -> language.nativeName
        }

      TrackKeyBoundsEffect(CTRL_SPACE, bounds)
      AppleKeycap(
        label = "",
        isSpecial = false,
        isPressed = pressedCtrl == CTRL_SPACE,
        theme = theme,
        transparency = transparency,
        modifier = Modifier
          .width(spaceWidth)
          .fillMaxHeight()
          .trackCtrl(CTRL_SPACE)
          .testTag("key_space"),
      ) {
        if (useMinimalSpace) {
          val isArabicBadge = language == KeyboardLanguage.ARABIC
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(end = 7.dp, bottom = 3.5.dp),
          ) {
            Text(
              text = language.shortBadge,
              color = Color(theme.keyTextColor).copy(alpha = 0.58f),
              fontFamily = LocalKeyboardFontFamily.current,
              fontWeight = FontWeight.Bold,
              fontSize = if (keyHeight < 38.dp) 9.5.sp else 10.5.sp,
              letterSpacing = if (isArabicBadge) 0.sp else (-0.3).sp,
              style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
              maxLines = 1,
              softWrap = false,
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .graphicsLayer {
                  scaleX = if (isArabicBadge) 0.90f else 0.84f
                  transformOrigin = TransformOrigin(1f, 1f)
                }
                .testTag("space_minimal_lang_badge"),
            )
          }
        } else {
          Text(
            text = spaceLabel,
            color = Color(theme.keyTextColor).copy(alpha = 0.58f),
            fontFamily = LocalKeyboardFontFamily.current,
            fontWeight = FontWeight.Normal,
            fontSize = if (keyHeight < 38.dp) 11.5.sp else 13.sp,
          )
        }
      }

      // 3. Right Cluster (optional Arabic Tashkeel / period in symbols + Return / Enter)
      Box(
        modifier = Modifier
          .width(rightClusterWidth)
          .fillMaxHeight(),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(keyGap),
        ) {
          if (showPunctuation) {
            key(CTRL_PERIOD) {
              TrackKeyBoundsEffect(CTRL_PERIOD, bounds)
              AppleKeycap(
                label = ".",
                isSpecial = true,
                isPressed = pressedCtrl == CTRL_PERIOD,
                theme = theme,
                fontSizeSp = (if (keyHeight < 38.dp) 18f else 21f) * charScale.coerceIn(0.75f, 1.35f),
                transparency = transparency,
                modifier = Modifier
                  .weight(1.0f)
                  .fillMaxHeight()
                  .trackCtrl(CTRL_PERIOD)
                  .testTag("key_period"),
              )
            }
          }

          if (hasTashkeel) {
            key(CTRL_TASHKEEL) {
              TrackKeyBoundsEffect(CTRL_TASHKEEL, bounds)
              AppleKeycap(
                label = "",
                isSpecial = false,
                isPressed = pressedCtrl == CTRL_TASHKEEL,
                theme = theme,
                transparency = transparency,
                modifier = Modifier
                  .weight(1.0f)
                  .fillMaxHeight()
                  .trackCtrl(CTRL_TASHKEEL)
                  .testTag("key_tashkeel"),
              ) {
                AppleIosTashkeelIcon(
                  tint = Color(theme.keyTextColor),
                  modifier = Modifier
                    .semantics { contentDescription = "Arabic diacritics" }
                    .size(if (keyHeight < 38.dp) 19.5.dp else 22.dp),
                )
              }
            }
          }

          TrackKeyBoundsEffect(CTRL_ENTER, bounds)
          AppleKeycap(
            label = "",
            isSpecial = !isActionHighlighted,
            isPressed = pressedCtrl == CTRL_ENTER,
            isHighlighted = isActionHighlighted,
            theme = theme,
            transparency = transparency,
            modifier = Modifier
              .weight(
                when {
                  hasTashkeel -> 1.38f + enterBoostUnits
                  showPunctuation -> 1.38f
                  else -> 1.0f
                },
              )
              .fillMaxHeight()
              .trackCtrl(CTRL_ENTER)
              .testTag("key_return"),
          ) {
            DynamicEnterKeyContent(
              actionType = actionType,
              tint =
                if (isActionHighlighted) Color(theme.onAccentColor)
                else Color(theme.specialKeyTextColor),
              fontSizeSp = functionFontSp,
            )
          }
        }
      }
    }

    val activeCtrlPopup =
      popupCtrlId?.takeIf { it == CTRL_TASHKEEL && keyPopupEnabled && !tashkeelOptionsVisible }
    val ctrlPopupRect = activeCtrlPopup?.let { bounds.rects[it] }
    val tashkeelAltLabels =
      if (tashkeelOptionsVisible) ARABIC_TASHKEEL_OPTIONS.map { it.displayLabel } else null
    KeyboardOverlayPopupHost(
      popupLabel = if (activeCtrlPopup != null && ctrlPopupRect != null) TASHKEEL_KEY_LABEL else null,
      popupKeyRect = ctrlPopupRect,
      popupAnimation = keyPopupAnimation,
      popupFontSizeSp = 28f * charScale.coerceIn(0.8f, 1.18f),
      accentAlternates = tashkeelAltLabels,
      accentSelectedIndex = tashkeelSelectedIndex,
      accentKeyRect = if (tashkeelOptionsVisible) tashkeelBaseRect else null,
      accentCharScale = charScale,
      theme = theme,
      containerWidthPx = rowWidthPx,
      gridCoordinates = rowCoords,
      popupIcon =
        if (activeCtrlPopup != null && ctrlPopupRect != null) {
          {
            AppleIosTashkeelIcon(
              tint = Color(theme.popupTextColor),
              modifier = Modifier.size(28.dp),
            )
          }
        } else {
          null
        },
    )
  }
}
