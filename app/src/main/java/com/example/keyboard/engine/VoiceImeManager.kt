package com.example.keyboard.engine

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VoiceRecognitionStatus {
  IDLE,
  VOICE_IME_DISABLED,
  UNAVAILABLE,
  CONNECTING,
  ERROR,
}

data class VoiceDictationState(
  val status: VoiceRecognitionStatus = VoiceRecognitionStatus.IDLE,
  val activeVoiceImeLabel: String? = null,
  val lastCommittedText: String = "",
  val isOnDeviceEngine: Boolean = true,
  val errorMessage: String? = null,
)

data class VoiceImeOption(
  val imeId: String,
  val packageName: String,
  val label: String,
  val subtype: InputMethodSubtype?,
  val isEnabled: Boolean,
  val isGoogleVoiceTyping: Boolean,
)

sealed interface VoiceImeAvailability {
  data class Available(
    val selected: VoiceImeOption,
    val allEnabled: List<VoiceImeOption>,
  ) : VoiceImeAvailability

  data class Disabled(
    val installed: List<VoiceImeOption>,
  ) : VoiceImeAvailability

  data object NotInstalled : VoiceImeAvailability
}

/**
 * FlorisBoard-style Android Voice Input Method (Voice IME) integration manager.
 *
 * Instead of creating an in-app `SpeechRecognizer` or requesting `RECORD_AUDIO`, GlideKey
 * discovers system Voice IMEs via `InputMethodSubtype.mode == "voice"` (such as Google Voice
 * Typing in `com.google.android.tts`) and delegates dictation via
 * `InputMethodService.switchInputMethod(imeId, subtype)`, preserving the Android 14+ IME
 * history stack so returning from Google Voice Typing restores GlideKey cleanly.
 */
