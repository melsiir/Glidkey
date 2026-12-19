// Coordinates Studio UI state, sandbox keyboard controller, clipboard monitoring, and settings persistence.
package com.example.studio

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ime.GlideKeyImeService
import com.example.keyboard.data.ClipboardHistoryRepository
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.data.KeyboardPreferencesRepository
import com.example.keyboard.data.SystemClipboardMonitor
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.AppLanguage
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardFontManager
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.ToolbarItem
import com.example.keyboard.theme.TrailStyle
import com.example.keyboard.theme.WallpaperManagerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImeStatus(
  val isEnabled: Boolean = false,
  val isSelected: Boolean = false,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = KeyboardPreferencesRepository(application)
  private val clipboardRepository = ClipboardHistoryRepository(application)

  val sandboxTarget = SandboxInputTarget()
  val keyboardController =
    GlideKeyController(
      dictionaryProvider = { lang -> WordDictionary.getInstance(application, lang) },
      inputTarget = sandboxTarget,
    )

  val settings: StateFlow<KeyboardSettings> =
    repository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = KeyboardSettings(),
    )

  val clipboardSnippets: StateFlow<List<ClipboardSnippet>> =
    clipboardRepository.snippetsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  private val clipboardMonitor =
    SystemClipboardMonitor(
      context = application,
      repository = clipboardRepository,
      scope = viewModelScope,
      isEnabledProvider = { settings.value.clipboardEnabled },
    )

  val quickPasteText: StateFlow<String?> = clipboardMonitor.latestQuickPaste

  private val _imeStatus = MutableStateFlow(ImeStatus())
  val imeStatus: StateFlow<ImeStatus> = _imeStatus.asStateFlow()

  init {
    refreshImeStatus()
    clipboardMonitor.start()
    keyboardController.configureForEditor(
      isNumeric = false,
      actionType = ImeActionType.SEND,
      settings = settings.value,
    )
  }

  override fun onCleared() {
    clipboardMonitor.stop()
    super.onCleared()
  }

  fun setPlaygroundEditorMode(isNumeric: Boolean, actionType: ImeActionType) {
    keyboardController.configureForEditor(
      isNumeric = isNumeric,
      actionType = actionType,
      settings = settings.value,
    )
  }

  fun refreshImeStatus() {
    val ctx = getApplication<Application>()
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    val component = ComponentName(ctx, GlideKeyImeService::class.java)
    val shortId = component.flattenToShortString()
    val fullId = component.flattenToString()

    val enabled =
      imm?.enabledInputMethodList?.any {
        it.id == shortId || it.id == fullId || it.packageName == ctx.packageName
      } == true

    val defaultIme =
      Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    val selected = defaultIme == shortId || defaultIme == fullId
    _imeStatus.value = ImeStatus(isEnabled = enabled, isSelected = selected)
  }

  fun selectTheme(themeId: String) {
    viewModelScope.launch { repository.selectTheme(themeId) }
  }

  fun toggleLightDark(currentlyDark: Boolean) {
    viewModelScope.launch { repository.toggleLightDark(currentlyDark) }
  }

  fun setAppearanceMode(mode: ThemeAppearanceMode) {
    viewModelScope.launch { repository.setAppearanceMode(mode) }
  }

  fun cycleActiveLanguage(delta: Int = 1) {
    val current = settings.value
    val enabled = current.enabledLanguageCodes.ifEmpty { listOf("en", "ar") }
    val idx = enabled.indexOf(current.activeLanguageCode).coerceAtLeast(0)
    val step = if (delta >= 0) 1 else -1
    val nextIdx = ((idx + step) % enabled.size + enabled.size) % enabled.size
    val nextCode = enabled[nextIdx]
    viewModelScope.launch {
      repository.setActiveLanguage(nextCode)
    }
  }

  fun setActiveLanguage(code: String) {
    viewModelScope.launch {
      repository.setActiveLanguage(code)
    }
  }

  fun toggleLanguageEnabled(code: String) {
    viewModelScope.launch { repository.toggleLanguageEnabled(code) }
  }

  fun updateCustomPalette(
    useDarkBase: Boolean,
    backgroundColor: Long,
    keyColor: Long,
    specialKeyColor: Long,
    textColor: Long,
    accentColor: Long,
  ) {
    viewModelScope.launch {
      repository.updateCustomPalette(
        useDarkBase = useDarkBase,
        backgroundColor = backgroundColor,
        keyColor = keyColor,
        specialKeyColor = specialKeyColor,
        textColor = textColor,
        accentColor = accentColor,
      )
    }
  }

  fun updateKeyStyling(cornerRadiusDp: Float, showShadows: Boolean, showBorders: Boolean) {
    viewModelScope.launch {
      repository.updateKeyStyling(cornerRadiusDp, showShadows, showBorders)
    }
  }

  fun setKeyboardTransparency(transparency: Float) {
    viewModelScope.launch { repository.setKeyboardTransparency(transparency) }
  }

  fun setFrostedBlurEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setFrostedBlurEnabled(enabled)
      if (enabled && settings.value.keyboardTransparency <= 0.01f) {
        repository.setKeyboardTransparency(0.38f)
      }
    }
  }

  fun setGestureTypingEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setGestureTypingEnabled(enabled) }
  }

  fun setGestureTrailStyle(style: TrailStyle) {
    viewModelScope.launch { repository.setGestureTrailStyle(style) }
  }

  fun setGestureTrailWidth(widthDp: Float) {
    viewModelScope.launch { repository.setGestureTrailWidth(widthDp) }
  }

  fun setKeyPopupEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setKeyPopupEnabled(enabled) }
  }

  fun setKeyPopupAnimation(animation: KeyPopupAnimation) {
    viewModelScope.launch { repository.setKeyPopupAnimation(animation) }
  }

  fun setHapticFeedback(enabled: Boolean) {
    viewModelScope.launch { repository.setHapticFeedback(enabled) }
  }

  fun setAutoCapitalize(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoCapitalize(enabled) }
  }

  fun setDoubleSpacePeriod(enabled: Boolean) {
    viewModelScope.launch { repository.setDoubleSpacePeriod(enabled) }
  }

  fun setShowNumberRow(enabled: Boolean) {
    viewModelScope.launch { repository.setShowNumberRow(enabled) }
  }

  fun setShowSuggestionStrip(enabled: Boolean) {
    viewModelScope.launch { repository.setShowSuggestionStrip(enabled) }
  }

  fun setSpaceSwipeAction(action: SpaceSwipeAction) {
    viewModelScope.launch { repository.setSpaceSwipeAction(action) }
  }

  fun setGlobeKeyAction(action: GlobeKeyAction) {
    viewModelScope.launch { repository.setGlobeKeyAction(action) }
  }

  fun setHideGlobeWhenSpaceSwipe(enabled: Boolean) {
    viewModelScope.launch { repository.setHideGlobeWhenSpaceSwipe(enabled) }
  }

  fun setSpaceCursorHoldDelayMs(delayMs: Int) {
    viewModelScope.launch { repository.setSpaceCursorHoldDelayMs(delayMs) }
  }

  fun setMinimalSpaceBar(enabled: Boolean) {
    viewModelScope.launch { repository.setMinimalSpaceBar(enabled) }
  }

  fun setSideMarginDp(marginDp: Float) {
    viewModelScope.launch { repository.setSideMarginDp(marginDp) }
  }

  fun setSoundFeedbackEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSoundFeedbackEnabled(enabled) }
  }

  fun setSoundFeedbackVolume(volume: Float) {
    viewModelScope.launch { repository.setSoundFeedbackVolume(volume) }
  }

  fun setCharacterSizeScale(scale: Float) {
    viewModelScope.launch { repository.setCharacterSizeScale(scale) }
  }

  fun setKeyboardFontId(fontId: String) {
    viewModelScope.launch { repository.setKeyboardFontId(fontId) }
  }

  fun importCustomFont(uri: Uri, onResult: (Result<String>) -> Unit) {
    viewModelScope.launch {
      val imported =
        withContext(Dispatchers.IO) {
          KeyboardFontManager.importCustomFontFromUri(getApplication(), uri)
        }
      imported.onSuccess { (path, displayName) ->
        repository.setCustomFontFile(path = path, displayName = displayName)
        onResult(Result.success(displayName))
      }.onFailure { err ->
        onResult(Result.failure(err))
      }
    }
  }

  fun setKeyPaddingDp(paddingDp: Float) {
    viewModelScope.launch { repository.setKeyPaddingDp(paddingDp) }
  }

  fun setRowSpacingDp(spacingDp: Float) {
    viewModelScope.launch { repository.setRowSpacingDp(spacingDp) }
  }

  fun setBottomMarginDp(marginDp: Float) {
    viewModelScope.launch { repository.setBottomMarginDp(marginDp) }
  }

  fun setKeyboardHeightScale(scale: Float) {
    viewModelScope.launch { repository.setKeyboardHeightScale(scale) }
  }

  fun setUseWallpaperBackground(enabled: Boolean) {
    viewModelScope.launch { repository.setUseWallpaperBackground(enabled) }
  }

  fun setWallpaperBlurRadiusDp(radiusDp: Float) {
    viewModelScope.launch { repository.setWallpaperBlurRadiusDp(radiusDp) }
  }

  fun setWallpaperDimAmount(dim: Float) {
    viewModelScope.launch { repository.setWallpaperDimAmount(dim) }
  }

  fun detectAndSetSystemWallpaper(onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val path =
        withContext(Dispatchers.IO) {
          WallpaperManagerHelper.tryDetectAndCacheSystemWallpaper(getApplication())
        }
      if (path != null) {
        repository.setWallpaperImagePath(path)
        repository.setUseWallpaperBackground(true)
        onResult(true)
      } else {
        onResult(false)
      }
    }
  }

  fun importWallpaperFromUri(uri: Uri, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val path =
        withContext(Dispatchers.IO) {
          WallpaperManagerHelper.importWallpaperFromUri(getApplication(), uri)
        }
      if (path != null) {
        repository.setWallpaperImagePath(path)
        repository.setUseWallpaperBackground(true)
        onResult(true)
      } else {
        onResult(false)
      }
    }
  }

  fun clearWallpaper() {
    viewModelScope.launch {
      repository.setWallpaperImagePath(null)
      repository.setUseWallpaperBackground(false)
    }
  }

  fun recordRecentEmoji(emoji: String) {
    viewModelScope.launch {
      repository.recordRecentEmoji(emoji)
    }
  }

  fun setClipboardEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setClipboardEnabled(enabled) }
    if (!enabled) {
      clipboardMonitor.markPastedOrDismissed()
    } else {
      clipboardMonitor.syncFromSystemClipboard()
    }
  }

  fun setShowQuickPasteSuggestion(enabled: Boolean) {
    viewModelScope.launch { repository.setShowQuickPasteSuggestion(enabled) }
  }

  fun syncSystemClipboard() {
    clipboardMonitor.syncFromSystemClipboard()
  }

  fun pasteClipboardSnippet(text: String) {
    keyboardController.onClipboardSnippetSelected(text, settings.value)
    clipboardMonitor.markPastedOrDismissed()
  }

  fun dismissQuickPaste() {
    clipboardMonitor.markPastedOrDismissed()
  }

  fun addPinnedSnippet(text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch { clipboardRepository.addPinnedSnippet(clean) }
  }

  fun togglePinSnippet(id: String) {
    viewModelScope.launch { clipboardRepository.togglePin(id) }
  }

  fun deleteClipboardSnippet(id: String) {
    viewModelScope.launch { clipboardRepository.deleteSnippet(id) }
  }

  fun clearUnpinnedClipboard() {
    clipboardMonitor.onClipboardCleared(clearSystemClipboard = true)
    viewModelScope.launch { clipboardRepository.clearUnpinned() }
  }

  fun setShowVoiceTypingKey(enabled: Boolean) {
    viewModelScope.launch { repository.setShowVoiceTypingKey(enabled) }
  }

  fun setShowEmojiKey(enabled: Boolean) {
    viewModelScope.launch { repository.setShowEmojiKey(enabled) }
  }

  fun setShowContextualEmojiSuggestions(enabled: Boolean) {
    viewModelScope.launch { repository.setShowContextualEmojiSuggestions(enabled) }
  }

  fun setEmojiSuggestionMinChars(minChars: Int) {
    viewModelScope.launch { repository.setEmojiSuggestionMinChars(minChars) }
  }

  fun setKeyboardTopCurveEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setKeyboardTopCurveEnabled(enabled) }
  }

  fun setArabicTashkeelKeyEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setArabicTashkeelKeyEnabled(enabled) }
  }

  fun setOneHandedMode(mode: OneHandedMode) {
    viewModelScope.launch { repository.setOneHandedMode(mode) }
  }

  fun setOneHandedWidthFraction(fraction: Float) {
    viewModelScope.launch { repository.setOneHandedWidthFraction(fraction) }
  }

  fun setOneHandedHeightScale(scale: Float) {
    viewModelScope.launch { repository.setOneHandedHeightScale(scale) }
  }

  fun setOneHandedVerticalOffsetDp(offsetDp: Float) {
    viewModelScope.launch { repository.setOneHandedVerticalOffsetDp(offsetDp) }
  }

  fun setFloatingPosition(xFraction: Float, yDp: Float) {
    viewModelScope.launch { repository.setFloatingPosition(xFraction, yDp) }
  }

  fun setTranslateLanguages(sourceCode: String, targetCode: String) {
    viewModelScope.launch { repository.setTranslateLanguages(sourceCode, targetCode) }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch { repository.setAppLanguage(language) }
  }

  fun setToolbarItemOrder(order: List<ToolbarItem>) {
    viewModelScope.launch { repository.setToolbarItemOrder(order) }
  }
}
