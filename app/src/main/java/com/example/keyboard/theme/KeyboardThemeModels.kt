// Defines keyboard theme specs, appearance enums, app language options, and persisted settings models.
package com.example.keyboard.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class AppLanguage(val code: String, val tag: String?) {
  SYSTEM("system", null),
  ENGLISH("en", "en"),
  ARABIC("ar", "ar");

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code == code } ?: SYSTEM
  }
}

enum class ThemeAppearanceMode(val label: String) {
  AUTO("Auto (System)"),
  LIGHT("Always Light"),
  DARK("Always Dark"),
}

enum class SpaceSwipeAction(val label: String, val subtitle: String) {
  CURSOR_CONTROL("Cursor Control", "Slide on spacebar to move cursor"),
  SWITCH_LANGUAGE("Switch Language", "Quick swipe switches language; hold & slide moves cursor"),
  SWITCH_KEYBOARD("Switch Keyboard", "Swipe spacebar to change system keyboard"),
}

enum class GlobeKeyAction(val label: String, val subtitle: String) {
  SWITCH_LANGUAGE("Switch Language", "Tap globe to switch language (hold for picker)"),
  SWITCH_KEYBOARD("Switch Keyboard", "Tap globe to switch system keyboard"),
}

enum class TrailStyle(val label: String, val subtitle: String) {
  CLASSIC_RIBBON("Silk Ribbon", "Smooth tapered Apple-style glide path"),
  NEON_GLOW("Neon Glow", "Luminous multi-pass glowing stroke"),
  SPARK_DOTS("Pulse Dots", "Dynamic floating trail particles"),
}

enum class KeyPopupAnimation(val label: String) {
  SPRING_BOUNCE("Spring Bounce"),
  CRISP_SNAP("Crisp Snap"),
  SUBTLE_SCALE("Subtle Fade"),
  NONE("Instant"),
}

enum class OneHandedMode(val label: String) {
  OFF("Full Width"),
  LEFT("Left"),
  RIGHT("Right"),
  FLOATING("Floating"),
}

enum class ToolbarItem(val id: String) {
  CLIPBOARD("clipboard"),
  EMOJI("emoji"),
  GLOBE("globe"),
  VOICE("voice"),
  ONE_HANDED("one_handed"),
  SETTINGS("settings");

  companion object {
    val DEFAULT_ORDER: List<ToolbarItem> = entries.toList()

    fun parseOrder(raw: String?): List<ToolbarItem> {
      if (raw.isNullOrBlank()) return DEFAULT_ORDER
      val parsed =
        raw.split(",")
          .mapNotNull { token -> entries.firstOrNull { it.id == token.trim() } }
          .distinct()
      return parsed + DEFAULT_ORDER.filter { it !in parsed }
    }

    fun serializeOrder(order: List<ToolbarItem>): String {
      val normalized = order.distinct() + DEFAULT_ORDER.filter { it !in order }
      return normalized.joinToString(",") { it.id }
    }
  }
}

data class DynamicKeyboardPalette(
  val isDark: Boolean,
  val primary: Long,
  val onPrimary: Long,
  val primaryContainer: Long,
  val onPrimaryContainer: Long,
  val secondaryContainer: Long,
  val onSecondaryContainer: Long,
  val surface: Long,
  val onSurface: Long,
  val surfaceVariant: Long,
  val onSurfaceVariant: Long,
  val surfaceContainer: Long,
  val surfaceContainerHigh: Long,
)

