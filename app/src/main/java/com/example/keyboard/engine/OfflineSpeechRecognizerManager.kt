package com.example.keyboard.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VoiceRecognitionStatus {
  IDLE,
  PERMISSION_REQUIRED,
  UNAVAILABLE,
  CONNECTING,
  LISTENING,
  ERROR,
}

data class VoiceDictationState(
  val status: VoiceRecognitionStatus = VoiceRecognitionStatus.IDLE,
  val partialText: String = "",
  val lastCommittedText: String = "",
  val rmsLevel: Float = 0f,
  val isOnDeviceEngine: Boolean = false,
  val errorMessage: String? = null,
)

/**
 * Gboard-style offline/on-device Google speech-to-text manager backed by Android's
 * [SpeechRecognizer]. Prefers [SpeechRecognizer.createOnDeviceSpeechRecognizer] (API 31+)
 * and sets [RecognizerIntent.EXTRA_PREFER_OFFLINE] = true.
 */
class OfflineSpeechRecognizerManager(
  private val context: Context,
  private val onFinalText: (String) -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null
  private var activeLanguage: KeyboardLanguage = KeyboardLanguage.ENGLISH
  private var activeOfflineOnly: Boolean = true
  private var usingOnDeviceInstance: Boolean = false
  private var retriedWithoutStrictOnDevice: Boolean = false

  private val _state = MutableStateFlow(VoiceDictationState())
  val state: StateFlow<VoiceDictationState> = _state.asStateFlow()

  fun hasMicPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun refreshPermissionState() {
    if (!hasMicPermission()) {
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.PERMISSION_REQUIRED,
          rmsLevel = 0f,
          errorMessage = "Allow microphone access for offline voice typing.",
        )
      }
    } else if (_state.value.status == VoiceRecognitionStatus.PERMISSION_REQUIRED) {
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.IDLE,
          errorMessage = null,
        )
      }
    }
  }

  fun startListening(language: KeyboardLanguage, preferOfflineOnly: Boolean) {
    activeLanguage = language
    activeOfflineOnly = preferOfflineOnly
    retriedWithoutStrictOnDevice = false
    runOnMain {
      startInternal(forceLegacyRecognizer = false)
    }
  }

  fun stopListening() {
    runOnMain {
      runCatching { recognizer?.stopListening() }
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.IDLE,
          rmsLevel = 0f,
        )
      }
    }
  }

  fun cancelAndDestroy() {
    runOnMain {
      destroyRecognizerInternal()
      _state.value = VoiceDictationState()
    }
  }

  private fun startInternal(forceLegacyRecognizer: Boolean) {
    if (!hasMicPermission()) {
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.PERMISSION_REQUIRED,
          partialText = "",
          rmsLevel = 0f,
          errorMessage = "Microphone permission is required for speech recognition.",
        )
      }
      return
    }

    val onDeviceSupported =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
    val standardSupported =
      runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    if (!onDeviceSupported && !standardSupported) {
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.UNAVAILABLE,
          rmsLevel = 0f,
          errorMessage = "No speech recognition service found on this device.",
        )
      }
      return
    }

    destroyRecognizerInternal()

    val useOnDevice = activeOfflineOnly && onDeviceSupported && !forceLegacyRecognizer
    val created =
      runCatching {
        if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
          SpeechRecognizer.createSpeechRecognizer(context)
        }
      }.getOrNull()

    if (created == null) {
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.UNAVAILABLE,
          rmsLevel = 0f,
          errorMessage = "Could not initialize Google speech recognition.",
        )
      }
      return
    }

    usingOnDeviceInstance = useOnDevice
    recognizer = created
    created.setRecognitionListener(recognitionListener)

    _state.update {
      it.copy(
        status = VoiceRecognitionStatus.CONNECTING,
        partialText = "",
        rmsLevel = 0.08f,
        isOnDeviceEngine = useOnDevice,
        errorMessage = null,
      )
    }

    val intent = buildRecognizerIntent(activeLanguage, activeOfflineOnly)
    runCatching {
      created.startListening(intent)
    }.onFailure { err ->
      _state.update {
        it.copy(
          status = VoiceRecognitionStatus.ERROR,
          rmsLevel = 0f,
          errorMessage = err.message ?: "Could not start voice dictation.",
        )
      }
    }
  }

  private fun destroyRecognizerInternal() {
    val current = recognizer
    recognizer = null
    if (current != null) {
      runCatching {
        current.setRecognitionListener(null)
        current.cancel()
        current.destroy()
      }
    }
  }

  private val recognitionListener =
    object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.LISTENING,
            errorMessage = null,
          )
        }
      }

      override fun onBeginningOfSpeech() {
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.LISTENING,
            errorMessage = null,
          )
        }
      }

      override fun onRmsChanged(rmsdB: Float) {
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
        _state.update { it.copy(rmsLevel = normalized) }
      }

      override fun onBufferReceived(buffer: ByteArray?) = Unit

      override fun onEndOfSpeech() {
        _state.update { it.copy(rmsLevel = 0.12f) }
      }

      override fun onError(error: Int) {
        val offlineModelUnavailable =
          error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE

        // If the dedicated API 31+ on-device recognizer reports a missing pack and we haven't
        // tried the Google Speech Services offline-preferred recognizer yet, fall back once cleanly.
        if (usingOnDeviceInstance && offlineModelUnavailable && !retriedWithoutStrictOnDevice) {
          retriedWithoutStrictOnDevice = true
          startInternal(forceLegacyRecognizer = true)
          return
        }

        val message = mapSpeechErrorMessage(error, activeLanguage, activeOfflineOnly)
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.ERROR,
            rmsLevel = 0f,
            errorMessage = message,
          )
        }
      }

      override fun onResults(results: Bundle?) {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val recognized = matches?.firstOrNull()?.trim().orEmpty()
        if (recognized.isNotEmpty()) {
          onFinalText(recognized)
        }
        _state.update {
          it.copy(
            status = VoiceRecognitionStatus.IDLE,
            partialText = "",
            lastCommittedText = recognized.ifEmpty { it.lastCommittedText },
            rmsLevel = 0f,
            errorMessage = null,
          )
        }
      }

      override fun onPartialResults(partialResults: Bundle?) {
        val partial =
          partialResults
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (partial.isNotEmpty()) {
          _state.update {
            it.copy(
              status = VoiceRecognitionStatus.LISTENING,
              partialText = partial,
            )
          }
        }
      }

      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

  private fun runOnMain(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
    } else {
      mainHandler.post(block)
    }
  }

  companion object {
    fun bcp47TagFor(language: KeyboardLanguage): String {
      return when (language) {
        KeyboardLanguage.ENGLISH -> "en-US"
        KeyboardLanguage.ARABIC -> "ar-SA"
        KeyboardLanguage.FRENCH -> "fr-FR"
        KeyboardLanguage.SPANISH -> "es-ES"
        KeyboardLanguage.GERMAN -> "de-DE"
      }
    }

    fun buildRecognizerIntent(language: KeyboardLanguage, preferOffline: Boolean): Intent {
      val bcp47 = bcp47TagFor(language)
      return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        if (preferOffline) {
          putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        }
      }
    }

    fun launchGoogleVoiceRecognizerIntent(context: Context, language: KeyboardLanguage, preferOffline: Boolean): Boolean {
      return runCatching {
        val intent = buildRecognizerIntent(language, preferOffline).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        context.startActivity(intent)
        true
      }.getOrDefault(false)
    }

    fun mapSpeechErrorMessage(
      error: Int,
      language: KeyboardLanguage,
      preferOffline: Boolean,
    ): String {
      return when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error — check microphone."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
          "Microphone permission needed for speech recognition."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap mic to try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — tap mic to speak."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
          if (preferOffline) {
            "Offline ${language.displayName} voice pack not downloaded in Google Speech Services."
          } else {
            "${language.displayName} speech recognition unavailable — check Google Speech Settings."
          }
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
          if (preferOffline) {
            "Offline voice pack unavailable right now — check Google Speech Settings."
          } else {
            "No internet connection — tap gear to download ${language.displayName} offline."
          }
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy — tap to retry."
        else -> "Voice typing stopped — tap mic to try again."
      }
    }

    const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
    const val GOOGLE_TTS_PLAY_STORE_URL =
      "https://play.google.com/store/apps/details?id=com.google.android.tts"

    fun buildSpeechSettingsIntents(context: Context): List<Intent> {
      val intents = ArrayList<Intent>(7)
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
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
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
      // Last-resort direct start in case PackageManager query visibility was restricted
      return buildSpeechSettingsIntents(context).any { intent ->
        runCatching {
          context.startActivity(intent)
          true
        }.getOrDefault(false)
      }
    }
  }
}
