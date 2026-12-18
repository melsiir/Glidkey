package com.example

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import com.example.keyboard.data.ClipboardHistoryLogic
import com.example.keyboard.data.ClipboardSnippet
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.SystemEmojiCatalog
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.keyboard.ui.ClipboardKeyboardPanel
import androidx.compose.ui.test.swipeLeft
import com.example.keyboard.ui.EmojiSearchHeaderStrip
import com.example.keyboard.ui.KeycapContentAlphaSemanticsKey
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
    assertEquals(6f, defaults.keyPaddingDp, 0.01f)
    assertEquals(10f, defaults.rowSpacingDp, 0.01f)
    assertEquals(0f, defaults.sideMarginDp, 0.01f)
    assertEquals(8f, defaults.bottomMarginDp, 0.01f)
  }

  @Test
  fun emojiSearchUsesMainKeyboardLayoutWithoutEmojiKey() {
    SystemEmojiCatalog.getOrBuildBlocking()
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

    // Initially on the horizontal Emoji grid: Search bar spans top row while category tabs sit in the bottom bar with ABC & Delete
    composeRule.onNodeWithTag("emoji_horizontal_grid").assertIsDisplayed()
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
    composeRule.waitForIdle()

    // Emoji Search reuses the main keyboard layout edge-to-edge without Cancel, turning Return into Done
    composeRule.onNodeWithTag("emoji_search_cancel").assertDoesNotExist()
    val pillBounds = composeRule.onNodeWithTag("emoji_search_pill").getBoundsInRoot()
    assertEquals(searchBounds.right.value, pillBounds.right.value, 6f)
    composeRule.onNodeWithTag("emoji_search_query_text").assertIsDisplayed()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("Search Emoji")
    composeRule.onNodeWithTag("key_q").assertIsDisplayed()
    composeRule.onNodeWithTag("key_space").assertIsDisplayed()
    composeRule.onNodeWithTag("key_return").assertIsDisplayed()
    composeRule.onNodeWithTag("key_return").assert(hasAnyDescendant(hasText("Done")))
    composeRule.onNodeWithTag("key_layer_switch").assertIsDisplayed()
    composeRule.onNodeWithTag("key_emoji").assertDoesNotExist()

    // Typing shows the clear button tucked toward the right edge of the pill and tapping it resets query
    composeRule.onNodeWithTag("key_s").performClick()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("s")
    composeRule.onNodeWithTag("emoji_search_clear").assertIsDisplayed()
    val clearBounds = composeRule.onNodeWithTag("emoji_search_clear").getBoundsInRoot()
    assertTrue((pillBounds.right - clearBounds.right) <= 6.dp)
    composeRule.onNodeWithTag("emoji_search_clear").performClick()
    composeRule.onNodeWithTag("emoji_search_query_text").assertTextContains("Search Emoji")

    // Tapping Done exits Emoji Search cleanly into QWERTY with SuggestionStrip & key_emoji restored
    composeRule.onNodeWithTag("key_return").performClick()
    composeRule.waitForIdle()
    assertEquals(KeyboardLayer.QWERTY, controller.uiState.value.layer)
    composeRule.onNodeWithTag("emoji_search_pill").assertDoesNotExist()
    composeRule.onNodeWithTag("strip_tools_toggle").assertIsDisplayed()
    composeRule.onNodeWithTag("key_emoji").assertIsDisplayed()
    composeRule.onNodeWithTag("key_q").assertIsDisplayed()
  }

  @Test
  fun emojiGridScrollsHorizontallyAndRespondsToCategoryTabs() {
    SystemEmojiCatalog.getOrBuildBlocking()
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

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_horizontal_grid").assertIsDisplayed()
    composeRule.onNodeWithTag("emoji_tab_nature").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_tab_smileys").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_horizontal_grid").assertIsDisplayed()
  }

  @Test
  fun spacebarLongPressFadesKeysAndSuggestionsAndMovesCursorFurther() {
    val target = SandboxInputTarget()
    target.commitText("abcdefghijklmnopqrstuvwxyz")
    val initialPos = target.state.value.selection
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = target,
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_q")
      .assert(hasAnyDescendant(SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 1f)))
    composeRule.onNode(
      SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 1f)
        .and(hasAnyDescendant(hasTestTag("strip_tools_toggle")))
    ).assertExists()

    composeRule.mainClock.autoAdvance = false
    try {
      // Press & hold Spacebar past cursor hold delay (200ms) + fade duration (150ms)
      composeRule.onNodeWithTag("key_space").performTouchInput {
        down(center)
      }
      composeRule.mainClock.advanceTimeBy(450L)

      composeRule.onNodeWithTag("key_q")
        .assert(hasAnyDescendant(SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 0f)))
      composeRule.onNodeWithTag("key_space")
        .assert(hasAnyDescendant(SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 0f)))
      composeRule.onNode(
        SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 0f)
          .and(hasAnyDescendant(hasTestTag("strip_tools_toggle")))
      ).assertExists()

      // Swipe left while holding to verify boosted (~8dp per step) cursor movement
      val dragPx = with(composeRule.density) { -80.dp.toPx() }
      composeRule.onNodeWithTag("key_space").performTouchInput {
        moveBy(Offset(dragPx, 0f))
      }
      composeRule.mainClock.advanceTimeBy(50L)
      val movedChars = initialPos - target.state.value.selection
      assertTrue("Expected at least 8 chars moved for 80dp drag, got $movedChars", movedChars >= 8)

      // Release Spacebar and verify glyphs & suggestion strip fade smoothly back in
      composeRule.onNodeWithTag("key_space").performTouchInput {
        up()
      }
      composeRule.mainClock.autoAdvance = true
      composeRule.waitForIdle()

      composeRule.onNodeWithTag("key_q")
        .assert(hasAnyDescendant(SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 1f)))
      composeRule.onNode(
        SemanticsMatcher.expectValue(KeycapContentAlphaSemanticsKey, 1f)
          .and(hasAnyDescendant(hasTestTag("strip_tools_toggle")))
      ).assertExists()
    } finally {
      composeRule.mainClock.autoAdvance = true
    }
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
    val observedHeights = mutableListOf<Float>()
    val observedOffsets = mutableListOf<Float>()

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(),
        isSystemDark = false,
        onSetOneHandedMode = { observedModes += it },
        onSetOneHandedWidthFraction = { observedWidths += it },
        onSetOneHandedHeightScale = { observedHeights += it },
        onSetOneHandedVerticalOffsetDp = { observedOffsets += it },
      )
    }

    // Expand toolbar and tap one-handed icon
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
    // Permanent side resize rail must NOT be present during typing
    composeRule.onNodeWithTag("one_handed_resize_handle").assertDoesNotExist()

    // Quick flip RIGHT -> LEFT
    composeRule.onNodeWithTag("one_handed_flip_side").performClick()
    composeRule.waitForIdle()
    assertEquals(OneHandedMode.LEFT, observedModes.lastOrNull())

    // Open interactive Resize & Move mode -> reveals outer edge/corner resizers, Move dragger, and Reset
    composeRule.onNodeWithTag("one_handed_scale_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_edit_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_move_handle").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_reset_button").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_scale_label").assertTextContains("78%×100%")
    listOf(
      "resizer_left",
      "resizer_right",
      "resizer_top",
      "resizer_bottom",
      "resizer_top_left",
      "resizer_top_right",
      "resizer_bottom_left",
      "resizer_bottom_right",
    ).forEach { tag ->
      composeRule.onNodeWithTag(tag).assertIsDisplayed()
    }

    // Drag bottom-right corner outward to resize both width and height simultaneously
    composeRule.onNodeWithTag("resizer_bottom_right").performTouchInput {
      down(center)
      moveBy(Offset(32f, 28f))
      up()
    }
    composeRule.waitForIdle()
    assertTrue("Expected corner drag to widen keyboard > 0.78f", (observedWidths.lastOrNull() ?: 0f) > 0.78f)
    assertTrue("Expected corner drag to heighten keyboard > 1.0f", (observedHeights.lastOrNull() ?: 0f) > 1.0f)

    // Drag Move dragger upward to adjust vertical position
    composeRule.onNodeWithTag("one_handed_move_handle").performTouchInput {
      down(center)
      moveBy(Offset(0f, -40f))
      up()
    }
    composeRule.waitForIdle()
    assertTrue("Expected move handle to raise vertical offset", (observedOffsets.lastOrNull() ?: 0f) > 0f)

    // Reset button returns width, height, and vertical offset to defaults
    composeRule.onNodeWithTag("one_handed_reset_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_scale_label").assertTextContains("78%×100%")
    assertEquals(KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH, observedWidths.lastOrNull() ?: 0f, 0.005f)
    assertEquals(KeyboardSettings.DEFAULT_ONE_HANDED_HEIGHT_SCALE, observedHeights.lastOrNull() ?: 0f, 0.005f)
    assertEquals(KeyboardSettings.DEFAULT_ONE_HANDED_VERTICAL_OFFSET_DP, observedOffsets.lastOrNull() ?: -1f, 0.1f)

    // Typing a key immediately hides the resizers and edit overlay
    composeRule.onNodeWithTag("key_t").performTouchInput {
      down(center)
      up()
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_edit_overlay").assertDoesNotExist()
    composeRule.onNodeWithTag("resizer_bottom_right").assertDoesNotExist()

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
    val observedWidths = mutableListOf<Float>()
    val observedHeights = mutableListOf<Float>()
    val observedPositions = mutableListOf<Pair<Float, Float>>()

    composeRule.setContent {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
      ) {
        AppleStyleKeyboard(
          controller = controller,
          settings = KeyboardSettings(
            oneHandedMode = OneHandedMode.RIGHT,
            floatingOffsetXFraction = 0.5f,
            floatingOffsetYDp = 80f,
          ),
          isSystemDark = false,
          onSetOneHandedMode = { observedModes += it },
          onSetOneHandedWidthFraction = { observedWidths += it },
          onSetOneHandedHeightScale = { observedHeights += it },
          onSetFloatingPosition = { x, y -> observedPositions += x to y },
        )
      }
    }

    // Switch from RIGHT docked gutter into FLOATING draggable card
    composeRule.onNodeWithTag("one_handed_float_mode").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_float_mode").performClick()
    composeRule.waitForIdle()

    assertEquals(OneHandedMode.FLOATING, observedModes.lastOrNull())
    composeRule.onNodeWithTag("keyboard_floating_card").assertIsDisplayed()
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").assertIsDisplayed()

    // Old overlapping toolbar/footer buttons must NOT exist
    composeRule.onNodeWithTag("one_handed_floating_dock_side").assertDoesNotExist()
    composeRule.onNodeWithTag("one_handed_expand_full").assertDoesNotExist()
    composeRule.onNodeWithTag("one_handed_scale_toggle").assertDoesNotExist()
    composeRule.onNodeWithTag("floating_reset_button").assertDoesNotExist()
    composeRule.onNodeWithTag("resizer_top_left").assertDoesNotExist()

    // 1. Clicking main dragger reveals outer edge/corner resizers and Reset button
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_reset_button").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_size_label").assertTextContains("78%×100%")
    composeRule.onNodeWithTag("resizer_left").assertIsDisplayed()
    composeRule.onNodeWithTag("resizer_top_right").assertIsDisplayed()
    composeRule.onNodeWithTag("resizer_bottom_left").assertIsDisplayed()

    // 2. Dragging top-right corner resizes both width & height; Reset restores defaults
    composeRule.onNodeWithTag("resizer_top_right").performTouchInput {
      down(center)
      moveBy(Offset(28f, -24f))
      up()
    }
    composeRule.waitForIdle()
    assertTrue((observedWidths.lastOrNull() ?: 0f) > 0.78f)
    assertTrue((observedHeights.lastOrNull() ?: 0f) > 1.0f)

    composeRule.onNodeWithTag("floating_reset_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_size_label").assertTextContains("78%×100%")
    assertEquals(KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH, observedWidths.lastOrNull() ?: 0f, 0.005f)
    assertEquals(KeyboardSettings.DEFAULT_ONE_HANDED_HEIGHT_SCALE, observedHeights.lastOrNull() ?: 0f, 0.005f)
    assertEquals(KeyboardSettings.DEFAULT_FLOATING_X, observedPositions.lastOrNull()?.first ?: -1f, 0.01f)
    assertEquals(KeyboardSettings.DEFAULT_FLOATING_Y_DP, observedPositions.lastOrNull()?.second ?: -1f, 0.5f)

    // 3. Pressing main dragger again hides resizers and reset button
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_reset_button").assertDoesNotExist()
    composeRule.onNodeWithTag("resizer_top_right").assertDoesNotExist()

    // 4. Typing dismisses resizers & reset button immediately
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_reset_button").assertIsDisplayed()
    composeRule.onNodeWithTag("key_t").performTouchInput {
      down(center)
      up()
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_reset_button").assertDoesNotExist()
    composeRule.onNodeWithTag("resizer_top_right").assertDoesNotExist()

    // 5. Dragging hides resizers + reveals bottom dock bubble, and releasing re-shows resizers
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("resizer_top_right").assertIsDisplayed()

    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performTouchInput {
      down(center)
      moveBy(Offset(0f, -45f))
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_dock_drop_zone").assertIsDisplayed()
    composeRule.onNodeWithTag("resizer_top_right").assertDoesNotExist()
    composeRule.onNodeWithTag("floating_reset_button").assertDoesNotExist()

    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performTouchInput {
      up()
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_dock_drop_zone").assertDoesNotExist()
    composeRule.onNodeWithTag("resizer_top_right").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_reset_button").assertIsDisplayed()

    // 6. Auto-hides after 3 seconds of inactivity
    composeRule.mainClock.advanceTimeBy(3100L)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("resizer_top_right").assertDoesNotExist()
    composeRule.onNodeWithTag("floating_reset_button").assertDoesNotExist()

    // 7. Dragging into the bottom dock bubble switches back to Full Keyboard Mode (OFF)
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performTouchInput {
      down(center)
      moveBy(Offset(0f, -20f))
    }
    composeRule.waitForIdle()
    val dockBounds = composeRule.onNodeWithTag("floating_dock_drop_zone").getBoundsInRoot()
    val handleBounds = composeRule.onNodeWithTag("one_handed_floating_drag_handle").getBoundsInRoot()
    val deltaToDock =
      with(composeRule.density) {
        Offset(
          x = ((dockBounds.left + dockBounds.right) / 2f - (handleBounds.left + handleBounds.right) / 2f).toPx(),
          y = ((dockBounds.top + dockBounds.bottom) / 2f - (handleBounds.top + handleBounds.bottom) / 2f).toPx(),
        )
      }
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performTouchInput {
      moveBy(deltaToDock)
      up()
    }
    composeRule.waitForIdle()
    assertEquals(OneHandedMode.OFF, observedModes.lastOrNull())
    composeRule.onNodeWithTag("keyboard_floating_card").assertDoesNotExist()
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
    var syncCount = 0

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(minimalSpaceBar = true),
        isSystemDark = false,
        clipboardSnippets = snippets,
        onSyncSystemClipboard = { syncCount++ },
      )
    }

    composeRule.onNodeWithTag("space_minimal_lang_badge").assertIsDisplayed()
    val typingContainerBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val typingHeightDp = typingContainerBounds.bottom - typingContainerBounds.top

    // Open clipboard via the tools strip
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_clipboard_button").performClick()
    composeRule.waitForIdle()

    // Should sync once on open rather than firing redundant main-thread syncs
    assertEquals(1, syncCount)

    // Clipboard height matches MAIN_TYPING height cleanly without resize jitter
    val clipboardContainerBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val clipboardHeightDp = clipboardContainerBounds.bottom - clipboardContainerBounds.top
    assertEquals(typingHeightDp.value, clipboardHeightDp.value, 1.5f)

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

  @Test
  fun topRowKeyPopupRendersFullHeightUnclippedWithoutSuggestionStrip() {
    val target = SandboxInputTarget()
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = target,
      )

    composeRule.setContent {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
      ) {
        AppleStyleKeyboard(
          controller = controller,
          settings = KeyboardSettings(
            showSuggestionStrip = false,
            keyboardTopCurveEnabled = true,
            keyPopupEnabled = true,
          ),
          isSystemDark = false,
        )
      }
    }

    composeRule.waitForIdle()
    val keyNode = composeRule.onNodeWithTag("key_t")
    keyNode.assertIsDisplayed()

    keyNode.performTouchInput { down(center) }
    composeRule.waitForIdle()

    val popupNode = composeRule.onNodeWithTag("key_popup_bubble")
    popupNode.assertIsDisplayed()
    popupNode.assert(hasAnyDescendant(hasText("T")))
    val popupBounds = popupNode.getBoundsInRoot()
    val popupHeight = popupBounds.bottom - popupBounds.top
    assertTrue("Expected full unclipped key popup height >= 58.dp, got $popupHeight", popupHeight >= 58.dp)

    keyNode.performTouchInput { up() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_popup_bubble").assertDoesNotExist()
    assertEquals("T", target.state.value.text)
  }

  @Test
  fun floatingKeyboardTopRowKeyPopupDisplaysFullHeightOnPress() {
    val target = SandboxInputTarget()
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = target,
      )

    composeRule.setContent {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
      ) {
        AppleStyleKeyboard(
          controller = controller,
          settings = KeyboardSettings(
            oneHandedMode = OneHandedMode.FLOATING,
            showSuggestionStrip = false,
            keyPopupEnabled = true,
          ),
          isSystemDark = false,
        )
      }
    }

    composeRule.waitForIdle()
    val keyNode = composeRule.onNodeWithTag("key_t")
    keyNode.performTouchInput { down(center) }
    composeRule.waitForIdle()

    val popupNode = composeRule.onNodeWithTag("key_popup_bubble")
    popupNode.assertIsDisplayed()
    popupNode.assert(hasAnyDescendant(hasText("T")))
    val popupBounds = popupNode.getBoundsInRoot()
    assertTrue((popupBounds.bottom - popupBounds.top) >= 58.dp)

    keyNode.performTouchInput { up() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_popup_bubble").assertDoesNotExist()
    assertEquals("T", target.state.value.text)
  }

  @Test
  fun topRowPopupDisplaysWithoutHeadroomOrClipping() {
    val target = SandboxInputTarget()
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = target,
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(
          showSuggestionStrip = false,
          keyboardTopCurveEnabled = true,
          keyPopupEnabled = true,
        ),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    val keyNode = composeRule.onNodeWithTag("key_t")
    keyNode.performTouchInput { down(center) }
    composeRule.waitForIdle()

    val popupNode = composeRule.onNodeWithTag("key_popup_bubble")
    popupNode.assertIsDisplayed()
    popupNode.assert(hasAnyDescendant(hasText("T")))
    val popupBounds = popupNode.getBoundsInRoot()
    assertTrue(
      "Expected full unclipped key popup height >= 58.dp, got ${popupBounds.bottom - popupBounds.top}",
      (popupBounds.bottom - popupBounds.top) >= 58.dp,
    )

    keyNode.performTouchInput { up() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_popup_bubble").assertDoesNotExist()
    assertEquals("T", target.state.value.text)

    // Verify reusing the same PopupWindow host for a subsequent key and long-press accent bar
    val keyE = composeRule.onNodeWithTag("key_e")
    keyE.performTouchInput { down(center) }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_popup_bubble").assertIsDisplayed()
    composeRule.onNodeWithTag("key_popup_bubble").assert(hasAnyDescendant(hasText("e")))

    composeRule.mainClock.advanceTimeBy(450L)
    composeRule.waitForIdle()
    val accentBar = composeRule.onNodeWithTag("accent_selector_bar")
    accentBar.assertIsDisplayed()
    val accentBounds = accentBar.getBoundsInRoot()
    assertTrue(
      "Expected full unclipped accent bar height >= 48.dp, got ${accentBounds.bottom - accentBounds.top}",
      (accentBounds.bottom - accentBounds.top) >= 48.dp,
    )

    keyE.performTouchInput { up() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("accent_selector_bar").assertDoesNotExist()
  }

  @Test
  fun emojiPanelMatchesKeyboardHeightForZeroResizeSwitching() {
    SystemEmojiCatalog.getOrBuildBlocking()
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(showSuggestionStrip = true),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    val typingBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val typingHeightDp = typingBounds.bottom - typingBounds.top

    composeRule.onNodeWithTag("key_emoji").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_horizontal_grid").assertIsDisplayed()

    val emojiBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val emojiHeightDp = emojiBounds.bottom - emojiBounds.top
    assertEquals(typingHeightDp.value, emojiHeightDp.value, 1.5f)

    composeRule.onNodeWithTag("emoji_back_abc").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_q").assertIsDisplayed()
    val returnedBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val returnedHeightDp = returnedBounds.bottom - returnedBounds.top
    assertEquals(typingHeightDp.value, returnedHeightDp.value, 1.5f)
  }

  @Test
  fun emojiSearchResultsScrollResetsToStartOnQueryChange() {
    val catalog = SystemEmojiCatalog.getOrBuildBlocking()
    val firstSuggested = catalog.defaultSearchPreview.first().emoji
    val firstSmileMatch = SystemEmojiCatalog.search("smile", catalog).first().emoji
    val queryState = mutableStateOf("")

    composeRule.setContent {
      EmojiSearchHeaderStrip(
        theme = KeyboardThemePresets.iosLight,
        transparency = 0f,
        searchQuery = queryState.value,
        recentEmojis = emptyList(),
        compactHeight = false,
        onQueryChange = { queryState.value = it },
        onEmojiClick = {},
        onKeyFeedback = {},
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_search_result_$firstSuggested").assertIsDisplayed()

    // Swipe right through suggested emojis so the first item scrolls off screen
    composeRule.onNodeWithTag("emoji_search_results_row").performTouchInput {
      swipeLeft(startX = right - 10f, endX = left + 10f)
    }
    composeRule.waitForIdle()

    // Searching a query with matches must snap back to the start of the results row
    queryState.value = "smile"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_search_result_$firstSmileMatch").assertIsDisplayed()

    // Swipe again within search results, then clear back to suggested emojis
    composeRule.onNodeWithTag("emoji_search_results_row").performTouchInput {
      swipeLeft(startX = right - 10f, endX = left + 10f)
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_search_clear").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("emoji_search_result_$firstSuggested").assertIsDisplayed()
  }

  @Test
  fun numberPadMatchesKeyboardHeightForZeroResizeSwitching() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val settingsState = mutableStateOf(KeyboardSettings(showSuggestionStrip = true, showNumberRow = false))

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = settingsState.value,
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    val typingHeight =
      composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot().let { it.bottom - it.top }

    composeRule.runOnIdle {
      controller.configureForEditor(
        isNumeric = true,
        actionType = ImeActionType.DONE,
        settings = settingsState.value,
      )
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("number_pad_layer").assertIsDisplayed()
    val numPadHeight =
      composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot().let { it.bottom - it.top }
    assertEquals(typingHeight.value, numPadHeight.value, 1.5f)

    // Verify with number row enabled as well (previously ~79.dp mismatch!)
    settingsState.value = KeyboardSettings(showSuggestionStrip = true, showNumberRow = true)
    composeRule.runOnIdle {
      controller.configureForEditor(
        isNumeric = false,
        actionType = ImeActionType.RETURN,
        settings = settingsState.value,
      )
    }
    composeRule.waitForIdle()
    val typingWithNumRowHeight =
      composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot().let { it.bottom - it.top }

    composeRule.runOnIdle {
      controller.configureForEditor(
        isNumeric = true,
        actionType = ImeActionType.NEXT,
        settings = settingsState.value,
      )
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("number_pad_layer").assertIsDisplayed()
    val numPadWithNumRowHeight =
      composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot().let { it.bottom - it.top }
    assertEquals(typingWithNumRowHeight.value, numPadWithNumRowHeight.value, 1.5f)
  }

  @Test
  fun oneHandedResizerModeKeepsCardDimensionsConstantAndFloatsOverlayAbove() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(oneHandedMode = OneHandedMode.LEFT),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    val before = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val beforeWidth = before.right - before.left
    val beforeHeight = before.bottom - before.top

    composeRule.onNodeWithTag("one_handed_scale_toggle").performClick()
    composeRule.waitForIdle()

    val after = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val afterWidth = after.right - after.left
    val afterHeight = after.bottom - after.top
    assertEquals(beforeWidth.value, afterWidth.value, 0.5f)
    assertEquals(beforeHeight.value, afterHeight.value, 0.5f)

    val overlay = composeRule.onNodeWithTag("one_handed_edit_overlay").getBoundsInRoot()
    assertTrue(
      "Expected edit overlay (${overlay.bottom}) to sit above keyboard card top (${after.top})",
      overlay.bottom <= after.top,
    )
  }

  @Test
  fun oneHandedRestoreStaysAnchoredToDockedSideInsteadOfCentering() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val modeState = mutableStateOf(OneHandedMode.LEFT)

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(oneHandedMode = modeState.value),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    val leftDocked = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    assertEquals(0f, leftDocked.left.value, 1f)

    composeRule.mainClock.autoAdvance = false
    modeState.value = OneHandedMode.OFF
    composeRule.mainClock.advanceTimeBy(48L)
    val midLeftRestore = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    assertEquals(
      "Expected LEFT->OFF expansion to keep left edge pinned",
      leftDocked.left.value,
      midLeftRestore.left.value,
      1.5f,
    )

    composeRule.mainClock.autoAdvance = true
    composeRule.waitForIdle()
    val fullBounds = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    val fullRight = fullBounds.right.value

    // Switch to RIGHT, then restore to OFF and confirm right edge stays pinned
    modeState.value = OneHandedMode.RIGHT
    composeRule.waitForIdle()
    val rightDocked = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    assertEquals(fullRight, rightDocked.right.value, 1.5f)

    composeRule.mainClock.autoAdvance = false
    modeState.value = OneHandedMode.OFF
    composeRule.mainClock.advanceTimeBy(48L)
    val midRightRestore = composeRule.onNodeWithTag("keyboard_docked_container").getBoundsInRoot()
    assertEquals(
      "Expected RIGHT->OFF expansion to keep right edge pinned",
      fullRight,
      midRightRestore.right.value,
      1.5f,
    )
    composeRule.mainClock.autoAdvance = true
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
  fun floatingKeyboardCanDragAbovePrevious160DpCap() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val observedY = mutableListOf<Float>()

    composeRule.setContent {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
      ) {
        AppleStyleKeyboard(
          controller = controller,
          settings = KeyboardSettings(
            oneHandedMode = OneHandedMode.FLOATING,
            floatingOffsetXFraction = 0.5f,
            floatingOffsetYDp = 16f,
          ),
          isSystemDark = false,
          onSetFloatingPosition = { _, y -> observedY += y },
        )
      }
    }

    composeRule.waitForIdle()
    val dragPx = with(composeRule.density) { 320.dp.toPx() }
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performTouchInput {
      down(center)
      moveBy(Offset(0f, -dragPx))
      up()
    }
    composeRule.waitForIdle()

    val finalY = observedY.lastOrNull() ?: 0f
    assertTrue("Expected floating Y > 160dp after dragging upward, got $finalY", finalY > 160f)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
  fun bottomResizerStaysAlignedAndAccurateWhenDragging() {
    val controller =
      GlideKeyController(
        dictionary = WordDictionary(emptyList()),
        inputTarget = SandboxInputTarget(),
      )
    val settingsState = mutableStateOf(
      KeyboardSettings(
        oneHandedMode = OneHandedMode.FLOATING,
        floatingOffsetXFraction = 0.5f,
        floatingOffsetYDp = 80f,
      )
    )
    var currentHeight = settingsState.value.oneHandedHeightScale
    var currentY = settingsState.value.floatingOffsetYDp

    composeRule.setContent {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
      ) {
        AppleStyleKeyboard(
          controller = controller,
          settings = settingsState.value,
          isSystemDark = false,
          onSetOneHandedHeightScale = { currentHeight = it },
          onSetFloatingPosition = { _, y -> currentY = y },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("one_handed_floating_drag_handle").performClick()
    composeRule.waitForIdle()

    val beforeCard = composeRule.onNodeWithTag("keyboard_floating_card").getBoundsInRoot()
    val beforeBL = composeRule.onNodeWithTag("resizer_bottom_left").getBoundsInRoot()
    val beforeBR = composeRule.onNodeWithTag("resizer_bottom_right").getBoundsInRoot()
    val beforeTL = composeRule.onNodeWithTag("resizer_top_left").getBoundsInRoot()
    assertEquals("Expected TL bracket 5dp above card", 5f, (beforeCard.top - beforeTL.top).value, 1f)
    assertEquals("Expected BL bracket 5dp below card", 5f, (beforeBL.bottom - beforeCard.bottom).value, 1f)
    assertEquals("Expected BR bracket 5dp below card", 5f, (beforeBR.bottom - beforeCard.bottom).value, 1f)

    val dragPx = with(composeRule.density) { -40.dp.toPx() }
    composeRule.onNodeWithTag("resizer_bottom_right").performTouchInput {
      down(center)
      moveBy(Offset(0f, dragPx))
      up()
    }
    composeRule.waitForIdle()

    val afterCard = composeRule.onNodeWithTag("keyboard_floating_card").getBoundsInRoot()
    val afterBL = composeRule.onNodeWithTag("resizer_bottom_left").getBoundsInRoot()
    val afterBR = composeRule.onNodeWithTag("resizer_bottom_right").getBoundsInRoot()
    assertEquals("Expected BL bracket 5dp below card after resize", 5f, (afterBL.bottom - afterCard.bottom).value, 1f)
    assertEquals("Expected BR bracket 5dp below card after resize", 5f, (afterBR.bottom - afterCard.bottom).value, 1f)
    // Top edge must stay anchored (within 2.dp) when resizing from bottom handle!
    assertEquals(beforeCard.top.value, afterCard.top.value, 2.5f)
    // Bottom edge should follow the 40.dp upward drag closely
    assertEquals(-40f, (afterCard.bottom - beforeCard.bottom).value, 2.5f)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
  fun emojiGridAddsVisibleGapBetweenCategories() {
    val catalog = SystemEmojiCatalog.getOrBuildBlocking()
    val firstSmiley = catalog.byCategory[com.example.keyboard.engine.EmojiCategory.SMILEYS]!!.first().emoji
    val recentSample = listOf("🚀", "🎉", "🔥", "🍕")

    composeRule.setContent {
      com.example.keyboard.ui.EmojiKeyboardLayer(
        theme = KeyboardThemePresets.iosLight,
        totalHeight = 250.dp,
        transparency = 0f,
        recentEmojis = recentSample,
        onEmojiClick = {},
        onBackToAbc = {},
        onBackspaceTap = {},
      )
    }

    composeRule.waitForIdle()
    val recentBounds = composeRule.onNodeWithTag("emoji_cell_🚀").getBoundsInRoot()
    val gapBounds = composeRule.onNodeWithTag("emoji_category_gap_recent").getBoundsInRoot()
    val smileyBounds = composeRule.onNodeWithTag("emoji_cell_$firstSmiley").getBoundsInRoot()

    val gapWidthDp = (gapBounds.right - gapBounds.left).value
    val separationDp = (smileyBounds.left - recentBounds.right).value
    assertTrue("Expected category gap >= 20dp, got $gapWidthDp", gapWidthDp >= 20f)
    assertTrue("Expected total separation >= 24dp between groups, got $separationDp", separationDp >= 24f)
  }
}

