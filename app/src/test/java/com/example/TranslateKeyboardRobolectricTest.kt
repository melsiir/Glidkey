// Robolectric CUJ tests for live in-field Google ML Kit on-device translation, synchronized deletion, Enter-to-clear finalization, model downloads, and language picker.
package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.TranslateBackend
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.ui.AppleStyleKeyboard
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeTranslateBackend(
  initialModels: Set<String> = setOf("en", "ar", "es"),
) : TranslateBackend {
  val downloadedModels = initialModels.toMutableSet()
  val downloadedRequests = mutableListOf<String>()
  var pendingDownloadGate: CompletableDeferred<Unit>? = null
  var translationMap: Map<Triple<String, String, String>, String> = mapOf(
    Triple("h", "en", "ar") to "ح",
    Triple("hi", "en", "ar") to "مرحبا",
    Triple("hi", "en", "es") to "hola",
    Triple("hola", "es", "en") to "hi",
  )

  override suspend fun getDownloadedLanguageCodes(): Set<String> = downloadedModels.toSet()

  override suspend fun downloadLanguageModel(code: String): Result<Unit> {
    downloadedRequests += code
    pendingDownloadGate?.await()
    downloadedModels += code
    return Result.success(Unit)
  }

  override suspend fun deleteLanguageModel(code: String): Result<Unit> {
    downloadedModels -= code
    return Result.success(Unit)
  }

  override suspend fun identifyLanguage(text: String): String = "en"

  override suspend fun translate(
    text: String,
    sourceCode: String,
    targetCode: String,
  ): Result<String> {
    val mapped = translationMap[Triple(text.lowercase(), sourceCode, targetCode)] ?: "$targetCode:$text"
    return Result.success(mapped)
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TranslateKeyboardRobolectricTest {
  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun translateButtonIsHiddenWhenTranslationDisabled() {
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dictionary = WordDictionary(emptyList()), inputTarget = target)

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(showSuggestionStrip = true),
        isSystemDark = false,
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_translate_button").assertDoesNotExist()
  }

  // Temporarily disabled while Translation feature is turned off (uncomment when re-enabling ML Kit translation).
  /*

  @Test
  fun translateWritesLiveIntoTargetDeletesWhenClearedAndKeepsTextOnEnter() {
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dictionary = WordDictionary(emptyList()), inputTarget = target)
    val fakeBackend = FakeTranslateBackend()

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(
          showSuggestionStrip = true,
          translateSourceLangCode = "en",
          translateTargetLangCode = "ar",
        ),
        isSystemDark = false,
        translateBackend = fakeBackend,
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_translate_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("translate_header_strip").assertIsDisplayed()

    // Type "hi" -> live translation appears directly inside target text area with no insert box
    composeRule.onNodeWithTag("key_h").performClick()
    composeRule.onNodeWithTag("key_i").performClick()
    composeRule.mainClock.advanceTimeBy(400L)
    composeRule.waitForIdle()
    assertEquals("مرحبا", target.state.value.text)
    composeRule.onNodeWithTag("translate_insert_button").assertDoesNotExist()
    composeRule.onNodeWithTag("translate_output_text", useUnmergedTree = true).assertDoesNotExist()

    // Deleting one char from translation box updates target text area live
    composeRule.onNodeWithTag("key_backspace").performClick()
    composeRule.mainClock.advanceTimeBy(400L)
    composeRule.waitForIdle()
    assertEquals("ح", target.state.value.text)

    // Clearing the translation box removes the live translated text from target text area
    composeRule.onNodeWithTag("translate_clear_button").performClick()
    composeRule.waitForIdle()
    assertEquals("", target.state.value.text)
    composeRule.onNodeWithTag("translate_input_placeholder").assertIsDisplayed()

    // Type "hi" again, then hit Enter -> draft box clears while text stays in target text area
    composeRule.onNodeWithTag("key_h").performClick()
    composeRule.onNodeWithTag("key_i").performClick()
    composeRule.mainClock.advanceTimeBy(400L)
    composeRule.waitForIdle()
    assertEquals("مرحبا", target.state.value.text)

    composeRule.onNodeWithTag("key_return").performClick()
    composeRule.waitForIdle()
    assertEquals("مرحبا", target.state.value.text)
    composeRule.onNodeWithTag("translate_input_placeholder").assertIsDisplayed()

    // Exit Translate mode -> typing appends normally directly into target text area
    composeRule.onNodeWithTag("translate_back_chevron").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("key_a").performClick()
    composeRule.waitForIdle()
    assertEquals("مرحباa", target.state.value.text)
  }

  @Test
  fun missingModelShowsPackSizeProgressAndCancelBeforeCompletingDownload() {
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dictionary = WordDictionary(emptyList()), inputTarget = target)
    val fakeBackend = FakeTranslateBackend(initialModels = setOf("en")).apply {
      pendingDownloadGate = CompletableDeferred()
    }
    val savedPairs = mutableListOf<Pair<String, String>>()

    composeRule.setContent {
      AppleStyleKeyboard(
        controller = controller,
        settings = KeyboardSettings(
          showSuggestionStrip = true,
          translateSourceLangCode = "en",
          translateTargetLangCode = "ar",
        ),
        isSystemDark = false,
        translateBackend = fakeBackend,
        onSetTranslateLanguages = { src, dst -> savedPairs += src to dst },
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_tools_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("strip_translate_button").performClick()
    composeRule.waitForIdle()

    // Switch target to Spanish via picker panel
    composeRule.onNodeWithTag("translate_target_picker").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("translate_language_picker_panel").assertIsDisplayed()
    composeRule.onNodeWithTag("translate_lang_es").performClick()
    composeRule.waitForIdle()
    assertEquals("en" to "es", savedPairs.lastOrNull())

    // Type "hi" -> Spanish pack missing -> shows Get Spanish · ~30 MB
    composeRule.onNodeWithTag("key_h").performClick()
    composeRule.onNodeWithTag("key_i").performClick()
    composeRule.mainClock.advanceTimeBy(400L)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("translate_download_button").assertIsDisplayed()
    composeRule.onNodeWithTag("translate_download_button")
      .assertTextContains("~30 MB", substring = true)
    assertEquals("", target.state.value.text)

    // Tap Download -> shows pack size, linear progress bar, and cancel button (no "Downloading…" text)
    composeRule.onNodeWithTag("translate_download_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("translate_downloading_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("translate_download_pack_info", useUnmergedTree = true)
      .assertTextContains("Spanish · ~30 MB")
    composeRule.onNodeWithTag("translate_download_progress").assertIsDisplayed()
    composeRule.onNodeWithTag("translate_cancel_download_button").assertIsDisplayed()

    // Cancel active download -> cancels cleanly and restores download button without translating
    composeRule.onNodeWithTag("translate_cancel_download_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("translate_downloading_pill").assertDoesNotExist()
    composeRule.onNodeWithTag("translate_download_button").assertIsDisplayed()
    assertEquals("", target.state.value.text)

    // Restart download without gate -> downloads "es" and auto-translates "hola" straight into target field
    fakeBackend.pendingDownloadGate = null
    composeRule.onNodeWithTag("translate_download_button").performClick()
    composeRule.mainClock.advanceTimeBy(450L)
    composeRule.waitForIdle()
    assertEquals("hola", target.state.value.text)

    // Swap updates language pair callback and replaces live translation in-place
    composeRule.onNodeWithTag("translate_swap_button").performClick()
    composeRule.mainClock.advanceTimeBy(400L)
    composeRule.waitForIdle()
    assertEquals("es" to "en", savedPairs.lastOrNull())
    assertEquals("hi", target.state.value.text)
  }
  */
}
