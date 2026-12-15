package com.example.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.keyboard.data.KeyboardPreferencesRepository
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeInputTarget
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.ui.theme.GlideKeyStudioTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class GlideKeyImeService :
  InputMethodService(),
  LifecycleOwner,
  ViewModelStoreOwner,
  SavedStateRegistryOwner {

  private val lifecycleRegistry = LifecycleRegistry(this)
  private val store = ViewModelStore()
  private val savedStateRegistryController = SavedStateRegistryController.create(this)
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override val lifecycle: Lifecycle get() = lifecycleRegistry
  override val viewModelStore: ViewModelStore get() = store
  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateRegistryController.savedStateRegistry

  private lateinit var repository: KeyboardPreferencesRepository
  private lateinit var controller: GlideKeyController
  private var latestSettings = KeyboardSettings()

  override fun onCreate() {
    super.onCreate()
    savedStateRegistryController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

    repository = KeyboardPreferencesRepository(applicationContext)
    val imeTarget =
      ImeInputTarget(
        connectionProvider = { currentInputConnection },
        onPerformEnter = { performEnterAction() },
      )
    controller =
      GlideKeyController(
        dictionaryProvider = { lang -> WordDictionary.getInstance(applicationContext, lang) },
        inputTarget = imeTarget,
      )
  }

  override fun onCreateInputView(): View {
    val decor = window?.window?.decorView
    decor?.setViewTreeLifecycleOwner(this)
    decor?.setViewTreeViewModelStoreOwner(this)
    decor?.setViewTreeSavedStateRegistryOwner(this)

    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

    return ComposeView(this).apply {
      setViewTreeLifecycleOwner(this@GlideKeyImeService)
      setViewTreeViewModelStoreOwner(this@GlideKeyImeService)
      setViewTreeSavedStateRegistryOwner(this@GlideKeyImeService)
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

      setContent {
        val settings by repository.settingsFlow.collectAsState(initial = KeyboardSettings())
        latestSettings = settings
        val systemDark = isSystemInDarkTheme()
        val effectiveDark = settings.resolveEffectiveDark(systemDark)

        GlideKeyStudioTheme(darkTheme = effectiveDark) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.navigationBars),
          ) {
            AppleStyleKeyboard(
              controller = controller,
              settings = settings,
              isSystemDark = systemDark,
              onCycleLanguage = { cycleLanguage(settings) },
              onGlobeLongPress = { switchKeyboard() },
            )
          }
        }
      }
    }
  }

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    controller.syncAutoCapitalization(latestSettings)
  }

  override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
    super.onCurrentInputMethodSubtypeChanged(newSubtype)
    val locale = newSubtype?.locale ?: return
    val lang =
      when {
        locale.startsWith("ar") -> KeyboardLanguage.ARABIC
        locale.startsWith("fr") -> KeyboardLanguage.FRENCH
        locale.startsWith("es") -> KeyboardLanguage.SPANISH
        locale.startsWith("de") -> KeyboardLanguage.GERMAN
        else -> KeyboardLanguage.ENGLISH
      }
    serviceScope.launch { repository.setActiveLanguage(lang.code) }
  }

  override fun onFinishInputView(finishingInput: Boolean) {
    super.onFinishInputView(finishingInput)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
  }

  override fun onDestroy() {
    serviceScope.cancel()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    store.clear()
    super.onDestroy()
  }

  private fun cycleLanguage(settings: KeyboardSettings) {
    val enabled = settings.enabledLanguageCodes.ifEmpty { listOf("en", "ar") }
    if (enabled.size <= 1) {
      switchKeyboard()
      return
    }
    val idx = enabled.indexOf(settings.activeLanguageCode)
    val nextCode = enabled[(idx + 1) % enabled.size]
    serviceScope.launch { repository.setActiveLanguage(nextCode) }
  }

  private fun performEnterAction() {
    val ic = currentInputConnection ?: return
    val info = currentInputEditorInfo
    val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
    val isMultiline = (info?.inputType ?: 0) and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE != 0

    if (!isMultiline && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
      ic.performEditorAction(actionId)
    } else {
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
  }

  private fun switchKeyboard() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      if (!switchToNextInputMethod(false)) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
      }
    } else {
      val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.showInputMethodPicker()
    }
  }
}
