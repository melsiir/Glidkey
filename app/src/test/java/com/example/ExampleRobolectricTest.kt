package com.example

import android.app.Application
import android.app.Dialog
import android.content.Context
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.PopupWindow
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.test.core.app.ApplicationProvider
import com.example.ime.GlideKeyImeService
import com.example.keyboard.engine.GlideKeyController
import com.example.keyboard.engine.SandboxInputTarget
import com.example.keyboard.engine.WordDictionary
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.ui.AppleStyleKeyboard
import com.example.keyboard.ui.resolveLetterAlternates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("GlideKey", appName)
  }

  @Test
  fun `ime service shows key popup with window-local coordinates`() {
    val serviceController = Robolectric.buildService(GlideKeyImeService::class.java).create()
    val service = serviceController.get()
    val inputView = service.onCreateInputView()
    assertTrue(
      "Expected IME ComposeView to use SoftInputWindow context rather than raw Service",
      inputView.context !== service,
    )

    lateinit var dialog: Dialog
    composeRule.runOnUiThread {
      dialog = Dialog(composeRule.activity).apply {
        setContentView(inputView, ViewGroup.LayoutParams(320, 280))
        window?.apply {
          attributes = attributes.apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0
            y = 180
            width = 320
            height = 280
          }
        }
        show()
      }
      service.onStartInputView(EditorInfo(), false)
      service.onWindowShown()
    }
    composeRule.waitForIdle()

    // Tap top-row 'e' key inside the IME ComposeView
    val keyNode = composeRule.onNodeWithTag("key_e")
    keyNode.assertIsDisplayed()
    keyNode.performTouchInput { down(center) }
    composeRule.waitForIdle()

    val appShadow = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>())
    val popupWindow: PopupWindow? = appShadow.latestPopupWindow
    assertNotNull("Expected IME key press to show PopupWindow", popupWindow)
    assertTrue("Expected IME PopupWindow to be showing", popupWindow!!.isShowing)

    val lp = popupWindow.contentView?.rootView?.layoutParams as? WindowManager.LayoutParams
    assertNotNull("Expected PopupWindow rootView to have WindowManager.LayoutParams", lp)
    assertTrue(
      "Expected window-local Y coordinate (< 100) rather than screen-offset >= 180, got ${lp!!.y}",
      lp.y < 100,
    )
    assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL, lp.type)
    assertTrue(
      "Expected FLAG_LAYOUT_NO_LIMITS so top-row popups are never clipped",
      (lp.flags and WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS) != 0,
    )

    composeRule.onNodeWithTag("key_popup_bubble").assertIsDisplayed()

    keyNode.performTouchInput { up() }
    composeRule.waitForIdle()
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    assertTrue("Expected IME PopupWindow to dismiss on release", !popupWindow.isShowing)
    composeRule.runOnUiThread { dialog.dismiss() }
    serviceController.destroy()
  }

  @Test
  @Config(sdk = [36], qualifiers = "ar")
  fun `long press accent selection stays left-to-right under RTL Arabic locale`() {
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
    val keyE = composeRule.onNodeWithTag("key_e")
    keyE.assertIsDisplayed()
    keyE.performTouchInput { down(center) }
    composeRule.mainClock.advanceTimeBy(450L)
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("accent_selector_bar").assertIsDisplayed()
    val cell0 = composeRule.onNodeWithTag("accent_cell_0").getBoundsInRoot()
    val cell1 = composeRule.onNodeWithTag("accent_cell_1").getBoundsInRoot()
    val cell2 = composeRule.onNodeWithTag("accent_cell_2").getBoundsInRoot()

    assertTrue(
      "Expected accent_cell_0 (${cell0.left}) to be visually left of accent_cell_1 (${cell1.left}) even under RTL locale",
      cell0.left < cell1.left,
    )
    assertTrue(
      "Expected accent_cell_1 (${cell1.left}) to be visually left of accent_cell_2 (${cell2.left}) even under RTL locale",
      cell1.left < cell2.left,
    )

    // Swipe right onto the rightmost cells, then release and verify a higher-index alternate is committed.
    val alternates = resolveLetterAlternates("e", uppercase = false)
    keyE.performTouchInput {
      moveBy(Offset(140f, 0f))
      up()
    }
    composeRule.waitForIdle()

    val committed = target.state.value.text.trimEnd()
    val committedIdx = alternates.indexOf(committed)
    assertTrue(
      "Expected right swipe to pick an alternate to the right of index 0 in $alternates, got '$committed'",
      committedIdx > 0,
    )
  }

  @Test
  fun `studio playground hides theme language subtitle and settings shows about section`() {
    composeRule.setContent {
      com.example.ui.theme.GlideKeyStudioTheme(darkTheme = false, dynamicColor = false) {
        GlideKeyStudioApp()
      }
    }
    composeRule.waitForIdle()

    // Main Playground title shows without theme/language subtitle underneath
    composeRule.onNodeWithTag("playground_header_title").assertIsDisplayed()
    composeRule.onAllNodesWithText("iOS Light • English").assertCountEquals(0)

    // Bottom navigation tabs with iOS SF icons are visible
    composeRule.onNodeWithTag("nav_playground").assertIsDisplayed()
    composeRule.onNodeWithTag("nav_themes").assertIsDisplayed()
    composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()

    // Open Settings tab and scroll to the About section
    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("settings_root_list")
      .performScrollToNode(hasTestTag("settings_about_section"))
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("settings_about_section").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_about_author").assertIsDisplayed()
    composeRule.onNodeWithText("Made with love by Mohammed Elsir").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_about_github_row").assertIsDisplayed()
    composeRule.onNodeWithText("GitHub").assertIsDisplayed()
    composeRule.onNodeWithText("github.com/melsiir/Glidkey").assertIsDisplayed()
  }
}
