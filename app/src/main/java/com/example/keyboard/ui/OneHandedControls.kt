// Feature: Interactive iOS-style outer edge/corner keyboard resizers, one-handed move/reset HUD, floating bottom dragger, and drag-to-dock full-keyboard bubble.
package com.example.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.theme.KeyboardSettings
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.OneHandedMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ResizeEdge(
  val fromLeft: Boolean?,
  val fromTop: Boolean?,
  val tag: String,
) {
  LEFT(fromLeft = true, fromTop = null, tag = "resizer_left"),
  RIGHT(fromLeft = false, fromTop = null, tag = "resizer_right"),
  TOP(fromLeft = null, fromTop = true, tag = "resizer_top"),
  BOTTOM(fromLeft = null, fromTop = false, tag = "resizer_bottom"),
  TOP_LEFT(fromLeft = true, fromTop = true, tag = "resizer_top_left"),
  TOP_RIGHT(fromLeft = false, fromTop = true, tag = "resizer_top_right"),
  BOTTOM_LEFT(fromLeft = true, fromTop = false, tag = "resizer_bottom_left"),
  BOTTOM_RIGHT(fromLeft = false, fromTop = false, tag = "resizer_bottom_right"),
}

data class AnchoredResizeResult(
  val widthFraction: Float,
  val heightScale: Float,
  val offsetXFraction: Float,
  val offsetYDp: Float,
)

/**
 * Pure anchored resize math keeping opposite edges fixed while dragging any edge or corner handle.
 */
internal fun computeAnchoredResizeDelta(
  edge: ResizeEdge,
  dxPx: Float,
  dyPx: Float,
  currentWidthFraction: Float,
  currentHeightScale: Float,
  currentOffsetXFraction: Float,
  currentOffsetYDp: Float,
  containerWidthPx: Float,
  baseHeightPx: Float,
  densityPxPerDp: Float,
  isFloating: Boolean,
  maxOffsetYDp: Float,
  baseHeightScale: Float = 1f,
): AnchoredResizeResult {
  val safeContainerW = containerWidthPx.coerceAtLeast(240f)
  val safeBaseH = baseHeightPx.coerceAtLeast(120f)
  val safeDensity = densityPxPerDp.coerceAtLeast(1f)

  var nextWidth = currentWidthFraction
  var nextXFraction = currentOffsetXFraction

  if (edge.fromLeft != null) {
    val dwPx = if (edge.fromLeft) -dxPx else dxPx
    nextWidth =
      (currentWidthFraction + dwPx / safeContainerW).coerceIn(
        KeyboardSettings.ONE_HANDED_WIDTH_MIN,
        KeyboardSettings.ONE_HANDED_WIDTH_MAX,
      )
    if (isFloating) {
      val oldCardW = safeContainerW * currentWidthFraction
      val newCardW = safeContainerW * nextWidth
      val oldLeftPx = (safeContainerW - oldCardW).coerceAtLeast(0f) * currentOffsetXFraction.coerceIn(0f, 1f)
      val newMaxTravel = (safeContainerW - newCardW).coerceAtLeast(1f)
      val desiredLeftPx =
        if (edge.fromLeft) (oldLeftPx + oldCardW) - newCardW
        else oldLeftPx
      nextXFraction = (desiredLeftPx / newMaxTravel).coerceIn(0f, 1f)
    }
  }

  var nextHeight = currentHeightScale
  var nextYDp = currentOffsetYDp

  if (edge.fromTop != null) {
    val dhPx = if (edge.fromTop) -dyPx else dyPx
    nextHeight =
      (currentHeightScale + dhPx / safeBaseH).coerceIn(
        KeyboardSettings.ONE_HANDED_HEIGHT_MIN,
        KeyboardSettings.ONE_HANDED_HEIGHT_MAX,
      )
    if (!edge.fromTop) {
      val prevClampedTotal = (baseHeightScale * currentHeightScale).coerceIn(0.65f, 1.65f)
      val nextClampedTotal = (baseHeightScale * nextHeight).coerceIn(0.65f, 1.65f)
      val effectiveDelta =
        if (baseHeightScale > 0.01f) (nextClampedTotal - prevClampedTotal) / baseHeightScale
        else nextHeight - currentHeightScale
      val appliedDeltaDp = (effectiveDelta * safeBaseH) / safeDensity
      nextYDp = (currentOffsetYDp - appliedDeltaDp).coerceIn(0f, maxOffsetYDp)
    }
  }

  return AnchoredResizeResult(
    widthFraction = nextWidth,
    heightScale = nextHeight,
    offsetXFraction = nextXFraction,
    offsetYDp = nextYDp,
  )
}