data class KeyboardThemeSpec(
  val id: String,
  val name: String,
  val subtitle: String,
  val isDark: Boolean,
  val backgroundColor: Long,
  val backgroundSecondaryColor: Long,
  val keyColor: Long,
  val keyPressedColor: Long,
  val keyTextColor: Long,
  val keyShadowColor: Long,
  val specialKeyColor: Long,
  val specialKeyPressedColor: Long,
  val specialKeyTextColor: Long,
  val accentColor: Long,
  val onAccentColor: Long = 0xFFFFFFFFL,
  val suggestionBarBg: Long,
  val suggestionTextColor: Long,
  val suggestionHighlightColor: Long,
  val popupBgColor: Long,
  val popupTextColor: Long,
  val keyCornerRadiusDp: Float = 8.5f,
  val showKeyShadow: Boolean = true,
  val showKeyBorder: Boolean = false,
  val keyBorderColor: Long = 0x22FFFFFF,
) {
  /** Subtle iOS-style muted gray tint for secondary strip chevrons across light/dark/custom themes. */
  fun chevronTintArgb(): Long {
    val base = Color(specialKeyTextColor)
    val neutralGray = Color(0xFF8E8E93L)
    val ratio = if (isDark) 0.62f else 0.72f
    val r = (base.red * (1f - ratio) + neutralGray.red * ratio).coerceIn(0f, 1f)
    val g = (base.green * (1f - ratio) + neutralGray.green * ratio).coerceIn(0f, 1f)
    val b = (base.blue * (1f - ratio) + neutralGray.blue * ratio).coerceIn(0f, 1f)
    val ri = (r * 255).toInt() and 0xFF
    val gi = (g * 255).toInt() and 0xFF
    val bi = (b * 255).toInt() and 0xFF
    return (0xFF000000L or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong())
  }
}

