// Provides live English/Arabic locale overrides, Android 13+ per-app locale sync, and localized enum/preset labels.
package com.example.studio

import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.KeyboardLanguage
import com.example.keyboard.theme.AppLanguage
import com.example.keyboard.theme.GlobeKeyAction
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardFontOption
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.OneHandedMode
import com.example.keyboard.theme.SpaceSwipeAction
import com.example.keyboard.theme.ThemeAppearanceMode
import com.example.keyboard.theme.ToolbarItem
import com.example.keyboard.theme.TrailStyle
import java.util.Locale

private class LocalizedResourcesContext(
  base: Context,
  private val localizedResources: Resources,
) : ContextWrapper(base) {
  override fun getResources(): Resources = localizedResources
}

/**
 * Applies the selected [AppLanguage] live to Compose resources and layout direction
 * without recreating the Activity, preserving the host Activity context for intents.
 */
@Composable
fun ProvideAppLocale(
  appLanguage: AppLanguage,
  content: @Composable () -> Unit,
) {
  val baseContext = LocalContext.current
  val baseConfig = LocalConfiguration.current

  if (appLanguage == AppLanguage.SYSTEM || appLanguage.tag == null) {
    val systemRtl = baseConfig.layoutDirection == View.LAYOUT_DIRECTION_RTL
    CompositionLocalProvider(
      LocalLayoutDirection provides if (systemRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
      content = content,
    )
    return
  }

  val tag = appLanguage.tag
  val (localizedContext, localizedConfig, layoutDirection) =
    remember(baseContext, baseConfig, tag) {
      val locale = Locale.forLanguageTag(tag)
      val config = Configuration(baseConfig).apply {
        setLocale(locale)
        setLayoutDirection(locale)
      }
      val configResources = baseContext.createConfigurationContext(config).resources
      val direction =
        if (config.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl
        else LayoutDirection.Ltr
      Triple(LocalizedResourcesContext(baseContext, configResources), config, direction)
    }

  CompositionLocalProvider(
    LocalContext provides localizedContext,
    LocalConfiguration provides localizedConfig,
    LocalLayoutDirection provides layoutDirection,
    content = content,
  )
}

/**
 * Mirrors an explicit app language choice into Android 13+ system per-app language settings.
 */
fun applySystemPerAppLocale(context: Context, appLanguage: AppLanguage) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    runCatching {
      val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
      localeManager.applicationLocales =
        if (appLanguage.tag != null) LocaleList.forLanguageTags(appLanguage.tag)
        else LocaleList.getEmptyLocaleList()
    }
  }
}

@StringRes
fun AppLanguage.labelRes(): Int =
  when (this) {
    AppLanguage.SYSTEM -> R.string.app_language_system
    AppLanguage.ENGLISH -> R.string.app_language_english
    AppLanguage.ARABIC -> R.string.app_language_arabic
  }

@Composable
fun AppLanguage.localizedLabel(): String = stringResource(labelRes())

@Composable
fun ThemeAppearanceMode.localizedLabel(): String =
  stringResource(
    when (this) {
      ThemeAppearanceMode.AUTO -> R.string.appearance_mode_auto
      ThemeAppearanceMode.LIGHT -> R.string.appearance_mode_light
      ThemeAppearanceMode.DARK -> R.string.appearance_mode_dark
    }
  )

@Composable
fun SpaceSwipeAction.localizedLabel(): String =
  stringResource(
    when (this) {
      SpaceSwipeAction.CURSOR_CONTROL -> R.string.space_swipe_cursor_label
      SpaceSwipeAction.SWITCH_LANGUAGE -> R.string.space_swipe_language_label
      SpaceSwipeAction.SWITCH_KEYBOARD -> R.string.space_swipe_keyboard_label
    }
  )

@Composable
fun SpaceSwipeAction.localizedSubtitle(): String =
  stringResource(
    when (this) {
      SpaceSwipeAction.CURSOR_CONTROL -> R.string.space_swipe_cursor_subtitle
      SpaceSwipeAction.SWITCH_LANGUAGE -> R.string.space_swipe_language_subtitle
      SpaceSwipeAction.SWITCH_KEYBOARD -> R.string.space_swipe_keyboard_subtitle
    }
  )

@Composable
fun GlobeKeyAction.localizedLabel(): String =
  stringResource(
    when (this) {
      GlobeKeyAction.SWITCH_LANGUAGE -> R.string.globe_action_language_label
      GlobeKeyAction.SWITCH_KEYBOARD -> R.string.globe_action_keyboard_label
    }
  )

@Composable
fun GlobeKeyAction.localizedSubtitle(): String =
  stringResource(
    when (this) {
      GlobeKeyAction.SWITCH_LANGUAGE -> R.string.globe_action_language_subtitle
      GlobeKeyAction.SWITCH_KEYBOARD -> R.string.globe_action_keyboard_subtitle
    }
  )

@Composable
fun TrailStyle.localizedLabel(): String =
  stringResource(
    when (this) {
      TrailStyle.CLASSIC_RIBBON -> R.string.trail_ribbon_label
      TrailStyle.NEON_GLOW -> R.string.trail_neon_label
      TrailStyle.SPARK_DOTS -> R.string.trail_dots_label
    }
  )

