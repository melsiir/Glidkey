package com.example

import com.example.keyboard.audio.KeyClickWavSynth
import com.example.keyboard.engine.GestureWordDecoder
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyLayoutCoords
import com.example.keyboard.engine.KeyPoint
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.engine.KeyboardLayer
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.ui.GboardSymbolsLayout
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureDecoderAndControllerTest {

  private fun loadDictionary(fileName: String): WordDictionary {
    val candidatePaths =
      listOf(
        "src/main/res/raw/$fileName",
        "app/src/main/res/raw/$fileName",
      )
    val file = candidatePaths.map { File(it) }.first { it.exists() }
    return WordDictionary(file.readLines())
  }

  private fun arabicNormalizedLayout(): KeyLayoutCoords {
    val row1 = listOf('ض', 'ص', 'ث', 'ق', 'ف', 'غ', 'ع', 'ه', 'خ', 'ح', 'ج')
    val row2 = listOf('ش', 'س', 'ي', 'ب', 'ل', 'ا', 'ت', 'ن', 'م', 'ك', 'ط')
    val row3 = listOf('ذ', 'ئ', 'ء', 'ؤ', 'ر', 'ى', 'ة', 'و', 'ز', 'ظ', 'د')
    val centers = HashMap<Char, KeyPoint>(35)
    row1.forEachIndexed { i, c -> centers[c] = KeyPoint((i + 0.5f) / 11f, 0.1667f) }
    row2.forEachIndexed { i, c -> centers[c] = KeyPoint((i + 0.5f) / 11f, 0.50f) }
    row3.forEachIndexed { i, c -> centers[c] = KeyPoint((i + 0.5f) / 12.38f, 0.8333f) }
    return KeyLayoutCoords(centers = centers, keyWidth = 1f / 11f, keyHeight = 0.3333f)
  }

  private fun simulateSwipePath(
    word: String,
    layout: KeyLayoutCoords,
    jitterX: Float = 0.006f,
    jitterY: Float = -0.005f,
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
    val dict = loadDictionary("english_words.txt")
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
  fun arabicGestureDecoderAndPredictionsWork() {
    val arDict = loadDictionary("arabic_words.txt")
    val decoder = GestureWordDecoder(arDict)
    val layout = arabicNormalizedLayout()

    for (word in listOf("مرحبا", "شكرا", "جميل")) {
      val path = simulateSwipePath(word, layout)
      val predictions = decoder.decodeGesture(path, layout, maxResults = 3)
      assertTrue("Expected '$word' in Arabic predictions $predictions", word in predictions)
    }

    val prefixPreds = decoder.predictForTapPrefix("مرح", language = KeyboardLanguage.ARABIC)
    assertTrue("Expected 'مرحبا' in $prefixPreds", "مرحبا" in prefixPreds)
  }

  @Test
  fun tapPredictionCompletesPrefixesAndFixesCommonTypos() {
    val dict = loadDictionary("english_words.txt")
    val decoder = GestureWordDecoder(dict)

    val completions = decoder.predictForTapPrefix("keyb")
    assertTrue(completions.any { it == "keyboard" })

    val corrections = decoder.predictForTapPrefix("teh")
    assertEquals("the", corrections.first())
  }

  @Test
  fun controllerHandlesGestureCommitUndoLanguageSwitchAndDoubleSpacePeriod() {
    val enDict = loadDictionary("english_words.txt")
    val arDict = loadDictionary("arabic_words.txt")
    val target = SandboxInputTarget()
    val controller =
      GlideKeyController(
        dictionaryProvider = { if (it == KeyboardLanguage.ARABIC) arDict else enDict },
        inputTarget = target,
      )
    val settings = KeyboardSettings()
    val layout = KeyLayoutCoords.appleQwertyNormalized()

    val helloPath = simulateSwipePath("hello", layout)
    val committed = controller.onGestureComplete(helloPath, layout, settings)
    assertEquals("Hello", committed)
    assertEquals("Hello", target.state.value.text)

    controller.onBackspaceTap(settings)
    assertEquals("", target.state.value.text)

    controller.onCharacterTap("h", settings)
    controller.onCharacterTap("i", settings)
    controller.onSpaceTap(settings, nowMs = 1000L)
    controller.onSpaceTap(settings, nowMs = 1150L)
    assertEquals("Hi. ", target.state.value.text)

    controller.onSpaceTrackpadMove(-2)
    assertEquals(2, target.state.value.selection)

    controller.syncLanguage(KeyboardLanguage.ARABIC, settings)
    assertEquals(KeyboardLanguage.ARABIC, controller.uiState.value.language)
    assertFalse(controller.uiState.value.language.hasShiftCase)
  }

  @Test
  fun controllerSwitchesToNumberPadAndTracksDynamicImeAction() {
    val enDict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(enDict, target)
    val settings = KeyboardSettings()

    controller.configureForEditor(
      isNumeric = true,
      actionType = ImeActionType.DONE,
      settings = settings,
    )
    assertEquals(KeyboardLayer.NUMBER_PAD, controller.uiState.value.layer)
    assertEquals(ImeActionType.DONE, controller.uiState.value.imeActionType)
    assertTrue(controller.uiState.value.isNumericField)

    controller.onCharacterTap("4", settings)
    controller.onCharacterTap("2", settings)
    assertEquals("42", target.state.value.text)

    controller.configureForEditor(
      isNumeric = false,
      actionType = ImeActionType.SEARCH,
      settings = settings,
    )
    assertEquals(KeyboardLayer.QWERTY, controller.uiState.value.layer)
    assertEquals(ImeActionType.SEARCH, controller.uiState.value.imeActionType)
    assertFalse(controller.uiState.value.isNumericField)
  }

  @Test
  fun themeEngineResolvesAutoLightDarkAndExplicitToggle() {
    val autoLight = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.IOS_LIGHT_ID,
      appearanceMode = ThemeAppearanceMode.AUTO,
    ).resolveActiveTheme(systemDark = false)
    assertEquals(KeyboardThemePresets.IOS_LIGHT_ID, autoLight.id)

    val pinnedDark = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.IOS_DARK_ID,
      appearanceMode = ThemeAppearanceMode.DARK,
    ).resolveActiveTheme(systemDark = false)
    assertEquals(KeyboardThemePresets.IOS_DARK_ID, pinnedDark.id)
    assertTrue(pinnedDark.isDark)

    val pinnedLight = KeyboardSettings(
      selectedThemeId = KeyboardThemePresets.IOS_LIGHT_ID,
      appearanceMode = ThemeAppearanceMode.LIGHT,
    ).resolveActiveTheme(systemDark = true)
    assertEquals(KeyboardThemePresets.IOS_LIGHT_ID, pinnedLight.id)
    assertFalse(pinnedLight.isDark)
  }

  @Test
  fun backspaceDeletesHighlightedSelectionInsteadOfPreviousChars() {
    val enDict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    target.commitText("hello world test")
    val controller = GlideKeyController(enDict, target)
    val settings = KeyboardSettings()

    // Select "world " (indices 6..12)
    target.selectRange(6, 12)
    assertTrue(target.hasSelection())

    controller.onBackspaceTap(settings)
    assertEquals("hello test", target.state.value.text)
    assertEquals(6, target.state.value.selection)
    assertFalse(target.hasSelection())

    // Subsequent backspace now deletes a single character before the cursor
    controller.onBackspaceTap(settings)
    assertEquals("hellotest", target.state.value.text)
    assertEquals(5, target.state.value.selection)
  }

  @Test
  fun materialYouThemeResolvesDynamicPaletteAndFallbacks() {
    val lightFallback =
      KeyboardSettings(
        selectedThemeId = KeyboardThemePresets.MATERIAL_YOU_ID,
        appearanceMode = ThemeAppearanceMode.LIGHT,
      ).resolveActiveTheme(systemDark = true, dynamicPalette = null)
    assertEquals(KeyboardThemePresets.MATERIAL_YOU_ID, lightFallback.id)
    assertFalse(lightFallback.isDark)

    val darkFallback =
      KeyboardSettings(
        selectedThemeId = KeyboardThemePresets.MATERIAL_YOU_ID,
        appearanceMode = ThemeAppearanceMode.DARK,
      ).resolveActiveTheme(systemDark = false, dynamicPalette = null)
    assertEquals(KeyboardThemePresets.MATERIAL_YOU_ID, darkFallback.id)
    assertTrue(darkFallback.isDark)

    val customPalette =
      com.example.keyboard.theme.DynamicKeyboardPalette(
        isDark = true,
        primary = 0xFFD0BCFFL,
        onPrimary = 0xFF381E72L,
        primaryContainer = 0xFF4F378BL,
        onPrimaryContainer = 0xFFEADDFFL,
        secondaryContainer = 0xFF4A4458L,
        onSecondaryContainer = 0xFFE8DEF8L,
        surface = 0xFF141218L,
        onSurface = 0xFFE6E0E9L,
        surfaceVariant = 0xFF49454FL,
        onSurfaceVariant = 0xFFCAC4D0L,
        surfaceContainer = 0xFF211F26L,
        surfaceContainerHigh = 0xFF2B2930L,
      )
    val resolvedDynamic =
      KeyboardSettings(
        selectedThemeId = KeyboardThemePresets.MATERIAL_YOU_ID,
        appearanceMode = ThemeAppearanceMode.AUTO,
      ).resolveActiveTheme(systemDark = false, dynamicPalette = customPalette)
    assertEquals(KeyboardThemePresets.MATERIAL_YOU_ID, resolvedDynamic.id)
    assertTrue(resolvedDynamic.isDark)
    assertEquals(0xFFD0BCFFL, resolvedDynamic.accentColor)
    assertEquals(0xFF381E72L, resolvedDynamic.onAccentColor)
    assertEquals(0xFF4A4458L, resolvedDynamic.specialKeyColor)
  }

  @Test
  fun controllerInputSessionEndedCancelsActiveRepeatsAndResetsGestureState() {
    val enDict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(enDict, target)
    val settings = KeyboardSettings()
    val layout = KeyLayoutCoords.appleQwertyNormalized()

    assertTrue(controller.isInputActive)
    val initialToken = controller.gestureCancelToken.value

    controller.onGestureComplete(simulateSwipePath("hello", layout), layout, settings)
    assertTrue(controller.uiState.value.lastCommittedWasGesture)

    controller.onInputSessionEnded()
    assertFalse(controller.isInputActive)
    assertEquals(initialToken + 1, controller.gestureCancelToken.value)
    assertFalse(controller.uiState.value.lastCommittedWasGesture)
    assertEquals(0, controller.uiState.value.lastGestureWordLength)

    controller.configureForEditor(isNumeric = false, actionType = ImeActionType.DONE, settings = settings)
    assertTrue(controller.isInputActive)
    assertEquals(ImeActionType.DONE, controller.uiState.value.imeActionType)
  }

  @Test
  fun gboardSymbolsLayoutMatchesStandardOrder() {
    assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), GboardSymbolsLayout.page1Row1)
    assertEquals(listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"), GboardSymbolsLayout.page1Row2)
    assertEquals(listOf("*", "\"", "'", ":", ";", "!", "?"), GboardSymbolsLayout.page1Row3Latin)
    assertEquals(listOf("*", "\"", "'", ":", "؛", "!", "؟"), GboardSymbolsLayout.page1Row3Arabic)

    assertEquals(listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆"), GboardSymbolsLayout.page2Row1)
    assertEquals(listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\"), GboardSymbolsLayout.page2Row2)
    assertEquals(listOf("%", "©", "®", "™", "✓", "[", "]"), GboardSymbolsLayout.page2Row3)
  }

  @Test
  fun controllerEmojiAndLanguageSwitchCommitExpectedCharacters() {
    val enDict = loadDictionary("english_words.txt")
    val arDict = loadDictionary("arabic_words.txt")
    val target = SandboxInputTarget()
    val controller =
      GlideKeyController(
        dictionaryProvider = { if (it == KeyboardLanguage.ARABIC) arDict else enDict },
        inputTarget = target,
      )
    val settings = KeyboardSettings()

    controller.syncLanguage(KeyboardLanguage.ARABIC, settings)
    controller.onCharacterTap("م", settings)
    assertEquals("م", target.state.value.text)

    controller.syncLanguage(KeyboardLanguage.ENGLISH, settings)
    controller.onCharacterTap("q", settings)
    assertEquals("مq", target.state.value.text)

    controller.setLayer(KeyboardLayer.EMOJI)
    controller.onEmojiSelected("😀")
    assertEquals("مq😀", target.state.value.text)
  }

  @Test
  fun spaceSwipeSettingsDefaultTo200msHoldAndVisibleGlobe() {
    val defaults = KeyboardSettings()
    assertEquals(200, defaults.spaceCursorHoldDelayMs)
    assertFalse(defaults.hideGlobeWhenSpaceSwipe)
    assertTrue(SpaceSwipeAction.SWITCH_LANGUAGE.subtitle.contains("hold", ignoreCase = true))

    val configured =
      defaults.copy(
        spaceSwipeAction = SpaceSwipeAction.SWITCH_LANGUAGE,
        hideGlobeWhenSpaceSwipe = true,
        spaceCursorHoldDelayMs = 250,
      )
    assertEquals(SpaceSwipeAction.SWITCH_LANGUAGE, configured.spaceSwipeAction)
    assertTrue(configured.hideGlobeWhenSpaceSwipe)
    assertEquals(250, configured.spaceCursorHoldDelayMs)
  }

  @Test
  fun suggestionBarColorMatchesKeyboardBackgroundAcrossThemes() {
    for (preset in KeyboardThemePresets.presets) {
      assertEquals(preset.backgroundColor, preset.suggestionBarBg)
    }
    assertEquals(
      KeyboardThemePresets.materialYouFallbackLight.backgroundColor,
      KeyboardThemePresets.materialYouFallbackLight.suggestionBarBg,
    )
    assertEquals(
      KeyboardThemePresets.materialYouFallbackDark.backgroundColor,
      KeyboardThemePresets.materialYouFallbackDark.suggestionBarBg,
    )
  }

  @Test
  fun minimalSpaceBarAndLanguageBadgesMatchExpectedLetters() {
    assertEquals("EN", KeyboardLanguage.ENGLISH.shortBadge)
    assertEquals("ع", KeyboardLanguage.ARABIC.shortBadge)
    assertEquals("FR", KeyboardLanguage.FRENCH.shortBadge)
    assertEquals("ES", KeyboardLanguage.SPANISH.shortBadge)
    assertEquals("DE", KeyboardLanguage.GERMAN.shortBadge)

    val defaults = KeyboardSettings()
    assertFalse(defaults.minimalSpaceBar)
    assertTrue(defaults.copy(minimalSpaceBar = true).minimalSpaceBar)
    assertEquals(0f, defaults.sideMarginDp, 0.001f)
    assertEquals(12f, defaults.copy(sideMarginDp = 12f).sideMarginDp, 0.001f)
    assertEquals(5f, defaults.keyPaddingDp, 0.001f)
    assertEquals(8f, defaults.copy(keyPaddingDp = 8f).keyPaddingDp, 0.001f)
    assertEquals(1.0f, defaults.keyboardHeightScale, 0.001f)
    assertEquals(1.2f, defaults.copy(keyboardHeightScale = 1.2f).keyboardHeightScale, 0.001f)
    assertFalse(defaults.useWallpaperBackground)
    assertEquals(null, defaults.wallpaperImagePath)
    assertEquals(24f, defaults.wallpaperBlurRadiusDp, 0.001f)
    assertEquals(0.20f, defaults.wallpaperDimAmount, 0.001f)
    val configuredWp = defaults.copy(useWallpaperBackground = true, wallpaperBlurRadiusDp = 30f, wallpaperDimAmount = 0.35f)
    assertTrue(configuredWp.useWallpaperBackground)
    assertEquals(30f, configuredWp.wallpaperBlurRadiusDp, 0.001f)
    assertEquals(0.35f, configuredWp.wallpaperDimAmount, 0.001f)
  }

  @Test
  fun soundClickSynthesisIsShortAndSoftAndTypographySettingsHaveExpectedDefaults() {
    val std = KeyClickWavSynth.generateStandardClickPcm()
    val mod = KeyClickWavSynth.generateModifierClickPcm()

    // Short ~14-16ms buffers at 44.1kHz with soft capped peaks (non-noisy)
    assertEquals((KeyClickWavSynth.SAMPLE_RATE * 14) / 1000, std.size)
    assertEquals((KeyClickWavSynth.SAMPLE_RATE * 16) / 1000, mod.size)
    val maxStd = std.maxOf { kotlin.math.abs(it.toInt()) }
    val maxMod = mod.maxOf { kotlin.math.abs(it.toInt()) }
    assertTrue("Peak amplitude should be softly capped (< 16000), was $maxStd", maxStd in 1500..16000)
    assertTrue("Modifier peak should be softly capped (< 16000), was $maxMod", maxMod in 1500..16000)
    // Tail should decay nearly to silence by end of buffer
    assertTrue(kotlin.math.abs(std.last().toInt()) < 400)
    assertTrue(kotlin.math.abs(mod.last().toInt()) < 500)

    val defaults = KeyboardSettings()
    assertFalse(defaults.soundFeedbackEnabled)
    assertEquals(0.45f, defaults.soundFeedbackVolume, 0.001f)
    assertEquals(1.0f, defaults.characterSizeScale, 0.001f)
    assertEquals(KeyboardFontOption.IOS_CLEAN.id, defaults.keyboardFontId)
    assertEquals(null, defaults.customFontPath)
    assertEquals(null, defaults.customFontName)
  }
}
