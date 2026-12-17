package com.example

import android.os.Build
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodSubtype
import com.example.keyboard.engine.GoogleVoiceTypingHelper
import com.example.keyboard.engine.VoiceImeTarget
import com.example.keyboard.theme.KeyboardSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleVoiceTypingRobolectricTest {

  private fun buildInputMethodInfo(
    packageName: String,
    className: String,
    label: String = packageName,
  ): InputMethodInfo {
    return InputMethodInfo(packageName, className, label, null)
  }

  private fun buildSubtype(
    id: Int,
    locale: String,
    mode: String,
  ): InputMethodSubtype {
    return InputMethodSubtype.InputMethodSubtypeBuilder()
      .setSubtypeId(id)
      .setSubtypeLocale(locale)
      .setSubtypeMode(mode)
      .setIsAuxiliary(mode == "voice")
      .build()
  }

  @Test
  fun selectsGoogleVoiceTypingFirstAndMatchesActiveLanguageSubtype() {
    val enVoice = buildSubtype(1, "en_US", "voice")
    val arVoice = buildSubtype(2, "ar", "voice")
    val googleVoiceIme =
      buildInputMethodInfo(
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        className = "com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService",
        label = "Google Voice Typing",
      )
    val systemVoiceIme =
      buildInputMethodInfo(
        packageName = "com.samsung.android.bixby.service",
        className = "com.samsung.android.bixby.voiceinput.VoiceImeService",
        label = "Samsung voice input",
      )
    val regularKeyboard =
      buildInputMethodInfo(
        packageName = "com.example.otherkeyboard",
        className = "com.example.otherkeyboard.LatinIme",
      )

    val voiceSubtypes = listOf(enVoice, arVoice)
    val systemSubtypes = listOf(buildSubtype(3, "en_US", "voice"))
    val regularSubtypes = listOf(buildSubtype(10, "en_US", "keyboard"))

    val targetEn =
      GoogleVoiceTypingHelper.findBestVoiceIme(
        enabledMethods = listOf(regularKeyboard, systemVoiceIme, googleVoiceIme),
        enabledSubtypesProvider = { info ->
          when (info.id) {
            googleVoiceIme.id -> voiceSubtypes
            systemVoiceIme.id -> systemSubtypes
            else -> regularSubtypes
          }
        },
        rawSubtypesProvider = { info ->
          when (info.id) {
            googleVoiceIme.id -> voiceSubtypes
            systemVoiceIme.id -> systemSubtypes
            else -> regularSubtypes
          }
        },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
      )

    assertNotNull(targetEn)
    assertEquals(GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE, targetEn?.packageName)
    assertEquals("en_US", targetEn?.subtype?.locale)
    assertTrue(targetEn?.isGoogleVoiceTyping == true)

    val targetAr =
      GoogleVoiceTypingHelper.findBestVoiceIme(
        enabledMethods = listOf(regularKeyboard, systemVoiceIme, googleVoiceIme),
        enabledSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        rawSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        activeLanguageCode = "ar",
        selfPackageName = "com.example",
      )

    assertEquals("ar", targetAr?.subtype?.locale)
  }

  @Test
  fun fallsBackToSystemVoiceImeWhenGoogleVoiceTypingNotFound() {
    val systemVoiceIme =
      buildInputMethodInfo(
        packageName = "com.oem.voiceinput",
        className = "com.oem.voiceinput.VoiceImeService",
      )
    val regularKeyboard =
      buildInputMethodInfo(
        packageName = "com.example.otherkeyboard",
        className = "com.example.otherkeyboard.LatinIme",
      )
    val systemSubtypes = listOf(buildSubtype(1, "en_US", "voice"))
    val regularSubtypes = listOf(buildSubtype(2, "en_US", "keyboard"))

    val target =
      GoogleVoiceTypingHelper.findBestVoiceIme(
        enabledMethods = listOf(regularKeyboard, systemVoiceIme),
        enabledSubtypesProvider = { info ->
          if (info.id == systemVoiceIme.id) systemSubtypes else regularSubtypes
        },
        rawSubtypesProvider = { info ->
          if (info.id == systemVoiceIme.id) systemSubtypes else regularSubtypes
        },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
      )

    assertNotNull(target)
    assertEquals("com.oem.voiceinput", target?.packageName)
    assertFalse(target?.isGoogleVoiceTyping == true)
  }

  @Test
  fun returnsNullWhenNoVoiceImeEnabledSoSystemPickerFallbackRuns() {
    val regularKeyboard =
      buildInputMethodInfo(
        packageName = "com.example.otherkeyboard",
        className = "com.example.otherkeyboard.LatinIme",
      )
    val target =
      GoogleVoiceTypingHelper.findBestVoiceIme(
        enabledMethods = listOf(regularKeyboard),
        enabledSubtypesProvider = { listOf(buildSubtype(1, "en_US", "keyboard")) },
        rawSubtypesProvider = { listOf(buildSubtype(1, "en_US", "keyboard")) },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
      )

    assertNull(target)
  }

  @Test
  fun executeVoiceImeSwitchUsesSubtypeOnApi28PlusAndFallsBackToIdOnlyOnFailure() {
    val enVoice = buildSubtype(1, "en_US", "voice")
    val target =
      VoiceImeTarget(
        imeId = "com.google.android.tts/.VoiceInputMethodService",
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        subtype = enVoice,
        isGoogleVoiceTyping = true,
      )

    var usedSubtype = false
    var usedIdOnly = false
    val directOk =
      GoogleVoiceTypingHelper.executeVoiceImeSwitch(
        target = target,
        sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        switchWithSubtype = { _, sub ->
          assertEquals(enVoice, sub)
          usedSubtype = true
        },
        switchByIdOnly = { usedIdOnly = true },
      )
    assertTrue(directOk)
    assertTrue(usedSubtype)
    assertFalse(usedIdOnly)

    var fallbackCalled = false
    val fallbackOk =
      GoogleVoiceTypingHelper.executeVoiceImeSwitch(
        target = target,
        sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        switchWithSubtype = { _, _ -> throw SecurityException("subtype rejected") },
        switchByIdOnly = { id ->
          assertEquals(target.imeId, id)
          fallbackCalled = true
        },
      )
    assertTrue(fallbackOk)
    assertTrue(fallbackCalled)
  }

  @Test
  fun keyboardSettingsDefaultsEnableVoiceTypingKey() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.showVoiceTypingKey)
  }
}
