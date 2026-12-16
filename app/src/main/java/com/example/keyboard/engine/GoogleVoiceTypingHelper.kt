package com.example.keyboard.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype

enum class VoiceImeAvailability {
  READY,
  INSTALLED_DISABLED,
  NOT_INSTALLED,
}

data class VoiceImeCandidate(
  val imeId: String,
  val packageName: String,
  val displayLabel: String,
  val subtype: InputMethodSubtype?,
  val isGoogleVoiceTyping: Boolean,
  val isEnabled: Boolean,
  val settingsActivity: String?,
)

data class VoiceTypingStatus(
  val availability: VoiceImeAvailability,
  val activeCandidate: VoiceImeCandidate?,
  val allVoiceCandidates: List<VoiceImeCandidate>,
) {
  val isReady: Boolean
    get() = availability == VoiceImeAvailability.READY && activeCandidate != null

  val primaryDisabledCandidate: VoiceImeCandidate?
    get() = allVoiceCandidates.firstOrNull { !it.isEnabled }
}

object GoogleVoiceTypingHelper {

  const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
  const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
  private const val VOICE_MODE = "voice"
  private const val KEYBOARD_MODE = "keyboard"

  fun inspect(
    context: Context,
    activeLanguageCode: String,
    preferredVoiceImeId: String? = null,
  ): VoiceTypingStatus {
    val imm =
      context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        ?: return VoiceTypingStatus(
          availability = VoiceImeAvailability.NOT_INSTALLED,
          activeCandidate = null,
          allVoiceCandidates = emptyList(),
        )

    val pm = context.packageManager
    val enabled = runCatching { imm.enabledInputMethodList }.getOrDefault(emptyList())
    val all = runCatching { imm.inputMethodList }.getOrDefault(emptyList())

    return resolveVoiceTypingStatus(
      enabledMethods = enabled,
      allMethods = all,
      enabledSubtypesProvider = { info ->
        runCatching { imm.getEnabledInputMethodSubtypeList(info, true) }.getOrDefault(emptyList())
      },
      labelProvider = { info ->
        runCatching { info.loadLabel(pm).toString() }
          .getOrNull()
          ?.takeIf { it.isNotBlank() }
          ?: defaultLabelForPackage(info.packageName)
      },
      activeLanguageCode = activeLanguageCode,
      selfPackageName = context.packageName,
      preferredVoiceImeId = preferredVoiceImeId,
    )
  }