/**
 * Reusable iOS-styled outer perimeter frame with 4 edge handles (left/right/top/bottom) and
 * 4 corner handles that simultaneously resize both width and height.
 */
@Composable
fun ResizableKeyboardFrame(
  isResizeActive: Boolean,
  cornerRadius: Dp,
  theme: KeyboardThemeSpec,
  onResizeStart: () -> Unit,
  onResizeDelta: (edge: ResizeEdge, dxPx: Float, dyPx: Float) -> Unit,
  onResizeEnd: () -> Unit,
  modifier: Modifier = Modifier,
  topCornerRadius: Dp = cornerRadius,
  bottomCornerRadius: Dp = cornerRadius,
  outerPadding: Dp = 6.dp,
  showBottomEdge: Boolean = true,
  leftOutsideOffset: Dp = 5.dp,
  rightOutsideOffset: Dp = 5.dp,
  topOutsideOffset: Dp = 5.dp,
  bottomOutsideOffset: Dp = 5.dp,
  content: @Composable BoxScope.() -> Unit,
) {
  val accentColor = Color(theme.accentColor)
  val borderShape =
    RoundedCornerShape(
      topStart = topCornerRadius,
      topEnd = topCornerRadius,
      bottomStart = bottomCornerRadius,
      bottomEnd = bottomCornerRadius,
    )
  val borderAlpha by animateFloatAsState(
    targetValue = if (isResizeActive) 0.78f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "resizer_border_alpha",
  )

  Box(modifier = modifier.padding(outerPadding)) {
    content()

    if (isResizeActive || borderAlpha > 0.02f) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .border(
            width = 1.5.dp,
            color = accentColor.copy(alpha = borderAlpha),
            shape = borderShape,
          )
      )
    }

    if (isResizeActive) {
      // Constrain all handles to content()'s exact bounds via matchParentSize() so
      // fillMaxHeight/fillMaxWidth edge handles never inflate the frame and leave a bottom gap.
      Box(modifier = Modifier.matchParentSize()) {
      // Edge Handles positioned on the same concentric outer track as the corner brackets
      EdgeResizeHandle(
        edge = ResizeEdge.LEFT,
        accentColor = accentColor,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .offset(x = -(leftOutsideOffset + 8.25.dp)),
      )
      EdgeResizeHandle(
        edge = ResizeEdge.RIGHT,
        accentColor = accentColor,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .offset(x = rightOutsideOffset + 8.25.dp),
      )
      EdgeResizeHandle(
        edge = ResizeEdge.TOP,
        accentColor = accentColor,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = -(topOutsideOffset + 8.25.dp)),
      )
      if (showBottomEdge) {
        EdgeResizeHandle(
          edge = ResizeEdge.BOTTOM,
          accentColor = accentColor,
          onStart = onResizeStart,
          onDelta = onResizeDelta,
          onEnd = onResizeEnd,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .offset(y = bottomOutsideOffset + 8.25.dp),
        )
      }

      // 4 concentric curved corner brackets aligned precisely with the blue perimeter border
      CornerResizeHandle(
        edge = ResizeEdge.TOP_LEFT,
        accentColor = accentColor,
        cornerRadius = topCornerRadius,
        offsetX = leftOutsideOffset,
        offsetY = topOutsideOffset,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.TopStart)
          .offset(x = -leftOutsideOffset, y = -topOutsideOffset),
      )
      CornerResizeHandle(
        edge = ResizeEdge.TOP_RIGHT,
        accentColor = accentColor,
        cornerRadius = topCornerRadius,
        offsetX = rightOutsideOffset,
        offsetY = topOutsideOffset,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = rightOutsideOffset, y = -topOutsideOffset),
      )
      CornerResizeHandle(
        edge = ResizeEdge.BOTTOM_LEFT,
        accentColor = accentColor,
        cornerRadius = bottomCornerRadius,
        offsetX = leftOutsideOffset,
        offsetY = bottomOutsideOffset,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .offset(x = -leftOutsideOffset, y = bottomOutsideOffset),
      )
      CornerResizeHandle(
        edge = ResizeEdge.BOTTOM_RIGHT,
        accentColor = accentColor,
        cornerRadius = bottomCornerRadius,
        offsetX = rightOutsideOffset,
        offsetY = bottomOutsideOffset,
        onStart = onResizeStart,
        onDelta = onResizeDelta,
        onEnd = onResizeEnd,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .offset(x = rightOutsideOffset, y = bottomOutsideOffset),
      )
      }
    }
  }
}

