package com.example

import android.os.Build
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.keyboard.engine.GoogleVoiceTypingHelper
import com.example.keyboard.engine.VoiceImeAvailability
import com.example.keyboard.engine.VoiceImeCandidate
import com.example.keyboard.engine.VoiceTypingStatus
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.ui.VoiceTypingSetupPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleVoiceTypingRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun buildInputMethodInfo(
    packageName: String,
    className: String,
    label: String = packageName,
    settingsActivity: String? = null,
  ): InputMethodInfo {
    return InputMethodInfo(packageName, className, label, settingsActivity)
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
  fun discoversEnabledGoogleVoiceTypingAndMatchesActiveLanguageSubtype() {
    val enVoice = buildSubtype(1, "en_US", "voice")
    val arVoice = buildSubtype(2, "ar", "voice")
    val googleVoiceIme =
      buildInputMethodInfo(
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        className = "com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService",
        label = "Google Voice Typing",
      )
    val regularKeyboard =
      buildInputMethodInfo(
        packageName = "com.example.otherkeyboard",
        className = "com.example.otherkeyboard.LatinIme",
        label = "Other Keyboard",
      )
    val regularSubtypes = listOf(buildSubtype(10, "en_US", "keyboard"))
    val voiceSubtypes = listOf(enVoice, arVoice)

    val statusEn =
      GoogleVoiceTypingHelper.resolveVoiceTypingStatus(
        enabledMethods = listOf(regularKeyboard, googleVoiceIme),
        allMethods = listOf(regularKeyboard, googleVoiceIme),
        enabledSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        rawSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        labelProvider = { "Google Voice Typing" },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
      )

    assertEquals(VoiceImeAvailability.READY, statusEn.availability)
    assertEquals(GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE, statusEn.activeCandidate?.packageName)
    assertEquals("en_US", statusEn.activeCandidate?.subtype?.locale)
    assertTrue(statusEn.activeCandidate?.isGoogleVoiceTyping == true)

    val statusAr =
      GoogleVoiceTypingHelper.resolveVoiceTypingStatus(
        enabledMethods = listOf(regularKeyboard, googleVoiceIme),
        allMethods = listOf(regularKeyboard, googleVoiceIme),
        enabledSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        rawSubtypesProvider = { info ->
          if (info.id == googleVoiceIme.id) voiceSubtypes else regularSubtypes
        },
        labelProvider = { "Google Voice Typing" },
        activeLanguageCode = "ar",
        selfPackageName = "com.example",
      )

    assertEquals(VoiceImeAvailability.READY, statusAr.availability)
    assertEquals("ar", statusAr.activeCandidate?.subtype?.locale)
  }

  @Test
  fun detectsDisabledGoogleVoiceTypingWhenInstalledButNotEnabled() {
    val googleVoiceIme =
      buildInputMethodInfo(
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        className = "com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService",
        label = "Speech Recognition and Synthesis from Google",
      )

    val status =
      GoogleVoiceTypingHelper.resolveVoiceTypingStatus(
        enabledMethods = emptyList(),
        allMethods = listOf(googleVoiceIme),
        enabledSubtypesProvider = { emptyList() },
        rawSubtypesProvider = { listOf(buildSubtype(1, "en_US", "voice")) },
        labelProvider = { "Speech Recognition and Synthesis from Google" },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
      )

    assertEquals(VoiceImeAvailability.INSTALLED_DISABLED, status.availability)
    assertNull(status.activeCandidate)
    assertEquals(1, status.allVoiceCandidates.size)
    assertFalse(status.allVoiceCandidates.first().isEnabled)
  }

  @Test
  fun prefersPreferredVoiceImeWhenSpecifiedAndEnabled() {
    val googleVoiceIme =
      buildInputMethodInfo(
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        className = "com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService",
      )
    val futoVoiceIme =
      buildInputMethodInfo(
        packageName = "org.futo.voiceinput",
        className = "org.futo.voiceinput.VoiceImeService",
      )
    val googleSubtypes = listOf(buildSubtype(1, "en_US", "voice"))
    val futoSubtypes = listOf(buildSubtype(2, "en_US", "voice"))

    val status =
      GoogleVoiceTypingHelper.resolveVoiceTypingStatus(
        enabledMethods = listOf(futoVoiceIme, googleVoiceIme),
        allMethods = listOf(futoVoiceIme, googleVoiceIme),
        enabledSubtypesProvider = { info ->
          if (info.id == futoVoiceIme.id) futoSubtypes else googleSubtypes
        },
        rawSubtypesProvider = { info ->
          if (info.id == futoVoiceIme.id) futoSubtypes else googleSubtypes
        },
        labelProvider = { it.packageName },
        activeLanguageCode = "en",
        selfPackageName = "com.example",
        preferredVoiceImeId = futoVoiceIme.id,
      )

    assertEquals(VoiceImeAvailability.READY, status.availability)
    assertEquals(futoVoiceIme.id, status.activeCandidate?.imeId)
  }

  @Test
  fun executeVoiceImeSwitchUsesSubtypeOnApi28PlusAndFallsBackToIdOnlyOnFailure() {
    val enVoice = buildSubtype(1, "en_US", "voice")
    val enabledCandidate =
      VoiceImeCandidate(
        imeId = "com.google.android.tts/.VoiceInputMethodService",
        packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
        displayLabel = "Google Voice Typing",
        subtype = enVoice,
        isGoogleVoiceTyping = true,
        isEnabled = true,
        settingsActivity = null,
      )

    var usedSubtype = false
    var usedIdOnly = false
    val directOk =
      GoogleVoiceTypingHelper.executeVoiceImeSwitch(
        candidate = enabledCandidate,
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
        candidate = enabledCandidate,
        sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        switchWithSubtype = { _, _ -> throw SecurityException("subtype rejected") },
        switchByIdOnly = { id ->
          assertEquals(enabledCandidate.imeId, id)
          fallbackCalled = true
        },
      )
    assertTrue(fallbackOk)
    assertTrue(fallbackCalled)

    val disabledResult =
      GoogleVoiceTypingHelper.executeVoiceImeSwitch(
        candidate = enabledCandidate.copy(isEnabled = false),
        sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        switchWithSubtype = { _, _ -> },
        switchByIdOnly = {},
      )
    assertFalse(disabledResult)
  }

  @Test
  fun keyboardSettingsDefaultsEnableVoiceTypingKey() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.showVoiceTypingKey)
    assertNull(defaults.preferredVoiceImeId)
  }

  @Test
  fun voiceSetupPanelDisplaysEnableSettingsActionWhenDisabled() {
    var openSettingsClicked = false
    var backClicked = false

    composeRule.setContent {
      VoiceTypingSetupPanel(
        voiceStatus =
          VoiceTypingStatus(
            availability = VoiceImeAvailability.INSTALLED_DISABLED,
            activeCandidate = null,
            allVoiceCandidates = emptyList(),
          ),
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 230.dp,
        transparency = 0f,
        isInAppPreview = false,
        onOpenInputMethodSettings = { openSettingsClicked = true },
        onOpenGoogleSpeechStore = {},
        onShowKeyboardPicker = {},
        onRetrySwitch = {},
        onBackToAbc = { backClicked = true },
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("Enable Google Voice Typing").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_open_settings_button").performClick()
    composeRule.onNodeWithTag("voice_back_abc").performClick()
    assertTrue(openSettingsClicked)
    assertTrue(backClicked)
  }

  @Test
  fun voiceSetupPanelDisplaysLiveTestActionWhenReadyInPreview() {
    var testLiveClicked = false

    composeRule.setContent {
      VoiceTypingSetupPanel(
        voiceStatus =
          VoiceTypingStatus(
            availability = VoiceImeAvailability.READY,
            activeCandidate =
              VoiceImeCandidate(
                imeId = "com.google.android.tts/.VoiceInputMethodService",
                packageName = GoogleVoiceTypingHelper.GOOGLE_TTS_PACKAGE,
                displayLabel = "Google Voice Typing",
                subtype = null,
                isGoogleVoiceTyping = true,
                isEnabled = true,
                settingsActivity = null,
              ),
            allVoiceCandidates = emptyList(),
          ),
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 230.dp,
        transparency = 0f,
        isInAppPreview = true,
        onOpenInputMethodSettings = {},
        onOpenGoogleSpeechStore = {},
        onShowKeyboardPicker = {},
        onRetrySwitch = {},
        onOpenLiveTestInput = { testLiveClicked = true },
        onBackToAbc = {},
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("Google Voice Typing Ready").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_test_live_input_button").performClick()
    assertTrue(testLiveClicked)
  }
}