@Composable
fun KeyPopupAnimation.localizedLabel(): String =
  stringResource(
    when (this) {
      KeyPopupAnimation.SPRING_BOUNCE -> R.string.popup_anim_spring
      KeyPopupAnimation.CRISP_SNAP -> R.string.popup_anim_snap
      KeyPopupAnimation.SUBTLE_SCALE -> R.string.popup_anim_fade
      KeyPopupAnimation.NONE -> R.string.popup_anim_none
    }
  )

@Composable
fun OneHandedMode.localizedLabel(): String =
  stringResource(
    when (this) {
      OneHandedMode.OFF -> R.string.one_handed_off
      OneHandedMode.LEFT -> R.string.one_handed_left
      OneHandedMode.RIGHT -> R.string.one_handed_right
      OneHandedMode.FLOATING -> R.string.one_handed_floating
    }
  )

@Composable
fun ToolbarItem.localizedLabel(): String =
  stringResource(
    when (this) {
      ToolbarItem.CLIPBOARD -> R.string.toolbar_item_clipboard
      ToolbarItem.EMOJI -> R.string.toolbar_item_emoji
      ToolbarItem.GLOBE -> R.string.toolbar_item_language
      ToolbarItem.VOICE -> R.string.toolbar_item_voice
      ToolbarItem.ONE_HANDED -> R.string.toolbar_item_one_handed
      ToolbarItem.SETTINGS -> R.string.toolbar_item_settings
    }
  )

@Composable
fun KeyboardFontOption.localizedLabel(): String =
  stringResource(
    when (this) {
      KeyboardFontOption.IOS_CLEAN -> R.string.font_ios_clean
      KeyboardFontOption.SOFT_ROUNDED -> R.string.font_rounded
      KeyboardFontOption.CAIRO_MODERN -> R.string.font_cairo
      KeyboardFontOption.JETBRAINS_MONO -> R.string.font_mono
      KeyboardFontOption.PLAYFAIR_SERIF -> R.string.font_serif
    }
  )

@Composable
fun KeyboardLanguage.localizedDisplayName(): String =
  stringResource(
    when (this) {
      KeyboardLanguage.ENGLISH -> R.string.lang_name_en
      KeyboardLanguage.ARABIC -> R.string.lang_name_ar
      KeyboardLanguage.FRENCH -> R.string.lang_name_fr
      KeyboardLanguage.SPANISH -> R.string.lang_name_es
      KeyboardLanguage.GERMAN -> R.string.lang_name_de
    }
  )

@Composable
fun ImeActionType.localizedLabel(): String =
  stringResource(
    when (this) {
      ImeActionType.SEND -> R.string.ime_action_send
      ImeActionType.SEARCH -> R.string.ime_action_search
      ImeActionType.GO -> R.string.ime_action_go
      ImeActionType.DONE -> R.string.ime_action_done
      ImeActionType.NEXT -> R.string.ime_action_next
      ImeActionType.RETURN -> R.string.ime_action_return
    }
  )

@Composable
fun KeyboardThemeSpec.localizedName(): String =
  when (id) {
    KeyboardThemePresets.IOS_LIGHT_ID -> stringResource(R.string.theme_ios_light_name)
    KeyboardThemePresets.IOS_DARK_ID -> stringResource(R.string.theme_ios_dark_name)
    KeyboardThemePresets.MATERIAL_YOU_ID -> stringResource(R.string.theme_material_you_name)
    KeyboardThemePresets.MIDNIGHT_OLED_ID -> stringResource(R.string.theme_midnight_oled_name)
    KeyboardThemePresets.MATCHA_SAGE_ID -> stringResource(R.string.theme_matcha_sage_name)
    KeyboardThemePresets.SUNSET_CORAL_ID -> stringResource(R.string.theme_sunset_coral_name)
    KeyboardThemePresets.CYBER_MINT_ID -> stringResource(R.string.theme_cyber_mint_name)
    KeyboardThemePresets.CUSTOM_ID -> stringResource(R.string.theme_custom_name)
    else -> name
  }

@Composable
fun KeyboardThemeSpec.localizedSubtitle(): String =
  when (id) {
    KeyboardThemePresets.IOS_LIGHT_ID -> stringResource(R.string.theme_ios_light_subtitle)
    KeyboardThemePresets.IOS_DARK_ID -> stringResource(R.string.theme_ios_dark_subtitle)
    KeyboardThemePresets.MATERIAL_YOU_ID -> stringResource(R.string.theme_material_you_subtitle)
    KeyboardThemePresets.MIDNIGHT_OLED_ID -> stringResource(R.string.theme_midnight_oled_subtitle)
    KeyboardThemePresets.MATCHA_SAGE_ID -> stringResource(R.string.theme_matcha_sage_subtitle)
    KeyboardThemePresets.SUNSET_CORAL_ID -> stringResource(R.string.theme_sunset_coral_subtitle)
    KeyboardThemePresets.CYBER_MINT_ID -> stringResource(R.string.theme_cyber_mint_subtitle)
    KeyboardThemePresets.CUSTOM_ID -> stringResource(R.string.theme_custom_subtitle)
    else -> subtitle
  }
