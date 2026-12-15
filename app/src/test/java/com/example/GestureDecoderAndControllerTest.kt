package com.example

import com.example.keyboard.engine.GestureWordDecoder
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.ThemeAppearanceMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureDecoderAndControllerTest {

  private fun loadDictionary(): WordDictionary {
    val candidatePaths =
      listOf(
        "src/main/res/raw/english_words.txt",
        "app/src/main/res/raw/english_words.txt",
      )
    val file = candidatePaths.map { File(it) }.first { it.exists() }
    return WordDictionary(file.readLines())
  }

  private fun simulateSwipePath(
    word: String,
    layout: KeyLayoutCoords,
    jitterX: Float = 0.008f,
    jitterY: Float = -0.006f,
  ): List<KeyPoint> {
    val centers = word.lowercase().map { layout.centers.getValue(it) }
    val out = ArrayList<KeyPoint>()
    for (i in 0 until centers.lastIndex) {
      val a = centers[i]
      val b = centers[i + 1]
      for (step in 0..5) {
        val t = step / 6f
        out.add(
          KeyPoint(
            x = a.x + (b.x - a.x) * t + if (i > 0) jitterX else 0f,
            y = a.y + (b.y - a.y) * t + if (i > 0) jitterY else 0f,
          )
        )
      }
    }
    out.add(centers.last())
    return out
  }

  @Test
  fun gestureDecoderAccuratelyPredictsSwipedWords() {
    val dict = loadDictionary()
    val decoder = GestureWordDecoder(dict)
    val layout = KeyLayoutCoords.appleQwertyNormalized()

    val testWords = listOf("hello", "swipe", "keyboard", "apple", "smooth", "theme", "world")
    for (word in testWords) {
      val path = simulateSwipePath(word, layout)
      val predictions = decoder.decodeGesture(path, layout, maxResults = 3)
      assertTrue(
        "Expected '$word' in top predictions $predictions",
        predictions.any { it.equals(word, ignoreCase = true) },
      )
      assertEquals("Expected '$word' as top prediction", word, predictions.first().lowercase())
    }
  }

  @Test
  fun tapPredictionCompletesPrefixesAndFixesCommonTypos() {
    val dict = loadDictionary()
    val decoder = GestureWordDecoder(dict)

    val completions = decoder.predictForTapPrefix("keyb")
    assertTrue(completions.any { it == "keyboard" })

    val corrections = decoder.predictForTapPrefix("teh")
    assertEquals("the", corrections.first())
  }

  @Test
  fun controllerHandlesGestureCommitUndoAndDoubleSpacePeriod() {
    val dict = loadDictionary()
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dict, target)
    val settings = KeyboardSettings()
    val layout = KeyLayoutCoords.appleQwertyNormalized()

    // Swipe "hello" with auto-cap on
    val helloPath = simulateSwipePath("hello", layout)
    val committed = controller.onGestureComplete(helloPath, layout, settings)
    assertEquals("Hello", committed)
    assertEquals("Hello", target.state.value.text)

    // Backspace immediately after gesture deletes entire swiped word
    controller.onBackspaceTap(settings)
    assertEquals("", target.state.value.text)

    // Tap "hi" + double space -> "Hi. "
    controller.onCharacterTap("h", settings)
    controller.onCharacterTap("i", settings)
    controller.onSpaceTap(settings, nowMs = 1000L)
    controller.onSpaceTap(settings, nowMs = 1150L)
    assertEquals("Hi. ", target.state.value.text)

    // Trackpad cursor move left by 2
    controller.onSpaceTrackpadMove(-2)
    assertEquals(2, target.state.value.selection)
  }

  @Test
  fun themeEngineResolvesAutoLightDarkAndCustomThemes() {
    val autoLight = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.IOS_LIGHT_ID,
      appearanceMode = ThemeAppearanceMode.AUTO,
    ).resolveActiveTheme(systemDark = false)
    assertEquals(KeyboardThemePresets.IOS_LIGHT_ID, autoLight.id)

    val autoDark = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.IOS_LIGHT_ID,
      appearanceMode = ThemeAppearanceMode.AUTO,
    ).resolveActiveTheme(systemDark = true)
    assertEquals(KeyboardThemePresets.IOS_DARK_ID, autoDark.id)

    val custom = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.CUSTOM_ID,
      customBackgroundColor = 0xFF1E1B4BL,
      customKeyColor = 0xFF312E81L,
      customAccentColor = 0xFFEC4899L,
    ).resolveActiveTheme(systemDark = false)
    assertEquals(KeyboardThemePresets.CUSTOM_ID, custom.id)
    assertEquals(0xFF1E1B4BL, custom.backgroundColor)
    assertEquals(0xFFEC4899L, custom.accentColor)
  }
}
