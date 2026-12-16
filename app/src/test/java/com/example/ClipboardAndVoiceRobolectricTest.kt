package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.keyboard.data.ClipboardHistoryLogic
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.ui.ClipboardKeyboardPanel
import com.example.keyboard.ui.EmojiKeyboardLayer
import com.example.keyboard.ui.SuggestionStrip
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
        showVoiceKey = true,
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
    composeRule.onNodeWithTag("strip_voice_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_voice_button").performClick()
    assertTrue(voiceClicked)
    voiceClicked = false

    composeRule.onNodeWithTag("strip_clipboard_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_settings_button").assertDoesNotExist()

    // Tap left '>' button -> hides suggestions and reveals icon-only Clipboard, Voice, and Settings icons
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    assertTrue(expanded)
    composeRule.onNodeWithTag("strip_clipboard_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_tools_voice_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_settings_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_voice_button").assertDoesNotExist()
    // Ensure no text labels render beside the tool icons
    composeRule.onNodeWithText("Clipboard").assertDoesNotExist()
    composeRule.onNodeWithText("Settings").assertDoesNotExist()

    composeRule.onNodeWithTag("strip_clipboard_button").performClick()
    composeRule.onNodeWithTag("strip_tools_voice_button").performClick()
    composeRule.onNodeWithTag("strip_settings_button").performClick()
    assertTrue(clipboardClicked)
    assertTrue(voiceClicked)
    assertTrue(settingsClicked)

    // Tap '>' again -> hides tool icons and restores suggestions + 1-tap mic button
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.onNodeWithTag("suggestion_slot_0").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_voice_button").assertIsDisplayed()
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
  fun keyboardSettingsDefaultsEnableClipboard() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.clipboardEnabled)
    assertTrue(defaults.showQuickPasteSuggestion)
  }

  @Test
  fun emojiSearchAbcButtonReturnsToOriginalKeyboard() {
    var backToAbcCalled = false
    composeRule.setContent {
      EmojiKeyboardLayer(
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
