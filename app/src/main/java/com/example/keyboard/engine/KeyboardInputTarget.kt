package com.example.keyboard.engine

import android.view.KeyEvent
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import com.example.keyboard.theme.KeyboardSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

enum class KeyboardLayer {
  QWERTY,
  SYMBOLS_123,
  SYMBOLS_EXT,
  EMOJI,
  NUMBER_PAD,
}

enum class ImeActionType {
  RETURN,
  SEARCH,
  GO,
  SEND,
  NEXT,
  DONE,
}

enum class ShiftState {
  OFF,
  SINGLE,
  CAPS_LOCK,
}

interface KeyboardInputTarget {
  fun commitText(text: String)
  fun deleteBeforeCursor(count: Int)
  fun hasSelection(): Boolean = false
  fun deleteSelection() {}
  fun replaceWordBeforeCursor(oldLength: Int, newWord: String)
  fun moveCursorBy(delta: Int)
  fun sendEnter()
  fun getTextBeforeCursor(maxChars: Int): String
  fun getTextAfterCursor(maxChars: Int): String
}

data class SandboxComposerState(
  val text: String = "",
  val selection: Int = 0,
  val selectionEnd: Int = 0,
  val submittedMessages: List<String> = listOf(
    "Swipe across the keys below to glide-type a word!",
    "Tap 🌐 to switch between English and العربية.",
  ),
)

class SandboxInputTarget : KeyboardInputTarget {
  private val _state = MutableStateFlow(SandboxComposerState())
  val state: StateFlow<SandboxComposerState> = _state.asStateFlow()

  fun selectRange(start: Int, end: Int) {
    _state.update { current ->
      val s = min(start, end).coerceIn(0, current.text.length)
      val e = max(start, end).coerceIn(0, current.text.length)
      current.copy(selection = s, selectionEnd = e)
    }
  }

  override fun hasSelection(): Boolean {
    val current = _state.value
    return current.selection != current.selectionEnd
  }

