// Feature: Scalable one-handed keyboard side gutter, alignment toggle, inline width controls, and floating drag bar.
package com.example.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.OneHandedMode
import kotlin.math.roundToInt

/**
 * Refined iOS-inspired side margin panel rendered opposite the docked keyboard in One-Handed mode.
 * Provides quick 1-tap Left/Right alignment switching, Floating switch, Full-Width expand,
 * and live drag/tap width scaling for comfortable thumb reach.
 */
@Composable
fun OneHandedSideGutter(
  mode: OneHandedMode,
  widthFraction: Float,
  totalContainerWidthPx: Float,
  theme: KeyboardThemeSpec,
  transparency: Float,
  isScaleBarExpanded: Boolean,
  onToggleSide: () -> Unit,
  onSwitchToFloating: () -> Unit = {},
  onExitOneHanded: () -> Unit,
  onToggleScaleBar: () -> Unit,
  onWidthFractionChange: (Float) -> Unit,
  onWidthDragFinished: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val pillBg =
    Color(theme.specialKeyColor).copy(
      alpha = (0.72f - transparency * 0.25f).coerceIn(0.38f, 0.85f)
    )
  val currentMode by rememberUpdatedState(mode)
  val currentFraction by rememberUpdatedState(widthFraction)
  val currentContainerWidth by rememberUpdatedState(totalContainerWidthPx)
  val currentOnWidthChange by rememberUpdatedState(onWidthFractionChange)
  val currentOnDragFinished by rememberUpdatedState(onWidthDragFinished)

  var isDraggingResize by remember { mutableStateOf(false) }

  val resizeRail: @Composable () -> Unit = {
    Box(
      modifier = Modifier
        .width(16.dp)
        .fillMaxHeight()
        .padding(vertical = 28.dp)
        .pointerInput(currentMode, currentContainerWidth) {
          detectHorizontalDragGestures(
            onDragStart = { isDraggingResize = true },
            onDragEnd = {
              isDraggingResize = false
              currentOnDragFinished(currentFraction)
            },
            onDragCancel = {
              isDraggingResize = false
              currentOnDragFinished(currentFraction)
            },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              val baseW = currentContainerWidth.coerceAtLeast(300f)
              val deltaFraction =
                if (currentMode == OneHandedMode.LEFT) dragAmount / baseW
                else -dragAmount / baseW
              val next = (currentFraction + deltaFraction).coerceIn(0.68f, 0.88f)
              currentOnWidthChange(next)
            },
          )
        }
        .testTag("one_handed_resize_handle"),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .width(if (isDraggingResize) 4.dp else 3.dp)
          .height(if (isDraggingResize) 56.dp else 44.dp)
          .clip(CircleShape)
          .background(
            if (isDraggingResize) Color(theme.accentColor)
            else fnColor.copy(alpha = 0.28f)
          )
      )
    }
  }

  Row(
    modifier = modifier
      .fillMaxHeight()
      .padding(vertical = 8.dp, horizontal = 2.dp)
      .testTag("one_handed_side_gutter"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    // Place the drag-to-resize rail on the edge closest to the docked keyboard
    if (mode == OneHandedMode.LEFT) {
      resizeRail()
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight(),
      verticalArrangement = Arrangement.SpaceEvenly,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // 1. Expand back to Full Width
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Expand to full width keyboard" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onExitOneHanded,
          )
          .testTag("one_handed_expand_full"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.OpenInFull,
          contentDescription = "Expand to full width",
          tint = fnColor.copy(alpha = 0.88f),
          modifier = Modifier.size(17.dp),
        )
      }

      // 2. Quick Left <-> Right alignment toggle
      val flipDesc =
        if (mode == OneHandedMode.LEFT) "Align keyboard right"
        else "Align keyboard left"
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(38.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = flipDesc }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleSide,
          )
          .testTag("one_handed_flip_side"),
        contentAlignment = Alignment.Center,
      ) {
        AppleStripChevronIcon(
          tint = fnColor,
          modifier = Modifier
            .size(18.dp)
            .graphicsLayer {
              rotationZ = if (mode == OneHandedMode.LEFT) 0f else 180f
            },
        )
      }

      // 3. Switch to Floating Draggable Mode
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Switch to floating draggable keyboard" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onSwitchToFloating,
          )
          .testTag("one_handed_float_mode"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.PictureInPictureAlt,
          contentDescription = "Floating keyboard",
          tint = fnColor.copy(alpha = 0.88f),
          modifier = Modifier.size(17.dp),
        )
      }

      // 4. Open / close inline width scaler (plus live width indicator while dragging)
      val pct = (widthFraction * 100f).roundToInt()
      val scaleActive = isScaleBarExpanded || isDraggingResize
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .background(
            if (scaleActive) Color(theme.accentColor).copy(alpha = 0.18f)
            else pillBg
          )
          .semantics { contentDescription = "Resize one-handed width" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleScaleBar,
          )
          .testTag("one_handed_scale_toggle"),
        contentAlignment = Alignment.Center,
      ) {
        if (isDraggingResize) {
          Text(
            text = "$pct%",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(theme.accentColor),
            maxLines = 1,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Adjust keyboard width",
            tint = if (scaleActive) Color(theme.accentColor) else fnColor.copy(alpha = 0.85f),
            modifier = Modifier.size(17.dp),
          )
        }
      }
    }

    if (mode == OneHandedMode.RIGHT) {
      resizeRail()
    }
  }
}