data class KeyboardSettings(
  val selectedThemeId: String = KeyboardThemePresets.IOS_LIGHT_ID,
  val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.AUTO,
  val enabledLanguageCodes: List<String> = listOf("en", "ar"),
  val activeLanguageCode: String = "en",
  val customUseDarkBase: Boolean = false,
  val customBackgroundColor: Long = 0xFFE5EAF2,
  val customKeyColor: Long = 0xFFFFFFFF,
  val customSpecialKeyColor: Long = 0xFFC5CEE0,
  val customTextColor: Long = 0xFF111827,
  val customAccentColor: Long = 0xFF007AFF,
  val keyCornerRadiusDp: Float = 8.5f,
  val showKeyShadows: Boolean = true,
  val showKeyBorders: Boolean = false,
  val gestureTypingEnabled: Boolean = true,
  val gestureTrailStyle: TrailStyle = TrailStyle.CLASSIC_RIBBON,
  val gestureTrailWidthDp: Float = 8f,
  val keyPopupEnabled: Boolean = true,
  val keyPopupAnimation: KeyPopupAnimation = KeyPopupAnimation.SPRING_BOUNCE,
  val hapticFeedbackEnabled: Boolean = true,
  val autoCapitalizeEnabled: Boolean = true,
  val doubleSpacePeriodEnabled: Boolean = true,
  val showNumberRow: Boolean = false,
  val showSuggestionStrip: Boolean = true,
  val keyboardTransparency: Float = 0f,
  val frostedBlurEnabled: Boolean = true,
  val spaceSwipeAction: SpaceSwipeAction = SpaceSwipeAction.CURSOR_CONTROL,
  val globeKeyAction: GlobeKeyAction = GlobeKeyAction.SWITCH_LANGUAGE,
  val hideGlobeWhenSpaceSwipe: Boolean = false,
  val spaceCursorHoldDelayMs: Int = 200,
  val minimalSpaceBar: Boolean = false,
  val sideMarginDp: Float = 0f,
  val soundFeedbackEnabled: Boolean = false,
  val soundFeedbackVolume: Float = 0.45f,
  val characterSizeScale: Float = 1.0f,
  val keyboardFontId: String = KeyboardFontOption.IOS_CLEAN.id,
  val customFontPath: String? = null,
  val customFontName: String? = null,
  val keyPaddingDp: Float = 6f,
  val rowSpacingDp: Float = 10f,
  val bottomMarginDp: Float = 8f,
  val keyboardHeightScale: Float = 1.0f,
  val useWallpaperBackground: Boolean = false,
  val wallpaperImagePath: String? = null,
  val wallpaperBlurRadiusDp: Float = 24f,
  val wallpaperDimAmount: Float = 0.20f,
  val recentEmojis: List<String> = emptyList(),
  val clipboardEnabled: Boolean = true,
  val showQuickPasteSuggestion: Boolean = true,
  val showVoiceTypingKey: Boolean = true,
  val showEmojiKey: Boolean = true,
  val showContextualEmojiSuggestions: Boolean = true,
  val emojiSuggestionMinChars: Int = 3,
  val keyboardTopCurveEnabled: Boolean = false,
  val arabicTashkeelKeyEnabled: Boolean = true,
  val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
  val oneHandedWidthFraction: Float = DEFAULT_ONE_HANDED_WIDTH,
  val oneHandedHeightScale: Float = DEFAULT_ONE_HANDED_HEIGHT_SCALE,
  val oneHandedVerticalOffsetDp: Float = DEFAULT_ONE_HANDED_VERTICAL_OFFSET_DP,
  val floatingOffsetXFraction: Float = DEFAULT_FLOATING_X,
  val floatingOffsetYDp: Float = DEFAULT_FLOATING_Y_DP,
  val translateSourceLangCode: String = "en",
  val translateTargetLangCode: String = "ar",
  val appLanguageCode: String = AppLanguage.SYSTEM.code,
  val toolbarItemOrder: List<ToolbarItem> = ToolbarItem.DEFAULT_ORDER,
) {
  companion object {
    const val ONE_HANDED_WIDTH_MIN = 0.62f
    const val ONE_HANDED_WIDTH_MAX = 0.94f
    const val DEFAULT_ONE_HANDED_WIDTH = 0.78f

    const val ONE_HANDED_HEIGHT_MIN = 0.75f
    const val ONE_HANDED_HEIGHT_MAX = 1.30f
    const val DEFAULT_ONE_HANDED_HEIGHT_SCALE = 1.0f

    const val ONE_HANDED_VERTICAL_OFFSET_MAX_DP = 120f
    const val DEFAULT_ONE_HANDED_VERTICAL_OFFSET_DP = 0f

    const val FLOATING_OFFSET_Y_MAX_DP = 1200f
    const val DEFAULT_FLOATING_X = 0.5f
    const val DEFAULT_FLOATING_Y_DP = 16f
  }

  fun resolveEffectiveDark(systemDark: Boolean): Boolean {
    return when (appearanceMode) {
      ThemeAppearanceMode.LIGHT -> false
      ThemeAppearanceMode.DARK -> true
      ThemeAppearanceMode.AUTO -> systemDark
    }
  }

  fun resolveActiveTheme(
    systemDark: Boolean,
    dynamicPalette: DynamicKeyboardPalette? = null,
  ): KeyboardThemeSpec {
    val wantDark = resolveEffectiveDark(systemDark)
    if (selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID) {
      val base =
        if (dynamicPalette != null) {
          KeyboardThemePresets.fromDynamicPalette(dynamicPalette)
        } else {
          if (wantDark) KeyboardThemePresets.materialYouFallbackDark
          else KeyboardThemePresets.materialYouFallbackLight
        }
      return base.copy(
        keyCornerRadiusDp = keyCornerRadiusDp,
        showKeyShadow = showKeyShadows,
        showKeyBorder = showKeyBorders,
      )
    }
    if (selectedThemeId == KeyboardThemePresets.CUSTOM_ID) {
      return buildCustomTheme()
    }
    val effectiveId =
      when {
        appearanceMode == ThemeAppearanceMode.LIGHT && selectedThemeId == KeyboardThemePresets.IOS_DARK_ID ->
          KeyboardThemePresets.IOS_LIGHT_ID
        appearanceMode == ThemeAppearanceMode.DARK && selectedThemeId == KeyboardThemePresets.IOS_LIGHT_ID ->
          KeyboardThemePresets.IOS_DARK_ID
        appearanceMode == ThemeAppearanceMode.AUTO && wantDark && selectedThemeId == KeyboardThemePresets.IOS_LIGHT_ID ->
          KeyboardThemePresets.IOS_DARK_ID
        appearanceMode == ThemeAppearanceMode.AUTO && !wantDark && selectedThemeId == KeyboardThemePresets.IOS_DARK_ID ->
          KeyboardThemePresets.IOS_LIGHT_ID
        else -> selectedThemeId
      }

    val preset = KeyboardThemePresets.findById(effectiveId)
    return preset.copy(
      keyCornerRadiusDp = keyCornerRadiusDp,
      showKeyShadow = showKeyShadows,
      showKeyBorder = showKeyBorders,
    )
  }

  fun buildCustomTheme(): KeyboardThemeSpec {
    val bgLum = Color(customBackgroundColor).luminance()
    val keyLum = Color(customKeyColor).luminance()
    val isDark = customUseDarkBase || bgLum < 0.35f
    val autoKeyText = if (keyLum < 0.45f) 0xFFF9FAFB else 0xFF111827
    val resolvedText =
      if (customTextColor == 0xFF000000L && keyLum < 0.25f) 0xFFF9FAFB else customTextColor
    val pressedKey = blendArgb(customKeyColor, if (isDark) 0xFFFFFFFF else 0xFF000000, 0.14f)
    val pressedSpecial = blendArgb(customSpecialKeyColor, if (isDark) 0xFFFFFFFF else 0xFF000000, 0.14f)
    val secondaryBg = blendArgb(customBackgroundColor, if (isDark) 0xFF000000 else 0xFFFFFFFF, 0.08f)
    val shadowCol = if (isDark) 0xFF050507 else blendArgb(customBackgroundColor, 0xFF000000, 0.35f)
    val suggestionText = if (bgLum < 0.45f) 0xFFF3F4F6 else 0xFF1F2937
    val accentLum = Color(customAccentColor).luminance()

    return KeyboardThemeSpec(
      id = KeyboardThemePresets.CUSTOM_ID,
      name = "Custom Studio",
      subtitle = "Your personalized palette",
      isDark = isDark,
      backgroundColor = customBackgroundColor,
      backgroundSecondaryColor = secondaryBg,
      keyColor = customKeyColor,
      keyPressedColor = pressedKey,
      keyTextColor = resolvedText.takeIf { it != 0L } ?: autoKeyText,
      keyShadowColor = shadowCol,
      specialKeyColor = customSpecialKeyColor,
      specialKeyPressedColor = pressedSpecial,
      specialKeyTextColor = if (Color(customSpecialKeyColor).luminance() < 0.45f) 0xFFF9FAFB else 0xFF111827,
      accentColor = customAccentColor,
      onAccentColor = if (accentLum > 0.55f) 0xFF111827 else 0xFFFFFFFF,
      suggestionBarBg = customBackgroundColor,
      suggestionTextColor = suggestionText,
      suggestionHighlightColor = customAccentColor,
      popupBgColor = customKeyColor,
      popupTextColor = resolvedText.takeIf { it != 0L } ?: autoKeyText,
      keyCornerRadiusDp = keyCornerRadiusDp,
      showKeyShadow = showKeyShadows,
      showKeyBorder = showKeyBorders,
      keyBorderColor = if (isDark) 0x26FFFFFF else 0x22000000,
    )
  }

  private fun blendArgb(base: Long, target: Long, ratio: Float): Long {
    val c1 = Color(base)
    val c2 = Color(target)
    val r = (c1.red * (1f - ratio) + c2.red * ratio).coerceIn(0f, 1f)
    val g = (c1.green * (1f - ratio) + c2.green * ratio).coerceIn(0f, 1f)
    val b = (c1.blue * (1f - ratio) + c2.blue * ratio).coerceIn(0f, 1f)
    val a = c1.alpha
    val ai = (a * 255).toInt() and 0xFF
    val ri = (r * 255).toInt() and 0xFF
    val gi = (g * 255).toInt() and 0xFF
    val bi = (b * 255).toInt() and 0xFF
    return ((ai.toLong() shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong())
  }
}

object KeyboardThemePresets {
  const val IOS_LIGHT_ID = "ios_light"
  const val IOS_DARK_ID = "ios_dark"
  const val MATERIAL_YOU_ID = "material_you"
  const val MIDNIGHT_OLED_ID = "midnight_oled"
  const val MATCHA_SAGE_ID = "matcha_sage"
  const val SUNSET_CORAL_ID = "sunset_coral"
  const val CYBER_MINT_ID = "cyber_mint"
  const val CUSTOM_ID = "custom"

  fun fromDynamicPalette(palette: DynamicKeyboardPalette): KeyboardThemeSpec {
    val isDark = palette.isDark
    val bgPrimary = mixColorLong(palette.surfaceContainer, palette.surfaceVariant, 0.45f)
    val bgSecondary = mixColorLong(bgPrimary, if (isDark) 0xFF000000L else palette.primaryContainer, if (isDark) 0.14f else 0.12f)
    val keyBg = if (isDark) palette.surfaceContainerHigh else palette.surface
    val keyPressed = mixColorLong(keyBg, palette.primary, 0.18f)
    val specialBg = palette.secondaryContainer
    val specialPressed = mixColorLong(specialBg, palette.primary, 0.22f)
    val shadowCol = if (isDark) 0xFF050507L else mixColorLong(palette.surfaceVariant, 0xFF000000L, 0.34f)
    val popupBg = if (isDark) palette.surfaceContainerHigh else palette.surface

    return KeyboardThemeSpec(
      id = MATERIAL_YOU_ID,
      name = "Material You (Dynamic)",
      subtitle = "Adapts to your Android wallpaper & system theme",
      isDark = isDark,
      backgroundColor = bgPrimary,
      backgroundSecondaryColor = bgSecondary,
      keyColor = keyBg,
      keyPressedColor = keyPressed,
      keyTextColor = palette.onSurface,
      keyShadowColor = shadowCol,
      specialKeyColor = specialBg,
      specialKeyPressedColor = specialPressed,
      specialKeyTextColor = palette.onSecondaryContainer,
      accentColor = palette.primary,
      onAccentColor = palette.onPrimary,
      suggestionBarBg = bgPrimary,
      suggestionTextColor = palette.onSurface,
      suggestionHighlightColor = palette.primary,
      popupBgColor = popupBg,
      popupTextColor = palette.onSurface,
      keyBorderColor = if (isDark) 0x22FFFFFFL else 0x1A000000L,
    )
  }

  val materialYouFallbackLight =
    KeyboardThemeSpec(
      id = MATERIAL_YOU_ID,
      name = "Material You (Dynamic)",
      subtitle = "Adapts to your Android wallpaper & system theme",
      isDark = false,
      backgroundColor = 0xFFE8EDF5,
      backgroundSecondaryColor = 0xFFDCE4F2,
      keyColor = 0xFFFCFDFE,
      keyPressedColor = 0xFFDCE6FA,
      keyTextColor = 0xFF191C20,
      keyShadowColor = 0xFF98A3B5,
      specialKeyColor = 0xFFD5E3FF,
      specialKeyPressedColor = 0xFFB8CEFB,
      specialKeyTextColor = 0xFF0D1D3A,
      accentColor = 0xFF285EA7,
      onAccentColor = 0xFFFFFFFF,
      suggestionBarBg = 0xFFE8EDF5,
      suggestionTextColor = 0xFF191C20,
      suggestionHighlightColor = 0xFF285EA7,
      popupBgColor = 0xFFFCFDFE,
      popupTextColor = 0xFF191C20,
    )

  val materialYouFallbackDark =
    KeyboardThemeSpec(
      id = MATERIAL_YOU_ID,
      name = "Material You (Dynamic)",
      subtitle = "Adapts to your Android wallpaper & system theme",
      isDark = true,
      backgroundColor = 0xFF181C22,
      backgroundSecondaryColor = 0xFF12151A,
      keyColor = 0xFF2B313B,
      keyPressedColor = 0xFF3E4959,
      keyTextColor = 0xFFE2E5EC,
      keyShadowColor = 0xFF06080B,
      specialKeyColor = 0xFF364458,
      specialKeyPressedColor = 0xFF475A74,
      specialKeyTextColor = 0xFFD6E4FF,
      accentColor = 0xFFA6C8FF,
      onAccentColor = 0xFF062E6F,
      suggestionBarBg = 0xFF181C22,
      suggestionTextColor = 0xFFE2E5EC,
      suggestionHighlightColor = 0xFFA6C8FF,
      popupBgColor = 0xFF353D49,
      popupTextColor = 0xFFE2E5EC,
    )

  private fun mixColorLong(base: Long, overlay: Long, ratio: Float): Long {
    val c1 = Color(base)
    val c2 = Color(overlay)
    val r = (c1.red * (1f - ratio) + c2.red * ratio).coerceIn(0f, 1f)
    val g = (c1.green * (1f - ratio) + c2.green * ratio).coerceIn(0f, 1f)
    val b = (c1.blue * (1f - ratio) + c2.blue * ratio).coerceIn(0f, 1f)
    val ri = (r * 255).toInt() and 0xFF
    val gi = (g * 255).toInt() and 0xFF
    val bi = (b * 255).toInt() and 0xFF
    return (0xFF000000L or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong())
  }

  val iosLight =
    KeyboardThemeSpec(
      id = IOS_LIGHT_ID,
      name = "iOS Classic Light",
      subtitle = "Crisp aluminum tray & porcelain keys",
      isDark = false,
      backgroundColor = 0xFFD1D3D9,
      backgroundSecondaryColor = 0xFFC7CAD2,
      keyColor = 0xFFFFFFFF,
      keyPressedColor = 0xFFE5E7EB,
      keyTextColor = 0xFF000000,
      keyShadowColor = 0xFF898A8D,
      specialKeyColor = 0xFFAEB3BE,
      specialKeyPressedColor = 0xFF969CA8,
      specialKeyTextColor = 0xFF111111,
      accentColor = 0xFF007AFF,
      suggestionBarBg = 0xFFD1D3D9,
      suggestionTextColor = 0xFF1C1C1E,
      suggestionHighlightColor = 0xFF007AFF,
      popupBgColor = 0xFFFFFFFF,
      popupTextColor = 0xFF000000,
    )

  val iosDark =
    KeyboardThemeSpec(
      id = IOS_DARK_ID,
      name = "iOS Dark Mode",
      subtitle = "Graphite keys with Apple blue trail",
      isDark = true,
      backgroundColor = 0xFF1C1C1E,
      backgroundSecondaryColor = 0xFF141416,
      keyColor = 0xFF3A3A3C,
      keyPressedColor = 0xFF545458,
      keyTextColor = 0xFFFFFFFF,
      keyShadowColor = 0xFF08080A,
      specialKeyColor = 0xFF2C2C2E,
      specialKeyPressedColor = 0xFF424246,
      specialKeyTextColor = 0xFFF2F2F7,
      accentColor = 0xFF0A84FF,
      suggestionBarBg = 0xFF1C1C1E,
      suggestionTextColor = 0xFFF2F2F7,
      suggestionHighlightColor = 0xFF0A84FF,
      popupBgColor = 0xFF48484A,
      popupTextColor = 0xFFFFFFFF,
    )

  val midnightOled =
    KeyboardThemeSpec(
      id = MIDNIGHT_OLED_ID,
      name = "Midnight OLED",
      subtitle = "Pure pitch black with electric indigo",
      isDark = true,
      backgroundColor = 0xFF000000,
      backgroundSecondaryColor = 0xFF07070A,
      keyColor = 0xFF18181C,
      keyPressedColor = 0xFF2E2E36,
      keyTextColor = 0xFFF8FAFC,
      keyShadowColor = 0xFF000000,
      specialKeyColor = 0xFF111115,
      specialKeyPressedColor = 0xFF26262E,
      specialKeyTextColor = 0xFFE2E8F0,
      accentColor = 0xFF6366F1,
      suggestionBarBg = 0xFF000000,
      suggestionTextColor = 0xFFF1F5F9,
      suggestionHighlightColor = 0xFF818CF8,
      popupBgColor = 0xFF27272E,
      popupTextColor = 0xFFFFFFFF,
      showKeyBorder = true,
      keyBorderColor = 0x28FFFFFF,
    )

  val matchaSage =
    KeyboardThemeSpec(
      id = MATCHA_SAGE_ID,
      name = "Matcha Sage",
      subtitle = "Calm botanical cream & emerald",
      isDark = false,
      backgroundColor = 0xFFDCE7DF,
      backgroundSecondaryColor = 0xFFCFE0D4,
      keyColor = 0xFFFAFDF9,
      keyPressedColor = 0xFFE5EFE7,
      keyTextColor = 0xFF182C20,
      keyShadowColor = 0xFF93AA99,
      specialKeyColor = 0xFFB8CEBF,
      specialKeyPressedColor = 0xFFA2BDA9,
      specialKeyTextColor = 0xFF14271C,
      accentColor = 0xFF2E7D52,
      suggestionBarBg = 0xFFDCE7DF,
      suggestionTextColor = 0xFF182C20,
      suggestionHighlightColor = 0xFF2E7D52,
      popupBgColor = 0xFFFAFDF9,
      popupTextColor = 0xFF182C20,
    )

  val sunsetCoral =
    KeyboardThemeSpec(
      id = SUNSET_CORAL_ID,
      name = "Sunset Coral",
      subtitle = "Warm terracotta blush & soft ivory",
      isDark = false,
      backgroundColor = 0xFFF4DDD4,
      backgroundSecondaryColor = 0xFFECCDC1,
      keyColor = 0xFFFFF8F5,
      keyPressedColor = 0xFFFBE6DE,
      keyTextColor = 0xFF2D1610,
      keyShadowColor = 0xFFB89588,
      specialKeyColor = 0xFFE1BFB3,
      specialKeyPressedColor = 0xFFD1A99B,
      specialKeyTextColor = 0xFF2D1610,
      accentColor = 0xFFE0523C,
      suggestionBarBg = 0xFFF4DDD4,
      suggestionTextColor = 0xFF2D1610,
      suggestionHighlightColor = 0xFFE0523C,
      popupBgColor = 0xFFFFF8F5,
      popupTextColor = 0xFF2D1610,
    )

  val cyberMint =
    KeyboardThemeSpec(
      id = CYBER_MINT_ID,
      name = "Cyber Mint",
      subtitle = "Deep slate keycaps with mint glow",
      isDark = true,
      backgroundColor = 0xFF0F172A,
      backgroundSecondaryColor = 0xFF090E1A,
      keyColor = 0xFF1E293B,
      keyPressedColor = 0xFF334155,
      keyTextColor = 0xFFF8FAFC,
      keyShadowColor = 0xFF040812,
      specialKeyColor = 0xFF162032,
      specialKeyPressedColor = 0xFF293548,
      specialKeyTextColor = 0xFFCBD5E1,
      accentColor = 0xFF10B981,
      suggestionBarBg = 0xFF0F172A,
      suggestionTextColor = 0xFFF1F5F9,
      suggestionHighlightColor = 0xFF34D399,
      popupBgColor = 0xFF334155,
      popupTextColor = 0xFFFFFFFF,
    )

  val presets: List<KeyboardThemeSpec> =
    listOf(iosLight, iosDark, midnightOled, matchaSage, sunsetCoral, cyberMint)

  fun findById(id: String): KeyboardThemeSpec = presets.firstOrNull { it.id == id } ?: iosLight
}
