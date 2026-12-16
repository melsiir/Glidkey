package com.example

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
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
import com.example.keyboard.engine.OfflineSpeechRecognizerManager
import com.example.keyboard.engine.VoiceDictationState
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
  fun speechIntentConfiguresGoogleOfflineExtrasAndTtsSettingsTargets() {
    val intent =
      OfflineSpeechRecognizerManager.buildRecognizerIntent(
        language = KeyboardLanguage.ENGLISH,
        preferOffline = true,
      )
    assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
    assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false))
    assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
    assertEquals("en-US", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val settingsIntents = OfflineSpeechRecognizerManager.buildSpeechSettingsIntents(context)
    assertTrue(settingsIntents.isNotEmpty())
    val first = settingsIntents.first()
    assertEquals(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, first.action)
    assertEquals(OfflineSpeechRecognizerManager.GOOGLE_TTS_PACKAGE, first.`package`)
    assertTrue((first.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    assertTrue(
      settingsIntents.any {
        it.dataString == OfflineSpeechRecognizerManager.GOOGLE_TTS_PLAY_STORE_URL
      }
    )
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
        onRequestMicPermission = {},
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
        onRequestMicPermission = {},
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
  fun keyboardSettingsDefaultsEnableClipboardAndOfflineSpeech() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.clipboardEnabled)
    assertTrue(defaults.showQuickPasteSuggestion)
    assertFalse(defaults.offlineSpeechOnly) // Online speech like Gboard by default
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
