package com.example.ime

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import com.example.MainActivity
import com.example.R
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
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
import com.example.keyboard.data.ClipboardHistoryRepository
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.data.KeyboardPreferencesRepository
import com.example.keyboard.data.SystemClipboardMonitor
import com.example.keyboard.engine.ContextualEmojiSuggester
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.GoogleVoiceTypingHelper
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.ImeInputTarget
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.SystemEmojiCatalog
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.AppLanguage
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.rememberResolvedKeyboardTheme
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.studio.ProvideAppLocale
import com.example.ui.theme.GlideKeyStudioTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
  private lateinit var clipboardRepository: ClipboardHistoryRepository
  private lateinit var clipboardMonitor: SystemClipboardMonitor
  private lateinit var controller: GlideKeyController
  private lateinit var inlineAutofillManager: InlineAutofillManager
  private var inputComposeView: ComposeView? = null
  private var latestSettings = KeyboardSettings()
  private var settingsLoaded: Boolean = false
  private var latestEffectiveDark: Boolean = false
  private var latestSystemBlurEnabled: Boolean = false
  private var lastAppliedBlurRadius: Int = -1
  private var lastAppliedSemRadius: Int = -1
  private var lastAppliedTopCurve: Boolean? = null
  private var lastAppliedLightNavBars: Boolean? = null
  private var lastAppliedFloatingLayout: Boolean? = null
  @Volatile
  private var floatingBoundsRect: android.graphics.Rect? = null
  private var isWindowVisible: Boolean = false
  private var compositionDisposed: Boolean = false

  override fun onCreate() {
    setTheme(R.style.Theme_GlideKeyIme)
    super.onCreate()
    savedStateRegistryController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

    repository = KeyboardPreferencesRepository(applicationContext)
    clipboardRepository = ClipboardHistoryRepository(applicationContext)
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
    inlineAutofillManager =
      InlineAutofillManager(
        context = this,
        mainExecutor = mainExecutor,
      )
    clipboardMonitor =
      SystemClipboardMonitor(
        context = applicationContext,
        repository = clipboardRepository,
        scope = serviceScope,
        isEnabledProvider = { settingsLoaded && latestSettings.clipboardEnabled },
      ).also { it.start() }

    serviceScope.launch {
      repository.settingsFlow.collect { loaded ->
        val firstLoad = !settingsLoaded
        val wasEnabled = latestSettings.clipboardEnabled
        latestSettings = loaded
        settingsLoaded = true
        if (!loaded.clipboardEnabled) {
          clipboardMonitor.markPastedOrDismissed()
        } else if (firstLoad || !wasEnabled) {
          clipboardMonitor.syncFromSystemClipboard()
        }
      }
    }
  }

  override fun onEvaluateFullscreenMode(): Boolean {
    // Keep landscape compact so users can see the app/game they are typing into.
    return false
  }

  override fun onComputeInsets(outInsets: Insets) {
    super.onComputeInsets(outInsets)
    if (latestSettings.oneHandedMode == OneHandedMode.FLOATING) {
      val decorHeight = window?.window?.decorView?.height ?: 0
      val bounds = floatingBoundsRect
      if (decorHeight > 0 && bounds != null && !bounds.isEmpty) {
        outInsets.contentTopInsets = decorHeight
        outInsets.visibleTopInsets = decorHeight
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(bounds)
      }
    }
  }

  override fun onCreateInputView(): View {
    val win = window?.window
    if (win != null) {
      WindowCompat.setDecorFitsSystemWindows(win, false)
      win.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
      win.setFormat(PixelFormat.TRANSLUCENT)
      win.setBackgroundDrawable(
        createImeBlurWindowDrawable(
          topCurveEnabled =
            latestSettings.keyboardTopCurveEnabled && latestSettings.oneHandedMode != OneHandedMode.FLOATING
        )
      )
      win.navigationBarColor = Color.TRANSPARENT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        win.isNavigationBarContrastEnforced = false
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val params = win.attributes
        params.layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        win.attributes = params
      }
    }

    val decor = win?.decorView
    decor?.setViewTreeLifecycleOwner(this)
    decor?.setViewTreeViewModelStoreOwner(this)
    decor?.setViewTreeSavedStateRegistryOwner(this)
    decor?.addOnAttachStateChangeListener(
      object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
          applyCurrentImeWindowAppearance(force = true)
        }

        override fun onViewDetachedFromWindow(v: View) {
          lastAppliedBlurRadius = -1
          lastAppliedSemRadius = -1
          lastAppliedTopCurve = null
        }
      }
    )

    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

    val composeContext = win?.context ?: this
    val composeView = ComposeView(composeContext).apply {
      setViewTreeLifecycleOwner(this@GlideKeyImeService)
      setViewTreeViewModelStoreOwner(this@GlideKeyImeService)
      setViewTreeSavedStateRegistryOwner(this@GlideKeyImeService)
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

      setContent {
        val settings by repository.settingsFlow.collectAsState(initial = latestSettings)
        val clipboardSnippets by clipboardRepository.snippetsFlow.collectAsState(initial = emptyList<ClipboardSnippet>())
        val quickPasteText by clipboardMonitor.latestQuickPaste.collectAsState()
        val inlineAutofillViews by inlineAutofillManager.suggestionViews.collectAsState()

        latestSettings = settings
        val systemDark = isSystemInDarkTheme()
        val activeTheme = rememberResolvedKeyboardTheme(settings = settings, isSystemDark = systemDark)
        val effectiveDark = activeTheme.isDark
        latestEffectiveDark = effectiveDark
        val useDynamicStudio = settings.selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID

        val imeWm = remember(win) {
          win?.windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        }
        var systemBlurEnabled by remember(imeWm) {
          mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              imeWm?.isCrossWindowBlurEnabled == true
            } else {
              false
            }
          )
        }
        latestSystemBlurEnabled = systemBlurEnabled

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && imeWm != null) {
          DisposableEffect(imeWm) {
            val listener = java.util.function.Consumer<Boolean> { enabled ->
              systemBlurEnabled = enabled
              latestSystemBlurEnabled = enabled
              applyCurrentImeWindowAppearance()
            }
            imeWm.addCrossWindowBlurEnabledListener(mainExecutor, listener)
            onDispose {
              imeWm.removeCrossWindowBlurEnabledListener(listener)
            }
          }
        }

        SideEffect {
          val isFloating = settings.oneHandedMode == OneHandedMode.FLOATING
          applyImeWindowAppearance(
            isDarkTheme = effectiveDark,
            transparency = settings.keyboardTransparency,
            frostedBlurRequested = settings.frostedBlurEnabled && !isFloating,
            systemBlurAllowed = systemBlurEnabled,
            topCurveEnabled = settings.keyboardTopCurveEnabled && !isFloating,
          )
        }

        ProvideAppLocale(appLanguage = AppLanguage.fromCode(settings.appLanguageCode)) {
        GlideKeyStudioTheme(darkTheme = effectiveDark, dynamicColor = useDynamicStudio) {
          val safeAreaInsets =
            WindowInsets.navigationBars
              .union(WindowInsets.tappableElement)
              .union(WindowInsets.displayCutout)
          val density = LocalDensity.current
          val symmetricSideDp =
            with(density) {
              val leftPx = safeAreaInsets.getLeft(this, LayoutDirection.Ltr)
              val rightPx = safeAreaInsets.getRight(this, LayoutDirection.Ltr)
              maxOf(leftPx, rightPx).toDp()
            }
          val bottomAndSideInsets =
            Modifier
              .windowInsetsPadding(safeAreaInsets.only(WindowInsetsSides.Bottom))
              .padding(horizontal = symmetricSideDp)
          val floatingTopInsets =
            Modifier.windowInsetsPadding(
              WindowInsets.statusBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top)
            )

          AppleStyleKeyboard(
            controller = controller,
            settings = settings,
            isSystemDark = systemDark,
            clipboardSnippets = clipboardSnippets,
            quickPasteText = quickPasteText,
            inlineAutofillViews = inlineAutofillViews,
            onCycleLanguage = { delta -> cycleLanguage(settings, delta) },
            onGlobeLongPress = { switchKeyboard() },
            onSwitchSystemKeyboard = { switchKeyboard() },
            onRecordRecentEmoji = { emoji ->
              serviceScope.launch { repository.recordRecentEmoji(emoji) }
            },
            onPasteClipboardSnippet = { clipText ->
              controller.onClipboardSnippetSelected(clipText, latestSettings)
              clipboardMonitor.markPastedOrDismissed()
            },
            onDismissQuickPaste = { clipboardMonitor.markPastedOrDismissed() },
            onTogglePinSnippet = { id ->
              serviceScope.launch { clipboardRepository.togglePin(id) }
            },
            onDeleteClipboardSnippet = { id ->
              serviceScope.launch { clipboardRepository.deleteSnippet(id) }
            },
            onClearUnpinnedClipboard = {
              clipboardMonitor.onClipboardCleared(clearSystemClipboard = true)
              serviceScope.launch { clipboardRepository.clearUnpinned() }
            },
            onSyncSystemClipboard = { clipboardMonitor.syncFromSystemClipboard() },
            onToggleClipboardEnabled = { enabled ->
              latestSettings = latestSettings.copy(clipboardEnabled = enabled)
              serviceScope.launch { repository.setClipboardEnabled(enabled) }
              if (!enabled) {
                clipboardMonitor.markPastedOrDismissed()
              } else {
                clipboardMonitor.syncFromSystemClipboard()
              }
            },
            onOpenAppSettings = {
              val intent =
                Intent(this@GlideKeyImeService, MainActivity::class.java).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
              startActivity(intent)
            },
            onTriggerVoiceTyping = {
              GoogleVoiceTypingHelper.switchToVoiceTyping(
                service = this@GlideKeyImeService,
                activeLanguageCode = latestSettings.activeLanguageCode,
              )
            },
            onSetOneHandedMode = { mode ->
              latestSettings = latestSettings.copy(oneHandedMode = mode)
              if (mode != OneHandedMode.FLOATING) {
                floatingBoundsRect = null
                window?.window?.decorView?.invalidate()
              }
              serviceScope.launch { repository.setOneHandedMode(mode) }
            },
            onSetOneHandedWidthFraction = { fraction ->
              latestSettings = latestSettings.copy(oneHandedWidthFraction = fraction)
              serviceScope.launch { repository.setOneHandedWidthFraction(fraction) }
            },
            onSetOneHandedHeightScale = { scale ->
              latestSettings = latestSettings.copy(oneHandedHeightScale = scale)
              serviceScope.launch { repository.setOneHandedHeightScale(scale) }
            },
            onSetOneHandedVerticalOffsetDp = { offsetDp ->
              latestSettings = latestSettings.copy(oneHandedVerticalOffsetDp = offsetDp)
              serviceScope.launch { repository.setOneHandedVerticalOffsetDp(offsetDp) }
            },
            onSetFloatingPosition = { xFraction, yDp ->
              latestSettings = latestSettings.copy(
                floatingOffsetXFraction = xFraction,
                floatingOffsetYDp = yDp,
              )
              serviceScope.launch { repository.setFloatingPosition(xFraction, yDp) }
            },
            onFloatingBoundsChanged = { newRect ->
              if (floatingBoundsRect != newRect) {
                floatingBoundsRect = newRect
                window?.window?.decorView?.invalidate()
              }
            },
            onSetTranslateLanguages = { src, dst ->
              latestSettings = latestSettings.copy(
                translateSourceLangCode = src,
                translateTargetLangCode = dst,
              )
              serviceScope.launch { repository.setTranslateLanguages(src, dst) }
            },
            bottomInsetsModifier = bottomAndSideInsets,
            floatingTopInsetsModifier = floatingTopInsets,
          )
        }
        }
      }
    }
    inputComposeView = composeView
    compositionDisposed = false
    return composeView
  }

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

    val inputType = info?.inputType ?: 0
    val inputClass = inputType and InputType.TYPE_MASK_CLASS
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    val isPasswordField =
      (inputClass == InputType.TYPE_CLASS_TEXT &&
        (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
          variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
          variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
        (inputClass == InputType.TYPE_CLASS_NUMBER &&
          variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    val isNumeric =
      inputClass == InputType.TYPE_CLASS_NUMBER ||
        inputClass == InputType.TYPE_CLASS_PHONE ||
        inputClass == InputType.TYPE_CLASS_DATETIME

    val actionType = resolveImeActionType(info)
    clipboardMonitor.setCurrentEditorSensitive(isPasswordField)
    inlineAutofillManager.clear()
    controller.configureForEditor(
      isNumeric = isNumeric,
      actionType = actionType,
      settings = latestSettings,
    )
    clipboardMonitor.syncFromSystemClipboard()
    applyCurrentImeWindowAppearance(force = false)
  }

  override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val activeTheme =
      latestSettings.resolveActiveTheme(
        systemDark = latestEffectiveDark,
      )
    return runCatching {
      inlineAutofillManager.createRequest(
        theme = activeTheme,
        uiExtras = uiExtras,
      )
    }.getOrNull()
  }

  override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    return inlineAutofillManager.handleResponse(response)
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
    inlineAutofillManager.clear()
    clipboardMonitor.consumePresentedQuickPaste()
    controller.onInputSessionEnded()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
  }

  override fun onWindowShown() {
    super.onWindowShown()
    isWindowVisible = true
    if (compositionDisposed) {
      inputComposeView?.createComposition()
      compositionDisposed = false
    }
    if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }
    clipboardMonitor.syncFromSystemClipboard()
    applyCurrentImeWindowAppearance(force = true)
    window?.window?.decorView?.post {
      applyCurrentImeWindowAppearance(force = true)
    }
  }

  override fun onWindowHidden() {
    super.onWindowHidden()
    isWindowVisible = false
    lastAppliedBlurRadius = -1
    lastAppliedSemRadius = -1
    lastAppliedTopCurve = null
    lastAppliedLightNavBars = null
    lastAppliedFloatingLayout = null
    clipboardMonitor.consumePresentedQuickPaste()
    inlineAutofillManager.clear()
    controller.onInputSessionEnded()
  }

  @Suppress("DEPRECATION")
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (!::controller.isInitialized) return

    val isSevere =
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
    if (isSevere) {
      releaseHeavyCaches()
    } else if (
      level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
    ) {
      // Keep active language and Compose view warm so normal reopening stays instant.
      controller.trimMemory(keepActiveLanguage = true)
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    if (!::controller.isInitialized) return
    releaseHeavyCaches()
  }

  private fun releaseHeavyCaches() {
    controller.trimMemory(keepActiveLanguage = false)
    SystemEmojiCatalog.clearCache()
    ContextualEmojiSuggester.clearDynamicIndex()
    if (!isWindowVisible && inputComposeView != null && !compositionDisposed) {
      inputComposeView?.disposeComposition()
      compositionDisposed = true
    }
  }

  override fun onDestroy() {
    isWindowVisible = false
    compositionDisposed = false
    inlineAutofillManager.clear()
    clipboardMonitor.stop()
    inputComposeView = null
    serviceScope.cancel()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    store.clear()
    super.onDestroy()
  }

  private fun createImeBlurWindowDrawable(topCurveEnabled: Boolean): Drawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.RECTANGLE
      setColor(Color.argb(5, 128, 128, 128))
      if (topCurveEnabled) {
        val radiusPx = 24f * resources.displayMetrics.density
        cornerRadii = floatArrayOf(radiusPx, radiusPx, radiusPx, radiusPx, 0f, 0f, 0f, 0f)
      }
    }
  }

  private fun applyCurrentImeWindowAppearance(force: Boolean = false) {
    if (force) {
      lastAppliedBlurRadius = -1
      lastAppliedSemRadius = -1
      lastAppliedTopCurve = null
      lastAppliedLightNavBars = null
      lastAppliedFloatingLayout = null
    }
    val win = window?.window
    val appWm = getSystemService(WindowManager::class.java)
    val blurAllowed =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (win?.windowManager?.isCrossWindowBlurEnabled == true) ||
          (appWm?.isCrossWindowBlurEnabled == true) ||
          latestSystemBlurEnabled
      } else {
        false
      }
    val isFloating = latestSettings.oneHandedMode == OneHandedMode.FLOATING
    applyImeWindowAppearance(
      isDarkTheme = latestEffectiveDark,
      transparency = latestSettings.keyboardTransparency,
      frostedBlurRequested = latestSettings.frostedBlurEnabled && !isFloating,
      systemBlurAllowed = blurAllowed,
      topCurveEnabled = latestSettings.keyboardTopCurveEnabled && !isFloating,
    )
  }

  private fun applyImeWindowAppearance(
    isDarkTheme: Boolean,
    transparency: Float,
    frostedBlurRequested: Boolean,
    systemBlurAllowed: Boolean,
    topCurveEnabled: Boolean,
  ) {
    val win = window?.window ?: return
    val lightNavBars = !isDarkTheme
    if (!win.decorView.isAttachedToWindow || lastAppliedLightNavBars != lightNavBars) {
      WindowCompat.setDecorFitsSystemWindows(win, false)
      win.navigationBarColor = Color.TRANSPARENT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        win.isNavigationBarContrastEnforced = false
      }
      WindowCompat.getInsetsController(win, win.decorView).isAppearanceLightNavigationBars = lightNavBars
      if (win.decorView.isAttachedToWindow) {
        lastAppliedLightNavBars = lightNavBars
      }
    }

    val isFloatingLayout = latestSettings.oneHandedMode == OneHandedMode.FLOATING
    if (!win.decorView.isAttachedToWindow || lastAppliedFloatingLayout != isFloatingLayout) {
      win.setLayout(
        WindowManager.LayoutParams.MATCH_PARENT,
        if (isFloatingLayout) WindowManager.LayoutParams.MATCH_PARENT
        else WindowManager.LayoutParams.WRAP_CONTENT,
      )
      if (win.decorView.isAttachedToWindow) {
        lastAppliedFloatingLayout = isFloatingLayout
      }
    }

    val wantBlur = frostedBlurRequested && transparency > 0.01f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val targetRadius =
        if (wantBlur && systemBlurAllowed) {
          (56f + transparency * 84f).roundToInt().coerceIn(56, 140)
        } else {
          0
        }
      win.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
      win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
      win.setDimAmount(0f)
      val attached = win.decorView.isAttachedToWindow
      val radiusChanged = lastAppliedBlurRadius != targetRadius
      val curveChanged = lastAppliedTopCurve != topCurveEnabled
      if (!attached || radiusChanged || curveChanged) {
        if (attached) {
          lastAppliedBlurRadius = targetRadius
          lastAppliedTopCurve = topCurveEnabled
        }
        win.setFormat(PixelFormat.TRANSLUCENT)
        if (win.decorView.background == null || curveChanged || !attached) {
          win.setBackgroundDrawable(createImeBlurWindowDrawable(topCurveEnabled))
        }
        win.setBackgroundBlurRadius(targetRadius)
        win.decorView.invalidate()
      }
    }

    val composeView = inputComposeView
    if (composeView != null) {
      val semRadius =
        if (wantBlur) (110f + transparency * 170f).roundToInt().coerceIn(110, 280) else 0
      if (!composeView.isAttachedToWindow || lastAppliedSemRadius != semRadius) {
        if (composeView.isAttachedToWindow) {
          lastAppliedSemRadius = semRadius
        }
        applySamsungViewBlur(composeView, semRadius)
      }
    }
  }

  private fun applySamsungViewBlur(targetView: View, radius: Int) {
    runCatching {
      val blurInfoClass =
        runCatching { Class.forName("android.view.SemBlurInfo") }
          .getOrElse { Class.forName("com.samsung.android.view.SemBlurInfo") }
      val semSetBlurInfo = View::class.java.getMethod("semSetBlurInfo", blurInfoClass)
      if (radius <= 0) {
        semSetBlurInfo.invoke(targetView, null)
        return
      }
      val builderClass =
        runCatching { Class.forName("android.view.SemBlurInfo\$Builder") }
          .getOrElse { Class.forName("com.samsung.android.view.SemBlurInfo\$Builder") }
      val modeWindow =
        runCatching { blurInfoClass.getField("BLUR_MODE_WINDOW").getInt(null) }.getOrDefault(0)
      val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(modeWindow)
      builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(builder, radius)
      runCatching {
        builderClass
          .getMethod("setBackgroundColor", Int::class.javaPrimitiveType)
          .invoke(builder, Color.TRANSPARENT)
      }
      val blurInfo = builderClass.getMethod("build").invoke(builder)
      semSetBlurInfo.invoke(targetView, blurInfo)
    }
  }

  private fun resolveImeActionType(info: EditorInfo?): ImeActionType {
    if (info == null) return ImeActionType.RETURN
    val imeOptions = info.imeOptions
    val noEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
    val isMultiline = (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
    if (noEnterAction && isMultiline) return ImeActionType.RETURN

    val actionId = imeOptions and EditorInfo.IME_MASK_ACTION
    val variation = info.inputType and InputType.TYPE_MASK_VARIATION
    val isBrowserUri =
      variation == InputType.TYPE_TEXT_VARIATION_URI ||
        variation == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT

    return when (actionId) {
      EditorInfo.IME_ACTION_SEARCH -> ImeActionType.SEARCH
      EditorInfo.IME_ACTION_GO -> ImeActionType.GO
      EditorInfo.IME_ACTION_SEND -> ImeActionType.SEND
      EditorInfo.IME_ACTION_NEXT -> ImeActionType.NEXT
      EditorInfo.IME_ACTION_DONE -> ImeActionType.DONE
      else -> if (isBrowserUri && actionId == EditorInfo.IME_ACTION_UNSPECIFIED) ImeActionType.GO else ImeActionType.RETURN
    }
  }

  private fun cycleLanguage(settings: KeyboardSettings, delta: Int = 1) {
    val enabled = settings.enabledLanguageCodes.ifEmpty { listOf("en", "ar") }
    if (enabled.size <= 1) {
      switchKeyboard()
      return
    }
    val idx = enabled.indexOf(settings.activeLanguageCode).coerceAtLeast(0)
    val step = if (delta >= 0) 1 else -1
    val nextIdx = ((idx + step) % enabled.size + enabled.size) % enabled.size
    val nextCode = enabled[nextIdx]
    serviceScope.launch { repository.setActiveLanguage(nextCode) }
  }

  private fun performEnterAction() {
    val ic = currentInputConnection ?: return
    val info = currentInputEditorInfo
    val imeOptions = info?.imeOptions ?: 0
    val actionId = imeOptions and EditorInfo.IME_MASK_ACTION
    val noEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
    val isMultiline = (info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0

    val canPerformAction =
      !noEnterAction &&
        actionId != EditorInfo.IME_ACTION_NONE &&
        actionId != EditorInfo.IME_ACTION_UNSPECIFIED &&
        (!isMultiline ||
          actionId == EditorInfo.IME_ACTION_SEND ||
          actionId == EditorInfo.IME_ACTION_SEARCH ||
          actionId == EditorInfo.IME_ACTION_GO ||
          actionId == EditorInfo.IME_ACTION_DONE)

    if (canPerformAction) {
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
