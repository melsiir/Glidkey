package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.keyboard.data.ClipboardHistoryLogic
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.VoiceDictationState
import com.example.keyboard.engine.VoiceImeManager
import com.example.keyboard.engine.VoiceImeOption
import com.example.keyboard.engine.VoiceRecognitionStatus
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.ui.ClipboardKeyboardPanel
import com.example.keyboard.ui.SuggestionStrip
import com.example.keyboard.ui.VoiceDictationPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClipboardAndVoiceRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun clipboardJsonRoundTripPreservesOrderAndPinnedState() {
    val sample =
      listOf(
        ClipboardSnippet(id = "1", text = "Recent item", createdAtMs = 500L, isPinned = false),
        ClipboardSnippet(id = "2", text = "Pinned email", createdAtMs = 100L, isPinned = true),
      )
    val json = ClipboardHistoryLogic.toJson(sample)
    val parsed = ClipboardHistoryLogic.parseJson(json)
    assertEquals(2, parsed.size)
    assertEquals("Pinned email", parsed[0].text)
    assertTrue(parsed[0].isPinned)
    assertEquals("Recent item", parsed[1].text)
  }

  @Test
  fun systemVoiceIntentAndSettingsTargetsAreConfiguredCleanly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent =
      VoiceImeManager.buildSystemVoiceIntent(
        context = context,
        language = KeyboardLanguage.ENGLISH,
      )
    assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
    assertEquals("en-US", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
    assertTrue(intent.hasExtra(RecognizerIntent.EXTRA_PROMPT))

    val settingsIntents = VoiceImeManager.buildSpeechSettingsIntents(context)
    assertTrue(settingsIntents.isNotEmpty())
    assertEquals(Settings.ACTION_VOICE_INPUT_SETTINGS, settingsIntents.first().action)
    assertTrue((settingsIntents.first().flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    assertTrue(
      settingsIntents.any {
        it.dataString == VoiceImeManager.GOOGLE_TTS_PLAY_STORE_URL
      }
    )
  }

  @Test
  fun systemVoiceResultAndErrorsAreHandledProperly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    var committed = ""
    val manager = VoiceImeManager(context) { committed = it }

    val resultData =
      Intent().apply {
        putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf("hello world"))
      }
    assertTrue(manager.handleSystemVoiceActivityResult(Activity.RESULT_OK, resultData))
    assertEquals("hello world", committed)
    assertEquals(VoiceRecognitionStatus.IDLE, manager.state.value.status)

    assertFalse(
      manager.handleSystemVoiceActivityResult(RecognizerIntent.RESULT_NO_MATCH, null)
    )
    assertEquals(VoiceRecognitionStatus.ERROR, manager.state.value.status)

    assertTrue(manager.handleSystemVoiceActivityResult(Activity.RESULT_CANCELED, null))
    assertEquals(VoiceRecognitionStatus.IDLE, manager.state.value.status)
  }

  @Test
  fun florisStyleVoiceImeDiscoveryMatchesVoiceModeSubtypeAndGoogleTts() {
    val gboardInfo =
      InputMethodInfo(
        "com.google.android.inputmethod.latin",
        "com.android.inputmethod.latin.LatinIME",
        "Gboard",
        null,
      )
    val googleTtsVoiceInfo =
      InputMethodInfo(
        VoiceImeManager.GOOGLE_TTS_PACKAGE,
        "com.google.android.apps.speech.tts.googletts.service.GoogleVoiceTypingIme",
        "Google Voice Typing",
        null,
      )
    val futoVoiceInfo =
      InputMethodInfo(
        "org.futo.voiceinput",
        "org.futo.voiceinput.VoiceImeService",
        "FUTO Voice Input",
        null,
      )

    val voiceSubtypeEn =
      InputMethodSubtype.InputMethodSubtypeBuilder()
        .setSubtypeLocale("en_US")
        .setSubtypeMode(VoiceImeManager.SUBTYPE_MODE_VOICE)
        .build()
    val voiceSubtypeAr =
      InputMethodSubtype.InputMethodSubtypeBuilder()
        .setSubtypeLocale("ar")
        .setSubtypeMode(VoiceImeManager.SUBTYPE_MODE_VOICE)
        .build()
    val keyboardSubtype =
      InputMethodSubtype.InputMethodSubtypeBuilder()
        .setSubtypeLocale("en_US")
        .setSubtypeMode("keyboard")
        .build()

    val options =
      VoiceImeManager.buildVoiceImeOptions(
        candidates = listOf(gboardInfo, futoVoiceInfo, googleTtsVoiceInfo),
        ownPackage = "com.aistudio.glidekey.vqrmtx",
        language = KeyboardLanguage.ARABIC,
        isEnabledList = true,
        subtypeProvider = { info ->
          when (info.packageName) {
            gboardInfo.packageName -> listOf(keyboardSubtype)
            googleTtsVoiceInfo.packageName -> listOf(voiceSubtypeEn, voiceSubtypeAr)
            futoVoiceInfo.packageName -> listOf(voiceSubtypeEn)
            else -> emptyList()
          }
        },
        labelProvider = { it.serviceName },
      )

    assertEquals(2, options.size)
    // Google Voice Typing prioritized by default when no custom preferred ID is set
    val defaultSelected = VoiceImeManager.selectPreferredVoiceIme(options, preferredImeId = null)
    assertEquals(googleTtsVoiceInfo.id, defaultSelected?.imeId)
    assertEquals("ar", defaultSelected?.subtype?.locale)

    // User preference selects FUTO Voice Input if chosen
    val customSelected =
      VoiceImeManager.selectPreferredVoiceIme(options, preferredImeId = futoVoiceInfo.id)
    assertEquals(futoVoiceInfo.id, customSelected?.imeId)
    assertEquals("en_US", customSelected?.subtype?.locale)
  }

  @Test
  fun suggestionStripArrowTogglesBetweenSuggestionsAndIconOnlyTools() {
    var expanded = false
    var clipboardClicked = false
    var voiceClicked = false
    var settingsClicked = false

    composeRule.setContent {
      val stateExpanded = remember { mutableStateOf(false) }
      SuggestionStrip(
        suggestions = listOf("The", "I", "Hello"),
        liveSwipeWord = null,
        theme = KeyboardThemePresets.iosLight,
        isToolsExpanded = stateExpanded.value,
        onToggleTools = {
          stateExpanded.value = !stateExpanded.value
          expanded = stateExpanded.value
        },
        onOpenClipboard = { clipboardClicked = true },
        onOpenVoice = { voiceClicked = true },
        onOpenSettings = { settingsClicked = true },
        onSuggestionClick = {},
      )
    }

    composeRule.onNodeWithTag("suggestion_slot_0").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_clipboard_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_voice_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_settings_button").assertDoesNotExist()

    // Tap left '>' button -> hides suggestions and reveals icon-only Clipboard, Voice, and Settings icons
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    assertTrue(expanded)
    composeRule.onNodeWithTag("strip_clipboard_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_voice_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_settings_button").assertIsDisplayed()
    // Ensure no text labels render beside the tool icons
    composeRule.onNodeWithText("Clipboard").assertDoesNotExist()
    composeRule.onNodeWithText("Voice").assertDoesNotExist()
    composeRule.onNodeWithText("Settings").assertDoesNotExist()

    composeRule.onNodeWithTag("strip_clipboard_button").performClick()
    composeRule.onNodeWithTag("strip_voice_button").performClick()
    composeRule.onNodeWithTag("strip_settings_button").performClick()
    assertTrue(clipboardClicked)
    assertTrue(voiceClicked)
    assertTrue(settingsClicked)

    // Tap '>' again -> hides tool icons and restores suggestions
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.onNodeWithTag("suggestion_slot_0").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_clipboard_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_settings_button").assertDoesNotExist()
  }

  @Test
  fun clipboardPanelSwitchHidesSnippetsWhenDisabledForPrivacy() {
    val sample =
      listOf(ClipboardSnippet(id = "secret", text = "Confidential Copy", createdAtMs = 1L))
    var enabledValue = false

    composeRule.setContent {
      val enabledState = remember { mutableStateOf(true) }
      ClipboardKeyboardPanel(
        snippets = sample,
        clipboardEnabled = enabledState.value,
        onToggleClipboardEnabled = {
          enabledState.value = it
          enabledValue = it
        },
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 220.dp,
        transparency = 0f,
        onPasteSnippet = {},
        onTogglePin = {},
        onDeleteSnippet = {},
        onClearUnpinned = {},
        onBackToAbc = {},
      )
    }

    composeRule.onNodeWithText("Confidential Copy").assertIsDisplayed()
    composeRule.onNodeWithTag("clipboard_panel_toggle").performClick()
    assertFalse(enabledValue)
    composeRule.onNodeWithTag("clipboard_disabled_state").assertIsDisplayed()
    composeRule.onNodeWithText("Confidential Copy").assertDoesNotExist()
  }

  @Test
  fun voicePanelShowsGearForGoogleTtsAndOmitsBottomKeyClutter() {
    var gearClicked = false

    composeRule.setContent {
      VoiceDictationPanel(
        voiceState = VoiceDictationState(),
        language = KeyboardLanguage.ENGLISH,
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 220.dp,
        transparency = 0f,
        onStartListening = {},
        onStopListening = {},
        onOpenImeSettings = {},
        onSwitchSystemKeyboard = {},
        onOpenSpeechSettings = { gearClicked = true },
        onBackspaceTap = {},
        onDoneToKeyboard = {},
      )
    }

    composeRule.onNodeWithTag("voice_settings_gear").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_mic_orb").assertIsDisplayed()
    composeRule.onNodeWithText("space").assertDoesNotExist()
    composeRule.onNodeWithText("Done").assertDoesNotExist()
    composeRule.onNodeWithText(".").assertDoesNotExist()
    composeRule.onNodeWithText("?").assertDoesNotExist()

    composeRule.onNodeWithTag("voice_settings_gear").performClick()
    assertTrue(gearClicked)
  }

  @Test
  fun clipboardPanelMasksSensitivePasswords() {
    val sample =
      listOf(
        ClipboardSnippet(
          id = "pw",
          text = "SuperSecretPassword99",
          createdAtMs = 1L,
          isSensitive = true,
        )
      )

    composeRule.setContent {
      ClipboardKeyboardPanel(
        snippets = sample,
        clipboardEnabled = true,
        onToggleClipboardEnabled = {},
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 220.dp,
        transparency = 0f,
        onPasteSnippet = {},
        onTogglePin = {},
        onDeleteSnippet = {},
        onClearUnpinned = {},
        onBackToAbc = {},
      )
    }

    composeRule.onNodeWithText("SuperSecretPassword99").assertDoesNotExist()
    composeRule.onNodeWithText(sample.first().displayText()).assertIsDisplayed()
  }

  @Test
  fun quickPasteSuggestionDismissAndClickWorkCleanly() {
    var dismissed = false
    var pasted = false

    composeRule.setContent {
      SuggestionStrip(
        suggestions = emptyList(),
        liveSwipeWord = null,
        theme = KeyboardThemePresets.iosLight,
        quickPasteText = "482910",
        onQuickPasteClick = { pasted = true },
        onDismissQuickPaste = { dismissed = true },
        onSuggestionClick = {},
      )
    }

    composeRule.onNodeWithTag("strip_quick_paste_chip").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_quick_paste_dismiss").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_quick_paste_dismiss").performClick()
    assertTrue(dismissed)
    composeRule.onNodeWithTag("strip_quick_paste_chip").performClick()
    assertTrue(pasted)
  }

  @Test
  fun voiceBackspaceButtonTriggersWholeWordDeleteCallback() {
    var backspaceTapped = false
    composeRule.setContent {
      VoiceDictationPanel(
        voiceState = VoiceDictationState(),
        language = KeyboardLanguage.ENGLISH,
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 220.dp,
        transparency = 0f,
        onStartListening = {},
        onStopListening = {},
        onOpenImeSettings = {},
        onSwitchSystemKeyboard = {},
        onOpenSpeechSettings = {},
        onBackspaceTap = { backspaceTapped = true },
        onDoneToKeyboard = {},
      )
    }
    composeRule.onNodeWithTag("voice_backspace").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_backspace").performClick()
    assertTrue(backspaceTapped)
  }

  @Test
  fun voicePanelShowsEnableActionWhenVoiceImeDisabled() {
    var enableClicked = false
    composeRule.setContent {
      VoiceDictationPanel(
        voiceState = VoiceDictationState(
          status = VoiceRecognitionStatus.VOICE_IME_DISABLED,
          errorMessage = "Enable Google Voice Typing in Keyboard Settings",
        ),
        language = KeyboardLanguage.ENGLISH,
        theme = KeyboardThemePresets.iosLight,
        panelHeight = 220.dp,
        transparency = 0f,
        onStartListening = {},
        onStopListening = {},
        onOpenImeSettings = { enableClicked = true },
        onSwitchSystemKeyboard = {},
        onOpenSpeechSettings = {},
        onBackspaceTap = {},
        onDoneToKeyboard = {},
      )
    }
    composeRule.onNodeWithTag("voice_enable_ime_button").assertIsDisplayed().performClick()
    assertTrue(enableClicked)
  }

  @Test
  fun keyboardSettingsDefaultsEnableClipboardAndAutoVoiceIme() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.clipboardEnabled)
    assertTrue(defaults.showQuickPasteSuggestion)
    assertEquals(null, defaults.preferredVoiceImeId)
  }

  @Test
  fun emojiSearchAbcButtonReturnsToOriginalKeyboard() {
    var backToAbcCalled = false
    composeRule.setContent {
      com.example.keyboard.ui.EmojiKeyboardLayer(
        theme = KeyboardThemePresets.iosLight,
        totalHeight = 220.dp,
        transparency = 0f,
        onEmojiClick = {},
        onBackToAbc = { backToAbcCalled = true },
        onBackspaceTap = {},
      )
    }

    // Open inline search
    composeRule.onNodeWithTag("emoji_search_button").performClick()
    composeRule.onNodeWithTag("emoji_search_back").assertIsDisplayed()

    // Tap "ABC" on emoji search page -> directly calls onBackToAbc to switch back to original keyboard
    composeRule.onNodeWithTag("emoji_search_back").performClick()
    assertTrue(backToAbcCalled)
  }
}