/**
 * Compact Apple-style top control bar shown inside the one-handed keyboard when resizing
 * or switching Left / Right / Floating alignment.
 */
@Composable
fun OneHandedScaleStrip(
  mode: OneHandedMode,
  widthFraction: Float,
  theme: KeyboardThemeSpec,
  transparency: Float,
  onSelectSide: (OneHandedMode) -> Unit,
  onStepWidth: (Float) -> Unit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val cardBg =
    Color(theme.keyColor).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.98f))
  val pillBg =
    Color(theme.specialKeyColor).copy(alpha = (0.72f - transparency * 0.2f).coerceIn(0.45f, 0.85f))
  val pct = (widthFraction * 100f).roundToInt()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 4.dp)
      .shadow(if (theme.showKeyShadow) 2.dp else 0.dp, RoundedCornerShape(12.dp))
      .clip(RoundedCornerShape(12.dp))
      .background(cardBg)
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .testTag("one_handed_scale_strip"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    // Quick Left / Right / Float pills
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(
        OneHandedMode.LEFT to "L",
        OneHandedMode.RIGHT to "R",
        OneHandedMode.FLOATING to "Float",
      ).forEach { (side, shortLabel) ->
        val selected = mode == side
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 30.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(theme.accentColor) else pillBg)
            .clickable { onSelectSide(side) }
            .padding(horizontal = if (side == OneHandedMode.FLOATING) 8.dp else 6.dp)
            .testTag("one_handed_quick_${side.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = shortLabel,
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color(theme.onAccentColor) else fnColor,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }

    // Precision Width Scale Stepper (- 78% +)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Decrease keyboard width" }
          .clickable(enabled = widthFraction > 0.685f) {
            onStepWidth((widthFraction - 0.04f).coerceIn(0.68f, 0.88f))
          }
          .testTag("one_handed_scale_down"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Remove,
          contentDescription = "Narrower",
          tint = fnColor.copy(alpha = if (widthFraction > 0.685f) 0.92f else 0.35f),
          modifier = Modifier.size(15.dp),
        )
      }

      Text(
        text = "$pct%",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(theme.keyTextColor),
        maxLines = 1,
        modifier = Modifier.testTag("one_handed_scale_label"),
      )

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Increase keyboard width" }
          .clickable(enabled = widthFraction < 0.875f) {
            onStepWidth((widthFraction + 0.04f).coerceIn(0.68f, 0.88f))
          }
          .testTag("one_handed_scale_up"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = "Wider",
          tint = fnColor.copy(alpha = if (widthFraction < 0.875f) 0.92f else 0.35f),
          modifier = Modifier.size(15.dp),
        )
      }
    }

    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onDone)
        .padding(horizontal = 4.dp, vertical = 4.dp)
        .testTag("one_handed_scale_done"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Done",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(theme.accentColor),
      )
    }
  }
}

