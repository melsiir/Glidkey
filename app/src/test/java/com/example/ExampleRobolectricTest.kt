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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.test.core.app.ApplicationProvider
import com.example.ime.GlideKeyImeService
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
}