class VoiceImeManager(
  private val context: Context,
  private val onFinalText: (String) -> Unit,
) {
  private val _state = MutableStateFlow(VoiceDictationState())
  val state: StateFlow<VoiceDictationState> = _state.asStateFlow()

  fun refreshAvailability(
    language: KeyboardLanguage,
    preferredImeId: String? = null,
  ): VoiceImeAvailability {
    val availability = discoverVoiceImes(context, language, preferredImeId)
    when (availability) {
      is VoiceImeAvailability.Available -> {
        _state.update { current ->
          if (current.status == VoiceRecognitionStatus.VOICE_IME_DISABLED ||
            current.status == VoiceRecognitionStatus.UNAVAILABLE
          ) {
            current.copy(
              status = VoiceRecognitionStatus.IDLE,
              activeVoiceImeLabel = availability.selected.label,
              errorMessage = null,
            )
          } else {
            current.copy(activeVoiceImeLabel = availability.selected.label)
          }
        }
      }
      is VoiceImeAvailability.Disabled -> {
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.VOICE_IME_DISABLED,
            activeVoiceImeLabel = availability.installed.firstOrNull()?.label,
            errorMessage = "Google Voice Typing is disabled in Android Keyboard Settings.",
          )
        }
      }
      VoiceImeAvailability.NotInstalled -> {
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.UNAVAILABLE,
            activeVoiceImeLabel = null,
            errorMessage = "No Voice Input Method found — install Speech Recognition & Synthesis from Google.",
          )
        }
      }
    }
    return availability
  }

  fun markSwitchedToVoiceIme(option: VoiceImeOption) {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.IDLE,
        activeVoiceImeLabel = option.label,
        isOnDeviceEngine = option.isGoogleVoiceTyping,
        errorMessage = null,
      )
    }
  }

  fun markVoiceImeDisabled(label: String? = null) {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.VOICE_IME_DISABLED,
        activeVoiceImeLabel = label,
        errorMessage = "Enable Google Voice Typing in Android Keyboard Settings to dictate.",
      )
    }
  }

  fun markVoiceImeUnavailable() {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.UNAVAILABLE,
        activeVoiceImeLabel = null,
        errorMessage = "No Voice Input Method installed — install Speech Recognition & Synthesis from Google.",
      )
    }
  }

  fun markLaunchingSystemVoice() {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.CONNECTING,
        errorMessage = null,
      )
    }
  }

  fun markError(message: String) {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.ERROR,
        errorMessage = message,
      )
    }
  }

  fun resetToIdle() {
    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.IDLE,
        errorMessage = null,
      )
    }
  }

  /**
   * Handles the result from Android's system [RecognizerIntent.ACTION_RECOGNIZE_SPEECH]
   * when triggered from the in-app Playground Activity.
   */
  fun handleSystemVoiceActivityResult(resultCode: Int, data: Intent?): Boolean {
    return when (resultCode) {
      Activity.RESULT_OK -> {
        val recognized = extractRecognizedText(data)
        if (recognized.isNotEmpty()) {
          onFinalText(recognized)
          _state.update {
            it.copy(
              status = VoiceRecognitionStatus.IDLE,
              lastCommittedText = recognized,
              errorMessage = null,
            )
          }
          true
        } else {
          markError("Didn't catch that — tap mic to try again.")
          false
        }
      }
      Activity.RESULT_CANCELED -> {
        resetToIdle()
        true
      }
      else -> {
        markError(mapSystemVoiceResultError(resultCode))
        false
      }
    }
  }

  companion object {
    const val SUBTYPE_MODE_VOICE = "voice"
    const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
    const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
    const val GOOGLE_TTS_PLAY_STORE_URL =
      "https://play.google.com/store/apps/details?id=com.google.android.tts"

    fun bcp47TagFor(language: KeyboardLanguage): String {
      return when (language) {
        KeyboardLanguage.ENGLISH -> "en-US"
        KeyboardLanguage.ARABIC -> "ar-SA"
        KeyboardLanguage.FRENCH -> "fr-FR"
        KeyboardLanguage.SPANISH -> "es-ES"
        KeyboardLanguage.GERMAN -> "de-DE"
      }
    }

    fun isVoiceImeInfo(
      imeInfo: InputMethodInfo,
      subtypes: List<InputMethodSubtype>,
    ): Boolean {
      if (subtypes.any { it.mode.equals(SUBTYPE_MODE_VOICE, ignoreCase = true) }) {
        return true
      }
      if (imeInfo.packageName == GOOGLE_TTS_PACKAGE ||
        imeInfo.packageName == GOOGLE_SEARCH_PACKAGE
      ) {
        return true
      }
      val identifier = "${imeInfo.id} ${imeInfo.serviceInfo?.name.orEmpty()}"
      return identifier.contains("voice", ignoreCase = true) &&
        !identifier.contains("latin", ignoreCase = true)
    }

    fun selectBestVoiceSubtype(
      subtypes: List<InputMethodSubtype>,
      language: KeyboardLanguage,
    ): InputMethodSubtype? {
      if (subtypes.isEmpty()) return null
      val voiceSubtypes =
        subtypes.filter { it.mode.equals(SUBTYPE_MODE_VOICE, ignoreCase = true) }
      val pool = voiceSubtypes.ifEmpty { subtypes }
      val langPrefix = language.code.lowercase()

      return pool.firstOrNull { subtype ->
        val locale = subtype.locale.lowercase()
        val tag =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            subtype.languageTag.lowercase()
          } else {
            ""
          }
        locale == langPrefix ||
          locale.startsWith("${langPrefix}_") ||
          locale.startsWith("${langPrefix}-") ||
          tag == langPrefix ||
          tag.startsWith("${langPrefix}-")
      } ?: pool.firstOrNull()
    }

    fun buildVoiceImeOptions(
      candidates: List<InputMethodInfo>,
      ownPackage: String,
      language: KeyboardLanguage,
      isEnabledList: Boolean,
      subtypeProvider: (InputMethodInfo) -> List<InputMethodSubtype>,
      labelProvider: (InputMethodInfo) -> String,
    ): List<VoiceImeOption> {
      val options =
        candidates
          .asSequence()
          .filter { it.packageName != ownPackage }
          .mapNotNull { info ->
            val declaredSubtypes =
              subtypeProvider(info).ifEmpty {
                (0 until info.subtypeCount).map { idx -> info.getSubtypeAt(idx) }
              }
            if (!isVoiceImeInfo(info, declaredSubtypes)) return@mapNotNull null

            val isGoogle =
              info.packageName == GOOGLE_TTS_PACKAGE ||
                info.packageName == GOOGLE_SEARCH_PACKAGE
            val bestSubtype = selectBestVoiceSubtype(declaredSubtypes, language)
            VoiceImeOption(
              imeId = info.id,
              packageName = info.packageName,
              label = labelProvider(info).ifBlank {
                if (isGoogle) "Google Voice Typing" else info.packageName
              },
              subtype = bestSubtype,
              isEnabled = isEnabledList,
              isGoogleVoiceTyping = isGoogle,
            )
          }
          .toList()

      return options.sortedWith(
        compareBy<VoiceImeOption>(
          { if (it.packageName == GOOGLE_TTS_PACKAGE) 0 else if (it.packageName == GOOGLE_SEARCH_PACKAGE) 1 else 2 },
          { it.label.lowercase() },
        )
      )
    }

    fun selectPreferredVoiceIme(
      enabledOptions: List<VoiceImeOption>,
      preferredImeId: String? = null,
    ): VoiceImeOption? {
      if (enabledOptions.isEmpty()) return null
      if (!preferredImeId.isNullOrBlank()) {
        enabledOptions.firstOrNull { it.imeId == preferredImeId }?.let { return it }
      }
      return enabledOptions.firstOrNull { it.packageName == GOOGLE_TTS_PACKAGE }
        ?: enabledOptions.firstOrNull { it.packageName == GOOGLE_SEARCH_PACKAGE }
        ?: enabledOptions.firstOrNull()
    }

    fun discoverVoiceImes(
      context: Context,
      language: KeyboardLanguage,
      preferredImeId: String? = null,
    ): VoiceImeAvailability {
      val imm =
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
          ?: return VoiceImeAvailability.NotInstalled
      val pm = context.packageManager

      val enabledOptions =
        buildVoiceImeOptions(
          candidates = imm.enabledInputMethodList,
          ownPackage = context.packageName,
          language = language,
          isEnabledList = true,
          subtypeProvider = { info ->
            runCatching { imm.getEnabledInputMethodSubtypeList(info, true) }
              .getOrNull()
              .orEmpty()
          },
          labelProvider = { info ->
            runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
          },
        )

      val selected = selectPreferredVoiceIme(enabledOptions, preferredImeId)
      if (selected != null) {
        return VoiceImeAvailability.Available(
          selected = selected,
          allEnabled = enabledOptions,
        )
      }

      val installedOptions =
        buildVoiceImeOptions(
          candidates = imm.inputMethodList,
          ownPackage = context.packageName,
          language = language,
          isEnabledList = false,
          subtypeProvider = { info ->
            (0 until info.subtypeCount).map { idx -> info.getSubtypeAt(idx) }
          },
          labelProvider = { info ->
            runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
          },
        )

      return if (installedOptions.isNotEmpty()) {
        VoiceImeAvailability.Disabled(installedOptions)
      } else {
        VoiceImeAvailability.NotInstalled
      }
    }

    fun buildSystemVoiceIntent(
      context: Context,
      language: KeyboardLanguage,
    ): Intent {
      val bcp47 = bcp47TagFor(language)
      val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
          putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
          putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in ${language.displayName}…")
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            putExtra(
              RecognizerIntent.EXTRA_ENABLE_FORMATTING,
              RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY,
            )
          }
        }
      val pm = context.packageManager
      val googleAppProbe =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).setPackage(GOOGLE_SEARCH_PACKAGE)
      val ttsProbe = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).setPackage(GOOGLE_TTS_PACKAGE)
      when {
        runCatching { googleAppProbe.resolveActivity(pm) != null }.getOrDefault(false) ->
          intent.setPackage(GOOGLE_SEARCH_PACKAGE)
        runCatching { ttsProbe.resolveActivity(pm) != null }.getOrDefault(false) ->
          intent.setPackage(GOOGLE_TTS_PACKAGE)
      }
      return intent
    }

    fun extractRecognizedText(data: Intent?): String {
      return data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()
    }

    fun mapSystemVoiceResultError(resultCode: Int): String {
      return when (resultCode) {
        RecognizerIntent.RESULT_NO_MATCH -> "Didn't catch that — tap mic to try again."
        RecognizerIntent.RESULT_AUDIO_ERROR -> "Audio recording error — check microphone."
        RecognizerIntent.RESULT_NETWORK_ERROR ->
          "Network error — check connection or offline speech pack."
        RecognizerIntent.RESULT_SERVER_ERROR -> "Google Speech service error — tap mic to retry."
        RecognizerIntent.RESULT_CLIENT_ERROR ->
          "Speech recognizer unavailable — check Google Speech Settings."
        else -> "Voice typing stopped — tap mic to try again."
      }
    }

    fun openInputMethodSettings(context: Context): Boolean {
      return runCatching {
        context.startActivity(
          Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
        true
      }.getOrDefault(false)
    }

    fun buildSpeechSettingsIntents(context: Context): List<Intent> {
      val intents = ArrayList<Intent>(7)
      intents.add(
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      intents.add(
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
          setPackage(GOOGLE_TTS_PACKAGE)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      runCatching { context.packageManager.getLaunchIntentForPackage(GOOGLE_TTS_PACKAGE) }
        .getOrNull()
        ?.let { launchIntent ->
          launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          intents.add(launchIntent)
        }
      intents.add(
        Intent("com.android.settings.TTS_SETTINGS").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      intents.add(
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$GOOGLE_TTS_PACKAGE")).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      intents.add(
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(GOOGLE_TTS_PLAY_STORE_URL)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      intents.add(
        Intent(Settings.ACTION_SETTINGS).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      return intents
    }

    fun openGoogleSpeechSettings(context: Context): Boolean {
      val pm = context.packageManager
      for (intent in buildSpeechSettingsIntents(context)) {
        val resolvable =
          runCatching { intent.resolveActivity(pm) != null }.getOrDefault(false)
        if (resolvable) {
          val started = runCatching {
            context.startActivity(intent)
            true
          }.getOrDefault(false)
          if (started) return true
        }
      }
      return buildSpeechSettingsIntents(context).any { intent ->
        runCatching {
          context.startActivity(intent)
          true
        }.getOrDefault(false)
      }
    }
  }
}