/**
 * Restrained iOS-style floating keyboard footer with dock, expand, resize, and a jitter-free
 * 2D drag handle tracked in steady root coordinates.
 */
@Composable
fun FloatingKeyboardFooter(
  theme: KeyboardThemeSpec,
  transparency: Float,
  isScaleBarExpanded: Boolean,
  isDragging: Boolean,
  onDragStart: () -> Unit,
  onDragDelta: (dxPx: Float, dyPx: Float) -> Unit,
  onDragEnd: () -> Unit,
  onDockToSide: () -> Unit,
  onExpandFull: () -> Unit,
  onToggleScaleBar: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val pillBg =
    Color(theme.specialKeyColor).copy(
      alpha = (0.58f - transparency * 0.2f).coerceIn(0.28f, 0.72f)
    )
  val currentOnDragStart by rememberUpdatedState(onDragStart)
  val currentOnDragDelta by rememberUpdatedState(onDragDelta)
  val currentOnDragEnd by rememberUpdatedState(onDragEnd)
  var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(0.5.dp)
        .background(fnColor.copy(alpha = 0.14f))
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Dock back to one-handed side
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Dock keyboard to side" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDockToSide,
          )
          .testTag("one_handed_floating_dock_side"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.VerticalAlignBottom,
          contentDescription = "Dock to side",
          tint = fnColor.copy(alpha = 0.88f),
          modifier = Modifier.size(16.dp),
        )
      }

      // Expand back to Full Width
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(pillBg)
          .semantics { contentDescription = "Expand to full width keyboard" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onExpandFull,
          )
          .testTag("one_handed_expand_full"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.OpenInFull,
          contentDescription = "Expand to full width",
          tint = fnColor.copy(alpha = 0.88f),
          modifier = Modifier.size(15.dp),
        )
      }

      // Center 2D floating drag handle
      Box(
        modifier = Modifier
          .weight(1f)
          .defaultMinSize(minHeight = 34.dp)
          .minimumInteractiveComponentSize()
          .onGloballyPositioned { handleCoords = it }
          .semantics { contentDescription = "Drag floating keyboard" }
          .pointerInput(Unit) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              var lastRootPos = handleCoords?.localToRoot(down.position) ?: down.position
              currentOnDragStart()
              try {
                drag(down.id) { change ->
                  val currentRoot = handleCoords?.localToRoot(change.position) ?: change.position
                  val dx = currentRoot.x - lastRootPos.x
                  val dy = currentRoot.y - lastRootPos.y
                  lastRootPos = currentRoot
                  if (dx != 0f || dy != 0f) {
                    currentOnDragDelta(dx, dy)
                  }
                  change.consume()
                }
              } finally {
                currentOnDragEnd()
              }
            }
          }
          .testTag("one_handed_floating_drag_handle"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .width(if (isDragging) 58.dp else 46.dp)
            .height(4.5.dp)
            .clip(CircleShape)
            .background(
              if (isDragging) Color(theme.accentColor)
              else fnColor.copy(alpha = 0.34f)
            )
        )
      }

      // Resize / scale toggle
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(
            if (isScaleBarExpanded) Color(theme.accentColor).copy(alpha = 0.18f)
            else pillBg
          )
          .semantics { contentDescription = "Resize floating keyboard" }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleScaleBar,
          )
          .testTag("one_handed_scale_toggle"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = "Resize floating keyboard",
          tint = if (isScaleBarExpanded) Color(theme.accentColor) else fnColor.copy(alpha = 0.85f),
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}
