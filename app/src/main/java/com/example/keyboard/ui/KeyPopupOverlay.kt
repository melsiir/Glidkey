/*
 * Feature: Unclipped Key Popup & Accent Overlay Window
 * Hosts key-preview popups and long-press accent selector bars in a non-touchable
 * floating Compose Popup sub-window so top-row key popups extend cleanly above the
 * keyboard border, curved corners, and IME window bounds without distorting blur.
 */
package com.example.keyboard.ui

import android.content.Context
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Anchors [content] inside an unclipped, non-touchable floating [Popup] positioned at
 * [anchorLocalOffset] relative to the parent container's top-left corner.
 *
 * Adding [shadowPadDp] around [content] prevents the popup's sub-window bounds from
 * cropping elevation shadows or spring-bounce scaling.
 */
@Composable
fun UnclippedKeyOverlayPopup(
  anchorLocalOffset: IntOffset,
  shadowPadDp: Dp = 16.dp,
  content: @Composable () -> Unit,
) {
  val hostView = LocalView.current
  val density = LocalDensity.current
  val padPx = with(density) { shadowPadDp.roundToPx() }

  val positionProvider =
    remember(anchorLocalOffset, padPx, hostView) {
      object : PopupPositionProvider {
        override fun calculatePosition(
          anchorBounds: IntRect,
          windowSize: IntSize,
          layoutDirection: LayoutDirection,
          popupContentSize: IntSize,
        ): IntOffset {
          val screenLoc = IntArray(2)
          val winLoc = IntArray(2)
          hostView.getLocationOnScreen(screenLoc)
          hostView.getLocationInWindow(winLoc)
          val windowScreenDeltaX = screenLoc[0] - winLoc[0]
          val windowScreenDeltaY = screenLoc[1] - winLoc[1]

          val targetScreenX = anchorBounds.left + windowScreenDeltaX + anchorLocalOffset.x
          val targetScreenY = (anchorBounds.top + windowScreenDeltaY + anchorLocalOffset.y).coerceAtLeast(0)
          return IntOffset(
            x = targetScreenX - padPx,
            y = targetScreenY - padPx,
          )
        }
      }
    }

  // Zero-size anchor pinned at the grid's top-left so anchorBounds.topLeft matches
  // the coordinate origin used by KeyBoundsTracker.rects.
  Box(modifier = Modifier.size(0.dp), contentAlignment = Alignment.TopStart) {
    Popup(
      popupPositionProvider = positionProvider,
      properties =
        PopupProperties(
          focusable = false,
          dismissOnBackPress = false,
          dismissOnClickOutside = false,
          clippingEnabled = false,
        ),
    ) {
      val popupView = LocalView.current
      val ensureNonTouchable =
        remember(popupView) {
          {
            val lp = popupView.layoutParams as? WindowManager.LayoutParams
            if (lp != null) {
              val desiredFlags =
                lp.flags or
                  WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                  WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                  WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
              if (lp.flags != desiredFlags) {
                lp.flags = desiredFlags
                if (popupView.isAttachedToWindow) {
                  val wm =
                    popupView.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                  runCatching { wm?.updateViewLayout(popupView, lp) }
                }
              }
            }
          }
        }

      SideEffect { ensureNonTouchable() }
      DisposableEffect(popupView) {
        ensureNonTouchable()
        val attachListener =
          object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = ensureNonTouchable()

            override fun onViewDetachedFromWindow(v: View) = Unit
          }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
          ensureNonTouchable()
        }
        popupView.addOnAttachStateChangeListener(attachListener)
        popupView.addOnLayoutChangeListener(layoutListener)
        onDispose {
          popupView.removeOnAttachStateChangeListener(attachListener)
          popupView.removeOnLayoutChangeListener(layoutListener)
        }
      }

      Box(modifier = Modifier.padding(shadowPadDp)) {
        content()
      }
    }
  }
}
