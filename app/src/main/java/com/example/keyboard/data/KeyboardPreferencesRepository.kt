package com.example.keyboard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.TrailStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glideKeyDataStore: DataStore<Preferences> by preferencesDataStore(name = "glidekey_settings")

class KeyboardPreferencesRepository(private val context: Context) {

  private object Keys {
    val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
    val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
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
  }

  val settingsFlow: Flow<KeyboardSettings> =
    context.glideKeyDataStore.data.map { prefs ->
      KeyboardSettings(
        selectedThemeId = prefs[Keys.SELECTED_THEME_ID] ?: KeyboardThemePresets.IOS_LIGHT_ID,
        appearanceMode =
          prefs[Keys.APPEARANCE_MODE]?.let { runCatching { ThemeAppearanceMode.valueOf(it) }.getOrNull() }
            ?: ThemeAppearanceMode.AUTO,
        customUseDarkBase = prefs[Keys.CUSTOM_DARK_BASE] ?: false,
        customBackgroundColor = prefs[Keys.CUSTOM_BG_COLOR] ?: 0xFFE5EAF2,
        customKeyColor = prefs[Keys.CUSTOM_KEY_COLOR] ?: 0xFFFFFFFF,
        customSpecialKeyColor = prefs[Keys.CUSTOM_SPECIAL_KEY_COLOR] ?: 0xFFC5CEE0,
        customTextColor = prefs[Keys.CUSTOM_TEXT_COLOR] ?: 0xFF111827,
        customAccentColor = prefs[Keys.CUSTOM_ACCENT_COLOR] ?: 0xFF007AFF,
        keyCornerRadiusDp = prefs[Keys.KEY_CORNER_RADIUS] ?: 6.5f,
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
      )
    }

  suspend fun selectTheme(themeId: String) {
    context.glideKeyDataStore.edit { it[Keys.SELECTED_THEME_ID] = themeId }
  }

  suspend fun setAppearanceMode(mode: ThemeAppearanceMode) {
    context.glideKeyDataStore.edit { it[Keys.APPEARANCE_MODE] = mode.name }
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
}
