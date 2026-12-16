package com.example.keyboard.ui

import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.keyboard.theme.WallpaperManagerHelper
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
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import com.example.keyboard.audio.KeyClickKind
import com.example.keyboard.audio.KeyClickSoundPlayer
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.ShiftState
import com.example.keyboard.engine.SystemEmojiCatalog
import com.example.keyboard.engine.VoiceDictationState
import com.example.keyboard.engine.VoiceImeManager
import com.example.keyboard.engine.VoiceRecognitionStatus
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.rememberKeyboardFontFamily
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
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
        row2SidePaddingDp = 16,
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
        row2SidePaddingDp = 16,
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

private const val KEY_SHIFT = "__shift__"
private const val KEY_BACKSPACE = "__backspace__"
private const val KEY_SYM_MODE = "__sym_mode__"

private const val CTRL_LEFT_SWITCH = "__ctrl_left__"
private const val CTRL_COMMA = "__ctrl_comma__"
private const val CTRL_EMOJI = "__ctrl_emoji__"
private const val CTRL_GLOBE = "__ctrl_globe__"
private const val CTRL_SPACE = "__ctrl_space__"
private const val CTRL_PERIOD = "__ctrl_period__"
private const val CTRL_ENTER = "__ctrl_enter__"

@Composable
fun AppleStyleKeyboard(
  controller: GlideKeyController,
  settings: KeyboardSettings,
  isSystemDark: Boolean,
  clipboardSnippets: List<ClipboardSnippet> = emptyList(),
  quickPasteText: String? = null,
  voiceState: VoiceDictationState = VoiceDictationState(),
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
  onStartVoiceListening: (() -> Unit)? = null,
  onStopVoiceListening: (() -> Unit)? = null,
  onOpenImeSettings: (() -> Unit)? = null,
  onOpenSpeechSettings: (() -> Unit)? = null,
  onOpenAppSettings: (() -> Unit)? = null,
  bottomInsetsModifier: Modifier = Modifier,
  modifier: Modifier = Modifier,
) {
  val uiState by controller.uiState.collectAsState()
  val cancelToken by controller.gestureCancelToken.collectAsState()
  val activeLanguage = remember(settings.activeLanguageCode) {
    KeyboardLanguage.fromCode(settings.activeLanguageCode)
  }

  var isStripToolsExpanded by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    SystemEmojiCatalog.ensureLoaded()
  }

  LaunchedEffect(activeLanguage) {
    controller.syncLanguage(activeLanguage, settings)
  }

  LaunchedEffect(uiState.layer) {
    if (uiState.layer == KeyboardLayer.CLIPBOARD) {
      isStripToolsExpanded = true
      onSyncSystemClipboard?.invoke()
    } else if (uiState.layer == KeyboardLayer.VOICE) {
      isStripToolsExpanded = true
    } else {
      if (voiceState.status == VoiceRecognitionStatus.CONNECTING) {
        onStopVoiceListening?.invoke()
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      onStopVoiceListening?.invoke()
    }
  }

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

  val heightScale = settings.keyboardHeightScale.coerceIn(0.75f, 1.35f)
  val padDp = settings.keyPaddingDp.coerceIn(2f, 10f)

  val keyHeight = ((if (isLandscape) 32f else 46f) * heightScale).dp
  val keyGap = padDp.dp
  val rowGap = if (isLandscape) (padDp * 0.7f).coerceAtLeast(2.5f).dp else (padDp + 3f).dp
  val stripHeight = ((if (isLandscape) 30f else 40f) * (1f + (heightScale - 1f) * 0.45f)).dp
  val numRowHeight = ((if (isLandscape) 28f else 38f) * heightScale).dp
  val numPadKeyHeight = ((if (isLandscape) 34f else 48f) * heightScale).dp

  val extraNumRowHeight = if (settings.showNumberRow) numRowHeight + rowGap else 0.dp
  val mainLayerHeight =
    keyHeight * 4 + rowGap * 3 + 6.dp + extraNumRowHeight + (if (settings.showSuggestionStrip) stripHeight else 4.dp)

  val transparency = settings.keyboardTransparency
  val effectiveAlpha =
    if (hasWallpaper) {
      val effectiveTrans = if (transparency <= 0.01f) 0.38f else transparency
      (1f - effectiveTrans * 0.75f).coerceIn(0.18f, 0.75f)
    } else {
      (1f - transparency * 0.90f).coerceIn(0.15f, 1f)
    }
  val charScale = settings.characterSizeScale.coerceIn(0.75f, 1.35f)

  fun performTapFeedback(
    soundKind: KeyClickKind = KeyClickKind.STANDARD,
    playSound: Boolean = true,
    isRepeat: Boolean = false,
    triggerHaptic: Boolean = true,
  ) {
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

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalKeyboardFontFamily provides keyboardFontFamily,
  ) {
    Box(modifier = modifier.fillMaxWidth()) {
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

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color(theme.backgroundColor).copy(alpha = effectiveAlpha),
                Color(theme.backgroundSecondaryColor).copy(alpha = effectiveAlpha),
              )
            )
          )
          .then(bottomInsetsModifier)
          .padding(
            start = sideMargin,
            end = sideMargin,
            bottom = if (isLandscape) 4.dp else 6.dp,
          ),
      ) {
      if (uiState.layer == KeyboardLayer.EMOJI) {
        EmojiKeyboardLayer(
          theme = theme,
          totalHeight = mainLayerHeight,
          transparency = transparency,
          recentEmojis = settings.recentEmojis,
          charScale = charScale,
          keyGap = keyGap,
          rowGap = rowGap,
          cancelToken = cancelToken,
          isInputActive = { controller.isInputActive },
          onEmojiClick = { emoji ->
            performTapFeedback(KeyClickKind.STANDARD)
            controller.onEmojiSelected(emoji)
            onRecordRecentEmoji?.invoke(emoji)
          },
          onBackToAbc = {
            performTapFeedback(KeyClickKind.MODIFIER)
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
      } else if (uiState.layer == KeyboardLayer.NUMBER_PAD) {
        Spacer(modifier = Modifier.height(4.dp))
        NumberPadLayer(
          theme = theme,
          actionType = uiState.imeActionType,
          keyHeight = numPadKeyHeight,
          rowGap = rowGap,
          keyGap = keyGap,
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
      } else {
        val utilityPanelHeight = keyHeight * 4 + rowGap * 3 + 6.dp + extraNumRowHeight
        val showStripHere =
          settings.showSuggestionStrip ||
            uiState.layer == KeyboardLayer.CLIPBOARD ||
            uiState.layer == KeyboardLayer.VOICE

        val effectiveQuickPaste =
          if (settings.clipboardEnabled && settings.showQuickPasteSuggestion) quickPasteText
          else null
        val pinnedQuickSnippet =
          if (settings.clipboardEnabled && settings.showQuickPasteSuggestion && !uiState.hasActiveWordPrefix) {
            clipboardSnippets.firstOrNull { it.isPinned && !it.isSensitive }?.text
          } else {
            null
          }

        if (showStripHere) {
          SuggestionStrip(
            suggestions = uiState.suggestions,
            liveSwipeWord = uiState.liveSwipeCandidate,
            theme = theme,
            stripHeight = stripHeight,
            transparency = transparency,
            isToolsExpanded = isStripToolsExpanded,
            isClipboardActive = uiState.layer == KeyboardLayer.CLIPBOARD,
            isVoiceActive = uiState.layer == KeyboardLayer.VOICE,
            quickPasteText = effectiveQuickPaste,
            pinnedQuickSnippet = pinnedQuickSnippet,
            onToggleTools = {
              performTapFeedback(KeyClickKind.MODIFIER)
              if (isStripToolsExpanded) {
                isStripToolsExpanded = false
                if (uiState.layer == KeyboardLayer.CLIPBOARD || uiState.layer == KeyboardLayer.VOICE) {
                  onStopVoiceListening?.invoke()
                  controller.setLayer(KeyboardLayer.QWERTY)
                }
              } else {
                isStripToolsExpanded = true
              }
            },
            onOpenClipboard = {
              performTapFeedback(KeyClickKind.MODIFIER)
              if (uiState.layer == KeyboardLayer.CLIPBOARD) {
                controller.setLayer(KeyboardLayer.QWERTY)
              } else {
                onStopVoiceListening?.invoke()
                onSyncSystemClipboard?.invoke()
                controller.setLayer(KeyboardLayer.CLIPBOARD)
              }
            },
            onOpenVoice = {
              performTapFeedback(KeyClickKind.MODIFIER)
              if (uiState.layer == KeyboardLayer.VOICE) {
                onStopVoiceListening?.invoke()
                controller.setLayer(KeyboardLayer.QWERTY)
              } else {
                controller.setLayer(KeyboardLayer.VOICE)
                onStartVoiceListening?.invoke()
              }
            },
            onOpenSettings = {
              performTapFeedback(KeyClickKind.MODIFIER)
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
            onSuggestionClick = { word ->
              performTapFeedback(KeyClickKind.STANDARD)
              controller.onSuggestionTapped(word, currentSettings)
            },
          )
        } else {
          Spacer(modifier = Modifier.height(4.dp))
        }

        when (uiState.layer) {
          KeyboardLayer.CLIPBOARD -> {
            ClipboardKeyboardPanel(
              snippets = clipboardSnippets,
              clipboardEnabled = settings.clipboardEnabled,
              onToggleClipboardEnabled = { enabled ->
                performTapFeedback(KeyClickKind.MODIFIER)
                onToggleClipboardEnabled?.invoke(enabled)
              },
              theme = theme,
              panelHeight = utilityPanelHeight,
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
                performTapFeedback(KeyClickKind.MODIFIER)
                onTogglePinSnippet?.invoke(id)
              },
              onDeleteSnippet = { id ->
                performTapFeedback(KeyClickKind.MODIFIER)
                onDeleteClipboardSnippet?.invoke(id)
              },
              onClearUnpinned = {
                performTapFeedback(KeyClickKind.MODIFIER)
                onClearUnpinnedClipboard?.invoke()
              },
              onPruneExpired = {
                onSyncSystemClipboard?.invoke()
              },
              onBackToAbc = {
                performTapFeedback(KeyClickKind.MODIFIER)
                isStripToolsExpanded = false
                controller.setLayer(KeyboardLayer.QWERTY)
              },
            )
          }
          KeyboardLayer.VOICE -> {
            VoiceDictationPanel(
              voiceState = voiceState,
              language = activeLanguage,
              theme = theme,
              panelHeight = utilityPanelHeight,
              transparency = transparency,
              onStartListening = {
                performTapFeedback(KeyClickKind.MODIFIER)
                onStartVoiceListening?.invoke()
              },
              onStopListening = {
                performTapFeedback(KeyClickKind.MODIFIER)
                onStopVoiceListening?.invoke()
              },
              onOpenImeSettings = {
                performTapFeedback(KeyClickKind.MODIFIER)
                if (onOpenImeSettings != null) {
                  onOpenImeSettings()
                } else {
                  VoiceImeManager.openInputMethodSettings(context)
                }
              },
              onSwitchSystemKeyboard = {
                performTapFeedback(KeyClickKind.MODIFIER)
                onSwitchSystemKeyboard?.invoke()
              },
              onOpenSpeechSettings = {
                performTapFeedback(KeyClickKind.MODIFIER)
                if (onOpenSpeechSettings != null) {
                  onOpenSpeechSettings()
                } else {
                  VoiceImeManager.openGoogleSpeechSettings(context)
                }
              },
              onBackspaceTap = {
                performTapFeedback(KeyClickKind.MODIFIER)
                controller.onBackspaceWordTap(currentSettings)
              },
              onBackspaceRepeatStart = {
                controller.onBackspaceWordTap(currentSettings)
                performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = true, triggerHaptic = true)
              },
              onBackspaceRepeatStep = {
                controller.onBackspaceRepeatStep(deleteWholeWord = true)
                performTapFeedback(KeyClickKind.MODIFIER, playSound = true, isRepeat = true, triggerHaptic = false)
              },
              onBackspaceRepeatEnd = {
                controller.onBackspaceRepeatEnd(currentSettings)
              },
              onDoneToKeyboard = {
                performTapFeedback(KeyClickKind.MODIFIER)
                onStopVoiceListening?.invoke()
                isStripToolsExpanded = false
                controller.setLayer(KeyboardLayer.QWERTY)
              },
            )
          }
          else -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = (padDp * 0.8f).dp, vertical = 3.dp),
              verticalArrangement = Arrangement.spacedBy(rowGap),
            ) {
              when (uiState.layer) {
                KeyboardLayer.QWERTY -> {
                  QwertyGridOnly(
                    language = activeLanguage,
                    controller = controller,
                    uiStateShift = uiState.shiftState,
                    settings = settings,
                    theme = theme,
                    keyHeight = keyHeight,
                    rowGap = rowGap,
                    keyGap = keyGap,
                    numRowHeight = numRowHeight,
                    transparency = transparency,
                    charScale = charScale,
                    cancelToken = cancelToken,
                    onKeyFeedback = ::performTapFeedback,
                  )
                }
                KeyboardLayer.SYMBOLS_123, KeyboardLayer.SYMBOLS_EXT -> {
                  SymbolsGridOnly(
                    language = activeLanguage,
                    isExtended = uiState.layer == KeyboardLayer.SYMBOLS_EXT,
                    controller = controller,
                    settings = settings,
                    theme = theme,
                    keyHeight = keyHeight,
                    rowGap = rowGap,
                    keyGap = keyGap,
                    transparency = transparency,
                    charScale = charScale,
                    cancelToken = cancelToken,
                    onKeyFeedback = ::performTapFeedback,
                  )
                }
                else -> Unit
              }

              val isSymbols =
                uiState.layer == KeyboardLayer.SYMBOLS_123 || uiState.layer == KeyboardLayer.SYMBOLS_EXT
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
                actionType = uiState.imeActionType,
                leftLabel = leftSwitchLabel,
                showGlobe = showGlobeButton,
                showPunctuation = isSymbols,
                spaceSwipeAction = settings.spaceSwipeAction,
                spaceCursorHoldDelayMs = settings.spaceCursorHoldDelayMs,
                minimalSpaceBar = settings.minimalSpaceBar,
                globeKeyAction = settings.globeKeyAction,
                keyHeight = keyHeight,
                keyGap = keyGap,
                transparency = transparency,
                charScale = charScale,
                cancelToken = cancelToken,
                onLeftSwitch = {
                  performTapFeedback(KeyClickKind.MODIFIER)
                  controller.setLayer(
                    if (isSymbols) KeyboardLayer.QWERTY else KeyboardLayer.SYMBOLS_123
                  )
                },
                onPunctuationTap = { ch ->
                  performTapFeedback(KeyClickKind.STANDARD)
                  controller.onCharacterTap(ch, settings)
                },
                onEmojiClick = {
                  performTapFeedback(KeyClickKind.MODIFIER)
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
                  controller.onSpaceTap(settings)
                },
                onSpaceCursorArmed = {
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                },
                onSpaceTrackpadStep = { delta ->
                  performTapFeedback(KeyClickKind.MODIFIER, playSound = false)
                  controller.onSpaceTrackpadMove(delta)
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
                  controller.onEnterTap(settings)
                },
                theme = theme,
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
  onKeyFeedback: (KeyClickKind, Boolean, Boolean, Boolean) -> Unit,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val layoutSpec = remember(language) { layoutForLanguage(language) }

  val bounds = remember { KeyBoundsTracker() }
  var gridWidthPx by remember { mutableFloatStateOf(0f) }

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
        gridWidthPx = coords.size.width.toFloat()
      }
      .pointerInput(settings.gestureTypingEnabled, language, cancelToken) {
        val touchSlopPx = with(density) { 14.dp.toPx() }
        val accentCellPx = with(density) { 38.dp.toPx() }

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
                    controller.onBackspaceRepeatStart(currentSettings)
                    onKeyFeedback(KeyClickKind.MODIFIER, true, true, true)
                    delay(50L)
                    var tick = 1
                    while (isActive && controller.isInputActive) {
                      controller.onBackspaceRepeatStep(deleteWholeWord = false)
                      onKeyFeedback(KeyClickKind.MODIFIER, true, true, tick % 2 == 0)
                      tick++
                      delay(if (tick <= 8) 50L else 42L)
                    }
                  }
                } else {
                  delay(380L)
                  if (!isSwiping && isActive && controller.isInputActive && isLetterKey) {
                    longPressTriggered = true
                    val alts = ACCENT_ALTERNATES[startKey]
                    if (alts != null) {
                      val formatted =
                        if (!currentLanguage.hasShiftCase || currentShift == ShiftState.OFF) alts
                        else alts.map { it.uppercase() }
                      accentOptions = formatted
                      accentBaseRect = bounds.rects[startKey]
                      accentSelectedIndex = 0
                      popupKeyId = null
                      onKeyFeedback(KeyClickKind.MODIFIER, false, false, true)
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
                      controller.onCharacterTap(picked, currentSettings)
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
                        controller.onShiftTapped()
                      }
                      KEY_BACKSPACE -> {
                        if (startKey != KEY_BACKSPACE) {
                          onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        }
                        controller.onBackspaceTap(currentSettings)
                      }
                      else -> {
                        val charToCommit =
                          if (isLetterKeyId(releaseKey) || isDigitKeyId(releaseKey)) releaseKey
                          else if (isLetterKey || isDigitKey) startKey
                          else null
                        if (charToCommit != null) {
                          controller.onCharacterTap(charToCommit, currentSettings)
                        }
                      }
                    }
                  }
                }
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
              controller.onBackspaceRepeatEnd(currentSettings)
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
              AppleShiftIcon(shiftState = uiStateShift, tint = shiftTint)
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
              modifier = Modifier.size(if (keyHeight < 38.dp) 18.dp else 21.dp),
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
    if (settings.keyPopupEnabled && activePopup != null && popupRect != null && accentOptions == null) {
      Box(modifier = Modifier.zIndex(10f)) {
        KeyPopupBubble(
          label = displayLabel(activePopup),
          keyRect = popupRect,
          theme = theme,
          animation = settings.keyPopupAnimation,
          containerWidthPx = gridWidthPx,
          fontSizeSp = (if (language == KeyboardLanguage.ARABIC) 32f else 30f) * charScale.coerceIn(0.8f, 1.18f),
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
          charScale = charScale,
        )
      }
    }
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
  var pressedKeyId by remember { mutableStateOf<String?>(null) }
  var popupKeyId by remember { mutableStateOf<String?>(null) }
  var symAlternates by remember { mutableStateOf<List<String>?>(null) }
  var symAltRect by remember { mutableStateOf<Rect?>(null) }
  var symAltIndex by remember { mutableIntStateOf(0) }

  val currentSettings by rememberUpdatedState(settings)
  val currentIsExtended by rememberUpdatedState(isExtended)
  val maxDistPx = with(density) { 26.dp.toPx() }
  val accentCellPx = with(density) { 38.dp.toPx() }

  fun Modifier.trackSymHit(id: String): Modifier =
    this.onGloballyPositioned { coords -> bounds.updateChild(id, coords) }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords ->
        bounds.updateRoot(coords)
        gridWidthPx = coords.size.width.toFloat()
      }
      .pointerInput(cancelToken, isExtended, language) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val rawStart = bounds.findKeyAt(down.position, maxDistPx) ?: return@awaitEachGesture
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
                    controller.onBackspaceRepeatStart(currentSettings)
                    onKeyFeedback(KeyClickKind.MODIFIER, true, true, true)
                    delay(50L)
                    var tick = 1
                    while (isActive && controller.isInputActive) {
                      controller.onBackspaceRepeatStep(deleteWholeWord = false)
                      onKeyFeedback(KeyClickKind.MODIFIER, true, true, tick % 2 == 0)
                      tick++
                      delay(if (tick <= 8) 50L else 42L)
                    }
                  }
                }
            } else if (isCharKey) {
              val alts = SYMBOL_ALTERNATES[startKey]
              if (alts != null) {
                longJob =
                  scope.launch {
                    delay(400L)
                    if (isActive && controller.isInputActive) {
                      longPressTriggered = true
                      symAlternates = alts
                      symAltRect = bounds.rects[startKey]
                      symAltIndex = 0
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
                      controller.onCharacterTap(picked, currentSettings)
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
                        controller.setLayer(
                          if (currentIsExtended) KeyboardLayer.SYMBOLS_123 else KeyboardLayer.SYMBOLS_EXT
                        )
                      }
                      KEY_BACKSPACE -> {
                        if (startKey != KEY_BACKSPACE) {
                          onKeyFeedback(KeyClickKind.MODIFIER, true, false, true)
                        }
                        controller.onBackspaceTap(currentSettings)
                      }
                      else -> {
                        controller.onCharacterTap(target, currentSettings)
                      }
                    }
                  }
                }
                break
              }

              if (symAlternates != null) {
                val base = symAltRect
                val opts = symAlternates
                if (base != null && opts != null) {
                  val barWidth = opts.size * accentCellPx
                  val barLeft =
                    (base.center.x - barWidth / 2f)
                      .coerceIn(6f, (gridWidthPx - barWidth - 6f).coerceAtLeast(6f))
                  symAltIndex =
                    ((change.position.x - barLeft) / accentCellPx).toInt().coerceIn(0, opts.lastIndex)
                }
                change.consume()
              }
            }
          } finally {
            longJob?.cancel()
            if (backspaceRepeatStarted) {
              controller.onBackspaceRepeatEnd(currentSettings)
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
              modifier = Modifier.size(if (keyHeight < 38.dp) 18.dp else 21.dp),
            )
          }
        }
      }
    }

    val activePopup = popupKeyId
    val popupRect = activePopup?.let { bounds.rects[it] }
    if (settings.keyPopupEnabled && activePopup != null && popupRect != null && symAlternates == null) {
      Box(modifier = Modifier.zIndex(10f)) {
        KeyPopupBubble(
          label = activePopup,
          keyRect = popupRect,
          theme = theme,
          animation = settings.keyPopupAnimation,
          containerWidthPx = gridWidthPx,
          fontSizeSp = (if (activePopup.length > 1) 18f else 28f) * charScale.coerceIn(0.8f, 1.18f),
        )
      }
    }

    val alts = symAlternates
    val altRect = symAltRect
    if (alts != null && altRect != null) {
      Box(modifier = Modifier.zIndex(12f)) {
        AccentSelectorBar(
          alternates = alts,
          selectedIndex = symAltIndex,
          keyRect = altRect,
          theme = theme,
          containerWidthPx = gridWidthPx,
          charScale = charScale,
        )
      }
    }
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
  showGlobe: Boolean,
  showPunctuation: Boolean,
  spaceSwipeAction: SpaceSwipeAction,
  spaceCursorHoldDelayMs: Int,
  minimalSpaceBar: Boolean,
  globeKeyAction: GlobeKeyAction,
  keyHeight: Dp,
  keyGap: Dp,
  transparency: Float,
  charScale: Float,
  cancelToken: Int,
  onLeftSwitch: () -> Unit,
  onPunctuationTap: (String) -> Unit,
  onEmojiClick: () -> Unit,
  onGlobeClick: () -> Unit,
  onGlobeLongPress: (() -> Unit)?,
  onSpaceTap: () -> Unit,
  onSpaceCursorArmed: () -> Unit,
  onSpaceTrackpadStep: (Int) -> Unit,
  onSpaceSwipeLanguage: (Int) -> Unit,
  onSpaceSwipeKeyboard: () -> Unit,
  onEnterTap: () -> Unit,
  theme: KeyboardThemeSpec,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val stepPx = with(density) { 14.dp.toPx() }
  val switchSwipeThresholdPx = with(density) { 26.dp.toPx() }
  val maxCtrlDistPx = with(density) { 24.dp.toPx() }
  val isActionHighlighted = actionType != ImeActionType.RETURN
  val commaChar = if (language == KeyboardLanguage.ARABIC) "،" else ","

  val bounds = remember { KeyBoundsTracker() }
  var pressedCtrl by remember { mutableStateOf<String?>(null) }

  val currentLeftSwitch by rememberUpdatedState(onLeftSwitch)
  val currentPunctuationTap by rememberUpdatedState(onPunctuationTap)
  val currentCommaChar by rememberUpdatedState(commaChar)
  val currentEmojiClick by rememberUpdatedState(onEmojiClick)
  val currentGlobeClick by rememberUpdatedState(onGlobeClick)
  val currentGlobeLong by rememberUpdatedState(onGlobeLongPress)
  val currentSpaceTap by rememberUpdatedState(onSpaceTap)
  val currentSpaceCursorArmed by rememberUpdatedState(onSpaceCursorArmed)
  val currentTrackpadStep by rememberUpdatedState(onSpaceTrackpadStep)
  val currentSwipeLang by rememberUpdatedState(onSpaceSwipeLanguage)
  val currentSwipeKeyboard by rememberUpdatedState(onSpaceSwipeKeyboard)
  val currentEnterTap by rememberUpdatedState(onEnterTap)
  val currentSpaceSwipeAction by rememberUpdatedState(spaceSwipeAction)
  val currentSpaceCursorHoldDelayMs by rememberUpdatedState(spaceCursorHoldDelayMs)

  fun Modifier.trackCtrl(id: String): Modifier =
    this.onGloballyPositioned { coords -> bounds.updateChild(id, coords) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(keyHeight)
      .onGloballyPositioned { bounds.updateRoot(it) }
      .pointerInput(
        cancelToken,
        spaceSwipeAction,
        spaceCursorHoldDelayMs,
        globeKeyAction,
        showGlobe,
        showPunctuation,
      ) {
        val touchSlopPx = with(density) { 10.dp.toPx() }
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startCtrl = bounds.findKeyAt(down.position, maxCtrlDistPx) ?: return@awaitEachGesture
          down.consume()
          pressedCtrl = startCtrl

          val startX = down.position.x
          var latestSpaceX = startX
          var lastStepX = startX
          var isDraggingSpace = false
          var hasTriggeredSpaceSwitch = false
          var cursorModeArmed = false
          var isCursorSliding = false
          var longGlobeTriggered = false
          var globeLongJob: Job? = null
          var cursorArmJob: Job? = null

          try {
            if (startCtrl == CTRL_GLOBE && currentGlobeLong != null) {
              globeLongJob =
                scope.launch {
                  delay(420L)
                  longGlobeTriggered = true
                  pressedCtrl = null
                  currentGlobeLong?.invoke()
                }
            } else if (
              startCtrl == CTRL_SPACE &&
                currentSpaceSwipeAction == SpaceSwipeAction.SWITCH_LANGUAGE
            ) {
              cursorArmJob =
                scope.launch {
                  delay(currentSpaceCursorHoldDelayMs.toLong().coerceIn(80L, 800L))
                  if (!hasTriggeredSpaceSwitch) {
                    cursorModeArmed = true
                    lastStepX = latestSpaceX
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
                change.consume()
                if (!isDraggingSpace && !cursorModeArmed && !longGlobeTriggered) {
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
                    CTRL_ENTER -> currentEnterTap()
                  }
                }
                break
              }

              if (startCtrl == CTRL_SPACE) {
                val currX = change.position.x
                latestSpaceX = currX
                val totalDx = currX - startX
                when (currentSpaceSwipeAction) {
                  SpaceSwipeAction.CURSOR_CONTROL -> {
                    if (!isDraggingSpace && abs(totalDx) > touchSlopPx) {
                      isDraggingSpace = true
                      lastStepX = currX
                    }
                    if (isDraggingSpace) {
                      change.consume()
                      val delta = currX - lastStepX
                      if (abs(delta) >= stepPx) {
                        val steps = (delta / stepPx).toInt()
                        lastStepX += steps * stepPx
                        currentTrackpadStep(steps)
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
            pressedCtrl = null
          }
        }
      },
    horizontalArrangement = Arrangement.spacedBy(keyGap),
  ) {
    val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
    val functionFontSp = (if (keyHeight < 38.dp) 13.5f else 15f) * modScale
    TrackKeyBoundsEffect(CTRL_LEFT_SWITCH, bounds)
    AppleKeycap(
      label = leftLabel,
      isSpecial = true,
      isPressed = pressedCtrl == CTRL_LEFT_SWITCH,
      theme = theme,
      fontSizeSp = functionFontSp,
      transparency = transparency,
      modifier = Modifier
        .weight(1.3f)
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
            .weight(0.9f)
            .fillMaxHeight()
            .trackCtrl(CTRL_COMMA)
            .testTag("key_comma"),
        )
      }
    }

    TrackKeyBoundsEffect(CTRL_EMOJI, bounds)
    AppleKeycap(
      label = "",
      isSpecial = true,
      isPressed = pressedCtrl == CTRL_EMOJI,
      theme = theme,
      transparency = transparency,
      modifier = Modifier
        .weight(if (showPunctuation) 0.95f else 1.05f)
        .fillMaxHeight()
        .trackCtrl(CTRL_EMOJI)
        .testTag("key_emoji"),
    ) {
      AppleIosEmojiIcon(
        tint = Color(theme.specialKeyTextColor),
        modifier = Modifier.size(if (keyHeight < 38.dp) 18.dp else 21.dp),
      )
    }

    if (showGlobe && !showPunctuation) {
      key(CTRL_GLOBE) {
        TrackKeyBoundsEffect(CTRL_GLOBE, bounds)
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = pressedCtrl == CTRL_GLOBE,
          theme = theme,
          transparency = transparency,
          modifier = Modifier
            .weight(1.05f)
            .fillMaxHeight()
            .trackCtrl(CTRL_GLOBE)
            .testTag("key_globe"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Language,
            contentDescription = "Switch language or keyboard",
            tint = Color(theme.specialKeyTextColor),
            modifier = Modifier.size(if (keyHeight < 38.dp) 17.dp else 20.dp),
          )
        }
      }
    }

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
        .weight(
          when {
            showPunctuation -> 3.25f
            showGlobe -> 4.0f
            else -> 4.9f
          }
        )
        .fillMaxHeight()
        .trackCtrl(CTRL_SPACE)
        .testTag("key_space"),
    ) {
      if (useMinimalSpace) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(end = 8.dp, bottom = 3.dp),
        ) {
          Text(
            text = language.shortBadge,
            color = Color(theme.keyTextColor).copy(alpha = 0.62f),
            fontFamily = LocalKeyboardFontFamily.current,
            fontWeight = FontWeight.Medium,
            fontSize = if (keyHeight < 38.dp) 11.5.sp else 13.sp,
            lineHeight = 14.sp,
            modifier = Modifier
              .align(Alignment.BottomEnd)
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
            .weight(0.9f)
            .fillMaxHeight()
            .trackCtrl(CTRL_PERIOD)
            .testTag("key_period"),
        )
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
        .weight(if (showPunctuation) 1.55f else 1.7f)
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
