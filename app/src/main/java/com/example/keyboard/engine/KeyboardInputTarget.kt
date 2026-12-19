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
  CLIPBOARD,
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
  fun prepareFastDelete() {}
  fun fastDeleteForRepeat(deleteWholeWord: Boolean) {
    deleteBeforeCursor(1)
  }
  fun hasSelection(): Boolean = false
  fun deleteSelection() {}
  fun replaceWordBeforeCursor(oldLength: Int, newWord: String)
  fun moveCursorBy(delta: Int)
  fun sendEnter()
  fun getTextBeforeCursor(maxChars: Int): String
  fun getTextAfterCursor(maxChars: Int): String
}

internal object GraphemeDeleteHelper {
  fun trailingGraphemeLength(text: CharSequence): Int {
    val len = text.length
    if (len <= 0) return 0
    if (len == 1) return 1

    val icuLen =
      runCatching {
        val bi = android.icu.text.BreakIterator.getCharacterInstance()
        bi.setText(text.toString())
        val end = bi.last()
        val prev = bi.previous()
        if (prev != android.icu.text.BreakIterator.DONE && end > prev) end - prev else -1
      }.getOrDefault(-1)
    if (icuLen in 1..len) return icuLen

    // Fallback for pre-ICU or plain JVM unit-test environments: handles variation selectors,
    // keycaps, Fitzpatrick skin tones, ZWJ sequences, and paired country flags atomically.
    var idx = len
    fun prevCp(endIdx: Int): Int = if (endIdx > 0) Character.codePointBefore(text, endIdx) else -1

    // Trailing variation selectors, keycap combiner, or tag cancel end
    while (idx > 0) {
      val cp = prevCp(idx)
      if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 || cp in 0xE0020..0xE007F) {
        idx -= Character.charCount(cp)
      } else {
        break
      }
    }
    if (idx <= 0) return len

    var cp = prevCp(idx)
    idx -= Character.charCount(cp)

    // Country flags: two adjacent regional indicators (0x1F1E6..0x1F1FF)
    if (cp in 0x1F1E6..0x1F1FF && idx > 0 && prevCp(idx) in 0x1F1E6..0x1F1FF) {
      val firstFlag = prevCp(idx)
      idx -= Character.charCount(firstFlag)
      return (len - idx).coerceIn(1, len)
    }

    // Fitzpatrick skin tone modifier attaches to preceding base emoji (and optional ZWJ chain)
    if (cp in 0x1F3FB..0x1F3FF && idx > 0) {
      while (idx > 0 && (prevCp(idx) == 0xFE0F || prevCp(idx) == 0xFE0E)) {
        idx -= Character.charCount(prevCp(idx))
      }
      if (idx > 0) {
        cp = prevCp(idx)
        idx -= Character.charCount(cp)
      }
    }

    // Zero-Width Joiner (U+200D) sequences
    while (idx > 0 && prevCp(idx) == 0x200D) {
      idx -= Character.charCount(0x200D)
      while (idx > 0 && (prevCp(idx) == 0xFE0F || prevCp(idx) == 0xFE0E)) {
        idx -= Character.charCount(prevCp(idx))
      }
      if (idx > 0) {
        val nextCp = prevCp(idx)
        idx -= Character.charCount(nextCp)
        if (nextCp in 0x1F3FB..0x1F3FF && idx > 0) {
          val baseCp = prevCp(idx)
          idx -= Character.charCount(baseCp)
        }
      }
    }