  internal fun resolveVoiceTypingStatus(
    enabledMethods: List<InputMethodInfo>,
    allMethods: List<InputMethodInfo>,
    enabledSubtypesProvider: (InputMethodInfo) -> List<InputMethodSubtype>,
    rawSubtypesProvider: (InputMethodInfo) -> List<InputMethodSubtype> = { info ->
      (0 until info.subtypeCount).map { info.getSubtypeAt(it) }
    },
    labelProvider: (InputMethodInfo) -> String,
    activeLanguageCode: String,
    selfPackageName: String,
    preferredVoiceImeId: String? = null,
  ): VoiceTypingStatus {
    val enabledIds = enabledMethods.mapTo(HashSet()) { it.id }

    // Merge enabled and all methods deduplicated by imeId, preserving enabled first.
    val mergedById = LinkedHashMap<String, InputMethodInfo>()
    for (info in enabledMethods) {
      mergedById[info.id] = info
    }
    for (info in allMethods) {
      mergedById.putIfAbsent(info.id, info)
    }

    val candidates = mutableListOf<VoiceImeCandidate>()

    for (info in mergedById.values) {
      if (info.packageName == selfPackageName) continue

      val enabledSubtypes = enabledSubtypesProvider(info)
      val rawSubtypes = rawSubtypesProvider(info)
      val combinedSubtypes = (enabledSubtypes + rawSubtypes)

      val isGoogleTts = info.packageName == GOOGLE_TTS_PACKAGE
      val hasVoiceSubtype = combinedSubtypes.any { it.mode.equals(VOICE_MODE, ignoreCase = true) }
      val hasKeyboardSubtype =
        combinedSubtypes.any { it.mode.equals(KEYBOARD_MODE, ignoreCase = true) }
      val isGoogleSearchVoice =
        info.packageName == GOOGLE_SEARCH_PACKAGE &&
          (hasVoiceSubtype || info.id.contains("voice", ignoreCase = true))
      val isDedicatedOtherVoiceIme =
        hasVoiceSubtype && (!hasKeyboardSubtype || info.id.contains("voice", ignoreCase = true))

      if (!isGoogleTts && !isGoogleSearchVoice && !isDedicatedOtherVoiceIme) {
        continue
      }

      val isEnabled = info.id in enabledIds
      val bestSubtype =
        selectBestSubtype(
          enabledSubtypes = enabledSubtypes,
          rawSubtypes = rawSubtypes,
          activeLanguageCode = activeLanguageCode,
        )

      candidates +=
        VoiceImeCandidate(
          imeId = info.id,
          packageName = info.packageName,
          displayLabel =
            if (isGoogleTts) {
              val rawLabel = labelProvider(info)
              if (rawLabel.contains("Voice", ignoreCase = true) || rawLabel.contains("Google", ignoreCase = true)) {
                rawLabel
              } else {
                "Google Voice Typing"
              }
            } else {
              labelProvider(info)
            },
          subtype = bestSubtype,
          isGoogleVoiceTyping = isGoogleTts || isGoogleSearchVoice,
          isEnabled = isEnabled,
          settingsActivity = info.settingsActivity,
        )
    }

    val sorted =
      candidates.sortedWith(
        compareByDescending<VoiceImeCandidate> { it.isEnabled }
          .thenByDescending { it.packageName == GOOGLE_TTS_PACKAGE }
          .thenByDescending { it.isGoogleVoiceTyping }
          .thenBy { it.displayLabel.lowercase() }
      )

    val enabledCandidates = sorted.filter { it.isEnabled }
    if (enabledCandidates.isNotEmpty()) {
      val preferred =
        if (!preferredVoiceImeId.isNullOrBlank()) {
          enabledCandidates.firstOrNull { it.imeId == preferredVoiceImeId }
        } else {
          null
        }
      val chosen =
        preferred
          ?: enabledCandidates.firstOrNull { it.packageName == GOOGLE_TTS_PACKAGE }
          ?: enabledCandidates.firstOrNull { it.isGoogleVoiceTyping }
          ?: enabledCandidates.first()

      return VoiceTypingStatus(
        availability = VoiceImeAvailability.READY,
        activeCandidate = chosen,
        allVoiceCandidates = sorted,
      )
    }

    if (sorted.isNotEmpty()) {
      return VoiceTypingStatus(
        availability = VoiceImeAvailability.INSTALLED_DISABLED,
        activeCandidate = null,
        allVoiceCandidates = sorted,
      )
    }

    return VoiceTypingStatus(
      availability = VoiceImeAvailability.NOT_INSTALLED,
      activeCandidate = null,
      allVoiceCandidates = emptyList(),
    )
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

  private fun defaultLabelForPackage(packageName: String): String {
    return when (packageName) {
      GOOGLE_TTS_PACKAGE, GOOGLE_SEARCH_PACKAGE -> "Google Voice Typing"
      else -> "Voice Typing"
    }
  }

  fun switchToVoiceTyping(
    service: InputMethodService,
    candidate: VoiceImeCandidate,
  ): Boolean {
    return executeVoiceImeSwitch(
      candidate = candidate,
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
  }

  internal fun executeVoiceImeSwitch(
    candidate: VoiceImeCandidate,
    sdkInt: Int,
    switchWithSubtype: (String, InputMethodSubtype?) -> Unit,
    switchByIdOnly: (String) -> Unit,
  ): Boolean {
    if (!candidate.isEnabled) return false

    if (sdkInt >= Build.VERSION_CODES.P && candidate.subtype != null) {
      val switchedWithSubtype =
        runCatching {
          switchWithSubtype(candidate.imeId, candidate.subtype)
          true
        }.getOrDefault(false)
      if (switchedWithSubtype) return true
    }

    return runCatching {
      switchByIdOnly(candidate.imeId)
      true
    }.getOrDefault(false)
  }

  fun openInputMethodSettings(context: Context): Boolean {
    val intent =
      Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun openVoiceTypingSettings(
    context: Context,
    candidate: VoiceImeCandidate?,
  ): Boolean {
    if (candidate != null && !candidate.settingsActivity.isNullOrBlank()) {
      val directIntent =
        Intent().apply {
          component = ComponentName(candidate.packageName, candidate.settingsActivity)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      if (runCatching { context.startActivity(directIntent) }.isSuccess) {
        return true
      }
    }

    val ttsSettingsIntent =
      Intent("com.android.settings.TTS_SETTINGS").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (runCatching { context.startActivity(ttsSettingsIntent) }.isSuccess) {
      return true
    }

    return openInputMethodSettings(context)
  }

  fun openGoogleSpeechPlayStore(context: Context): Boolean {
    val marketIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GOOGLE_TTS_PACKAGE")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (runCatching { context.startActivity(marketIntent) }.isSuccess) {
      return true
    }
    val webIntent =
      Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=$GOOGLE_TTS_PACKAGE"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(webIntent)
      true
    }.getOrDefault(false)
  }
}
