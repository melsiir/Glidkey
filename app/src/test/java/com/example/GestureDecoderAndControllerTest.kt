package com.example

import com.example.keyboard.audio.KeyClickWavSynth
import com.example.keyboard.engine.ContextualEmojiSuggester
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
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.ui.ARABIC_TASHKEEL_OPTIONS
import com.example.keyboard.ui.GboardSymbolsLayout
import com.example.keyboard.ui.TASHKEEL_DEFAULT_CHAR
import com.example.keyboard.ui.TASHKEEL_KEY_LABEL
import com.example.keyboard.ui.computeAccentSelectorMetrics
import com.example.keyboard.ui.computeAccentSelectorPivotX
import com.example.keyboard.ui.computeBottomControlWeights
import com.example.keyboard.ui.computeIosBottomRowGeometry
import com.example.keyboard.ui.computeLeftClusterWeights
import com.example.keyboard.ui.resolveAccentSelectionIndex
import com.example.keyboard.ui.resolveLetterAlternates
import com.example.keyboard.ui.resolveSymbolAlternates
import com.example.keyboard.ui.shouldCancelHoldForMovement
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
    assertEquals(6f, defaults.keyPaddingDp, 0.001f)
    assertEquals(8f, defaults.copy(keyPaddingDp = 8f).keyPaddingDp, 0.001f)
    assertEquals(8.5f, defaults.keyCornerRadiusDp, 0.001f)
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

  @Test
  fun fastBackspaceRepeatDeletesCharactersWordsAndEmojisCleanly() {
    val dict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dict, target)
    val settings = KeyboardSettings()

    // 1. Atomic emoji & multi-char delete without splitting surrogate pairs
    target.commitText("Hi 😀👍🏻")
    controller.onBackspaceRepeatStart(settings)
    assertEquals("Hi 😀", target.state.value.text) // deletes 👍🏻 atomically
    controller.onBackspaceRepeatStep(deleteWholeWord = false)
    assertEquals("Hi ", target.state.value.text) // deletes 😀 atomically

    // 2. Accelerated whole-word deletion during prolonged hold
    target.clearText()
    target.commitText("hello world keyboard")
    controller.onBackspaceRepeatStart(settings)
    assertEquals("hello world keyboar", target.state.value.text)
    controller.onBackspaceRepeatStep(deleteWholeWord = true)
    assertEquals("hello world ", target.state.value.text)
    controller.onBackspaceRepeatStep(deleteWholeWord = true)
    assertEquals("hello ", target.state.value.text)
    controller.onBackspaceRepeatEnd(settings)
    assertEquals(com.example.keyboard.engine.ShiftState.OFF, controller.uiState.value.shiftState)
  }

  @Test
  fun systemEmojiCatalogDiscoversEmojisFlagsAndSearchesByName() {
    val catalog = com.example.keyboard.engine.SystemEmojiCatalog.getOrBuildBlocking()
    assertTrue("Expected dynamically discovered catalog to load", catalog.isLoaded)
    assertTrue(
      "Expected hundreds of system emojis discovered dynamically, got ${catalog.allEntries.size}",
      catalog.allEntries.size > 300,
    )

    val fireMatches = com.example.keyboard.engine.SystemEmojiCatalog.search("fire", catalog)
    assertTrue("Expected 🔥 in 'fire' search results", fireMatches.any { it.emoji == "🔥" })

    val flags = catalog.byCategory[com.example.keyboard.engine.EmojiCategory.FLAGS].orEmpty()
    assertTrue("Expected dynamic ISO flags", flags.size > 150)

    val saMatches = com.example.keyboard.engine.SystemEmojiCatalog.search("saudi", catalog)
    assertTrue("Expected Saudi flag in search results", saMatches.any { it.emoji == "🇸🇦" })

    val suMatches = com.example.keyboard.engine.SystemEmojiCatalog.search("su", catalog)
    assertTrue("Expected Sudan flag in 'su' search results, got ${suMatches.take(10).map { it.emoji }}", suMatches.any { it.emoji == "🇸🇩" })

    val smileys = catalog.byCategory[com.example.keyboard.engine.EmojiCategory.SMILEYS].orEmpty()
    val grinningIdx = smileys.indexOfFirst { it.emoji == "😀" }
    val heartIdx = smileys.indexOfFirst { it.emoji == "❤️" || it.emoji == "❤" }
    if (grinningIdx >= 0 && heartIdx >= 0) {
      assertTrue(
        "Expected smiling faces before hearts in Smileys category (😀=$grinningIdx, ❤️=$heartIdx)",
        grinningIdx < heartIdx,
      )
    }
  }

  @Test
  fun clipboardLogicPinsDeduplicatesAndPreservesPinnedOnClear() {
    val initial = emptyList<com.example.keyboard.data.ClipboardSnippet>()
    val step1 = com.example.keyboard.data.ClipboardHistoryLogic.recordText(initial, "first clip", 100L)
    val step2 = com.example.keyboard.data.ClipboardHistoryLogic.recordText(step1, "email@example.com", 200L, pinByDefault = true)
    val step3 = com.example.keyboard.data.ClipboardHistoryLogic.recordText(step2, "third clip", 300L)

    // Pinned snippet should sort first even when newer unpinned items are added
    assertEquals("email@example.com", step3.first().text)
    assertTrue(step3.first().isPinned)
    assertEquals(3, step3.size)

    // Re-copying a pinned snippet preserves its pinned state and updates timestamp without duplicating
    val step4 = com.example.keyboard.data.ClipboardHistoryLogic.recordText(step3, "email@example.com", 400L)
    assertEquals(3, step4.size)
    assertTrue(step4.first { it.text == "email@example.com" }.isPinned)

    // Clearing unpinned removes only non-pinned entries
    val cleared = com.example.keyboard.data.ClipboardHistoryLogic.clearUnpinned(step4)
    assertEquals(1, cleared.size)
    assertEquals("email@example.com", cleared.single().text)
  }

  @Test
  fun clipboardLogicExpiresUnpinnedAfter5MinutesAndMasksSensitivePasswords() {
    val startMs = 1_000_000L
    val list1 =
      com.example.keyboard.data.ClipboardHistoryLogic.recordText(
        current = emptyList(),
        text = "MySecretPass123",
        nowMs = startMs,
        pinByDefault = true, // sensitive items must not be pinned
        isSensitive = true,
      )
    val sensitiveEntry = list1.single()
    assertTrue(sensitiveEntry.isSensitive)
    assertFalse(sensitiveEntry.isPinned)
    assertTrue(sensitiveEntry.displayText().all { it == '•' })
    assertFalse(sensitiveEntry.displayText().contains("MySecretPass123"))

    val list2 =
      com.example.keyboard.data.ClipboardHistoryLogic.recordText(
        current = list1,
        text = "Permanent Address",
        nowMs = startMs + 1000L,
        pinByDefault = true,
      )
    val list3 =
      com.example.keyboard.data.ClipboardHistoryLogic.recordText(
        current = list2,
        text = "Regular unpinned note",
        nowMs = startMs + 2000L,
        pinByDefault = false,
      )

    // Before 5 minutes, all 3 exist
    val beforeExpiry =
      com.example.keyboard.data.ClipboardHistoryLogic.pruneExpired(
        items = list3,
        nowMs = startMs + com.example.keyboard.data.ClipboardHistoryLogic.PASSWORD_TTL_MS - 1000L,
      )
    assertEquals(3, beforeExpiry.size)

    // After 5 minutes, ONLY unpinned sensitive password item expires; regular unpinned note & pinned item stay!
    val afterExpiry =
      com.example.keyboard.data.ClipboardHistoryLogic.pruneExpired(
        items = list3,
        nowMs = startMs + com.example.keyboard.data.ClipboardHistoryLogic.PASSWORD_TTL_MS + 1L,
      )
    assertEquals(2, afterExpiry.size)
    assertTrue("Pinned item must remain", afterExpiry.any { it.text == "Permanent Address" })
    assertTrue("Regular unpinned item must remain", afterExpiry.any { it.text == "Regular unpinned note" })
    assertFalse("Sensitive password must expire", afterExpiry.any { it.text == "MySecretPass123" })
  }

  @Test
  fun backspaceWordTapDeletesWholeWordsCleanly() {
    val dict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    target.commitText("hello world typing")
    val controller = GlideKeyController(dict, target)
    val settings = KeyboardSettings()

    controller.onBackspaceWordTap(settings)
    assertEquals("hello world ", target.state.value.text)
    controller.onBackspaceWordTap(settings)
    assertEquals("hello ", target.state.value.text)
    controller.onBackspaceWordTap(settings)
    assertEquals("", target.state.value.text)
  }

  @Test
  fun controllerCommitsClipboardWithSmartSpacingAndTracksWordPrefix() {
    val dict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dict, target)
    val settings = KeyboardSettings()

    controller.onCharacterTap("t", settings)
    assertTrue(controller.uiState.value.hasActiveWordPrefix)
    controller.onSpaceTap(settings)
    assertFalse(controller.uiState.value.hasActiveWordPrefix)

    controller.onClipboardSnippetSelected("hello!", settings)
    assertEquals("T hello!", target.state.value.text)
    assertFalse(controller.uiState.value.hasActiveWordPrefix)
  }

  @Test
  fun keyboardMarginAndSuggestionBarVoiceDefaultsAreConsistent() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.showVoiceTypingKey)
    assertEquals(6f, defaults.keyPaddingDp, 0.01f)
    assertEquals(10f, defaults.rowSpacingDp, 0.01f)
    assertEquals(0f, defaults.sideMarginDp, 0.01f)
    assertEquals(8f, defaults.bottomMarginDp, 0.01f)
    assertEquals(8.5f, defaults.keyCornerRadiusDp, 0.01f)
    assertEquals(OneHandedMode.OFF, defaults.oneHandedMode)
    assertEquals(0.78f, defaults.oneHandedWidthFraction, 0.005f)

    val customized =
      defaults.copy(
        showVoiceTypingKey = false,
        keyPaddingDp = 7f,
        rowSpacingDp = 10f,
        sideMarginDp = 12f,
        bottomMarginDp = 14f,
        oneHandedMode = OneHandedMode.LEFT,
        oneHandedWidthFraction = 0.72f,
      )
    assertFalse(customized.showVoiceTypingKey)
    assertEquals(7f, customized.keyPaddingDp, 0.01f)
    assertEquals(10f, customized.rowSpacingDp, 0.01f)
    assertEquals(12f, customized.sideMarginDp, 0.01f)
    assertEquals(14f, customized.bottomMarginDp, 0.01f)
    assertEquals(OneHandedMode.LEFT, customized.oneHandedMode)
    assertEquals(0.72f, customized.oneHandedWidthFraction, 0.005f)
  }

  @Test
  fun contextualEmojiSuggesterMatchesWordsPrefixesArabicAndRecentBoost() {
    val happyEmojis =
      ContextualEmojiSuggester.suggest(
        activeToken = "happy",
        previousWord = "",
        topWordSuggestion = null,
        recentEmojis = listOf("😄"),
      )
    assertTrue("Expected happy emojis to include 😊 and 😄", happyEmojis.containsAll(listOf("😄", "😊")))
    assertEquals("Recent emoji 😄 should be prioritized", "😄", happyEmojis.first())

    val prefixMatch =
      ContextualEmojiSuggester.suggest(
        activeToken = "birt",
        previousWord = "",
        topWordSuggestion = "birthday",
      )
    assertTrue("Expected birthday prefix to suggest 🎂", prefixMatch.contains("🎂"))

    val arabicMatch =
      ContextualEmojiSuggester.suggest(
        activeToken = "صباح",
        previousWord = "",
        topWordSuggestion = null,
      )
    assertTrue("Expected Arabic morning word to suggest ☀️", arabicMatch.contains("☀️"))

    val afterSpace =
      ContextualEmojiSuggester.suggest(
        activeToken = "",
        previousWord = "fire",
        topWordSuggestion = null,
      )
    assertEquals(listOf("🔥"), afterSpace)

    val stopword =
      ContextualEmojiSuggester.suggest(
        activeToken = "the",
        previousWord = "",
        topWordSuggestion = null,
      )
    assertTrue("Stopwords should not clutter prediction bar with emojis", stopword.isEmpty())
  }

  @Test
  fun controllerContextualEmojisUpdateAndInsertCleanly() {
    val dict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dict, target)
    val settings = KeyboardSettings(showContextualEmojiSuggestions = true)

    "happy".forEach { ch ->
      controller.onCharacterTap(ch.toString(), settings)
    }
    assertTrue(controller.uiState.value.contextualEmojis.contains("😊"))

    controller.onContextualEmojiSelected("😊", settings)
    assertEquals("Happy 😊", target.state.value.text)

    // Selecting a second emoji immediately after an emoji stacks directly without an extra space
    controller.onContextualEmojiSelected("🎉", settings)
    assertEquals("Happy 😊🎉", target.state.value.text)

    // Disabled contextual emoji setting suppresses suggestions
    val disabledSettings = settings.copy(showContextualEmojiSuggestions = false)
    controller.onCharacterTap(" ", disabledSettings)
    "love".forEach { ch ->
      controller.onCharacterTap(ch.toString(), disabledSettings)
    }
    assertTrue(controller.uiState.value.contextualEmojis.isEmpty())
  }

  @Test
  fun floatingOneHandedSettingsDefaultsAndCustomization() {
    val defaults = KeyboardSettings()
    assertTrue(defaults.showContextualEmojiSuggestions)
    assertEquals(0.5f, defaults.floatingOffsetXFraction, 0.005f)
    assertEquals(16f, defaults.floatingOffsetYDp, 0.01f)
    assertEquals(1.0f, defaults.oneHandedHeightScale, 0.005f)
    assertEquals(0f, defaults.oneHandedVerticalOffsetDp, 0.01f)

    val floating =
      defaults.copy(
        oneHandedMode = OneHandedMode.FLOATING,
        oneHandedWidthFraction = 0.74f,
        oneHandedHeightScale = 1.12f,
        oneHandedVerticalOffsetDp = 24f,
        floatingOffsetXFraction = 0.25f,
        floatingOffsetYDp = 64f,
        showContextualEmojiSuggestions = false,
      )
    assertEquals(OneHandedMode.FLOATING, floating.oneHandedMode)
    assertEquals(0.74f, floating.oneHandedWidthFraction, 0.005f)
    assertEquals(1.12f, floating.oneHandedHeightScale, 0.005f)
    assertEquals(24f, floating.oneHandedVerticalOffsetDp, 0.01f)
    assertEquals(0.25f, floating.floatingOffsetXFraction, 0.005f)
    assertEquals(64f, floating.floatingOffsetYDp, 0.01f)
    assertFalse(floating.showContextualEmojiSuggestions)
  }

  @Test
  fun anchoredResizeDeltaKeepsOppositeEdgesStableAcrossEdgesAndCorners() {
    val containerW = 1000f
    val baseH = 600f
    val density = 2f

    // Dragging TOP_LEFT corner outward (dx < 0, dy < 0) widens & heightens while preserving bottom/right anchor
    val topLeftGrow =
      com.example.keyboard.ui.computeAnchoredResizeDelta(
        edge = com.example.keyboard.ui.ResizeEdge.TOP_LEFT,
        dxPx = -100f,
        dyPx = -60f,
        currentWidthFraction = 0.78f,
        currentHeightScale = 1.0f,
        currentOffsetXFraction = 0.5f,
        currentOffsetYDp = 40f,
        containerWidthPx = containerW,
        baseHeightPx = baseH,
        densityPxPerDp = density,
        isFloating = true,
        maxOffsetYDp = 160f,
      )
    assertEquals(0.88f, topLeftGrow.widthFraction, 0.001f)
    assertEquals(1.10f, topLeftGrow.heightScale, 0.001f)
    // Top resize keeps bottom offset anchored at 40dp
    assertEquals(40f, topLeftGrow.offsetYDp, 0.01f)

    // Dragging BOTTOM_RIGHT corner downward & right widens & heightens while decreasing bottom offset to anchor top
    val bottomRightGrow =
      com.example.keyboard.ui.computeAnchoredResizeDelta(
        edge = com.example.keyboard.ui.ResizeEdge.BOTTOM_RIGHT,
        dxPx = 80f,
        dyPx = 60f,
        currentWidthFraction = 0.78f,
        currentHeightScale = 1.0f,
        currentOffsetXFraction = 0.5f,
        currentOffsetYDp = 50f,
        containerWidthPx = containerW,
        baseHeightPx = baseH,
        densityPxPerDp = density,
        isFloating = true,
        maxOffsetYDp = 160f,
      )
    assertEquals(0.86f, bottomRightGrow.widthFraction, 0.001f)
    assertEquals(1.10f, bottomRightGrow.heightScale, 0.001f)
    // 60px growth at density=2 -> 30dp lower bottom offset (50 - 30 = 20dp)
    assertEquals(20f, bottomRightGrow.offsetYDp, 0.01f)
  }

  @Test
  fun functionKeyIconsDrawablesAreDistinctAndResolved() {
    val drawableIds =
      listOf(
        R.drawable.ic_sf_chevron_forward,
        R.drawable.ic_sf_delete_backward,
        R.drawable.ic_sf_gearshape,
        R.drawable.ic_sf_gearshape_fill,
        R.drawable.ic_sf_globe,
        R.drawable.ic_sf_globe_fill,
        R.drawable.ic_sf_magnifyingglass,
        R.drawable.ic_sf_microphone,
        R.drawable.ic_sf_microphone_fill,
        R.drawable.ic_sf_shift,
        R.drawable.ic_sf_shift_fill,
        R.drawable.ic_sf_clipboard,
        R.drawable.ic_sf_clipboard_fill,
        R.drawable.ic_sf_xmark_circle,
        R.drawable.ic_sf_xmark_circle_fill,
        R.drawable.ic_keyboard_emoji_light,
        R.drawable.ic_keyboard_emoji_dark,
        R.drawable.ic_emoji_cat_1_recent,
        R.drawable.ic_emoji_cat_2_smileys,
        R.drawable.ic_emoji_cat_3_nature,
        R.drawable.ic_emoji_cat_4_food,
        R.drawable.ic_emoji_cat_5_activity,
        R.drawable.ic_emoji_cat_6_travel,
        R.drawable.ic_emoji_cat_7_objects,
        R.drawable.ic_emoji_cat_8_symbols,
        R.drawable.ic_emoji_cat_9_flags,
        R.drawable.ic_sf_arrow_4way,
        R.drawable.ic_sf_pin,
        R.drawable.ic_sf_pin_fill,
        R.drawable.ic_sf_pin_slash,
        R.drawable.ic_sf_pin_slash_fill,
        R.drawable.ic_sf_return,
        R.drawable.ic_sf_trash,
        R.drawable.ic_sf_trash_fill,
        R.drawable.ic_sf_keyboard,
        R.drawable.ic_sf_keyboard_fill,
        R.drawable.ic_sf_paintpalette,
        R.drawable.ic_sf_paintpalette_fill,
      )
    assertEquals(38, drawableIds.distinct().size)
    assertTrue(drawableIds.all { it != 0 })
  }

  @Test
  fun longPressAlternatesOmitHeldCharacterInLowerAndUpperCase() {
    val eLower = resolveLetterAlternates("e", uppercase = false)
    assertTrue(eLower.isNotEmpty())
    assertFalse("Lowercase 'e' must not appear in its alternates", eLower.contains("e"))
    assertFalse("Uppercase 'E' must not appear in lowercase alternates", eLower.contains("E"))
    assertTrue(eLower.contains("é"))

    val eUpper = resolveLetterAlternates("e", uppercase = true)
    assertTrue(eUpper.isNotEmpty())
    assertFalse("Uppercase 'E' must not appear in shifted alternates", eUpper.contains("E"))
    assertFalse("Lowercase 'e' must not appear in shifted alternates", eUpper.contains("e"))
    assertTrue(eUpper.contains("É"))

    val arabicAlef = resolveLetterAlternates("ا", uppercase = false)
    assertTrue(arabicAlef.isNotEmpty())
    assertFalse("Arabic alef 'ا' must be omitted from its alternates", arabicAlef.contains("ا"))
    assertTrue(arabicAlef.contains("أ"))

    val dollarAlts = resolveSymbolAlternates("$")
    assertTrue(dollarAlts.isNotEmpty())
    assertFalse("Symbol '$' must not repeat in symbol alternates", dollarAlts.contains("$"))
    assertTrue(dollarAlts.contains("€"))
  }

  @Test
  fun contextualEmojiSuggesterRespectsMinimumCharacterSetting() {
    // Default threshold = 3: 2-letter tokens ("hi", "ok") do not trigger
    assertTrue(
      ContextualEmojiSuggester.suggest(
        activeToken = "hi",
        minWordLength = 3,
      ).isEmpty()
    )
    assertTrue(
      ContextualEmojiSuggester.suggest(
        activeToken = "",
        previousWord = "ok",
        minWordLength = 3,
      ).isEmpty()
    )

    // 3-letter token / prefix triggers when threshold is 3, suppressed when threshold is 4
    val threeCharDefault = ContextualEmojiSuggester.suggest(activeToken = "hap", minWordLength = 3)
    assertTrue("Expected 'hap' prefix to trigger when minWordLength=3", threeCharDefault.isNotEmpty())

    val threeCharWithFourMin = ContextualEmojiSuggester.suggest(activeToken = "hap", minWordLength = 4)
    assertTrue("Expected 'hap' to be suppressed when minWordLength=4", threeCharWithFourMin.isEmpty())

    val fourCharWithFourMin = ContextualEmojiSuggester.suggest(activeToken = "happ", minWordLength = 4)
    assertTrue("Expected 'happ' to trigger when minWordLength=4", fourCharWithFourMin.isNotEmpty())

    // Verify GlideKeyController honors settings.emojiSuggestionMinChars
    val dict = loadDictionary("english_words.txt")
    val target = SandboxInputTarget()
    val controller = GlideKeyController(dict, target)
    val strictSettings = KeyboardSettings(showContextualEmojiSuggestions = true, emojiSuggestionMinChars = 4)
    "hey".forEach { controller.onCharacterTap(it.toString(), strictSettings) }
    assertTrue("3-letter word should not trigger emoji when minChars=4", controller.uiState.value.contextualEmojis.isEmpty())

    controller.onCharacterTap(" ", strictSettings)
    "love".forEach { controller.onCharacterTap(it.toString(), strictSettings) }
    assertTrue("4-letter word should trigger emoji when minChars=4", controller.uiState.value.contextualEmojis.contains("❤️"))
  }

  @Test
  fun bottomControlRowCapsSpacebarBetweenXAndNAndExpandsSideKeys() {
    val combinations =
      listOf(true, false).flatMap { punct ->
        listOf(true, false).flatMap { emoji ->
          listOf(true, false).map { globe -> Triple(punct, emoji, globe) }
        }
      }

    for ((punct, emoji, globe) in combinations) {
      val weights = computeBottomControlWeights(showPunctuation = punct, showEmoji = emoji, showGlobe = globe)
      val spaceFrac = weights.spaceFraction(showPunctuation = punct, showEmoji = emoji, showGlobe = globe)
      assertTrue(
        "Spacebar fraction $spaceFrac must remain capped <= 0.51f (x-to-n inclusive span) for ($punct, $emoji, $globe)",
        spaceFrac <= 0.51f,
      )

      val hasExtraItems = (emoji && globe) || (punct && emoji)
      if (hasExtraItems) {
        assertTrue(
          "Spacebar fraction $spaceFrac should shrink (< 0.45f) when extra items are present to give them room",
          spaceFrac < 0.45f && spaceFrac >= 0.35f,
        )
      } else {
        assertTrue(
          "Spacebar fraction $spaceFrac at maximum limit should comfortably cover x-to-n keys (>= 0.45f)",
          spaceFrac >= 0.45f,
        )
      }
    }

    val noExtras = computeBottomControlWeights(showPunctuation = false, showEmoji = false, showGlobe = false)
    assertTrue("Side keys expand to take remaining width when Emoji/Globe are omitted", noExtras.leftSwitch >= 2.4f && noExtras.enter >= 2.4f)
  }

  @Test
  fun topCurveDefaultAndGrayChevronThemeTintAreConsistent() {
    val defaults = KeyboardSettings()
    assertEquals(3, defaults.emojiSuggestionMinChars)
    assertFalse(defaults.keyboardTopCurveEnabled)

    val lightChevron = KeyboardThemePresets.iosLight.chevronTintArgb()
    val darkChevron = KeyboardThemePresets.iosDark.chevronTintArgb()
    assertTrue("Light chevron should be muted gray rather than raw text color", lightChevron != KeyboardThemePresets.iosLight.specialKeyTextColor)
    assertTrue("Dark chevron should be muted gray rather than raw text color", darkChevron != KeyboardThemePresets.iosDark.specialKeyTextColor)
  }

  @Test
  fun spacebarBoundsAlignPerfectWithXAndNKeysInRow3() {
    val screenWidths = listOf(320f, 360f, 390f, 412f, 600f, 800f)
    val keyGaps = listOf(4f, 5f, 6f, 8f)

    for (width in screenWidths) {
      for (gap in keyGaps) {
        // 1. At maximum limit (extraItemsCount = 0):
        val geomMax = computeIosBottomRowGeometry(totalWidthPx = width, keyGapPx = gap, isLatin = true, extraItemsCount = 0)
        assertTrue("geomMax must be flagged as at maximum limit", geomMax.isAtMaximumLimit)
        assertEquals("geomMax spaceWidth must equal maxSpaceWidth", geomMax.maxSpaceWidth, geomMax.spaceWidth, 0.001f)

        // Space left edge must align with left edge of 'x' in Row 3
        assertEquals(
          "Space left bound must align with 'x' key left edge for width=$width, gap=$gap",
          geomMax.xLeftInRow3,
          geomMax.spaceLeft,
          0.001f,
        )

        // Space right edge must align with right edge of 'n' in Row 3
        assertEquals(
          "Space right bound must align with 'n' key right edge for width=$width, gap=$gap",
          geomMax.nRightInRow3,
          geomMax.spaceRight,
          0.001f,
        )

        // Space width must exactly span the distance from 'x' to 'n'
        assertEquals(
          "Space width must match distance between 'x' left edge and 'n' right edge",
          geomMax.nRightInRow3 - geomMax.xLeftInRow3,
          geomMax.spaceWidth,
          0.001f,
        )

        // Entire row must sum to totalWidth
        val totalMax = geomMax.leftClusterWidth + gap + geomMax.spaceWidth + gap + geomMax.rightClusterWidth
        assertEquals(
          "Bottom row clusters and gaps at maximum limit must sum exactly to total screen width",
          width,
          totalMax,
          0.001f,
        )

        // 2. When more items are present (e.g. extraItemsCount = 1, such as both Emoji and Globe):
        val geomShrunk = computeIosBottomRowGeometry(totalWidthPx = width, keyGapPx = gap, isLatin = true, extraItemsCount = 1)
        assertFalse("geomShrunk must not be flagged at maximum limit", geomShrunk.isAtMaximumLimit)
        assertTrue("Spacebar must shrink when extra items are present", geomShrunk.spaceWidth < geomMax.spaceWidth)
        assertTrue("Left cluster must expand to accommodate extra item", geomShrunk.leftClusterWidth > geomMax.leftClusterWidth)

        val slotWidth = geomMax.unitKeyWidth + gap
        assertEquals(
          "Spacebar must shrink by exactly one key slot width to give consistent room",
          geomMax.spaceWidth - slotWidth,
          geomShrunk.spaceWidth,
          0.001f,
        )

        val totalShrunk = geomShrunk.leftClusterWidth + gap + geomShrunk.spaceWidth + gap + geomShrunk.rightClusterWidth
        assertEquals(
          "Bottom row clusters and gaps with shrunk spacebar must still sum exactly to screen width",
          width,
          totalShrunk,
          0.001f,
        )
      }
    }
  }

  @Test
  fun arabicBottomRowMatchesIosEnterProportionsAndIncludesTashkeelSupport() {
    val latinMax = computeIosBottomRowGeometry(totalWidthPx = 390f, keyGapPx = 5f, isLatin = true, extraItemsCount = 0)
    val arabicMax = computeIosBottomRowGeometry(totalWidthPx = 390f, keyGapPx = 5f, isLatin = false, extraItemsCount = 0)

    assertEquals(
      "Arabic right cluster must match iOS Latin proportions (~24.4%) instead of expanding to ~36%",
      latinMax.rightClusterWidth,
      arabicMax.rightClusterWidth,
      0.001f,
    )
    assertTrue(
      "Arabic right cluster fraction should be ~24.4% (< 26%)",
      arabicMax.rightClusterWidth / 390f < 0.26f,
    )

    // With Tashkeel active, Return expands by taking 0.85u from Spacebar (~22-24% width)
    val arabicBoosted =
      computeIosBottomRowGeometry(
        totalWidthPx = 390f,
        keyGapPx = 5f,
        isLatin = false,
        extraItemsCount = 0,
        extraRightWeightUnits = 0.85f,
      )
    assertTrue(
      "Arabic right cluster with Tashkeel + enlarged Enter should expand from ${arabicMax.rightClusterWidth} to ${arabicBoosted.rightClusterWidth}",
      arabicBoosted.rightClusterWidth > arabicMax.rightClusterWidth + 20f,
    )
    assertEquals(
      "Enlarged Arabic right cluster + shrunk Spacebar must still sum exactly to row width",
      390f,
      arabicBoosted.leftClusterWidth + 5f + arabicBoosted.spaceWidth + 5f + arabicBoosted.rightClusterWidth,
      0.001f,
    )

    // With both Emoji and Globe on left + Tashkeel enabled on right
    val arabicFullBar = computeBottomControlWeights(showPunctuation = false, showEmoji = true, showGlobe = true, showTashkeel = true)
    assertEquals(1.00f, arabicFullBar.tashkeel, 0.001f)
    assertEquals(2.30f, arabicFullBar.enter, 0.001f)
    val fullBarSpaceFrac = arabicFullBar.spaceFraction(showPunctuation = false, showEmoji = true, showGlobe = true, showTashkeel = true)
    assertTrue("Spacebar shrinks cleanly (< 0.36f) with Tashkeel + enlarged Enter + Emoji + Globe, got $fullBarSpaceFrac", fullBarSpaceFrac in 0.28f..0.36f)

    // Arabic bar with Tashkeel enabled and one left extra key shifts 0.85u from Spacebar to Enter (~42% Spacebar)
    val arabicEmojiTashkeel = computeBottomControlWeights(showPunctuation = false, showEmoji = true, showGlobe = false, showTashkeel = true)
    val emojiTashkeelFrac = arabicEmojiTashkeel.spaceFraction(showPunctuation = false, showEmoji = true, showGlobe = false, showTashkeel = true)
    assertTrue("Arabic space fraction with Tashkeel + enlarged Enter should be in 0.38..0.46, got $emojiTashkeelFrac", emojiTashkeelFrac in 0.38f..0.46f)

    // Settings default and Tashkeel option list validation
    assertTrue("arabicTashkeelKeyEnabled must default to true", KeyboardSettings().arabicTashkeelKeyEnabled)
    assertEquals("\u064B", TASHKEEL_DEFAULT_CHAR)
    assertEquals("\u25CC\u064B", TASHKEEL_KEY_LABEL)
    assertEquals(8, ARABIC_TASHKEEL_OPTIONS.size)
    assertEquals(TASHKEEL_DEFAULT_CHAR, ARABIC_TASHKEEL_OPTIONS.last().diacritic)
    assertEquals(TASHKEEL_KEY_LABEL, ARABIC_TASHKEEL_OPTIONS.last().displayLabel)
    assertEquals(8, ARABIC_TASHKEEL_OPTIONS.map { it.diacritic }.distinct().size)

    // Narrow / one-handed container clamps the 8-item Tashkeel bar inside bounds
    val narrowContainer = 260f
    val metrics =
      computeAccentSelectorMetrics(
        optionCount = ARABIC_TASHKEEL_OPTIONS.size,
        keyCenterX = 210f,
        containerWidthPx = narrowContainer,
        desiredCellPx = 38f,
        barPaddingPx = 8f,
      )
    assertTrue("Accent bar must stay within container left margin", metrics.barLeftPx >= 6f)
    assertTrue(
      "Accent bar must stay within container right margin (${metrics.barLeftPx + metrics.barWidthPx} vs $narrowContainer)",
      metrics.barLeftPx + metrics.barWidthPx <= narrowContainer - 5.9f,
    )
    assertTrue("Desired cell width scales down proportionally in narrow mode", metrics.cellWidthPx < 38f)
  }

  @Test
  fun movementCancelsAccentHoldAndPopupTransitionsFromHeldKeyUpward() {
    // 1. Small natural thumb jitter within the same key must keep long-press alive
    assertFalse(
      "Micro jitter inside same key must not cancel long-press",
      shouldCancelHoldForMovement(
        startX = 100f,
        startY = 80f,
        currX = 104f,
        currY = 83f,
        startKeyId = "e",
        hoveredKeyId = "e",
        cancelRadiusPx = 24f,
        crossKeyRadiusPx = 16f,
      ),
    )

    // 2. Swiping past cancelRadiusPx OR crossing onto a neighboring key must cancel long-press immediately
    assertTrue(
      "Swiping away from key must cancel accent hold even before hold delay elapses",
      shouldCancelHoldForMovement(
        startX = 100f,
        startY = 80f,
        currX = 132f,
        currY = 84f,
        startKeyId = "e",
        hoveredKeyId = "r",
        cancelRadiusPx = 24f,
        crossKeyRadiusPx = 16f,
      ),
    )
    assertTrue(
      "Crossing onto adjacent key past crossKeyRadiusPx must cancel accent hold",
      shouldCancelHoldForMovement(
        startX = 100f,
        startY = 80f,
        currX = 119f,
        currY = 82f,
        startKeyId = "e",
        hoveredKeyId = "r",
        cancelRadiusPx = 24f,
        crossKeyRadiusPx = 16f,
      ),
    )

    // 3. Upward accent popup transform pivot aligns directly with left, center, and right key positions
    val leftMetrics = computeAccentSelectorMetrics(5, keyCenterX = 24f, containerWidthPx = 390f, desiredCellPx = 38f, barPaddingPx = 8f)
    val leftPivot = computeAccentSelectorPivotX(keyCenterX = 24f, barLeftPx = leftMetrics.barLeftPx, barWidthPx = leftMetrics.barWidthPx)
    assertTrue("Left-edge key popup must pivot near left bottom of bar (was $leftPivot)", leftPivot <= 0.20f)

    val centerMetrics = computeAccentSelectorMetrics(5, keyCenterX = 195f, containerWidthPx = 390f, desiredCellPx = 38f, barPaddingPx = 8f)
    val centerPivot = computeAccentSelectorPivotX(keyCenterX = 195f, barLeftPx = centerMetrics.barLeftPx, barWidthPx = centerMetrics.barWidthPx)
    assertEquals(0.5f, centerPivot, 0.01f)

    val rightMetrics = computeAccentSelectorMetrics(5, keyCenterX = 366f, containerWidthPx = 390f, desiredCellPx = 38f, barPaddingPx = 8f)
    val rightPivot = computeAccentSelectorPivotX(keyCenterX = 366f, barLeftPx = rightMetrics.barLeftPx, barWidthPx = rightMetrics.barWidthPx)
    assertTrue("Right-edge key popup must pivot near right bottom of bar (was $rightPivot)", rightPivot >= 0.80f)

    // 4. Initial selection sits right above the held key so highlight matches the key's X position
    val centerIdx =
      resolveAccentSelectionIndex(
        pointerX = 195f,
        optionCount = 5,
        keyCenterX = 195f,
        containerWidthPx = 390f,
        desiredCellPx = 38f,
        barPaddingPx = 8f,
      )
    assertEquals(2, centerIdx)
  }

  @Test
  fun leftClusterGivesEmojiGenerousWidthWhilePreservingSpacebarXToNBounds() {
    // 2 items on left (123 + Emoji): total weight stays 2.38u so Spacebar aligns x-to-n,
    // while Emoji gets 1.18u (nearly equal to 123 at 1.20u).
    val twoItem = computeLeftClusterWeights(showPunctuation = false, showEmoji = true, showGlobe = false)
    assertEquals(2.38f, twoItem.switchWeight + twoItem.emojiWeight, 0.001f)
    assertTrue("Emoji key should be roomy (>= 1.15u), was ${twoItem.emojiWeight}", twoItem.emojiWeight >= 1.15f)
    assertTrue("Switch and Emoji weights should be balanced like iOS", kotlin.math.abs(twoItem.switchWeight - twoItem.emojiWeight) <= 0.05f)

    // 3 items on left (123 + Emoji + Globe): total weight sums cleanly to 3.38u
    val threeItem = computeLeftClusterWeights(showPunctuation = false, showEmoji = true, showGlobe = true)
    assertEquals(3.38f, threeItem.switchWeight + threeItem.emojiWeight + threeItem.globeWeight, 0.001f)
    assertTrue("Emoji key remains wide (>= 1.10u) when Globe is also shown", threeItem.emojiWeight >= 1.10f)
  }
}