    return (len - idx).coerceIn(1, len)
  }

  fun trailingWordDeleteLength(text: CharSequence): Int {
    val len = text.length
    if (len <= 0) return 0
    var idx = len
    // First consume trailing horizontal spaces (stop at newline if non-empty before it)
    while (idx > 0 && (text[idx - 1] == ' ' || text[idx - 1] == '\t')) {
      idx--
    }
    if (idx == 0) return len

    if (text[idx - 1] == '\n' || text[idx - 1] == '\r') {
      return if (idx < len) len - idx else 1
    }

    val lastCp = Character.codePointBefore(text, idx)
    if (Character.isLetterOrDigit(lastCp) || lastCp == '_'.code || lastCp == '\''.code) {
      while (idx > 0) {
        val cp = Character.codePointBefore(text, idx)
        if (Character.isLetterOrDigit(cp) || cp == '_'.code || cp == '\''.code) {
          idx -= Character.charCount(cp)
        } else {
          break
        }
      }
      return (len - idx).coerceAtLeast(1)
    }

    // For emojis or punctuation runs, remove at least one full trailing grapheme cluster
    val grapheme = trailingGraphemeLength(text.subSequence(0, idx))
    return (len - (idx - grapheme)).coerceAtLeast(1)
  }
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
      if (pos == 0) return@update current
      val delCount =
        if (count == 1) {
          val windowStart = max(0, pos - 24)
          GraphemeDeleteHelper.trailingGraphemeLength(current.text.subSequence(windowStart, pos))
        } else {
          min(count, pos)
        }
      if (delCount == 0) return@update current
      val nextText = current.text.removeRange(pos - delCount, pos)
      val nextPos = pos - delCount
      current.copy(text = nextText, selection = nextPos, selectionEnd = nextPos)
    }
  }

  override fun fastDeleteForRepeat(deleteWholeWord: Boolean) {
    _state.update { current ->
      val pos = min(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      val end = max(current.selection, current.selectionEnd).coerceIn(0, current.text.length)
      if (pos != end) {
        val nextText = current.text.removeRange(pos, end)
        return@update current.copy(text = nextText, selection = pos, selectionEnd = pos)
      }
      if (pos == 0) return@update current
      val windowStart = max(0, pos - if (deleteWholeWord) 48 else 24)
      val slice = current.text.subSequence(windowStart, pos)
      val delCount =
        if (deleteWholeWord) GraphemeDeleteHelper.trailingWordDeleteLength(slice)
        else GraphemeDeleteHelper.trailingGraphemeLength(slice)
      val safeDel = min(delCount, pos)
      val nextText = current.text.removeRange(pos - safeDel, pos)
      val nextPos = pos - safeDel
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

  override fun prepareFastDelete() {
    connectionProvider()?.finishComposingText()
  }

  override fun deleteBeforeCursor(count: Int) {
    if (count <= 0) return
    val ic = connectionProvider() ?: return
    if (hasSelection()) {
      deleteSelection()
      return
    }
    ic.finishComposingText()
    if (count == 1) {
      val before = ic.getTextBeforeCursor(20, 0)
      if (!before.isNullOrEmpty()) {
        val graphemeLen = GraphemeDeleteHelper.trailingGraphemeLength(before)
        ic.deleteSurroundingText(graphemeLen, 0)
      } else {
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
      }
    } else {
      ic.deleteSurroundingText(count, 0)
    }
  }

  override fun fastDeleteForRepeat(deleteWholeWord: Boolean) {
    val ic = connectionProvider() ?: return
    val before = ic.getTextBeforeCursor(if (deleteWholeWord) 48 else 20, 0)
    if (!before.isNullOrEmpty()) {
      val delLen =
        if (deleteWholeWord) GraphemeDeleteHelper.trailingWordDeleteLength(before)
        else GraphemeDeleteHelper.trailingGraphemeLength(before)
      ic.deleteSurroundingText(delLen, 0)
    } else {
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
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
    if (delta == 0) return
    val ic = connectionProvider() ?: return
    val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
    if (extracted != null) {
      val pos = (extracted.selectionStart + delta).coerceIn(0, extracted.text?.length ?: 0)
      ic.setSelection(pos, pos)
    } else {
      val keyCode = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
      val steps = kotlin.math.abs(delta).coerceAtMost(8)
      repeat(steps) {
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
      }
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
  val contextualEmojis: List<String> = emptyList(),
  val lastGestureWordLength: Int = 0,
  val lastCommittedWasGesture: Boolean = false,
  val hasActiveWordPrefix: Boolean = false,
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

  /**
   * Releases inactive language decoders and dictionaries on mild trim, or all cached
   * decoders and dictionaries on severe memory pressure.
   */
  fun trimMemory(keepActiveLanguage: Boolean) {
    if (keepActiveLanguage) {
      val activeLang = _uiState.value.language
      decoders.keys.removeAll { it != activeLang }
      WordDictionary.evictExcept(activeLang)
    } else {
      decoders.clear()
      WordDictionary.clearCache()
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

  /**
   * Deletes an entire trailing word cleanly.
   */
  fun onBackspaceWordTap(settings: KeyboardSettings) {
    if (inputTarget.hasSelection()) {
      inputTarget.deleteSelection()
    } else {
      inputTarget.prepareFastDelete()
      inputTarget.fastDeleteForRepeat(deleteWholeWord = true)
    }
    _uiState.update {
      it.copy(
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
        liveSwipeCandidate = null,
      )
    }
    syncAutoCapitalization(settings)
  }

  /**
   * Called once when the user begins holding Backspace. Handles any active selection or
   * trailing gesture word, flushes composing text once, and deletes the first character cleanly.
   */
  fun onBackspaceRepeatStart(settings: KeyboardSettings) {
    if (inputTarget.hasSelection()) {
      inputTarget.deleteSelection()
      _uiState.update {
        it.copy(
          lastCommittedWasGesture = false,
          lastGestureWordLength = 0,
          liveSwipeCandidate = null,
        )
      }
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
      inputTarget.prepareFastDelete()
      return
    }
    inputTarget.prepareFastDelete()
    inputTarget.fastDeleteForRepeat(deleteWholeWord = false)
  }

  /**
   * Ultra-fast repeat step while Backspace is held. Deliberately skips selection IPC,
   * dictionary predictions, and Compose state updates so text deletion runs at full speed.
   */
  fun onBackspaceRepeatStep(deleteWholeWord: Boolean) {
    inputTarget.fastDeleteForRepeat(deleteWholeWord)
  }

  /**
   * Synchronizes Shift capitalization and tap predictions ONCE after Backspace hold ends.
   */
  fun onBackspaceRepeatEnd(settings: KeyboardSettings) {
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

  /**
   * Inserts a contextual emoji suggestion cleanly next to the typed word: adds a leading space
   * only when immediately preceded by a letter or digit so consecutive emojis stack cleanly.
   */
  fun onContextualEmojiSelected(emoji: String, settings: KeyboardSettings) {
    val before = inputTarget.getTextBeforeCursor(4)
    val needsLeadingSpace = before.isNotEmpty() && before.last().isLetterOrDigit()
    inputTarget.commitText(if (needsLeadingSpace) " $emoji" else emoji)
    _uiState.update {
      it.copy(
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
        liveSwipeCandidate = null,
        hasActiveWordPrefix = false,
      )
    }
    refreshTapPredictions(settings)
  }

  fun onClipboardSnippetSelected(text: String, settings: KeyboardSettings) {
    if (text.isEmpty()) return
    inputTarget.commitText(text)
    _uiState.update {
      it.copy(
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
        liveSwipeCandidate = null,
      )
    }
    syncAutoCapitalization(settings)
  }

  /**
   * Atomically updates or removes the live translated text currently placed in the target input
   * field while keeping surrounding host-app text untouched.
   */
  fun replaceLiveTranslation(previousLength: Int, nextText: String) {
    if (previousLength > 0) {
      if (nextText.isEmpty()) {
        inputTarget.deleteBeforeCursor(previousLength)
      } else {
        inputTarget.replaceWordBeforeCursor(previousLength, nextText)
      }
    } else if (nextText.isNotEmpty()) {
      inputTarget.commitText(nextText)
    }
    _uiState.update {
      it.copy(
        lastCommittedWasGesture = false,
        lastGestureWordLength = 0,
        liveSwipeCandidate = null,
      )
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
      val topWord = candidates.first()
      val emojiList =
        if (settings.showContextualEmojiSuggestions) {
          ContextualEmojiSuggester.suggest(
            activeToken = topWord,
            topWordSuggestion = topWord,
            recentEmojis = settings.recentEmojis,
            minWordLength = settings.emojiSuggestionMinChars,
          )
        } else {
          emptyList()
        }
      _uiState.update {
        it.copy(
          liveSwipeCandidate = topWord,
          suggestions = candidates,
          contextualEmojis = emojiList,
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

    val contextualEmojis =
      if (settings.showContextualEmojiSuggestions) {
        ContextualEmojiSuggester.suggest(
          activeToken = "",
          previousWord = best,
          recentEmojis = settings.recentEmojis,
          minWordLength = settings.emojiSuggestionMinChars,
        )
      } else {
        emptyList()
      }

    _uiState.update {
      it.copy(
        shiftState = nextShift,
        suggestions = candidates,
        contextualEmojis = contextualEmojis,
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
    val contextualEmojis =
      if (settings.showContextualEmojiSuggestions) {
        ContextualEmojiSuggester.suggest(
          activeToken = token,
          previousWord = prevWord,
          topWordSuggestion = preds.firstOrNull(),
          recentEmojis = settings.recentEmojis,
          minWordLength = settings.emojiSuggestionMinChars,
        )
      } else {
        emptyList()
      }
    _uiState.update {
      it.copy(
        suggestions = preds,
        contextualEmojis = contextualEmojis,
        hasActiveWordPrefix = token.isNotEmpty(),
      )
    }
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
