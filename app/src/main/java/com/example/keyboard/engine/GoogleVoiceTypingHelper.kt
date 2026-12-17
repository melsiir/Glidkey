package com.example.keyboard.engine

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype

internal data class VoiceImeTarget(
  val imeId: String,
  val packageName: String,
  val subtype: InputMethodSubtype?,
  val isGoogleVoiceTyping: Boolean,
)

object GoogleVoiceTypingHelper {

  const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
  const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
  private const val VOICE_MODE = "voice"
  private const val KEYBOARD_MODE = "keyboard"

  fun switchToVoiceTyping(
    service: InputMethodService,
    activeLanguageCode: String,
  ): Boolean {
    val imm = service.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      ?: return false
    val enabledMethods = runCatching { imm.enabledInputMethodList }.getOrDefault(emptyList())

    val target =
      findBestVoiceIme(
        enabledMethods = enabledMethods,
        enabledSubtypesProvider = { info ->
          runCatching { imm.getEnabledInputMethodSubtypeList(info, true) }.getOrDefault(emptyList())
        },
        activeLanguageCode = activeLanguageCode,
        selfPackageName = service.packageName,
      )

    if (target != null) {
      val switched =
        executeVoiceImeSwitch(
          target = target,
          sdkInt = Build.VERSION.SDK_INT,
          switchWithSubtype = { imeId, subtype ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              service.switchInputMethod(imeId, subtype)
            } else {
              service.switchInputMethod(imeId)
            }
          },
          switchByIdOnly = { imeId ->
            service.switchInputMethod(imeId)
          },
        )
      if (switched) return true
    }

    // Fall back to the system input method picker if no voice IME can be switched directly.
    return runCatching {
      imm.showInputMethodPicker()
      true
    }.getOrDefault(false)
  }

  internal fun findBestVoiceIme(
    enabledMethods: List<InputMethodInfo>,
    enabledSubtypesProvider: (InputMethodInfo) -> List<InputMethodSubtype>,
    rawSubtypesProvider: (InputMethodInfo) -> List<InputMethodSubtype> = { info ->
      (0 until info.subtypeCount).map { info.getSubtypeAt(it) }
    },
    activeLanguageCode: String,
    selfPackageName: String,
  ): VoiceImeTarget? {
    val candidates = mutableListOf<VoiceImeTarget>()

    for (info in enabledMethods) {
      if (info.packageName == selfPackageName) continue

      val enabledSubtypes = enabledSubtypesProvider(info)
      val rawSubtypes = rawSubtypesProvider(info)
      val combinedSubtypes = enabledSubtypes + rawSubtypes

      val isGoogleTts = info.packageName == GOOGLE_TTS_PACKAGE
      val hasVoiceSubtype = combinedSubtypes.any { it.mode.equals(VOICE_MODE, ignoreCase = true) }
      val hasKeyboardSubtype =
        combinedSubtypes.any { it.mode.equals(KEYBOARD_MODE, ignoreCase = true) }
      val isGoogleSearchVoice =
        info.packageName == GOOGLE_SEARCH_PACKAGE &&
          (hasVoiceSubtype || info.id.contains(VOICE_MODE, ignoreCase = true))
      val isSystemVoiceFallback =
        hasVoiceSubtype && (!hasKeyboardSubtype || info.id.contains(VOICE_MODE, ignoreCase = true))

      if (!isGoogleTts && !isGoogleSearchVoice && !isSystemVoiceFallback) {
        continue
      }

      candidates +=
        VoiceImeTarget(
          imeId = info.id,
          packageName = info.packageName,
          subtype =
            selectBestSubtype(
              enabledSubtypes = enabledSubtypes,
              rawSubtypes = rawSubtypes,
              activeLanguageCode = activeLanguageCode,
            ),
          isGoogleVoiceTyping = isGoogleTts || isGoogleSearchVoice,
        )
    }

    return candidates.firstOrNull { it.packageName == GOOGLE_TTS_PACKAGE }
      ?: candidates.firstOrNull { it.isGoogleVoiceTyping }
      ?: candidates.firstOrNull()
  }

  internal fun executeVoiceImeSwitch(
    target: VoiceImeTarget,
    sdkInt: Int,
    switchWithSubtype: (String, InputMethodSubtype?) -> Unit,
    switchByIdOnly: (String) -> Unit,
  ): Boolean {
    if (sdkInt >= Build.VERSION_CODES.P && target.subtype != null) {
      val switchedWithSubtype =
        runCatching {
          switchWithSubtype(target.imeId, target.subtype)
          true
        }.getOrDefault(false)
      if (switchedWithSubtype) return true
    }

    return runCatching {
      switchByIdOnly(target.imeId)
      true
    }.getOrDefault(false)
  }

  private fun selectBestSubtype(
    enabledSubtypes: List<InputMethodSubtype>,
    rawSubtypes: List<InputMethodSubtype>,
    activeLanguageCode: String,
  ): InputMethodSubtype? {
    val enabledVoice = enabledSubtypes.filter { it.mode.equals(VOICE_MODE, ignoreCase = true) }
    val rawVoice = rawSubtypes.filter { it.mode.equals(VOICE_MODE, ignoreCase = true) }
    val pool =
      when {
        enabledVoice.isNotEmpty() -> enabledVoice
        rawVoice.isNotEmpty() -> rawVoice
        enabledSubtypes.isNotEmpty() -> enabledSubtypes
        rawSubtypes.isNotEmpty() -> rawSubtypes
        else -> return null
      }

    val targetLang = normalizeLanguageBase(activeLanguageCode)
    return pool.firstOrNull { matchesLanguage(it, targetLang) }
      ?: pool.firstOrNull { matchesLanguage(it, "en") }
      ?: pool.firstOrNull()
  }

  private fun matchesLanguage(subtype: InputMethodSubtype, targetLang: String): Boolean {
    val tag =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        subtype.languageTag.orEmpty()
      } else {
        ""
      }
    val locale = subtype.locale
    return normalizeLanguageBase(tag) == targetLang ||
      normalizeLanguageBase(locale) == targetLang
  }

  private fun normalizeLanguageBase(raw: String): String {
    return raw.trim().lowercase().substringBefore('-').substringBefore('_')
  }
}
