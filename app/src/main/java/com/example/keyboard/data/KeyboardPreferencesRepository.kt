// Persists GlideKey Studio and IME preferences using Jetpack DataStore.
package com.example.keyboard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.keyboard.theme.AppLanguage
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.ToolbarItem
import com.example.keyboard.theme.TrailStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.glideKeyDataStore: DataStore<Preferences> by preferencesDataStore(name = "glidekey_settings")

class KeyboardPreferencesRepository(private val context: Context) {

  private object Keys {
    val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
    val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
    val ENABLED_LANGUAGES = stringPreferencesKey("enabled_languages")
    val ACTIVE_LANGUAGE = stringPreferencesKey("active_language")
    val CUSTOM_DARK_BASE = booleanPreferencesKey("custom_dark_base")
    val CUSTOM_BG_COLOR = longPreferencesKey("custom_bg_color")
    val CUSTOM_KEY_COLOR = longPreferencesKey("custom_key_color")
    val CUSTOM_SPECIAL_KEY_COLOR = longPreferencesKey("custom_special_key_color")
    val CUSTOM_TEXT_COLOR = longPreferencesKey("custom_text_color")
    val CUSTOM_ACCENT_COLOR = longPreferencesKey("custom_accent_color")
    val KEY_CORNER_RADIUS = floatPreferencesKey("key_corner_radius")
    val SHOW_KEY_SHADOWS = booleanPreferencesKey("show_key_shadows")
    val SHOW_KEY_BORDERS = booleanPreferencesKey("show_key_borders")
    val GESTURE_TYPING_ENABLED = booleanPreferencesKey("gesture_typing_enabled")
    val GESTURE_TRAIL_STYLE = stringPreferencesKey("gesture_trail_style")
    val GESTURE_TRAIL_WIDTH = floatPreferencesKey("gesture_trail_width")
    val KEY_POPUP_ENABLED = booleanPreferencesKey("key_popup_enabled")
    val KEY_POPUP_ANIMATION = stringPreferencesKey("key_popup_animation")
    val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    val AUTO_CAPITALIZE = booleanPreferencesKey("auto_capitalize")
    val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
    val SHOW_NUMBER_ROW = booleanPreferencesKey("show_number_row")
    val SHOW_SUGGESTION_STRIP = booleanPreferencesKey("show_suggestion_strip")
    val KEYBOARD_TRANSPARENCY = floatPreferencesKey("keyboard_transparency")
    val FROSTED_BLUR_ENABLED = booleanPreferencesKey("frosted_blur_enabled")
    val SPACE_SWIPE_ACTION = stringPreferencesKey("space_swipe_action")
    val GLOBE_KEY_ACTION = stringPreferencesKey("globe_key_action")
    val HIDE_GLOBE_WHEN_SPACE_SWIPE = booleanPreferencesKey("hide_globe_when_space_swipe")
    val SPACE_CURSOR_HOLD_DELAY_MS = intPreferencesKey("space_cursor_hold_delay_ms")
    val MINIMAL_SPACE_BAR = booleanPreferencesKey("minimal_space_bar")
    val SIDE_MARGIN_DP = floatPreferencesKey("side_margin_dp")
    val SOUND_FEEDBACK_ENABLED = booleanPreferencesKey("sound_feedback_enabled")
    val SOUND_FEEDBACK_VOLUME = floatPreferencesKey("sound_feedback_volume")
    val CHARACTER_SIZE_SCALE = floatPreferencesKey("character_size_scale")
    val KEYBOARD_FONT_ID = stringPreferencesKey("keyboard_font_id")
    val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
    val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
    val KEY_PADDING_DP = floatPreferencesKey("key_padding_dp")
    val ROW_SPACING_DP = floatPreferencesKey("row_spacing_dp")
    val BOTTOM_MARGIN_DP = floatPreferencesKey("bottom_margin_dp")
    val KEYBOARD_HEIGHT_SCALE = floatPreferencesKey("keyboard_height_scale")
    val USE_WALLPAPER_BACKGROUND = booleanPreferencesKey("use_wallpaper_background")
    val WALLPAPER_IMAGE_PATH = stringPreferencesKey("wallpaper_image_path")
    val WALLPAPER_BLUR_RADIUS_DP = floatPreferencesKey("wallpaper_blur_radius_dp")
    val WALLPAPER_DIM_AMOUNT = floatPreferencesKey("wallpaper_dim_amount")
    val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
    val CLIPBOARD_ENABLED = booleanPreferencesKey("clipboard_enabled")
    val SHOW_QUICK_PASTE = booleanPreferencesKey("show_quick_paste")
    val SHOW_VOICE_TYPING_KEY = booleanPreferencesKey("show_voice_typing_key")
    val SHOW_EMOJI_KEY = booleanPreferencesKey("show_emoji_key")
    val SHOW_CONTEXTUAL_EMOJI_SUGGESTIONS = booleanPreferencesKey("show_contextual_emoji_suggestions")
    val EMOJI_SUGGESTION_MIN_CHARS = intPreferencesKey("emoji_suggestion_min_chars")
    val KEYBOARD_TOP_CURVE_ENABLED = booleanPreferencesKey("keyboard_top_curve_enabled")
    val ARABIC_TASHKEEL_KEY_ENABLED = booleanPreferencesKey("arabic_tashkeel_key_enabled")
    val ONE_HANDED_MODE = stringPreferencesKey("one_handed_mode")
    val ONE_HANDED_WIDTH_FRACTION = floatPreferencesKey("one_handed_width_fraction")
    val ONE_HANDED_HEIGHT_SCALE = floatPreferencesKey("one_handed_height_scale")
    val ONE_HANDED_VERTICAL_OFFSET_DP = floatPreferencesKey("one_handed_vertical_offset_dp")
    val FLOATING_OFFSET_X_FRACTION = floatPreferencesKey("floating_offset_x_fraction")
    val FLOATING_OFFSET_Y_DP = floatPreferencesKey("floating_offset_y_dp")
    val TRANSLATE_SOURCE_LANG = stringPreferencesKey("translate_source_lang")
    val TRANSLATE_TARGET_LANG = stringPreferencesKey("translate_target_lang")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val TOOLBAR_ITEM_ORDER = stringPreferencesKey("toolbar_item_order")
  }

