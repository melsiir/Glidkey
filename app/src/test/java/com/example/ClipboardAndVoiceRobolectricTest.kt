package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.keyboard.data.ClipboardHistoryLogic
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.keyboard.ui.ClipboardKeyboardPanel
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
@Config(sdk = [36])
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

    // Tap left '>' button -> hides suggestions and reveals icon-only Clipboard, Voice, One-Handed, and Settings icons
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
  fun suggestionStripHidesSpeechRecognitionIconWhenDisabled() {
    composeRule.setContent {
      val stateExpanded = remember { mutableStateOf(false) }
      SuggestionStrip(
        suggestions = listOf("Hi", "Hey"),
        liveSwipeWord = null,
        theme = KeyboardThemePresets.iosLight,
        isToolsExpanded = stateExpanded.value,
        showVoiceKey = false,
        onToggleTools = { stateExpanded.value = !stateExpanded.value },
        onOpenClipboard = {},
        onOpenVoice = {},
        onOpenSettings = {},
        onSuggestionClick = {},
      )
    }

    composeRule.onNodeWithTag("suggestion_slot_0").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_voice_button").assertDoesNotExist()

    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.onNodeWithTag("strip_clipboard_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_tools_voice_button").assertDoesNotExist()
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
  fun keyboardSettingsDefaultsEnableClipboardAndMargins() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.clipboardEnabled)
    assertTrue(defaults.showQuickPasteSuggestion)
    assertTrue(defaults.showVoiceTypingKey)
    assertEquals(5f, defaults.keyPaddingDp, 0.01f)
    assertEquals(8f, defaults.rowSpacingDp, 0.01f)
    assertEquals(0f, defaults.sideMarginDp, 0.01f)
    assertEquals(6f, defaults.bottomMarginDp, 0.01f)
  }

  @Test
  fun emojiSearchUsesMainKeyboardLayoutWithoutEmojiKey() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    controller.setLayer(KeyboardLayer.EMOJI)

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(),
        isSystemDark = false,
      )
    }

    // Initially on the Emoji grid: Search bar spans top row while category tabs sit in the bottom bar with ABC & Delete
    val searchBounds = composeRule.onNodeWithTag("emoji_search_button").getBoundsInRoot()
    val abcBounds = composeRule.onNodeWithTag("emoji_back_abc").getBoundsInRoot()
    val smileysTabBounds = composeRule.onNodeWithTag("emoji_tab_smileys").getBoundsInRoot()
    val backspaceBounds = composeRule.onNodeWithTag("emoji_backspace").getBoundsInRoot()
    assertTrue((searchBounds.right - searchBounds.left) > 200.dp)
    assertTrue(smileysTabBounds.top > searchBounds.bottom)
    assertEquals(abcBounds.top.value, smileysTabBounds.top.value, 6f)
    assertEquals(backspaceBounds.top.value, smileysTabBounds.top.value, 6f)
    assertTrue(smileysTabBounds.left >= abcBounds.right - 1.dp)
    assertTrue(backspaceBounds.left >= smileysTabBounds.right - 1.dp)

    composeRule.onNodeWithTag("emoji_search_button").performClick()

    // Emoji Search reuses the main keyboard layout with identical keycaps while omitting key_emoji
    composeRule.onNodeWithTag("emoji_search_query_text").assertIsDisplayed()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("Search Emoji")
    composeRule.onNodeWithTag("key_q").assertIsDisplayed()
    composeRule.onNodeWithTag("key_space").assertIsDisplayed()
    composeRule.onNodeWithTag("key_return").assertIsDisplayed()
    composeRule.onNodeWithTag("key_layer_switch").assertIsDisplayed()
    composeRule.onNodeWithTag("key_emoji").assertDoesNotExist()

    // Typing shows the clear button inside the right edge of the search bar and tapping it resets query
    composeRule.onNodeWithTag("key_s").performClick()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("s")
    composeRule.onNodeWithTag("emoji_search_clear").assertIsDisplayed()
    composeRule.onNodeWithTag("emoji_search_clear").performClick()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("Search Emoji")

    // Cancelling returns to Emoji grid; tapping ABC restores main keyboard with key_emoji
    composeRule.onNodeWithTag("emoji_search_cancel").performClick()
    composeRule.onNodeWithTag("emoji_back_abc").assertIsDisplayed()
    composeRule.onNodeWithTag("emoji_back_abc").performClick()
    composeRule.onNodeWithTag("key_emoji").assertIsDisplayed()
  }

  @Test
  fun oneHandedToolbarIconTogglesAlignmentAndScalingControls() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val observedModes = mutableListOf<OneHandedMode>()
    val observedWidths = mutableListOf<Float>()

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(),
        isSystemDark = false,
        onSetOneHandedMode = { observedModes += it },
        onSetOneHandedWidthFraction = { observedWidths += it },
      )
    }

    // Expand toolbar and tap one-handed icon next to other tools
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_one_handed_button").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_one_handed_button").performClick()
    composeRule.waitForIdle()

    assertEquals(OneHandedMode.RIGHT, observedModes.lastOrNull())
    composeRule.onNodeWithTag("one_handed_side_gutter").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_flip_side").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_expand_full").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_scale_toggle").assertIsDisplayed()

    // Quick flip RIGHT -> LEFT
    composeRule.onNodeWithTag("one_handed_flip_side").performClick()
    composeRule.waitForIdle()
    assertEquals(OneHandedMode.LEFT, observedModes.lastOrNull())

    // Open inline width scale bar and scale width up from 78% -> 82%
    composeRule.onNodeWithTag("one_handed_scale_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_scale_strip").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_scale_label").assertTextContains("78%")
    composeRule.onNodeWithTag("one_handed_scale_up").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_scale_label").assertTextContains("82%")
    assertEquals(0.82f, observedWidths.lastOrNull() ?: 0f, 0.01f)

    // Exit back to full width
    composeRule.onNodeWithTag("one_handed_expand_full").performClick()
    composeRule.waitForIdle()
    assertEquals(OneHandedMode.OFF, observedModes.lastOrNull())
    composeRule.onNodeWithTag("one_handed_side_gutter").assertDoesNotExist()
  }

  @Test
  fun suggestionStripDisplaysContextualEmojiChipsAndFiresCallback() {
    var clickedEmoji: String? = null
    composeRule.setContent {
      SuggestionStrip(
        suggestions = listOf("happy", "happily", "happiness"),
        liveSwipeWord = null,
        theme = KeyboardThemePresets.iosLight,
        contextualEmojis = listOf("😊", "😄"),
        onContextualEmojiClick = { clickedEmoji = it },
        onSuggestionClick = {},
      )
    }

    composeRule.onNodeWithTag("strip_contextual_emoji_0").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_contextual_emoji_1").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_contextual_emoji_0").performClick()
    assertEquals("😊", clickedEmoji)
  }

  @Test
  fun oneHandedFloatingModeShowsDraggableHandleAndDockControls() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val observedModes = mutableListOf<OneHandedMode>()

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(
          oneHandedMode = OneHandedMode.RIGHT,
          floatingOffsetXFraction = 0.2f,
        ),
        isSystemDark = false,
        onSetOneHandedMode = { observedModes += it },
      )
    }

    // Switch from RIGHT docked gutter into FLOATING draggable card
    composeRule.onNodeWithTag("one_handed_float_mode").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_float_mode").performClick()
    composeRule.waitForIdle()

    assertEquals(OneHandedMode.FLOATING, observedModes.lastOrNull())
    composeRule.onNodeWithTag("keyboard_floating_card").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_floating_dock_side").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_expand_full").assertIsDisplayed()

    // Dock back from floating left-half (0.2f) -> LEFT one-handed mode
    composeRule.onNodeWithTag("one_handed_floating_dock_side").performClick()
    composeRule.waitForIdle()
    assertEquals(OneHandedMode.LEFT, observedModes.lastOrNull())
    composeRule.onNodeWithTag("one_handed_side_gutter").assertIsDisplayed()
  }

  @Test
  fun dockedKeyboardWithTopCurveEnabledDisplaysCoreLayout() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(
          keyboardTopCurveEnabled = true,
          emojiSuggestionMinChars = 4,
        ),
        isSystemDark = false,
      )
    }

    composeRule.onNodeWithTag("keyboard_docked_container").assertIsDisplayed()
    composeRule.onNodeWithTag("strip_tools_toggle").assertIsDisplayed()
    composeRule.onNodeWithTag("key_space").assertIsDisplayed()
    composeRule.onNodeWithTag("key_return").assertIsDisplayed()
  }

  @Test
  fun clipboardPageRemovesToolbarAndDisplaysGridAndChevronHeader() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val snippets =
      listOf(
        ClipboardSnippet(id = "c1", text = "First copied snippet", createdAtMs = 200L),
        ClipboardSnippet(id = "c2", text = "Second copied snippet", createdAtMs = 100L),
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(),
        isSystemDark = false,
        clipboardSnippets = snippets,
      )
    }

    // Open clipboard via the tools strip
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_clipboard_button").performClick()
    composeRule.waitForIdle()

    // Toolbar icons and old ABC/Keyboard back button must be absent on clipboard page
    composeRule.onNodeWithTag("strip_tools_voice_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_settings_button").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_one_handed_button").assertDoesNotExist()
    composeRule.onNodeWithTag("clipboard_back_abc").assertDoesNotExist()

    // Unified header bar keeps chevron + Clipboard label + Clear + Switch
    composeRule.onNodeWithTag("clipboard_back_chevron").assertIsDisplayed()
    composeRule.onNodeWithTag("clipboard_title").assertIsDisplayed()
    composeRule.onNodeWithTag("clipboard_title").assertTextContains("Clipboard · 2")
    composeRule.onNodeWithTag("clipboard_clear_button").assertIsDisplayed()
    composeRule.onNodeWithTag("clipboard_panel_toggle").assertIsDisplayed()

    // Clipboard items render side-by-side in a multi-column grid
    val firstBounds = composeRule.onNodeWithTag("clipboard_item_c1").getBoundsInRoot()
    val secondBounds = composeRule.onNodeWithTag("clipboard_item_c2").getBoundsInRoot()
    assertEquals(firstBounds.top.value, secondBounds.top.value, 2f)
    assertTrue(secondBounds.left > firstBounds.left)

    // Tapping the header chevron returns cleanly to QWERTY
    composeRule.onNodeWithTag("clipboard_back_chevron").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_q").assertIsDisplayed()
    composeRule.onNodeWithTag("clipboard_back_chevron").assertDoesNotExist()
  }
}