@Composable
private fun EdgeResizeHandle(
  edge: ResizeEdge,
  accentColor: Color,
  onStart: () -> Unit,
  onDelta: (ResizeEdge, Float, Float) -> Unit,
  onEnd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isVerticalEdge = edge == ResizeEdge.LEFT || edge == ResizeEdge.RIGHT
  var isDragging by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .then(
        if (isVerticalEdge) Modifier.width(20.dp).fillMaxHeight(0.54f)
        else Modifier.fillMaxWidth(0.46f).height(20.dp)
      )
      .resizePointerTracker(
        edge = edge,
        onDragStateChange = { isDragging = it },
        onStart = onStart,
        onDelta = onDelta,
        onEnd = onEnd,
      )
      .testTag(edge.tag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .then(
          if (isVerticalEdge) {
            Modifier.width(if (isDragging) 4.5.dp else 3.5.dp).height(if (isDragging) 42.dp else 32.dp)
          } else {
            Modifier.width(if (isDragging) 42.dp else 32.dp).height(if (isDragging) 4.5.dp else 3.5.dp)
          }
        )
        .shadow(2.dp, CircleShape)
        .clip(CircleShape)
        .background(accentColor)
    )
  }
}

@Composable
private fun CornerResizeHandle(
  edge: ResizeEdge,
  accentColor: Color,
  cornerRadius: Dp,
  offsetX: Dp,
  offsetY: Dp,
  onStart: () -> Unit,
  onDelta: (ResizeEdge, Float, Float) -> Unit,
  onEnd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isDragging by remember { mutableStateOf(false) }
  val strokeWidth by animateDpAsState(
    targetValue = if (isDragging) 4.5.dp else 3.5.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "corner_bracket_stroke",
  )
  val straightArm by animateDpAsState(
    targetValue = if (isDragging) 10.dp else 6.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "corner_bracket_arm",
  )
  val minArm by animateDpAsState(
    targetValue = if (isDragging) 24.dp else 19.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "corner_bracket_min_arm",
  )

  // Fixed outer hit-box size so activating drag never shifts the touch bounds under the finger
  val halfStroke = strokeWidth * 0.5f
  val rXDp = (cornerRadius + offsetX - halfStroke).coerceAtLeast(0.dp)
  val rYDp = (cornerRadius + offsetY - halfStroke).coerceAtLeast(0.dp)
  val maxHalfStroke = 2.25.dp
  val maxRXDp = (cornerRadius + offsetX - maxHalfStroke).coerceAtLeast(0.dp)
  val maxRYDp = (cornerRadius + offsetY - maxHalfStroke).coerceAtLeast(0.dp)
  val boxWidthDp = maxOf(maxHalfStroke + maxRXDp + 10.dp, 24.dp)
  val boxHeightDp = maxOf(maxHalfStroke + maxRYDp + 10.dp, 24.dp)
  val canvasWidthDp = maxOf(halfStroke + rXDp + straightArm, minArm)
  val canvasHeightDp = maxOf(halfStroke + rYDp + straightArm, minArm)
  val alignment =
    when (edge) {
      ResizeEdge.TOP_LEFT -> Alignment.TopStart
      ResizeEdge.TOP_RIGHT -> Alignment.TopEnd
      ResizeEdge.BOTTOM_LEFT -> Alignment.BottomStart
      else -> Alignment.BottomEnd
    }

  Box(
    modifier = modifier
      .size(width = boxWidthDp, height = boxHeightDp)
      .resizePointerTracker(
        edge = edge,
        onDragStateChange = { isDragging = it },
        onStart = onStart,
        onDelta = onDelta,
        onEnd = onEnd,
      )
      .testTag(edge.tag),
    contentAlignment = alignment,
  ) {
    Canvas(modifier = Modifier.size(width = canvasWidthDp, height = canvasHeightDp)) {
      val sw = strokeWidth.toPx()
      val half = sw * 0.5f
      val w = size.width
      val h = size.height
      val rX = rXDp.toPx().coerceIn(0f, (w - sw).coerceAtLeast(0f))
      val rY = rYDp.toPx().coerceIn(0f, (h - sw).coerceAtLeast(0f))

      val path = Path().apply {
        when (edge) {
          ResizeEdge.TOP_LEFT -> {
            moveTo(half, h - half)
            if (rX > 0.5f && rY > 0.5f) {
              lineTo(half, half + rY)
              arcTo(
                rect = Rect(left = half, top = half, right = half + 2f * rX, bottom = half + 2f * rY),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
              )
            } else {
              lineTo(half, half)
            }
            lineTo(w - half, half)
          }
          ResizeEdge.TOP_RIGHT -> {
            moveTo(half, half)
            if (rX > 0.5f && rY > 0.5f) {
              lineTo(w - half - rX, half)
              arcTo(
                rect = Rect(left = w - half - 2f * rX, top = half, right = w - half, bottom = half + 2f * rY),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
              )
            } else {
              lineTo(w - half, half)
            }
            lineTo(w - half, h - half)
          }
          ResizeEdge.BOTTOM_LEFT -> {
            moveTo(half, half)
            if (rX > 0.5f && rY > 0.5f) {
              lineTo(half, h - half - rY)
              arcTo(
                rect = Rect(left = half, top = h - half - 2f * rY, right = half + 2f * rX, bottom = h - half),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -90f,
                forceMoveTo = false,
              )
            } else {
              lineTo(half, h - half)
            }
            lineTo(w - half, h - half)
          }
          else -> {
            moveTo(w - half, half)
            if (rX > 0.5f && rY > 0.5f) {
              lineTo(w - half, h - half - rY)
              arcTo(
                rect = Rect(left = w - half - 2f * rX, top = h - half - 2f * rY, right = w - half, bottom = h - half),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
              )
            } else {
              lineTo(w - half, h - half)
            }
            lineTo(half, h - half)
          }
        }
      }

      drawPath(
        path = path,
        color = accentColor,
        style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }
  }
}

/**
 * Maps a local pointer coordinate into a bottom-anchored root coordinate frame where
 * Y is measured downward as `-distanceFromBottom`. Because Android IME windows are
 * bottom-anchored, growing or shrinking a WRAP_CONTENT IME window shifts both rootHeight
 * and rootY by the same amount in the same layout frame, canceling out relayout oscillation
 * without relying on lagging WindowManager getLocationOnScreen() offsets.
 */
private fun pointerBottomAnchoredPosition(
  coords: LayoutCoordinates?,
  localPosition: Offset,
): Offset {
  if (coords == null || !coords.isAttached) return localPosition
  val rootPos = coords.localToRoot(localPosition)
  val rootHeight = coords.findRootCoordinates().size.height.toFloat()
  return Offset(rootPos.x, -(rootHeight - rootPos.y))
}

@Composable
private fun Modifier.resizePointerTracker(
  edge: ResizeEdge,
  onDragStateChange: (Boolean) -> Unit,
  onStart: () -> Unit,
  onDelta: (ResizeEdge, Float, Float) -> Unit,
  onEnd: () -> Unit,
): Modifier {
  val currentEdge by rememberUpdatedState(edge)
  val currentOnStart by rememberUpdatedState(onStart)
  val currentOnDelta by rememberUpdatedState(onDelta)
  val currentOnEnd by rememberUpdatedState(onEnd)
  val currentOnDragState by rememberUpdatedState(onDragStateChange)
  var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  return this
    .onGloballyPositioned { coords = it }
    .pointerInput(currentEdge) {
      awaitEachGesture {
        // Consume on Initial pass so underlying keys (e.g. Return/123) never fire or dismiss resize mode
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        val startPos = pointerBottomAnchoredPosition(coords, down.position)
        var lastTotalDx = 0f
        var lastTotalDy = 0f
        currentOnDragState(true)
        currentOnStart()
        try {
          drag(down.id) { change ->
            val currentPos = pointerBottomAnchoredPosition(coords, change.position)
            val totalDx = currentPos.x - startPos.x
            val totalDy = currentPos.y - startPos.y
            if (totalDx != lastTotalDx || totalDy != lastTotalDy) {
              lastTotalDx = totalDx
              lastTotalDy = totalDy
              currentOnDelta(currentEdge, totalDx, totalDy)
            }
            change.consume()
          }
        } finally {
          currentOnDragState(false)
          currentOnEnd()
        }
      }
    }
}

/**
 * Clean iOS-styled side margin gutter rendered opposite the docked keyboard in One-Handed mode.
 * Does not render permanent edge drag rails during typing; offers Expand, Flip Side, Float Mode,
 * and an interactive Size & Move Editor toggle.
 */
@Composable
fun OneHandedSideGutter(
  mode: OneHandedMode,
  theme: KeyboardThemeSpec,
  transparency: Float,
  isResizeEditorOpen: Boolean,
  onToggleSide: () -> Unit,
  onSwitchToFloating: () -> Unit = {},
  onExitOneHanded: () -> Unit,
  onToggleResizeEditor: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val pillBg =
    Color(theme.specialKeyColor).copy(
      alpha = (0.72f - transparency * 0.25f).coerceIn(0.38f, 0.85f)
    )

  Column(
    modifier = modifier
      .fillMaxHeight()
      .padding(vertical = 8.dp, horizontal = 4.dp)
      .testTag("one_handed_side_gutter"),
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

    // 4. Toggle interactive Move & Outer Edge/Corner Resize Mode
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(36.dp)
        .clip(CircleShape)
        .background(
          if (isResizeEditorOpen) Color(theme.accentColor).copy(alpha = 0.22f)
          else pillBg
        )
        .semantics { contentDescription = "Resize and move one-handed keyboard" }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onToggleResizeEditor,
        )
        .testTag("one_handed_scale_toggle"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.AspectRatio,
        contentDescription = "Resize and move keyboard",
        tint = if (isResizeEditorOpen) Color(theme.accentColor) else fnColor.copy(alpha = 0.85f),
        modifier = Modifier.size(17.dp),
      )
    }
  }
}