  val settingsFlow: Flow<KeyboardSettings> =
    context.glideKeyDataStore.data.map { prefs ->
      val enabledLangs =
        prefs[Keys.ENABLED_LANGUAGES]
          ?.split(",")
          ?.map { it.trim() }
          ?.filter { it.isNotEmpty() }
          ?.ifEmpty { listOf("en", "ar") }
          ?: listOf("en", "ar")
      val activeLang = prefs[Keys.ACTIVE_LANGUAGE]?.takeIf { it in enabledLangs } ?: enabledLangs.first()

      KeyboardSettings(
        selectedThemeId = prefs[Keys.SELECTED_THEME_ID] ?: KeyboardThemePresets.IOS_LIGHT_ID,
        appearanceMode =
          prefs[Keys.APPEARANCE_MODE]?.let { runCatching { ThemeAppearanceMode.valueOf(it) }.getOrNull() }
            ?: ThemeAppearanceMode.AUTO,
        enabledLanguageCodes = enabledLangs,
        activeLanguageCode = activeLang,
        customUseDarkBase = prefs[Keys.CUSTOM_DARK_BASE] ?: false,
        customBackgroundColor = prefs[Keys.CUSTOM_BG_COLOR] ?: 0xFFE5EAF2,
        customKeyColor = prefs[Keys.CUSTOM_KEY_COLOR] ?: 0xFFFFFFFF,
        customSpecialKeyColor = prefs[Keys.CUSTOM_SPECIAL_KEY_COLOR] ?: 0xFFC5CEE0,
        customTextColor = prefs[Keys.CUSTOM_TEXT_COLOR] ?: 0xFF111827,
        customAccentColor = prefs[Keys.CUSTOM_ACCENT_COLOR] ?: 0xFF007AFF,
        keyCornerRadiusDp = prefs[Keys.KEY_CORNER_RADIUS] ?: 8.5f,
        showKeyShadows = prefs[Keys.SHOW_KEY_SHADOWS] ?: true,
        showKeyBorders = prefs[Keys.SHOW_KEY_BORDERS] ?: false,
        gestureTypingEnabled = prefs[Keys.GESTURE_TYPING_ENABLED] ?: true,
        gestureTrailStyle =
          prefs[Keys.GESTURE_TRAIL_STYLE]?.let { runCatching { TrailStyle.valueOf(it) }.getOrNull() }
            ?: TrailStyle.CLASSIC_RIBBON,
        gestureTrailWidthDp = prefs[Keys.GESTURE_TRAIL_WIDTH] ?: 8f,
        keyPopupEnabled = prefs[Keys.KEY_POPUP_ENABLED] ?: true,
        keyPopupAnimation =
          prefs[Keys.KEY_POPUP_ANIMATION]?.let { runCatching { KeyPopupAnimation.valueOf(it) }.getOrNull() }
            ?: KeyPopupAnimation.SPRING_BOUNCE,
        hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
        autoCapitalizeEnabled = prefs[Keys.AUTO_CAPITALIZE] ?: true,
        doubleSpacePeriodEnabled = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
        showNumberRow = prefs[Keys.SHOW_NUMBER_ROW] ?: false,
        showSuggestionStrip = prefs[Keys.SHOW_SUGGESTION_STRIP] ?: true,
        keyboardTransparency = (prefs[Keys.KEYBOARD_TRANSPARENCY] ?: 0f).coerceIn(0f, 0.7f),
        frostedBlurEnabled = prefs[Keys.FROSTED_BLUR_ENABLED] ?: true,
        spaceSwipeAction =
          prefs[Keys.SPACE_SWIPE_ACTION]?.let { runCatching { SpaceSwipeAction.valueOf(it) }.getOrNull() }
            ?: SpaceSwipeAction.CURSOR_CONTROL,
        globeKeyAction =
          prefs[Keys.GLOBE_KEY_ACTION]?.let { runCatching { GlobeKeyAction.valueOf(it) }.getOrNull() }
            ?: GlobeKeyAction.SWITCH_LANGUAGE,
        hideGlobeWhenSpaceSwipe = prefs[Keys.HIDE_GLOBE_WHEN_SPACE_SWIPE] ?: false,
        spaceCursorHoldDelayMs = (prefs[Keys.SPACE_CURSOR_HOLD_DELAY_MS] ?: 200).coerceIn(100, 500),
        minimalSpaceBar = prefs[Keys.MINIMAL_SPACE_BAR] ?: false,
        sideMarginDp = (prefs[Keys.SIDE_MARGIN_DP] ?: 0f).coerceIn(0f, 24f),
        soundFeedbackEnabled = prefs[Keys.SOUND_FEEDBACK_ENABLED] ?: false,
        soundFeedbackVolume = (prefs[Keys.SOUND_FEEDBACK_VOLUME] ?: 0.45f).coerceIn(0.1f, 1f),
        characterSizeScale = (prefs[Keys.CHARACTER_SIZE_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
        keyboardFontId = prefs[Keys.KEYBOARD_FONT_ID] ?: KeyboardFontOption.IOS_CLEAN.id,
        customFontPath = prefs[Keys.CUSTOM_FONT_PATH],
        customFontName = prefs[Keys.CUSTOM_FONT_NAME],
        keyPaddingDp = (prefs[Keys.KEY_PADDING_DP] ?: 6f).coerceIn(2f, 12f),
        rowSpacingDp = (prefs[Keys.ROW_SPACING_DP] ?: 10f).coerceIn(3f, 16f),
        bottomMarginDp = (prefs[Keys.BOTTOM_MARGIN_DP] ?: 8f).coerceIn(0f, 28f),
        keyboardHeightScale = (prefs[Keys.KEYBOARD_HEIGHT_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
        useWallpaperBackground = prefs[Keys.USE_WALLPAPER_BACKGROUND] ?: false,
        wallpaperImagePath = prefs[Keys.WALLPAPER_IMAGE_PATH],
        wallpaperBlurRadiusDp = (prefs[Keys.WALLPAPER_BLUR_RADIUS_DP] ?: 24f).coerceIn(8f, 50f),
        wallpaperDimAmount = (prefs[Keys.WALLPAPER_DIM_AMOUNT] ?: 0.20f).coerceIn(0f, 0.70f),
        recentEmojis =
          prefs[Keys.RECENT_EMOJIS]
            ?.split("\u001F")
            ?.filter { it.isNotEmpty() }
            ?: emptyList(),
        clipboardEnabled = prefs[Keys.CLIPBOARD_ENABLED] ?: true,
        showQuickPasteSuggestion = prefs[Keys.SHOW_QUICK_PASTE] ?: true,
        showVoiceTypingKey = prefs[Keys.SHOW_VOICE_TYPING_KEY] ?: true,
        showEmojiKey = prefs[Keys.SHOW_EMOJI_KEY] ?: true,
        showContextualEmojiSuggestions = prefs[Keys.SHOW_CONTEXTUAL_EMOJI_SUGGESTIONS] ?: true,
        emojiSuggestionMinChars = (prefs[Keys.EMOJI_SUGGESTION_MIN_CHARS] ?: 3).coerceIn(3, 6),
        keyboardTopCurveEnabled = prefs[Keys.KEYBOARD_TOP_CURVE_ENABLED] ?: false,
        arabicTashkeelKeyEnabled = prefs[Keys.ARABIC_TASHKEEL_KEY_ENABLED] ?: true,
        oneHandedMode =
          prefs[Keys.ONE_HANDED_MODE]?.let { runCatching { OneHandedMode.valueOf(it) }.getOrNull() }
            ?: OneHandedMode.OFF,
        oneHandedWidthFraction =
          (prefs[Keys.ONE_HANDED_WIDTH_FRACTION] ?: KeyboardSettings.DEFAULT_ONE_HANDED_WIDTH)
            .coerceIn(KeyboardSettings.ONE_HANDED_WIDTH_MIN, KeyboardSettings.ONE_HANDED_WIDTH_MAX),
        oneHandedHeightScale =
          (prefs[Keys.ONE_HANDED_HEIGHT_SCALE] ?: KeyboardSettings.DEFAULT_ONE_HANDED_HEIGHT_SCALE)
            .coerceIn(KeyboardSettings.ONE_HANDED_HEIGHT_MIN, KeyboardSettings.ONE_HANDED_HEIGHT_MAX),
        oneHandedVerticalOffsetDp =
          (prefs[Keys.ONE_HANDED_VERTICAL_OFFSET_DP] ?: KeyboardSettings.DEFAULT_ONE_HANDED_VERTICAL_OFFSET_DP)
            .coerceIn(0f, KeyboardSettings.ONE_HANDED_VERTICAL_OFFSET_MAX_DP),
        floatingOffsetXFraction =
          (prefs[Keys.FLOATING_OFFSET_X_FRACTION] ?: KeyboardSettings.DEFAULT_FLOATING_X)
            .coerceIn(0f, 1f),
        floatingOffsetYDp =
          (prefs[Keys.FLOATING_OFFSET_Y_DP] ?: KeyboardSettings.DEFAULT_FLOATING_Y_DP)
            .coerceIn(0f, KeyboardSettings.FLOATING_OFFSET_Y_MAX_DP),
        translateSourceLangCode = prefs[Keys.TRANSLATE_SOURCE_LANG] ?: "en",
        translateTargetLangCode = prefs[Keys.TRANSLATE_TARGET_LANG] ?: "ar",
        appLanguageCode = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]).code,
        toolbarItemOrder = ToolbarItem.parseOrder(prefs[Keys.TOOLBAR_ITEM_ORDER]),
      )
    }

  suspend fun selectTheme(themeId: String) {
    context.glideKeyDataStore.edit { prefs ->
      prefs[Keys.SELECTED_THEME_ID] = themeId
      when (themeId) {
        KeyboardThemePresets.IOS_LIGHT_ID -> prefs[Keys.APPEARANCE_MODE] = ThemeAppearanceMode.LIGHT.name
        KeyboardThemePresets.IOS_DARK_ID -> prefs[Keys.APPEARANCE_MODE] = ThemeAppearanceMode.DARK.name
      }
    }
  }

  suspend fun toggleLightDark(currentlyDark: Boolean) {
    context.glideKeyDataStore.edit { prefs ->
      val nextDark = !currentlyDark
      prefs[Keys.APPEARANCE_MODE] =
        if (nextDark) ThemeAppearanceMode.DARK.name else ThemeAppearanceMode.LIGHT.name
      val currentTheme = prefs[Keys.SELECTED_THEME_ID] ?: KeyboardThemePresets.IOS_LIGHT_ID
      when (currentTheme) {
        KeyboardThemePresets.MATERIAL_YOU_ID -> Unit
        KeyboardThemePresets.CUSTOM_ID -> {
          prefs[Keys.CUSTOM_DARK_BASE] = nextDark
          if (nextDark) {
            prefs[Keys.CUSTOM_BG_COLOR] = 0xFF1C1C1EL
            prefs[Keys.CUSTOM_KEY_COLOR] = 0xFF3A3A3CL
            prefs[Keys.CUSTOM_SPECIAL_KEY_COLOR] = 0xFF2C2C2EL
            prefs[Keys.CUSTOM_TEXT_COLOR] = 0xFFFFFFFFL
          } else {
            prefs[Keys.CUSTOM_BG_COLOR] = 0xFFE5EAF2L
            prefs[Keys.CUSTOM_KEY_COLOR] = 0xFFFFFFFFL
            prefs[Keys.CUSTOM_SPECIAL_KEY_COLOR] = 0xFFC5CEE0L
            prefs[Keys.CUSTOM_TEXT_COLOR] = 0xFF111827L
          }
        }
        else -> {
          prefs[Keys.SELECTED_THEME_ID] =
            if (nextDark) KeyboardThemePresets.IOS_DARK_ID else KeyboardThemePresets.IOS_LIGHT_ID
        }
      }
    }
  }

  suspend fun setAppearanceMode(mode: ThemeAppearanceMode) {
    context.glideKeyDataStore.edit { it[Keys.APPEARANCE_MODE] = mode.name }
  }

  suspend fun setActiveLanguage(code: String) {
    context.glideKeyDataStore.edit { prefs ->
      val current =
        prefs[Keys.ENABLED_LANGUAGES]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
          ?: listOf("en", "ar")
      if (code !in current) {
        prefs[Keys.ENABLED_LANGUAGES] = (current + code).joinToString(",")
      }
      prefs[Keys.ACTIVE_LANGUAGE] = code
    }
  }

  suspend fun toggleLanguageEnabled(code: String) {
    context.glideKeyDataStore.edit { prefs ->
      val current =
        prefs[Keys.ENABLED_LANGUAGES]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
          ?.toMutableList()
          ?: mutableListOf("en", "ar")

      if (code in current) {
        if (current.size > 1) {
          current.remove(code)
        }
      } else {
        current.add(code)
      }
      prefs[Keys.ENABLED_LANGUAGES] = current.joinToString(",")
      val active = prefs[Keys.ACTIVE_LANGUAGE] ?: current.first()
      if (active !in current) {
        prefs[Keys.ACTIVE_LANGUAGE] = current.first()
      }
    }
  }

  suspend fun updateCustomPalette(
    useDarkBase: Boolean,
    backgroundColor: Long,
    keyColor: Long,
    specialKeyColor: Long,
    textColor: Long,
    accentColor: Long,
  ) {
    context.glideKeyDataStore.edit {
      it[Keys.SELECTED_THEME_ID] = KeyboardThemePresets.CUSTOM_ID
      it[Keys.CUSTOM_DARK_BASE] = useDarkBase
      it[Keys.CUSTOM_BG_COLOR] = backgroundColor
      it[Keys.CUSTOM_KEY_COLOR] = keyColor
      it[Keys.CUSTOM_SPECIAL_KEY_COLOR] = specialKeyColor
      it[Keys.CUSTOM_TEXT_COLOR] = textColor
      it[Keys.CUSTOM_ACCENT_COLOR] = accentColor
    }
  }

  suspend fun updateKeyStyling(cornerRadiusDp: Float, showShadows: Boolean, showBorders: Boolean) {
    context.glideKeyDataStore.edit {
      it[Keys.KEY_CORNER_RADIUS] = cornerRadiusDp
      it[Keys.SHOW_KEY_SHADOWS] = showShadows
      it[Keys.SHOW_KEY_BORDERS] = showBorders
    }
  }

  suspend fun setGestureTypingEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.GESTURE_TYPING_ENABLED] = enabled }
  }

  suspend fun setGestureTrailStyle(style: TrailStyle) {
    context.glideKeyDataStore.edit { it[Keys.GESTURE_TRAIL_STYLE] = style.name }
  }

  suspend fun setGestureTrailWidth(widthDp: Float) {
    context.glideKeyDataStore.edit { it[Keys.GESTURE_TRAIL_WIDTH] = widthDp }
  }

  suspend fun setKeyPopupEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.KEY_POPUP_ENABLED] = enabled }
  }

  suspend fun setKeyPopupAnimation(animation: KeyPopupAnimation) {
    context.glideKeyDataStore.edit { it[Keys.KEY_POPUP_ANIMATION] = animation.name }
  }

  suspend fun setHapticFeedback(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
  }

  suspend fun setAutoCapitalize(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.AUTO_CAPITALIZE] = enabled }
  }

  suspend fun setDoubleSpacePeriod(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.DOUBLE_SPACE_PERIOD] = enabled }
  }

  suspend fun setShowNumberRow(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_NUMBER_ROW] = enabled }
  }

  suspend fun setShowSuggestionStrip(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_SUGGESTION_STRIP] = enabled }
  }

  suspend fun setKeyboardTransparency(transparency: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.KEYBOARD_TRANSPARENCY] = transparency.coerceIn(0f, 0.7f)
    }
  }

  suspend fun setFrostedBlurEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.FROSTED_BLUR_ENABLED] = enabled }
  }

  suspend fun setSpaceSwipeAction(action: SpaceSwipeAction) {
    context.glideKeyDataStore.edit { it[Keys.SPACE_SWIPE_ACTION] = action.name }
  }

  suspend fun setGlobeKeyAction(action: GlobeKeyAction) {
    context.glideKeyDataStore.edit { it[Keys.GLOBE_KEY_ACTION] = action.name }
  }

  suspend fun setHideGlobeWhenSpaceSwipe(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.HIDE_GLOBE_WHEN_SPACE_SWIPE] = enabled }
  }

  suspend fun setSpaceCursorHoldDelayMs(delayMs: Int) {
    context.glideKeyDataStore.edit {
      it[Keys.SPACE_CURSOR_HOLD_DELAY_MS] = delayMs.coerceIn(100, 500)
    }
  }

  suspend fun setMinimalSpaceBar(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.MINIMAL_SPACE_BAR] = enabled }
  }

  suspend fun setSideMarginDp(marginDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.SIDE_MARGIN_DP] = marginDp.coerceIn(0f, 24f)
    }
  }

  suspend fun setSoundFeedbackEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SOUND_FEEDBACK_ENABLED] = enabled }
  }

  suspend fun setSoundFeedbackVolume(volume: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.SOUND_FEEDBACK_VOLUME] = volume.coerceIn(0.1f, 1f)
    }
  }

  suspend fun setCharacterSizeScale(scale: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.CHARACTER_SIZE_SCALE] = scale.coerceIn(0.75f, 1.35f)
    }
  }

  suspend fun setKeyboardFontId(fontId: String) {
    context.glideKeyDataStore.edit { it[Keys.KEYBOARD_FONT_ID] = fontId }
  }

  suspend fun setCustomFontFile(path: String, displayName: String) {
    context.glideKeyDataStore.edit {
      it[Keys.CUSTOM_FONT_PATH] = path
      it[Keys.CUSTOM_FONT_NAME] = displayName
      it[Keys.KEYBOARD_FONT_ID] = KeyboardFontOption.CUSTOM_FILE_ID
    }
  }

  suspend fun setKeyPaddingDp(paddingDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.KEY_PADDING_DP] = paddingDp.coerceIn(2f, 12f)
    }
  }

  suspend fun setRowSpacingDp(spacingDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.ROW_SPACING_DP] = spacingDp.coerceIn(3f, 16f)
    }
  }

  suspend fun setBottomMarginDp(marginDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.BOTTOM_MARGIN_DP] = marginDp.coerceIn(0f, 28f)
    }
  }

  suspend fun setKeyboardHeightScale(scale: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.KEYBOARD_HEIGHT_SCALE] = scale.coerceIn(0.75f, 1.35f)
    }
  }

  suspend fun setUseWallpaperBackground(enabled: Boolean) {
    context.glideKeyDataStore.edit {
      it[Keys.USE_WALLPAPER_BACKGROUND] = enabled
    }
  }

  suspend fun setWallpaperImagePath(path: String?) {
    context.glideKeyDataStore.edit {
      if (path != null) {
        it[Keys.WALLPAPER_IMAGE_PATH] = path
      } else {
        it.remove(Keys.WALLPAPER_IMAGE_PATH)
      }
    }
  }

  suspend fun setWallpaperBlurRadiusDp(radiusDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.WALLPAPER_BLUR_RADIUS_DP] = radiusDp.coerceIn(8f, 50f)
    }
  }

  suspend fun setWallpaperDimAmount(dim: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.WALLPAPER_DIM_AMOUNT] = dim.coerceIn(0f, 0.70f)
    }
  }

  suspend fun recordRecentEmoji(emoji: String) {
    if (emoji.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      val current =
        prefs[Keys.RECENT_EMOJIS]
          ?.split("\u001F")
          ?.filter { it.isNotEmpty() && it != emoji }
          .orEmpty()
      val updated = (listOf(emoji) + current).take(35)
      prefs[Keys.RECENT_EMOJIS] = updated.joinToString("\u001F")
    }
  }

  suspend fun setClipboardEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.CLIPBOARD_ENABLED] = enabled }
  }

  suspend fun setShowQuickPasteSuggestion(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_QUICK_PASTE] = enabled }
  }

  suspend fun setShowVoiceTypingKey(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_VOICE_TYPING_KEY] = enabled }
  }

  suspend fun setShowEmojiKey(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_EMOJI_KEY] = enabled }
  }

  suspend fun setShowContextualEmojiSuggestions(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.SHOW_CONTEXTUAL_EMOJI_SUGGESTIONS] = enabled }
  }

  suspend fun setEmojiSuggestionMinChars(minChars: Int) {
    context.glideKeyDataStore.edit {
      it[Keys.EMOJI_SUGGESTION_MIN_CHARS] = minChars.coerceIn(3, 6)
    }
  }

  suspend fun setKeyboardTopCurveEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.KEYBOARD_TOP_CURVE_ENABLED] = enabled }
  }

  suspend fun setArabicTashkeelKeyEnabled(enabled: Boolean) {
    context.glideKeyDataStore.edit { it[Keys.ARABIC_TASHKEEL_KEY_ENABLED] = enabled }
  }

  suspend fun setOneHandedMode(mode: OneHandedMode) {
    context.glideKeyDataStore.edit { it[Keys.ONE_HANDED_MODE] = mode.name }
  }

  suspend fun setOneHandedWidthFraction(fraction: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.ONE_HANDED_WIDTH_FRACTION] =
        fraction.coerceIn(KeyboardSettings.ONE_HANDED_WIDTH_MIN, KeyboardSettings.ONE_HANDED_WIDTH_MAX)
    }
  }

  suspend fun setOneHandedHeightScale(scale: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.ONE_HANDED_HEIGHT_SCALE] =
        scale.coerceIn(KeyboardSettings.ONE_HANDED_HEIGHT_MIN, KeyboardSettings.ONE_HANDED_HEIGHT_MAX)
    }
  }

  suspend fun setOneHandedVerticalOffsetDp(offsetDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.ONE_HANDED_VERTICAL_OFFSET_DP] =
        offsetDp.coerceIn(0f, KeyboardSettings.ONE_HANDED_VERTICAL_OFFSET_MAX_DP)
    }
  }

  suspend fun setFloatingPosition(xFraction: Float, yDp: Float) {
    context.glideKeyDataStore.edit {
      it[Keys.FLOATING_OFFSET_X_FRACTION] = xFraction.coerceIn(0f, 1f)
      it[Keys.FLOATING_OFFSET_Y_DP] = yDp.coerceIn(0f, KeyboardSettings.FLOATING_OFFSET_Y_MAX_DP)
    }
  }

  suspend fun setTranslateLanguages(sourceCode: String, targetCode: String) {
    context.glideKeyDataStore.edit {
      it[Keys.TRANSLATE_SOURCE_LANG] = sourceCode
      it[Keys.TRANSLATE_TARGET_LANG] = targetCode
    }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.glideKeyDataStore.edit {
      it[Keys.APP_LANGUAGE] = language.code
    }
  }

  suspend fun setToolbarItemOrder(order: List<ToolbarItem>) {
    context.glideKeyDataStore.edit {
      it[Keys.TOOLBAR_ITEM_ORDER] = ToolbarItem.serializeOrder(order)
    }
  }
}