  override fun deleteSelection() {
    _state.update { current ->
      val s = min(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      val e = max(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      if (s == e) return@update current
      val nextText = current.text.removeRange(s, e)
      current.copy(text = nextText, selection = s, selectionEnd = s)
    }
  }

  override fun commitText(text: String) {
    _state.update { current ->
      val s = min(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      val e = max(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      val nextText = current.text.substring(0, s) + text + current.text.substring(e)
      val nextPos = s + text.length
      current.copy(text = nextText, selection = nextPos, selectionEnd = nextPos)
    }
  }

  override fun deleteBeforeCursor(count: Int) {
    if (count <= 0) return
    if (hasSelection()) {
      deleteSelection()
      return
    }
    _state.update { current ->
      val pos = current.selection.coerceIn(0, current.text.length)
      val delCount = min(count, pos)
      if (delCount == 0) return@update current
      val nextText = current.text.removeRange(pos - delCount, pos)
      val nextPos = pos - delCount
      current.copy(text = nextText, selection = nextPos, selectionEnd = nextPos)
    }
  }

  override fun replaceWordBeforeCursor(oldLength: Int, newWord: String) {
    _state.update { current ->
      val pos = current.selection.coerceIn(0, current.text.length)
      val delCount = min(oldLength, pos)
      val start = pos - delCount
      val nextText = current.text.substring(0, start) + newWord + current.text.substring(pos)
      val nextPos = start + newWord.length
      current.copy(text = nextText, selection = nextPos, selectionEnd = nextPos)
    }
  }

  override fun moveCursorBy(delta: Int) {
    _state.update { current ->
      val nextPos = (current.selection + delta).coerceIn(0, current.text.length)
      current.copy(selection = nextPos, selectionEnd = nextPos)
    }
  }

  override fun sendEnter() {
    _state.update { current ->
      val trimmed = current.text.trim()
      if (trimmed.isNotEmpty()) {
        current.copy(
          text = "",
          selection = 0,
          selectionEnd = 0,
          submittedMessages = (current.submittedMessages + trimmed).takeLast(12),
        )
      } else {
        current
      }
    }
  }

  fun clearText() {
    _state.update { it.copy(text = "", selection = 0, selectionEnd = 0) }
  }

  override fun getTextBeforeCursor(maxChars: Int): String {
    val current = _state.value
    val pos = min(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
    val start = max(0, pos - maxChars)
    return current.text.substring(start, pos)
  }

  override fun getTextAfterCursor(maxChars: Int): String {
    val current = _state.value
    val pos = max(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
    val end = min(current.text.length, pos + maxChars)
    return current.text.substring(pos, end)
  }
}

class ImeInputTarget(
  private val connectionProvider: () -> InputConnection?,
  private val onPerformEnter: () -> Unit,
) : KeyboardInputTarget {

  override fun hasSelection(): Boolean {
    val ic = connectionProvider() ?: return false
    val selected = ic.getSelectedText(0)
    if (!selected.isNullOrEmpty()) return true
    val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
    return extracted != null &&
      extracted.selectionStart >= 0 &&
      extracted.selectionEnd >= 0 &&
      extracted.selectionStart != extracted.selectionEnd
  }

  override fun deleteSelection() {
    val ic = connectionProvider() ?: return
    // Finish composing and send native KEYCODE_DEL so EditText, Samsung Notes,
    // WebView, and Compose editors all immediately delete the entire highlighted text.
    ic.finishComposingText()
    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
  }

  override fun commitText(text: String) {
    connectionProvider()?.commitText(text, 1)
  }

  override fun deleteBeforeCursor(count: Int) {
    if (count <= 0) return
    val ic = connectionProvider() ?: return
    if (hasSelection()) {
      deleteSelection()
      return
    }
    if (count == 1) {
      ic.finishComposingText()
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
    } else {
      ic.deleteSurroundingText(count, 0)
    }
  }

  override fun replaceWordBeforeCursor(oldLength: Int, newWord: String) {
    val ic = connectionProvider() ?: return
    ic.beginBatchEdit()
    ic.deleteSurroundingText(oldLength, 0)
    ic.commitText(newWord, 1)
    ic.endBatchEdit()
  }

  override fun moveCursorBy(delta: Int) {
    val ic = connectionProvider() ?: return
    val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
    if (extracted != null) {
      val pos = (extracted.selectionStart + delta).coerceIn(0, extracted.text?.length ?: 0)
      ic.setSelection(pos, pos)
    }
  }

  override fun sendEnter() {
    onPerformEnter()
  }

  override fun getTextBeforeCursor(maxChars: Int): String {
    return connectionProvider()?.getTextBeforeCursor(maxChars, 0)?.toString().orEmpty()
  }

  override fun getTextAfterCursor(maxChars: Int): String {
    return connectionProvider()?.getTextAfterCursor(maxChars, 0)?.toString().orEmpty()
  }
}

data class KeyboardUiState(
  val language: KeyboardLanguage = KeyboardLanguage.ENGLISH,
  val layer: KeyboardLayer = KeyboardLayer.QWERTY,
  val shiftState: ShiftState = ShiftState.SINGLE,
  val imeActionType: ImeActionType = ImeActionType.RETURN,
  val isNumericField: Boolean = false,
  val suggestions: List<String> = listOf("I", "The", "Hello"),
  val liveSwipeCandidate: String? = null,
  val lastGestureWordLength: Int = 0,
  val lastCommittedWasGesture: Boolean = false,
)

class GlideKeyController(
  private val dictionaryProvider: (KeyboardLanguage) -> WordDictionary,
  private val inputTarget: KeyboardInputTarget,
) {
  constructor(dictionary: WordDictionary, inputTarget: KeyboardInputTarget) : this(
    dictionaryProvider = { dictionary },
    inputTarget = inputTarget,
  )

  private val decoders = ConcurrentHashMap<KeyboardLanguage, GestureWordDecoder>()

  private fun decoderFor(language: KeyboardLanguage): GestureWordDecoder =
    decoders.getOrPut(language) { GestureWordDecoder(dictionaryProvider(language)) }

  private val _uiState = MutableStateFlow(KeyboardUiState())
  val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

  private val _gestureCancelToken = MutableStateFlow(0)
  val gestureCancelToken: StateFlow<Int> = _gestureCancelToken.asStateFlow()

  @Volatile
  var isInputActive: Boolean = true
    private set

  private var lastShiftTapTimeMs: Long = 0L
  private var lastSpaceTapTimeMs: Long = 0L

  fun onInputSessionEnded() {
    isInputActive = false
    _gestureCancelToken.update { it + 1 }
    _uiState.update {
      it.copy(
        liveSwipeCandidate = null,
        lastGestureWordLength = 0,
        lastCommittedWasGesture = false,
      )
    }
  }

  fun configureForEditor(
    isNumeric: Boolean,
    actionType: ImeActionType,
    settings: KeyboardSettings,
  ) {
    isInputActive = true
    val targetLayer = if (isNumeric) KeyboardLayer.NUMBER_PAD else KeyboardLayer.QWERTY
    _uiState.update {
      it.copy(
        layer = targetLayer,
        isNumericField = isNumeric,
        imeActionType = actionType,
        liveSwipeCandidate = null,
        lastGestureWordLength = 0,
        lastCommittedWasGesture = false,
      )
    }
    syncAutoCapitalization(settings)
  }

  fun syncLanguage(language: KeyboardLanguage, settings: KeyboardSettings) {
    if (_uiState.value.language == language) return
    val nextShift =
      if (!language.hasShiftCase) ShiftState.OFF
      else if (shouldAutoCapitalize(settings, language)) ShiftState.SINGLE
      else ShiftState.OFF
    _uiState.update {
      it.copy(
        language = language,
        layer = if (it.isNumericField) KeyboardLayer.NUMBER_PAD else KeyboardLayer.QWERTY,
        shiftState = nextShift,
        liveSwipeCandidate = null,
        lastGestureWordLength = 0,
        lastCommittedWasGesture = false,
      )
    }
    refreshTapPredictions(settings)
  }

  fun syncAutoCapitalization(settings: KeyboardSettings) {
    val lang = _uiState.value.language
    if (!lang.hasShiftCase) {
      _uiState.update { it.copy(shiftState = ShiftState.OFF) }
      refreshTapPredictions(settings)
      return
    }
    if (_uiState.value.shiftState == ShiftState.CAPS_LOCK) return
    val shouldCap = shouldAutoCapitalize(settings, lang)
    val nextShift = if (shouldCap) ShiftState.SINGLE else ShiftState.OFF
    _uiState.update { it.copy(shiftState = nextShift) }
    refreshTapPredictions(settings)
  }

  fun setLayer(layer: KeyboardLayer) {
    _uiState.update { it.copy(layer = layer, liveSwipeCandidate = null) }
  }

  fun onShiftTapped(nowMs: Long = System.currentTimeMillis()) {
    if (!_uiState.value.language.hasShiftCase) return
    val current = _uiState.value.shiftState
    val next =
      when {
        current == ShiftState.CAPS_LOCK -> ShiftState.OFF
        current == ShiftState.SINGLE && nowMs - lastShiftTapTimeMs < 360L -> ShiftState.CAPS_LOCK
        current == ShiftState.SINGLE -> ShiftState.OFF
        else -> ShiftState.SINGLE
      }
    lastShiftTapTimeMs = nowMs
    _uiState.update { it.copy(shiftState = next) }
  }

  fun onCharacterTap(charText: String, settings: KeyboardSettings) {
    val lang = _uiState.value.language
    val output =
      if (lang.hasShiftCase && charText.length == 1 && charText[0].isLetter()) {
        when (_uiState.value.shiftState) {
          ShiftState.OFF -> charText.lowercase()
          ShiftState.SINGLE, ShiftState.CAPS_LOCK -> charText.uppercase()
        }
      } else {
        charText
      }

    inputTarget.commitText(output)

    val nextShift =
      if (lang.hasShiftCase &&
        _uiState.value.shiftState == ShiftState.SINGLE &&
        output.firstOrNull()?.isLetter() == true
      ) {
        ShiftState.OFF
      } else {
        _uiState.value.shiftState
      }

    _uiState.update {
      it.copy(
        shiftState = nextShift,
        liveSwipeCandidate = null,
        lastGestureWordLength = 0,
        lastCommittedWasGesture = false,
      )
    }

    if (output in listOf(".", "!", "?", "؟", "\n")) {
      syncAutoCapitalization(settings)
    } else {
      refreshTapPredictions(settings)
    }
  }

  fun onSpaceTap(settings: KeyboardSettings, nowMs: Long = System.currentTimeMillis()) {
    val before = inputTarget.getTextBeforeCursor(4)
    val isDoubleTap =
      settings.doubleSpacePeriodEnabled &&
        nowMs - lastSpaceTapTimeMs < 380L &&
        before.length >= 2 &&
        before.last() == ' ' &&
        before[before.length - 2].isLetterOrDigit()

    if (isDoubleTap) {
      inputTarget.replaceWordBeforeCursor(1, ". ")
      lastSpaceTapTimeMs = 0L
      _uiState.update {
        it.copy(
          shiftState =
            if (it.language.hasShiftCase && settings.autoCapitalizeEnabled) ShiftState.SINGLE
            else it.shiftState,
          lastCommittedWasGesture = false,
          lastGestureWordLength = 0,
        )
      }
    } else {
      inputTarget.commitText(" ")
      lastSpaceTapTimeMs = nowMs
      _uiState.update {
        it.copy(
          lastCommittedWasGesture = false,
          lastGestureWordLength = 0,
        )
      }
      if (before.endsWith(".") || before.endsWith("!") || before.endsWith("?") || before.endsWith("؟")) {
        syncAutoCapitalization(settings)
      }
    }
    refreshTapPredictions(settings)
  }

  fun onBackspaceTap(settings: KeyboardSettings) {
    if (inputTarget.hasSelection()) {
      inputTarget.deleteSelection()
      _uiState.update {
        it.copy(
          lastCommittedWasGesture = false,
          lastGestureWordLength = 0,
          liveSwipeCandidate = null,
        )
      }
      syncAutoCapitalization(settings)
      return
    }
    val state = _uiState.value
    if (state.lastCommittedWasGesture && state.lastGestureWordLength > 0) {
      val before = inputTarget.getTextBeforeCursor(state.lastGestureWordLength + 2)
      val delCount =
        if (before.endsWith(" ") && before.length > state.lastGestureWordLength) {
          state.lastGestureWordLength + 1
        } else {
          state.lastGestureWordLength
        }
      inputTarget.deleteBeforeCursor(delCount)
      _uiState.update {
        it.copy(
          lastCommittedWasGesture = false,
          lastGestureWordLength = 0,
          liveSwipeCandidate = null,
        )
      }
    } else {
      inputTarget.deleteBeforeCursor(1)
    }
    syncAutoCapitalization(settings)
  }

  fun onEnterTap(settings: KeyboardSettings) {
    inputTarget.sendEnter()
    _uiState.update {
      it.copy(
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
        liveSwipeCandidate = null,
      )
    }
    syncAutoCapitalization(settings)
  }

  fun onEmojiSelected(emoji: String) {
    inputTarget.commitText(emoji)
    _uiState.update {
      it.copy(lastCommittedWasGesture = false, lastGestureWordLength = 0)
    }
  }

  fun onSpaceTrackpadMove(stepDelta: Int) {
    if (stepDelta != 0) {
      inputTarget.moveCursorBy(stepDelta)
    }
  }

  fun onGestureUpdate(
    path: List<KeyPoint>,
    layout: KeyLayoutCoords,
    settings: KeyboardSettings,
  ) {
    val lang = _uiState.value.language
    val shouldCap = lang.hasShiftCase && _uiState.value.shiftState != ShiftState.OFF
    val candidates =
      decoderFor(lang).decodeGesture(path, layout, maxResults = 3, capitalizeFirst = shouldCap)
    if (candidates.isNotEmpty()) {
      _uiState.update {
        it.copy(
          liveSwipeCandidate = candidates.first(),
          suggestions = candidates,
        )
      }
    }
  }

  fun onGestureComplete(
    path: List<KeyPoint>,
    layout: KeyLayoutCoords,
    settings: KeyboardSettings,
  ): String? {
    val lang = _uiState.value.language
    val shouldCap = lang.hasShiftCase && _uiState.value.shiftState != ShiftState.OFF
    val candidates =
      decoderFor(lang).decodeGesture(path, layout, maxResults = 3, capitalizeFirst = shouldCap)
    val best = candidates.firstOrNull()
    if (best == null) {
      _uiState.update { it.copy(liveSwipeCandidate = null) }
      return null
    }

    val before = inputTarget.getTextBeforeCursor(2)
    val needsLeadingSpace =
      before.isNotEmpty() && !before.last().isWhitespace() && before.last() !in listOf('(', '"', '\'', '/')
    val commitString = if (needsLeadingSpace) " $best" else best

    inputTarget.commitText(commitString)

    val nextShift =
      if (lang.hasShiftCase && _uiState.value.shiftState == ShiftState.SINGLE) ShiftState.OFF
      else _uiState.value.shiftState

    _uiState.update {
      it.copy(
        shiftState = nextShift,
        suggestions = candidates,
        liveSwipeCandidate = null,
        lastGestureWordLength = best.length,
        lastCommittedWasGesture = true,
      )
    }
    return best
  }

  fun onSuggestionTapped(suggestion: String, settings: KeyboardSettings) {
    val state = _uiState.value
    if (state.lastCommittedWasGesture && state.lastGestureWordLength > 0) {
      inputTarget.replaceWordBeforeCursor(state.lastGestureWordLength, suggestion)
      _uiState.update {
        it.copy(
          lastGestureWordLength = suggestion.length,
          lastCommittedWasGesture = true,
        )
      }
      return
    }

    val before = inputTarget.getTextBeforeCursor(40)
    val currentToken = extractTrailingLetters(before)
    if (currentToken.isNotEmpty()) {
      inputTarget.replaceWordBeforeCursor(currentToken.length, "$suggestion ")
    } else {
      val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
      inputTarget.commitText(if (needsLeadingSpace) " $suggestion " else "$suggestion ")
    }
    _uiState.update {
      it.copy(
        shiftState =
          if (it.language.hasShiftCase && it.shiftState == ShiftState.SINGLE) ShiftState.OFF
          else it.shiftState,
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
      )
    }
    refreshTapPredictions(settings)
  }

  private fun refreshTapPredictions(settings: KeyboardSettings) {
    val lang = _uiState.value.language
    val before = inputTarget.getTextBeforeCursor(48)
    val token = extractTrailingLetters(before)
    val prevWord = if (token.isEmpty()) extractPreviousWord(before) else null
    val shouldCap = lang.hasShiftCase && _uiState.value.shiftState != ShiftState.OFF

    val preds =
      decoderFor(lang).predictForTapPrefix(
        prefix = token,
        previousWord = prevWord,
        capitalizeFirst = shouldCap,
        maxResults = 3,
        language = lang,
      )
    _uiState.update { it.copy(suggestions = preds) }
  }

  private fun shouldAutoCapitalize(settings: KeyboardSettings, language: KeyboardLanguage): Boolean {
    if (!language.hasShiftCase || !settings.autoCapitalizeEnabled) return false
    val before = inputTarget.getTextBeforeCursor(24)
    if (before.isEmpty()) return true
    val trimmed = before.trimEnd()
    if (trimmed.isEmpty()) return true
    if (before.endsWith("\n")) return true
    val lastChar = trimmed.last()
    return (lastChar == '.' || lastChar == '!' || lastChar == '?') && before.last().isWhitespace()
  }

  private fun extractTrailingLetters(before: String): String {
    if (before.isEmpty()) return ""
    var idx = before.length - 1
    while (idx >= 0 && before[idx].isLetter()) {
      idx--
    }
    return before.substring(idx + 1)
  }

  private fun extractPreviousWord(before: String): String? {
    val trimmed = before.trimEnd()
    if (trimmed.isEmpty()) return null
    var idx = trimmed.length - 1
    while (idx >= 0 && trimmed[idx].isLetter()) {
      idx--
    }
    val word = trimmed.substring(idx + 1)
    return word.ifEmpty { null }
  }
}