/**
 * Compact frosted iOS-style edit bar for docked One-Handed mode providing a 2D Move Dragger,
 * live dimension readout, Reset-to-defaults button, and Done dismissal.
 */
@Composable
fun OneHandedEditOverlay(
  widthFraction: Float,
  heightScale: Float,
  theme: KeyboardThemeSpec,
  transparency: Float,
  onMoveStart: () -> Unit = {},
  onMoveDelta: (dxPx: Float, dyPx: Float) -> Unit,
  onMoveEnd: () -> Unit,
  onReset: () -> Unit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = Color(theme.accentColor)
  val fnColor = Color(theme.specialKeyTextColor)
  val cardBg =
    Color(theme.keyColor).copy(alpha = (0.95f - transparency * 0.22f).coerceIn(0.75f, 0.98f))
  val pillBg =
    Color(theme.specialKeyColor).copy(alpha = (0.72f - transparency * 0.2f).coerceIn(0.42f, 0.85f))

  val currentOnMoveStart by rememberUpdatedState(onMoveStart)
  val currentOnMoveDelta by rememberUpdatedState(onMoveDelta)
  val currentOnMoveEnd by rememberUpdatedState(onMoveEnd)
  var dragCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var isMoving by remember { mutableStateOf(false) }

  val widthPct = (widthFraction * 100f).roundToInt()
  val heightPct = (heightScale * 100f).roundToInt()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .shadow(if (theme.showKeyShadow) 3.dp else 0.dp, RoundedCornerShape(14.dp))
      .clip(RoundedCornerShape(14.dp))
      .background(cardBg)
      .border(0.5.dp, accentColor.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .testTag("one_handed_edit_overlay"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Move dragger (vertical position + horizontal side switching)
    Row(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .defaultMinSize(minHeight = 32.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (isMoving) accentColor.copy(alpha = 0.22f) else pillBg)
        .onGloballyPositioned { dragCoords = it }
        .semantics { contentDescription = "Drag to move one-handed keyboard" }
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            down.consume()
            val startPos = pointerBottomAnchoredPosition(dragCoords, down.position)
            var lastTotalDx = 0f
            var lastTotalDy = 0f
            isMoving = true
            currentOnMoveStart()
            try {
              drag(down.id) { change ->
                val currentPos = pointerBottomAnchoredPosition(dragCoords, change.position)
                val totalDx = currentPos.x - startPos.x
                val totalDy = currentPos.y - startPos.y
                if (totalDx != lastTotalDx || totalDy != lastTotalDy) {
                  lastTotalDx = totalDx
                  lastTotalDy = totalDy
                  currentOnMoveDelta(totalDx, totalDy)
                }
                change.consume()
              }
            } finally {
              isMoving = false
              currentOnMoveEnd()
            }
          }
        }
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag("one_handed_move_handle"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      AppleIosMoveArrowsIcon(
        tint = if (isMoving) accentColor else fnColor.copy(alpha = 0.9f),
        modifier = Modifier
          .size(15.dp)
          .semantics { contentDescription = "Move keyboard" },
      )
      Text(
        text = "Move",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isMoving) accentColor else Color(theme.keyTextColor),
        maxLines = 1,
      )
    }

    Text(
      text = "${widthPct}%×${heightPct}%",
      fontFamily = LocalKeyboardFontFamily.current,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Medium,
      color = fnColor.copy(alpha = 0.85f),
      maxLines = 1,
      modifier = Modifier
        .weight(1f)
        .testTag("one_handed_scale_label"),
    )

    // Reset button
    Row(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .defaultMinSize(minHeight = 32.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(pillBg)
        .clickable(onClick = onReset)
        .padding(horizontal = 8.dp, vertical = 5.dp)
        .testTag("one_handed_reset_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.RestartAlt,
        contentDescription = "Reset one-handed layout",
        tint = fnColor.copy(alpha = 0.9f),
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "Reset",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(theme.keyTextColor),
        maxLines = 1,
      )
    }

    // Done button
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onDone)
        .padding(horizontal = 6.dp, vertical = 5.dp)
        .testTag("one_handed_resize_done"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Done",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = accentColor,
      )
    }
  }
}

