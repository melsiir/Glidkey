package com.example.studio

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ime.GlideKeyImeService
import com.example.keyboard.data.KeyboardPreferencesRepository
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.TrailStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImeStatus(
  val isEnabled: Boolean = false,
  val isSelected: Boolean = false,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = KeyboardPreferencesRepository(application)
  private val dictionary = WordDictionary.getInstance(application)

  val sandboxTarget = SandboxInputTarget()
  val keyboardController = GlideKeyController(dictionary, sandboxTarget)

  val settings: StateFlow<KeyboardSettings> =
    repository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = KeyboardSettings(),
    )

  private val _imeStatus = MutableStateFlow(ImeStatus())
  val imeStatus: StateFlow<ImeStatus> = _imeStatus.asStateFlow()

  init {
    refreshImeStatus()
  }

  fun refreshImeStatus() {
    val ctx = getApplication<Application>()
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    val expectedId = ComponentName(ctx, GlideKeyImeService::class.java).flattenToShortString()
    val enabled = imm?.enabledInputMethodList?.any { it.id == expectedId } == true
    val defaultIme =
      Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    val selected = defaultIme == expectedId
    _imeStatus.value = ImeStatus(isEnabled = enabled, isSelected = selected)
  }

  fun selectTheme(themeId: String) {
    viewModelScope.launch { repository.selectTheme(themeId) }
  }

  fun setAppearanceMode(mode: ThemeAppearanceMode) {
    viewModelScope.launch { repository.setAppearanceMode(mode) }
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
}
