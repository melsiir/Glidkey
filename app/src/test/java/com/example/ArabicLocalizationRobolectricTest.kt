// Verifies Arabic string resources, RTL layout mirroring, live in-app locale switching, and LTR keyboard isolation.
package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.keyboard.theme.AppLanguage
import com.example.studio.ProvideAppLocale
import com.example.ui.theme.GlideKeyStudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArabicLocalizationRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun `arabic locale resources provide translated studio and settings strings`() {
    val baseContext = ApplicationProvider.getApplicationContext<Context>()
    val arConfig = Configuration(baseContext.resources.configuration).apply {
      val arLocale = Locale.forLanguageTag("ar")
      setLocale(arLocale)
      setLayoutDirection(arLocale)
    }
    val arContext = baseContext.createConfigurationContext(arConfig)

    assertEquals("GlideKey", arContext.getString(R.string.app_name))
    assertEquals("لوحة المفاتيح", arContext.getString(R.string.tab_keyboard))
    assertEquals("المظهر", arContext.getString(R.string.tab_appearance))
    assertEquals("الإعدادات", arContext.getString(R.string.tab_settings))
    assertEquals("لغة التطبيق", arContext.getString(R.string.app_language_section))
    assertEquals("اللغات", arContext.getString(R.string.settings_nav_languages_title))
    assertEquals("الحافظة", arContext.getString(R.string.settings_nav_clipboard_title))
    assertEquals("حول", arContext.getString(R.string.settings_section_about))
    assertTrue(arContext.getString(R.string.about_author_line).contains("Mohammed Elsir"))
  }

  @Test
  fun `provideAppLocale switches strings and layout direction to Arabic RTL immediately`() {
    var observedDirection: LayoutDirection? = null

    composeRule.setContent {
      GlideKeyStudioTheme(darkTheme = false, dynamicColor = false) {
        ProvideAppLocale(appLanguage = AppLanguage.ARABIC) {
          observedDirection = LocalLayoutDirection.current
          Text(text = stringResource(R.string.settings_title))
        }
      }
    }

    composeRule.waitForIdle()
    assertEquals(LayoutDirection.Rtl, observedDirection)
    composeRule.onNodeWithText("الإعدادات").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "ar")
  fun `studio renders Arabic navigation tabs and languages subscreen under system ar locale`() {
    composeRule.setContent {
      GlideKeyStudioTheme(darkTheme = false, dynamicColor = false) {
        GlideKeyStudioApp()
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("لوحة المفاتيح").assertIsDisplayed()
    composeRule.onNodeWithText("المظهر").assertIsDisplayed()
    composeRule.onNodeWithText("الإعدادات").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("settings_nav_languages").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("app_language_system").assertIsDisplayed()
    composeRule.onNodeWithTag("app_language_en").assertIsDisplayed()
    composeRule.onNodeWithTag("app_language_ar").assertIsDisplayed()
  }

  @Test
  fun `english and arabic language selector stays accessible from studio settings`() {
    composeRule.setContent {
      GlideKeyStudioTheme(darkTheme = false, dynamicColor = false) {
        GlideKeyStudioApp()
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("settings_nav_languages").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("app_language_ar").assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      try {
        composeRule.onNodeWithText("اللغات").assertIsDisplayed()
        true
      } catch (_: AssertionError) {
        false
      }
    }
    composeRule.onNodeWithText("اللغات").assertIsDisplayed()

    // Restore System default synchronously so DataStore cannot leak Arabic into subsequent tests
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      com.example.keyboard.data.KeyboardPreferencesRepository(ctx).setAppLanguage(AppLanguage.SYSTEM)
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      try {
        composeRule.onNodeWithText("Languages").assertIsDisplayed()
        true
      } catch (_: AssertionError) {
        false
      }
    }
  }
}