/**
 * Minimal iOS-style floating keyboard bottom bar containing only the centered Main Dragger,
 * plus an inline Reset button shown strictly while resize handles are active.
 * Keeps top toolbar completely unobstructed.
 */
@Composable
fun FloatingKeyboardFooter(
  theme: KeyboardThemeSpec,
  transparency: Float,
  widthFraction: Float,
  heightScale: Float,
  isResizeControlsVisible: Boolean,
  isDragging: Boolean,
  onToggleResizers: () -> Unit,
  onReset: () -> Unit,
  onDragStart: (pointerRoot: Offset) -> Unit,
  onDragMove: (dxPx: Float, dyPx: Float, pointerRoot: Offset) -> Unit,
  onDragEnd: (pointerRoot: Offset) -> Unit,
  modifier: Modifier = Modifier,
) {
  val fnColor = Color(theme.specialKeyTextColor)
  val accentColor = Color(theme.accentColor)
  val pillBg =
    Color(theme.specialKeyColor).copy(
      alpha = (0.64f - transparency * 0.22f).coerceIn(0.32f, 0.78f)
    )
  val viewConfig = LocalViewConfiguration.current
  val scope = rememberCoroutineScope()

  val currentOnToggleResizers by rememberUpdatedState(onToggleResizers)
  val currentOnDragStart by rememberUpdatedState(onDragStart)
  val currentOnDragMove by rememberUpdatedState(onDragMove)
  val currentOnDragEnd by rememberUpdatedState(onDragEnd)
  var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  val widthPct = (widthFraction * 100f).roundToInt()
  val heightPct = (heightScale * 100f).roundToInt()

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(0.5.dp)
        .background(fnColor.copy(alpha = 0.14f))
    )
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .padding(horizontal = 10.dp),
    ) {
      // Optional compact dimension badge on the left when resizers are visible
      androidx.compose.animation.AnimatedVisibility(
        visible = isResizeControlsVisible && !isDragging,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.CenterStart),
      ) {
        Text(
          text = "${widthPct}%×${heightPct}%",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
          color = fnColor.copy(alpha = 0.72f),
          maxLines = 1,
          modifier = Modifier.testTag("floating_size_label"),
        )
      }

      // Centered Main Dragger: Tap -> toggle outer resizers; Hold/Drag -> move floating keyboard + show dock bubble
      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .width(84.dp)
          .defaultMinSize(minHeight = 34.dp)
          .minimumInteractiveComponentSize()
          .onGloballyPositioned { handleCoords = it }
          .semantics {
            contentDescription = "Drag or tap to resize floating keyboard"
            onClick {
              currentOnToggleResizers()
              true
            }
          }
          .pointerInput(viewConfig.touchSlop) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
              down.consume()
              val downLocal = down.position
              val startAnchored = pointerBottomAnchoredPosition(handleCoords, downLocal)
              var lastAnchored = startAnchored
              var lastRoot = handleCoords?.localToRoot(downLocal) ?: downLocal
              var isDragSession = false
              var dragEnded = false

              val holdJob =
                scope.launch {
                  delay(360L)
                  if (!isDragSession) {
                    isDragSession = true
                    currentOnDragStart(lastRoot)
                  }
                }

              try {
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  val currentAnchored = pointerBottomAnchoredPosition(handleCoords, change.position)
                  val currentRoot = handleCoords?.localToRoot(change.position) ?: change.position

                  if (!change.pressed) {
                    holdJob.cancel()
                    change.consume()
                    if (isDragSession) {
                      dragEnded = true
                      currentOnDragEnd(currentRoot)
                    } else {
                      currentOnToggleResizers()
                    }
                    break
                  }

                  if (
                    !isDragSession &&
                      (currentAnchored - startAnchored).getDistance() > viewConfig.touchSlop
                  ) {
                    holdJob.cancel()
                    isDragSession = true
                    currentOnDragStart(lastRoot)
                  }

                  if (isDragSession) {
                    val dx = currentAnchored.x - lastAnchored.x
                    val dy = currentAnchored.y - lastAnchored.y
                    lastAnchored = currentAnchored
                    lastRoot = currentRoot
                    if (dx != 0f || dy != 0f) {
                      currentOnDragMove(dx, dy, currentRoot)
                    }
                    change.consume()
                  } else {
                    lastRoot = currentRoot
                  }
                }
              } finally {
                holdJob.cancel()
                if (isDragSession && !dragEnded) {
                  currentOnDragEnd(lastRoot)
                }
              }
            }
          }
          .testTag("one_handed_floating_drag_handle"),
        contentAlignment = Alignment.Center,
      ) {
        val barWidth by animateDpAsState(
          targetValue = when {
            isDragging -> 60.dp
            isResizeControlsVisible -> 52.dp
            else -> 44.dp
          },
          animationSpec = spring(stiffness = Spring.StiffnessMedium),
          label = "floating_dragger_width",
        )
        Box(
          modifier = Modifier
            .width(barWidth)
            .height(4.5.dp)
            .clip(CircleShape)
            .background(
              when {
                isDragging || isResizeControlsVisible -> accentColor
                else -> fnColor.copy(alpha = 0.36f)
              }
            )
        )
      }

      // Reset button at CenterEnd while resizers are active (hidden while dragging & on auto-hide)
      androidx.compose.animation.AnimatedVisibility(
        visible = isResizeControlsVisible && !isDragging,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.CenterEnd),
      ) {
        Row(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(26.dp)
            .clip(CircleShape)
            .background(pillBg)
            .clickable(onClick = onReset)
            .padding(horizontal = 8.dp)
            .testTag("floating_reset_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = "Reset floating keyboard",
            tint = fnColor.copy(alpha = 0.9f),
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = "Reset",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color(theme.keyTextColor),
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Bottom-center frosted iOS dock bubble revealed when holding or dragging the floating keyboard.
 * Releasing the floating keyboard inside this bubble returns to Full Keyboard mode.
 */
@Composable
fun FloatingDockDropBubble(
  visible: Boolean,
  isHovered: Boolean,
  theme: KeyboardThemeSpec,
  onBoundsChanged: (Rect?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = Color(theme.accentColor)
  val scale by animateFloatAsState(
    targetValue = if (isHovered) 1.08f else 1.0f,
    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
    label = "dock_bubble_scale",
  )

  if (!visible) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
      onBoundsChanged(null)
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + scaleIn(initialScale = 0.86f),
    exit = fadeOut() + scaleOut(targetScale = 0.86f),
    modifier = modifier,
  ) {
    val bgColor =
      if (isHovered) accentColor
      else Color(theme.keyColor).copy(alpha = if (theme.isDark) 0.92f else 0.95f)
    val contentColor =
      if (isHovered) Color(theme.onAccentColor)
      else Color(theme.keyTextColor)

    Row(
      modifier = Modifier
        .padding(bottom = 8.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .onGloballyPositioned { coords ->
          onBoundsChanged(coords.boundsInRoot())
        }
        .shadow(
          elevation = if (isHovered) 10.dp else 6.dp,
          shape = CircleShape,
          clip = false,
        )
        .clip(CircleShape)
        .background(bgColor)
        .border(
          width = if (isHovered) 1.5.dp else 0.75.dp,
          color = if (isHovered) Color.White.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.35f),
          shape = CircleShape,
        )
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .semantics { contentDescription = "Drop here for full keyboard" }
        .testTag("floating_dock_drop_zone"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = if (isHovered) "Release for Full" else "Full Keyboard",
        fontFamily = LocalKeyboardFontFamily.current,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}
