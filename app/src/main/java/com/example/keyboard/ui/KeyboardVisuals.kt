package com.example.keyboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.ShiftState
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.TrailStyle
import com.example.ui.theme.InterFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val LocalKeyboardFontFamily = staticCompositionLocalOf<FontFamily> { InterFamily }

data class TrailSample(
  val offset: Offset,
  val timestampMs: Long,
)

class KeyBoundsTracker {
  private var rootCoords: LayoutCoordinates? = null
  private val childCoords = HashMap<String, LayoutCoordinates>()
  val rects = HashMap<String, Rect>()

  fun updateRoot(coords: LayoutCoordinates) {
    rootCoords = coords
    recomputeAll()
  }

  fun updateChild(id: String, coords: LayoutCoordinates) {
    childCoords[id] = coords
    val root = rootCoords
    if (root != null && root.isAttached && coords.isAttached) {
      val pos = root.localPositionOf(coords, Offset.Zero)
      rects[id] = Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
    }
  }

  fun remove(id: String) {
    childCoords.remove(id)
    rects.remove(id)
  }

  fun removePrefix(prefix: String) {
    childCoords.keys.removeAll { it.startsWith(prefix) }
    rects.keys.removeAll { it.startsWith(prefix) }
  }

  fun clear() {
    childCoords.clear()
    rects.clear()
  }

  fun recomputeAll() {
    val root = rootCoords ?: return
    if (!root.isAttached) return
    val iterator = childCoords.entries.iterator()
    while (iterator.hasNext()) {
      val (id, coords) = iterator.next()
      if (coords.isAttached) {
        val pos = root.localPositionOf(coords, Offset.Zero)
        rects[id] = Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
      } else {
        iterator.remove()
        rects.remove(id)
      }
    }
  }

  fun findKeyAt(pos: Offset, maxDistPx: Float): String? {
    if (rects.isEmpty()) recomputeAll()
    rects.entries.forEach { (id, rect) ->
      if (rect.contains(pos)) return id
    }
    var bestId: String? = null
    var bestDist = Float.MAX_VALUE
    val maxDistSq = maxDistPx * maxDistPx
    rects.entries.forEach { (id, rect) ->
      val nearestX = pos.x.coerceIn(rect.left, rect.right)
      val nearestY = pos.y.coerceIn(rect.top, rect.bottom)
      val dx = pos.x - nearestX
      val dy = pos.y - nearestY
      val d = dx * dx + dy * dy
      if (d < bestDist) {
        bestDist = d
        bestId = id
      }
    }
    return if (bestDist <= maxDistSq) bestId else null
  }
}

@Composable
fun TrackKeyBoundsEffect(
  id: String,
  bounds: KeyBoundsTracker,
) {
  DisposableEffect(id, bounds) {
    onDispose { bounds.remove(id) }
  }
}

private fun DrawScope.aspectFitRect(targetAspect: Float): Rect {
  val availW = size.width.coerceAtLeast(1f)
  val availH = size.height.coerceAtLeast(1f)
  val availAspect = availW / availH
  val boxW: Float
  val boxH: Float
  if (availAspect > targetAspect) {
    boxH = availH
    boxW = boxH * targetAspect
  } else {
    boxW = availW
    boxH = boxW / targetAspect
  }
  val left = (availW - boxW) * 0.5f
  val top = (availH - boxH) * 0.5f
  return Rect(left, top, left + boxW, top + boxH)
}

@Composable
fun AppleShiftIcon(
  shiftState: ShiftState,
  tint: Color,
  modifier: Modifier = Modifier.size(width = 22.dp, height = 19.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(47f / 40f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height
    val isCaps = shiftState == ShiftState.CAPS_LOCK
    val strokePx = bh * 0.112f

    val topY = t + if (isCaps) bh * 0.04f else bh * 0.08f
    val shoulderY = t + if (isCaps) bh * 0.49f else bh * 0.56f
    val bottomY = t + if (isCaps) bh * 0.74f else bh * 0.91f

    val arrowPath = Path().apply {
      moveTo(l + bw * 0.50f, topY)
      lineTo(l + bw * 0.94f, shoulderY)
      lineTo(l + bw * 0.68f, shoulderY)
      lineTo(l + bw * 0.68f, bottomY)
      lineTo(l + bw * 0.32f, bottomY)
      lineTo(l + bw * 0.32f, shoulderY)
      lineTo(l + bw * 0.06f, shoulderY)
      close()
    }

    val cornerEffect = PathEffect.cornerPathEffect(bh * 0.11f)
    val outlineStroke = Stroke(
      width = strokePx,
      cap = StrokeCap.Round,
      join = StrokeJoin.Round,
      pathEffect = cornerEffect,
    )

    when (shiftState) {
      ShiftState.OFF -> {
        drawPath(path = arrowPath, color = tint, style = outlineStroke)
      }
      ShiftState.SINGLE -> {
        drawPath(path = arrowPath, color = tint, style = Fill)
        drawPath(path = arrowPath, color = tint, style = outlineStroke)
      }
      ShiftState.CAPS_LOCK -> {
        drawPath(path = arrowPath, color = tint, style = Fill)
        drawPath(path = arrowPath, color = tint, style = outlineStroke)
        val barH = bh * 0.115f
        drawRoundRect(
          color = tint,
          topLeft = Offset(l + bw * 0.30f, t + bh * 0.855f),
          size = Size(bw * 0.40f, barH),
          cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
        )
      }
    }
  }
}

@Composable
fun AppleDeleteIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(width = 23.dp, height = 19.5.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(41f / 35f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height

    val strokePx = bh * 0.105f
    val cornerEffect = PathEffect.cornerPathEffect(bh * 0.145f)

    val topY = t + bh * 0.10f
    val botY = t + bh * 0.90f
    val midY = t + bh * 0.50f
    val tipX = l + bw * 0.06f
    val shoulderX = l + bw * 0.34f
    val rightX = l + bw * 0.94f

    val badgePath = Path().apply {
      moveTo(shoulderX, topY)
      lineTo(rightX, topY)
      lineTo(rightX, botY)
      lineTo(shoulderX, botY)
      lineTo(tipX, midY)
      close()
    }
    drawPath(
      path = badgePath,
      color = tint,
      style = Stroke(
        width = strokePx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = cornerEffect,
      ),
    )

    val cx = (shoulderX + rightX) * 0.5f - bw * 0.01f
    val crossR = bh * 0.165f
    drawLine(
      color = tint,
      start = Offset(cx - crossR, midY - crossR),
      end = Offset(cx + crossR, midY + crossR),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(cx + crossR, midY - crossR),
      end = Offset(cx - crossR, midY + crossR),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun AppleStripChevronIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(width = 9.dp, height = 14.dp),
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
      moveTo(w * 0.22f, h * 0.14f)
      lineTo(w * 0.78f, h * 0.50f)
      lineTo(w * 0.22f, h * 0.86f)
    }
    drawPath(
      path = path,
      color = tint,
      style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
fun AppleReturnIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(width = 21.dp, height = 18.5.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(59f / 52f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height

    val strokePx = bh * 0.108f
    val topY = t + bh * 0.12f
    val shaftY = t + bh * 0.62f
    val hookStartX = l + bw * 0.54f
    val tailX = l + bw * 0.90f
    val tipX = l + bw * 0.09f
    val cornerEffect = PathEffect.cornerPathEffect(bh * 0.12f)

    // Authentic iOS hooked return arrow matching top-bar hook -> 90° down -> 90° left -> < arrowhead
    val returnPath = Path().apply {
      moveTo(hookStartX, topY)
      lineTo(tailX, topY)
      lineTo(tailX, shaftY)
      lineTo(tipX, shaftY)
    }

    val barbEndX = tipX + bw * 0.25f
    val barbH = bh * 0.27f
    val arrowHeadPath = Path().apply {
      moveTo(barbEndX, shaftY - barbH)
      lineTo(tipX, shaftY)
      lineTo(barbEndX, shaftY + barbH)
    }

    drawPath(
      path = returnPath,
      color = tint,
      style = Stroke(
        width = strokePx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = cornerEffect,
      ),
    )
    drawPath(
      path = arrowHeadPath,
      color = tint,
      style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
fun AppleIosEmojiIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(21.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(1f)
    val s = box.width
    val cx = box.center.x
    val cy = box.center.y

    val eyeW = s * 0.095f
    val eyeH = s * 0.16f
    val eyeSpacingX = s * 0.165f
    val eyeY = cy - s * 0.135f

    val mouthHalfW = s * 0.255f
    val mouthTopY = cy + s * 0.055f
    val mouthCtrlY = cy + s * 0.37f

    val mouthPath = Path().apply {
      moveTo(cx - mouthHalfW, mouthTopY)
      quadraticTo(cx, mouthTopY + s * 0.045f, cx + mouthHalfW, mouthTopY)
      cubicTo(
        cx + mouthHalfW * 0.86f,
        mouthCtrlY,
        cx - mouthHalfW * 0.86f,
        mouthCtrlY,
        cx - mouthHalfW,
        mouthTopY,
      )
      close()
    }

    if (isDark) {
      val r = s * 0.46f
      val solidFacePath = Path().apply {
        fillType = PathFillType.EvenOdd
        addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        addOval(
          Rect(
            cx - eyeSpacingX - eyeW * 0.54f,
            eyeY - eyeH * 0.54f,
            cx - eyeSpacingX + eyeW * 0.54f,
            eyeY + eyeH * 0.54f,
          )
        )
        addOval(
          Rect(
            cx + eyeSpacingX - eyeW * 0.54f,
            eyeY - eyeH * 0.54f,
            cx + eyeSpacingX + eyeW * 0.54f,
            eyeY + eyeH * 0.54f,
          )
        )
        addPath(mouthPath)
      }
      drawPath(path = solidFacePath, color = tint, style = Fill)
    } else {
      val r = s * 0.44f
      val strokePx = s * 0.088f
      drawCircle(
        color = tint,
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = strokePx),
      )
      drawOval(
        color = tint,
        topLeft = Offset(cx - eyeSpacingX - eyeW * 0.5f, eyeY - eyeH * 0.5f),
        size = Size(eyeW, eyeH),
      )
      drawOval(
        color = tint,
        topLeft = Offset(cx + eyeSpacingX - eyeW * 0.5f, eyeY - eyeH * 0.5f),
        size = Size(eyeW, eyeH),
      )
      drawPath(
        path = mouthPath,
        color = tint,
        style = Stroke(
          width = s * 0.072f,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
      )
    }
  }
}

@Composable
fun AppleIosGlobeIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(21.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(56f / 57f)
    val s = minOf(box.width, box.height)
    val cx = box.center.x
    val cy = box.center.y
    val r = s * 0.44f
    val strokePx = s * 0.076f
    val innerStrokePx = strokePx * 0.92f

    val circlePath = Path().apply {
      addOval(Rect(cx - r, cy - r, cx + r, cy + r))
    }

    clipPath(circlePath) {
      // Equator and central meridian
      drawLine(
        color = tint,
        start = Offset(cx - r, cy),
        end = Offset(cx + r, cy),
        strokeWidth = innerStrokePx,
      )
      drawLine(
        color = tint,
        start = Offset(cx, cy - r),
        end = Offset(cx, cy + r),
        strokeWidth = innerStrokePx,
      )
      // Elliptical vertical longitude lines
      drawOval(
        color = tint,
        topLeft = Offset(cx - r * 0.48f, cy - r),
        size = Size(r * 0.96f, 2f * r),
        style = Stroke(width = innerStrokePx),
      )
      // Gently curved top & bottom latitude lines
      val topLat = Path().apply {
        moveTo(cx - r * 0.95f, cy - r * 0.56f)
        quadraticTo(cx, cy - r * 0.28f, cx + r * 0.95f, cy - r * 0.56f)
      }
      val botLat = Path().apply {
        moveTo(cx - r * 0.95f, cy + r * 0.56f)
        quadraticTo(cx, cy + r * 0.28f, cx + r * 0.95f, cy + r * 0.56f)
      }
      drawPath(path = topLat, color = tint, style = Stroke(width = innerStrokePx))
      drawPath(path = botLat, color = tint, style = Stroke(width = innerStrokePx))
    }

    drawCircle(
      color = tint,
      radius = r,
      center = Offset(cx, cy),
      style = Stroke(width = strokePx),
    )
  }
}

@Composable
fun AppleIosClipboardIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(38f / 46f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height

    val strokePx = bh * 0.095f
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

    val boardLeft = l + bw * 0.10f
    val boardRight = l + bw * 0.90f
    val boardTop = t + bh * 0.15f
    val boardBottom = t + bh * 0.93f
    val boardR = bh * 0.12f

    val clipW = bw * 0.44f
    val clipLeft = l + (bw - clipW) * 0.5f
    val clipRight = clipLeft + clipW
    val clipTop = t + bh * 0.05f
    val clipBottom = t + bh * 0.22f
    val clipR = bh * 0.07f

    if (isDark) {
      val solidPath = Path().apply {
        fillType = PathFillType.EvenOdd
        // Board body
        addRoundRect(
          RoundRect(
            boardLeft,
            boardTop,
            boardRight,
            boardBottom,
            CornerRadius(boardR, boardR),
          )
        )
        // Top clamp clip
        addRoundRect(
          RoundRect(
            clipLeft,
            clipTop,
            clipRight,
            clipBottom,
            CornerRadius(clipR, clipR),
          )
        )
        // Clip inner cutout notch
        val notchW = clipW * 0.42f
        val notchH = (clipBottom - clipTop) * 0.38f
        val notchLeft = l + (bw - notchW) * 0.5f
        val notchTop = clipTop + (clipBottom - clipTop) * 0.30f
        addRoundRect(
          RoundRect(
            notchLeft,
            notchTop,
            notchLeft + notchW,
            notchTop + notchH,
            CornerRadius(notchH * 0.5f, notchH * 0.5f),
          )
        )
        // Two horizontal cutout document lines
        val lineH = bh * 0.072f
        val lineR = lineH * 0.5f
        addRoundRect(
          RoundRect(
            l + bw * 0.26f,
            t + bh * 0.44f,
            l + bw * 0.74f,
            t + bh * 0.44f + lineH,
            CornerRadius(lineR, lineR),
          )
        )
        addRoundRect(
          RoundRect(
            l + bw * 0.26f,
            t + bh * 0.62f,
            l + bw * 0.60f,
            t + bh * 0.62f + lineH,
            CornerRadius(lineR, lineR),
          )
        )
      }
      drawPath(path = solidPath, color = tint, style = Fill)
    } else {
      val boardPath = Path().apply {
        moveTo(clipRight, boardTop)
        lineTo(boardRight - boardR, boardTop)
        arcTo(
          rect = Rect(boardRight - 2f * boardR, boardTop, boardRight, boardTop + 2f * boardR),
          startAngleDegrees = 270f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(boardRight, boardBottom - boardR)
        arcTo(
          rect = Rect(boardRight - 2f * boardR, boardBottom - 2f * boardR, boardRight, boardBottom),
          startAngleDegrees = 0f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(boardLeft + boardR, boardBottom)
        arcTo(
          rect = Rect(boardLeft, boardBottom - 2f * boardR, boardLeft + 2f * boardR, boardBottom),
          startAngleDegrees = 90f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(boardLeft, boardTop + boardR)
        arcTo(
          rect = Rect(boardLeft, boardTop, boardLeft + 2f * boardR, boardTop + 2f * boardR),
          startAngleDegrees = 180f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(clipLeft, boardTop)
      }
      drawPath(path = boardPath, color = tint, style = stroke)

      drawRoundRect(
        color = tint,
        topLeft = Offset(clipLeft, clipTop),
        size = Size(clipW, clipBottom - clipTop),
        cornerRadius = CornerRadius(clipR, clipR),
        style = stroke,
      )

      val lineInset = l + bw * 0.28f
      val lineRight = l + bw * 0.72f
      drawLine(
        color = tint.copy(alpha = 0.85f),
        start = Offset(lineInset, t + bh * 0.47f),
        end = Offset(lineRight, t + bh * 0.47f),
        strokeWidth = strokePx * 0.95f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = tint.copy(alpha = 0.85f),
        start = Offset(lineInset, t + bh * 0.65f),
        end = Offset(lineRight - bw * 0.14f, t + bh * 0.65f),
        strokeWidth = strokePx * 0.95f,
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
fun AppleIosGearIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(1f)
    val s = box.width
    val cx = box.center.x
    val cy = box.center.y

    val strokePx = s * 0.092f
    val outerR = s * 0.46f
    val innerR = s * 0.35f
    val holeR = s * 0.165f

    val numTeeth = 6
    val gearPath = Path()
    val stepAngle = 360.0 / numTeeth
    val toothWidthAngle = stepAngle * 0.40

    for (i in 0 until numTeeth) {
      val baseAngle = i * stepAngle
      val a0 = Math.toRadians(baseAngle - toothWidthAngle * 0.5)
      val a1 = Math.toRadians(baseAngle + toothWidthAngle * 0.5)
      val a2 = Math.toRadians(baseAngle + stepAngle * 0.5 - toothWidthAngle * 0.5)

      val p0 = Offset(cx + (outerR * Math.cos(a0)).toFloat(), cy + (outerR * Math.sin(a0)).toFloat())
      val p1 = Offset(cx + (outerR * Math.cos(a1)).toFloat(), cy + (outerR * Math.sin(a1)).toFloat())
      val p2 = Offset(cx + (innerR * Math.cos(a2)).toFloat(), cy + (innerR * Math.sin(a2)).toFloat())

      if (i == 0) {
        gearPath.moveTo(p0.x, p0.y)
      } else {
        gearPath.lineTo(p0.x, p0.y)
      }
      gearPath.lineTo(p1.x, p1.y)
      gearPath.lineTo(p2.x, p2.y)
    }
    gearPath.close()

    val cornerEffect = PathEffect.cornerPathEffect(s * 0.08f)

    if (isDark) {
      val solidGearPath = Path().apply {
        fillType = PathFillType.EvenOdd
        addPath(gearPath)
        addOval(Rect(cx - holeR, cy - holeR, cx + holeR, cy + holeR))
      }
      drawPath(path = solidGearPath, color = tint, style = Fill)
      drawPath(
        path = gearPath,
        color = tint,
        style = Stroke(
          width = strokePx * 0.6f,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
          pathEffect = cornerEffect,
        ),
      )
    } else {
      drawPath(
        path = gearPath,
        color = tint,
        style = Stroke(
          width = strokePx,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
          pathEffect = cornerEffect,
        ),
      )
      drawCircle(
        color = tint,
        radius = holeR,
        center = Offset(cx, cy),
        style = Stroke(width = strokePx),
      )
    }
  }
}

@Composable
fun AppleIosMicIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(21.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(50f / 73f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height

    val strokeWidth = bw * 0.135f
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

    val capWidth = bw * 0.42f
    val capHeight = bh * 0.54f
    val capLeft = l + (bw - capWidth) * 0.5f
    val capTop = t + bh * 0.06f

    if (isDark) {
      val fillPad = strokeWidth * 0.35f
      val solidW = capWidth + fillPad * 2f
      val solidH = capHeight + fillPad * 2f
      val solidR = solidW * 0.5f
      drawRoundRect(
        color = tint,
        topLeft = Offset(capLeft - fillPad, capTop - fillPad),
        size = Size(solidW, solidH),
        cornerRadius = CornerRadius(solidR, solidR),
        style = Fill,
      )
    } else {
      val capRadius = capWidth * 0.5f
      drawRoundRect(
        color = tint,
        topLeft = Offset(capLeft, capTop),
        size = Size(capWidth, capHeight),
        cornerRadius = CornerRadius(capRadius, capRadius),
        style = stroke,
      )
    }

    val cradleLeft = l + bw * 0.10f
    val cradleRight = l + bw * 0.90f
    val cradleR = (cradleRight - cradleLeft) * 0.5f
    val cradleBottom = t + bh * 0.77f
    val arcCenterY = cradleBottom - cradleR
    val arcTop = cradleBottom - 2f * cradleR
    val cradleArmTop = t + bh * 0.38f

    val cradlePath = Path().apply {
      moveTo(cradleLeft, cradleArmTop)
      lineTo(cradleLeft, arcCenterY)
      arcTo(
        rect = Rect(cradleLeft, arcTop, cradleRight, cradleBottom),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -180f,
        forceMoveTo = false,
      )
      lineTo(cradleRight, cradleArmTop)
    }
    drawPath(path = cradlePath, color = tint, style = stroke)

    val cx = l + bw * 0.5f
    val baseY = t + bh * 0.93f
    drawLine(
      color = tint,
      start = Offset(cx, cradleBottom),
      end = Offset(cx, baseY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(l + bw * 0.18f, baseY),
      end = Offset(l + bw * 0.82f, baseY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun DynamicEnterKeyContent(
  actionType: ImeActionType,
  tint: Color,
  fontSizeSp: Float = 15f,
) {
  when (actionType) {
    ImeActionType.SEARCH -> {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = "Search",
        tint = tint,
        modifier = Modifier.size(21.dp),
      )
    }
    ImeActionType.GO -> {
      Text(
        text = "Go",
        color = tint,
        fontFamily = LocalKeyboardFontFamily.current,
        fontWeight = FontWeight.Medium,
        fontSize = fontSizeSp.sp,
        letterSpacing = 0.sp,
        maxLines = 1,
        softWrap = false,
      )
    }
    ImeActionType.SEND, ImeActionType.RETURN -> {
      AppleReturnIcon(tint = tint)
    }
    ImeActionType.NEXT -> {
      Text(
        text = "Next",
        color = tint,
        fontFamily = LocalKeyboardFontFamily.current,
        fontWeight = FontWeight.Medium,
        fontSize = fontSizeSp.sp,
        letterSpacing = 0.sp,
        maxLines = 1,
        softWrap = false,
      )
    }
    ImeActionType.DONE -> {
      Text(
        text = "Done",
        color = tint,
        fontFamily = LocalKeyboardFontFamily.current,
        fontWeight = FontWeight.Medium,
        fontSize = fontSizeSp.sp,
        letterSpacing = 0.sp,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun GestureTrailOverlay(
  trailPoints: List<TrailSample>,
  fadeAlpha: Float,
  trailStyle: TrailStyle,
  trailWidthDp: Float,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    if (trailPoints.size < 2 || fadeAlpha <= 0.01f) return@Canvas

    val baseWidthPx = trailWidthDp.dp.toPx()
    val n = trailPoints.size

    when (trailStyle) {
      TrailStyle.CLASSIC_RIBBON -> {
        for (i in 1 until n) {
          val progress = i.toFloat() / (n - 1).coerceAtLeast(1)
          val p0 = trailPoints[i - 1].offset
          val p1 = trailPoints[i].offset
          val segAlpha = (0.18f + 0.78f * progress * progress) * fadeAlpha
          val segWidth = baseWidthPx * (0.25f + 0.85f * progress)

          drawLine(
            color = accentColor.copy(alpha = segAlpha.coerceIn(0f, 1f)),
            start = p0,
            end = p1,
            strokeWidth = segWidth,
            cap = StrokeCap.Round,
          )
        }
        val tip = trailPoints.last().offset
        drawCircle(
          color = Color.White.copy(alpha = (0.55f * fadeAlpha).coerceIn(0f, 1f)),
          radius = baseWidthPx * 0.45f,
          center = tip,
        )
      }

      TrailStyle.NEON_GLOW -> {
        val path = Path().apply {
          moveTo(trailPoints.first().offset.x, trailPoints.first().offset.y)
          for (i in 1 until n) {
            val prev = trailPoints[i - 1].offset
            val curr = trailPoints[i].offset
            val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
            quadraticTo(prev.x, prev.y, mid.x, mid.y)
          }
          lineTo(trailPoints.last().offset.x, trailPoints.last().offset.y)
        }
        drawPath(
          path = path,
          brush = Brush.linearGradient(
            colors = listOf(
              accentColor.copy(alpha = 0.05f * fadeAlpha),
              accentColor.copy(alpha = 0.45f * fadeAlpha),
            ),
            start = trailPoints.first().offset,
            end = trailPoints.last().offset,
          ),
          style = Stroke(width = baseWidthPx * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
          path = path,
          brush = Brush.linearGradient(
            colors = listOf(
              accentColor.copy(alpha = 0.15f * fadeAlpha),
              Color.White.copy(alpha = 0.92f * fadeAlpha),
            ),
            start = trailPoints.first().offset,
            end = trailPoints.last().offset,
          ),
          style = Stroke(width = baseWidthPx * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
          color = accentColor.copy(alpha = 0.35f * fadeAlpha),
          radius = baseWidthPx * 1.4f,
          center = trailPoints.last().offset,
        )
      }

      TrailStyle.SPARK_DOTS -> {
        for (i in 1 until n) {
          val progress = i.toFloat() / (n - 1).coerceAtLeast(1)
          val p0 = trailPoints[i - 1].offset
          val p1 = trailPoints[i].offset
          drawLine(
            color = accentColor.copy(alpha = (0.5f * progress * fadeAlpha).coerceIn(0f, 1f)),
            start = p0,
            end = p1,
            strokeWidth = baseWidthPx * 0.45f,
            cap = StrokeCap.Round,
          )
          if (i % 2 == 0 || i == n - 1) {
            val radius = baseWidthPx * (0.28f + 0.55f * progress)
            drawCircle(
              color = accentColor.copy(alpha = (0.85f * progress * fadeAlpha).coerceIn(0f, 1f)),
              radius = radius,
              center = p1,
            )
            drawCircle(
              color = Color.White.copy(alpha = (0.7f * progress * fadeAlpha).coerceIn(0f, 1f)),
              radius = radius * 0.42f,
              center = p1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun KeyPopupBubble(
  label: String,
  keyRect: Rect,
  theme: KeyboardThemeSpec,
  animation: KeyPopupAnimation,
  containerWidthPx: Float,
  fontSizeSp: Float = 30f,
) {
  val density = LocalDensity.current
  val animScale = remember(label, keyRect) { Animatable(if (animation == KeyPopupAnimation.NONE) 1f else 0.75f) }

  LaunchedEffect(label, keyRect, animation) {
    when (animation) {
      KeyPopupAnimation.SPRING_BOUNCE -> {
        animScale.snapTo(0.72f)
        animScale.animateTo(
          targetValue = 1f,
          animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh,
          ),
        )
      }
      KeyPopupAnimation.CRISP_SNAP -> {
        animScale.snapTo(0.84f)
        animScale.animateTo(1f, animationSpec = tween(durationMillis = 70))
      }
      KeyPopupAnimation.SUBTLE_SCALE -> {
        animScale.snapTo(0.92f)
        animScale.animateTo(1f, animationSpec = tween(durationMillis = 110))
      }
      KeyPopupAnimation.NONE -> animScale.snapTo(1f)
    }
  }

  val keyWidthDp = with(density) { keyRect.width.toDp() }
  val keyHeightDp = with(density) { keyRect.height.toDp() }
  val bubbleWidthDp = (keyWidthDp * 1.30f).coerceIn(52.dp, 64.dp)
  val bubbleHeightDp = (keyHeightDp * 1.32f).coerceIn(58.dp, 72.dp)
  val bubbleWidthPx = with(density) { bubbleWidthDp.toPx() }
  val bubbleHeightPx = with(density) { bubbleHeightDp.toPx() }
  val liftOffsetPx = with(density) { 10.dp.toPx() }

  val targetX = (keyRect.center.x - bubbleWidthPx / 2f)
    .coerceIn(4f, (containerWidthPx - bubbleWidthPx - 4f).coerceAtLeast(4f))
  val targetY = keyRect.top - bubbleHeightPx + liftOffsetPx

  Box(
    modifier = Modifier
      .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
      .size(width = bubbleWidthDp, height = bubbleHeightDp)
      .graphicsLayer {
        scaleX = animScale.value
        scaleY = animScale.value
        transformOrigin = TransformOrigin(0.5f, 1f)
      }
      .shadow(
        elevation = 10.dp,
        shape = RoundedCornerShape(12.dp),
        clip = false,
        ambientColor = Color.Black.copy(alpha = if (theme.isDark) 0.45f else 0.16f),
        spotColor = Color.Black.copy(alpha = if (theme.isDark) 0.55f else 0.22f),
      )
      .clip(RoundedCornerShape(12.dp))
      .background(Color(theme.popupBgColor)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = Color(theme.popupTextColor),
      fontFamily = LocalKeyboardFontFamily.current,
      fontWeight = FontWeight.Normal,
      fontSize = fontSizeSp.sp,
      letterSpacing = (-0.5).sp,
      style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
      maxLines = 1,
      softWrap = false,
    )
  }
}

@Composable
fun AccentSelectorBar(
  alternates: List<String>,
  selectedIndex: Int,
  keyRect: Rect,
  theme: KeyboardThemeSpec,
  containerWidthPx: Float,
  charScale: Float = 1f,
) {
  val density = LocalDensity.current
  val cellWidthDp = 38.dp
  val barHeightDp = 48.dp
  val barWidthPx = with(density) { (cellWidthDp * alternates.size + 8.dp).toPx() }
  val barHeightPx = with(density) { barHeightDp.toPx() }

  val x = (keyRect.center.x - barWidthPx / 2f)
    .coerceIn(6f, (containerWidthPx - barWidthPx - 6f).coerceAtLeast(6f))
  val y = keyRect.top - barHeightPx - with(density) { 6.dp.toPx() }

  Row(
    modifier = Modifier
      .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
      .height(barHeightDp)
      .shadow(10.dp, RoundedCornerShape(12.dp))
      .clip(RoundedCornerShape(12.dp))
      .background(Color(theme.popupBgColor))
      .padding(horizontal = 4.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    alternates.forEachIndexed { idx, ch ->
      val active = idx == selectedIndex
      Box(
        modifier = Modifier
          .width(cellWidthDp)
          .fillMaxHeight()
          .clip(RoundedCornerShape(8.dp))
          .background(if (active) Color(theme.accentColor) else Color.Transparent),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = ch,
          color = if (active) Color.White else Color(theme.popupTextColor),
          fontFamily = LocalKeyboardFontFamily.current,
          fontWeight = FontWeight.Normal,
          fontSize = (21f * charScale.coerceIn(0.8f, 1.2f)).sp,
          style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
        )
      }
    }
  }
}

@Composable
fun SuggestionStrip(
  suggestions: List<String>,
  liveSwipeWord: String?,
  theme: KeyboardThemeSpec,
  stripHeight: Dp = 40.dp,
  transparency: Float = 0f,
  isToolsExpanded: Boolean = false,
  isClipboardActive: Boolean = false,
  showVoiceKey: Boolean = false,
  quickPasteText: String? = null,
  pinnedQuickSnippet: String? = null,
  onToggleTools: () -> Unit = {},
  onOpenClipboard: () -> Unit = {},
  onOpenVoice: (() -> Unit)? = null,
  onOpenSettings: () -> Unit = {},
  onQuickPasteClick: (String) -> Unit = {},
  onDismissQuickPaste: () -> Unit = {},
  onSuggestionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val chevronRotation by animateFloatAsState(
    targetValue = if (isToolsExpanded) 180f else 0f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
    label = "strip_chevron_rot",
  )

  val functionKeyIconColor = Color(theme.specialKeyTextColor)

  val activeQuickClip =
    when {
      !quickPasteText.isNullOrBlank() && liveSwipeWord == null -> quickPasteText to false
      !pinnedQuickSnippet.isNullOrBlank() && liveSwipeWord == null -> pinnedQuickSnippet to true
      else -> null
    }

  val slots = remember(suggestions, liveSwipeWord) {
    val s0 = suggestions.getOrNull(1) ?: ""
    val s1 = liveSwipeWord ?: suggestions.getOrNull(0) ?: ""
    val s2 = suggestions.getOrNull(2) ?: ""
    listOf(s0, s1, s2)
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(stripHeight)
      .background(Color.Transparent)
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // Left '>' arrow toggle: sleek Apple-style chevron shrunk to 9.dp x 14.dp
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .width(30.dp)
        .fillMaxHeight()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onToggleTools,
        )
        .testTag("strip_tools_toggle"),
      contentAlignment = Alignment.Center,
    ) {
      AppleStripChevronIcon(
        tint = functionKeyIconColor,
        modifier = Modifier
          .size(width = 9.dp, height = 14.dp)
          .graphicsLayer { rotationZ = chevronRotation },
      )
    }

    AnimatedContent(
      targetState = isToolsExpanded,
      transitionSpec = {
        (fadeIn(tween(170)) + slideInHorizontally(tween(180)) { -it / 6 }) togetherWith
          (fadeOut(tween(130)) + slideOutHorizontally(tween(150)) { -it / 8 })
      },
      label = "strip_tools_swap",
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight(),
    ) { toolsShown ->
      if (toolsShown) {
        // Expanded minimal iOS icon toolbar: Clipboard, Voice Typing, and Settings gear
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          IosStripIconTool(
            contentDescription = "Clipboard",
            active = isClipboardActive,
            tint = functionKeyIconColor,
            onClick = onOpenClipboard,
            modifier = Modifier
              .width(42.dp)
              .fillMaxHeight()
              .testTag("strip_clipboard_button"),
          ) {
            AppleIosClipboardIcon(
              tint = if (isClipboardActive) Color(theme.accentColor) else functionKeyIconColor,
              isDark = theme.isDark,
            )
          }
          if (onOpenVoice != null) {
            IosStripIconTool(
              contentDescription = "Google Voice Typing",
              active = false,
              tint = functionKeyIconColor,
              onClick = onOpenVoice,
              modifier = Modifier
                .width(42.dp)
                .fillMaxHeight()
                .testTag("strip_tools_voice_button"),
            ) {
              AppleIosMicIcon(
                tint = functionKeyIconColor,
                isDark = theme.isDark,
              )
            }
          }
          IosStripIconTool(
            contentDescription = "Settings",
            active = false,
            tint = functionKeyIconColor,
            onClick = onOpenSettings,
            modifier = Modifier
              .width(42.dp)
              .fillMaxHeight()
              .testTag("strip_settings_button"),
          ) {
            AppleIosGearIcon(
              tint = functionKeyIconColor,
              isDark = theme.isDark,
            )
          }
        }
      } else {
        // Normal Suggestions (with optional borderless, icon-free Quick-Paste suggestion)
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (activeQuickClip != null) {
            val (clipText, isPinned) = activeQuickClip
            val keyCircleAlpha = (1f - transparency * 0.35f).coerceIn(0.62f, 1f)
            val keyCircleColor = Color(theme.keyColor).copy(alpha = keyCircleAlpha)
            Row(
              modifier = Modifier
                .widthIn(max = 185.dp)
                .fillMaxHeight(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier
                  .weight(1f, fill = false)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(7.dp))
                  .clickable { onQuickPasteClick(clipText) }
                  .padding(start = 6.dp, end = 4.dp)
                  .testTag("strip_quick_paste_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                if (isPinned) {
                  Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Pinned snippet",
                    tint = Color(theme.suggestionTextColor).copy(alpha = 0.68f),
                    modifier = Modifier.size(13.dp),
                  )
                }
                Text(
                  text = clipText.replace('\n', ' ').trim(),
                  color = Color(theme.suggestionTextColor).copy(alpha = 0.96f),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontWeight = FontWeight.Medium,
                  fontSize = 14.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (!isPinned) {
                // Key-styled small circular X dismiss container
                Box(
                  modifier = Modifier
                    .size(26.dp)
                    .clickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      onClick = onDismissQuickPaste,
                    )
                    .testTag("strip_quick_paste_dismiss"),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier = Modifier
                      .size(20.dp)
                      .shadow(
                        elevation = if (theme.showKeyShadow) 1.5.dp else 0.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color(theme.keyShadowColor),
                        spotColor = Color(theme.keyShadowColor),
                      )
                      .clip(CircleShape)
                      .background(keyCircleColor),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Close,
                      contentDescription = "Dismiss copied suggestion",
                      tint = Color(theme.keyTextColor).copy(alpha = 0.78f),
                      modifier = Modifier.size(12.dp),
                    )
                  }
                }
              }
            }

            Box(
              modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
            )

            Spacer(modifier = Modifier.width(2.dp))

            // Remaining top 2 suggestions alongside quick-paste chip
            val compactSlots = listOf(slots[1], slots[2])
            compactSlots.forEachIndexed { idx, word ->
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(7.dp))
                  .clickable(enabled = word.isNotBlank()) { onSuggestionClick(word) }
                  .testTag("suggestion_slot_$idx"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = word,
                  color = Color(theme.suggestionTextColor).copy(alpha = if (idx == 0) 0.96f else 0.86f),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                  fontSize = 14.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
              if (idx == 0) {
                Box(
                  modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
                )
              }
            }
          } else {
            slots.forEachIndexed { index, word ->
              val isCenter = index == 1
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(7.dp))
                  .background(
                    if (isCenter && liveSwipeWord != null) {
                      Color(theme.accentColor).copy(alpha = 0.16f)
                    } else {
                      Color.Transparent
                    }
                  )
                  .clickable(enabled = word.isNotBlank()) { onSuggestionClick(word) }
                  .testTag("suggestion_slot_$index"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = word,
                  color =
                    if (isCenter && liveSwipeWord != null) Color(theme.suggestionHighlightColor)
                    else Color(theme.suggestionTextColor).copy(alpha = if (isCenter) 0.96f else 0.86f),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                  fontSize = 15.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
              if (index < 2) {
                Box(
                  modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
                )
              }
            }
          }
        }
      }
    }

    if (showVoiceKey && onOpenVoice != null && !isToolsExpanded) {
      Box(
        modifier = Modifier
          .width(1.dp)
          .height(16.dp)
          .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
      )
      IosStripIconTool(
        contentDescription = "Google Voice Typing",
        active = false,
        tint = functionKeyIconColor,
        onClick = onOpenVoice,
        modifier = Modifier
          .width(40.dp)
          .fillMaxHeight()
          .testTag("strip_voice_button"),
      ) {
        AppleIosMicIcon(
          tint = functionKeyIconColor,
          isDark = theme.isDark,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun IosStripIconTool(
  contentDescription: String,
  active: Boolean,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  iconContent: @Composable () -> Unit,
) {
  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .semantics { this.contentDescription = contentDescription }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    iconContent()
  }
}

@Composable
private fun IosStripIconTool(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  active: Boolean,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  IosStripIconTool(
    contentDescription = contentDescription,
    active = active,
    tint = tint,
    onClick = onClick,
    modifier = modifier,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (active) tint else tint.copy(alpha = 0.78f),
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun AppleKeycap(
  label: String,
  isSpecial: Boolean,
  isPressed: Boolean,
  isHighlighted: Boolean = false,
  customBgColor: Color? = null,
  customTextColor: Color? = null,
  theme: KeyboardThemeSpec,
  fontSizeSp: Float = 22f,
  transparency: Float = 0f,
  modifier: Modifier = Modifier,
  content: (@Composable () -> Unit)? = null,
) {
  val shape = RoundedCornerShape(theme.keyCornerRadiusDp.dp)
  val keyAlpha =
    if (isHighlighted || isPressed) 1f
    else (1f - transparency * 0.40f).coerceIn(0.58f, 1f)

  val baseBg =
    when {
      customBgColor != null -> customBgColor.copy(alpha = keyAlpha)
      isHighlighted -> Color(theme.accentColor)
      isPressed && isSpecial -> Color(theme.specialKeyPressedColor)
      isPressed -> Color(theme.keyPressedColor)
      isSpecial -> Color(theme.specialKeyColor).copy(alpha = keyAlpha)
      else -> Color(theme.keyColor).copy(alpha = keyAlpha)
    }

  val textColor =
    when {
      customTextColor != null -> customTextColor
      isHighlighted -> Color(theme.onAccentColor)
      isSpecial -> Color(theme.specialKeyTextColor)
      else -> Color(theme.keyTextColor)
    }

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = tween(durationMillis = 55),
    label = "key_scale",
  )

  val shadowAlpha =
    ((if (theme.isDark) 0.72f else 0.56f) * (1f - transparency * 0.65f)).coerceIn(0.14f, 0.85f)

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .drawBehind {
        if (theme.showKeyShadow) {
          val radiusPx = theme.keyCornerRadiusDp.dp.toPx()
          val shadowDropPx = 1.5.dp.toPx()
          val keyHeightPx = (size.height - shadowDropPx).coerceAtLeast(1f)
          val keyPath = Path().apply {
            addRoundRect(
              RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = keyHeightPx,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
              )
            )
          }
          // Clip out the keycap body so the shadow ONLY draws along the bottom 1.5dp lip
          // and never darkens or muddies translucent keycaps.
          clipPath(keyPath, clipOp = ClipOp.Difference) {
            drawRoundRect(
              color = Color(theme.keyShadowColor).copy(alpha = shadowAlpha),
              topLeft = Offset(0f, shadowDropPx),
              size = Size(size.width, keyHeightPx),
              cornerRadius = CornerRadius(radiusPx, radiusPx),
            )
          }
        }
      },
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = if (theme.showKeyShadow) 1.5.dp else 0.dp)
        .clip(shape)
        .background(baseBg)
        .then(
          if (theme.showKeyBorder) {
            Modifier.border(0.75.dp, Color(theme.keyBorderColor), shape)
          } else {
            Modifier
          }
        ),
      contentAlignment = Alignment.Center,
    ) {
      if (content != null) {
        content()
      } else {
        Text(
          text = label,
          color = textColor,
          fontFamily = LocalKeyboardFontFamily.current,
          fontWeight = if (isSpecial) FontWeight.Medium else FontWeight.Normal,
          fontSize = fontSizeSp.sp,
          letterSpacing = if (isSpecial) 0.sp else (-0.25).sp,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Visible,
          style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
        )
      }
    }
  }
}

private val NUMPAD_SUBLETTERS = mapOf(
  "2" to "ABC",
  "3" to "DEF",
  "4" to "GHI",
  "5" to "JKL",
  "6" to "MNO",
  "7" to "PQRS",
  "8" to "TUV",
  "9" to "WXYZ",
  "0" to "+",
  "*" to "ABC",
)

@Composable
fun NumberPadLayer(
  theme: KeyboardThemeSpec,
  actionType: ImeActionType,
  keyHeight: Dp,
  rowGap: Dp,
  keyGap: Dp = 6.dp,
  transparency: Float,
  charScale: Float = 1f,
  cancelToken: Int = 0,
  isInputActive: () -> Boolean = { true },
  onCharacterTap: (String) -> Unit,
  onBackspaceDownFeedback: () -> Unit = {},
  onBackspaceTap: () -> Unit,
  onBackspaceRepeatStart: () -> Unit = {},
  onBackspaceRepeatStep: (Boolean) -> Unit = { onBackspaceTap() },
  onBackspaceRepeatEnd: () -> Unit = {},
  onBackspaceRepeatFeedback: (Boolean) -> Unit = {},
  onActionTap: () -> Unit,
  onSwitchToAbc: () -> Unit,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val bounds = remember { KeyBoundsTracker() }
  var pressedKey by remember { mutableStateOf<String?>(null) }

  val currentOnChar by rememberUpdatedState(onCharacterTap)
  val currentOnBackspaceDownFeedback by rememberUpdatedState(onBackspaceDownFeedback)
  val currentOnBackspace by rememberUpdatedState(onBackspaceTap)
  val currentOnBackspaceRepeatStart by rememberUpdatedState(onBackspaceRepeatStart)
  val currentOnBackspaceRepeatStep by rememberUpdatedState(onBackspaceRepeatStep)
  val currentOnBackspaceRepeatEnd by rememberUpdatedState(onBackspaceRepeatEnd)
  val currentOnBackspaceRepeatFeedback by rememberUpdatedState(onBackspaceRepeatFeedback)
  val currentOnAction by rememberUpdatedState(onActionTap)
  val currentOnAbc by rememberUpdatedState(onSwitchToAbc)
  val currentIsInputActive by rememberUpdatedState(isInputActive)

  val digitRows = listOf(
    listOf("1", "2", "3", "-"),
    listOf("4", "5", "6", ","),
    listOf("7", "8", "9", "__DEL__"),
    listOf("*", "0", ".", "__ACTION__"),
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 4.dp)
      .onGloballyPositioned { bounds.updateRoot(it) }
      .pointerInput(cancelToken) {
        val maxDistPx = with(density) { 44.dp.toPx() }
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startKey = bounds.findKeyAt(down.position, maxDistPx) ?: return@awaitEachGesture
          down.consume()
          pressedKey = startKey
          if (startKey == "__DEL__") {
            currentOnBackspaceDownFeedback()
          }

          var longTriggered = false
          var backspaceRepeatStarted = false
          var longJob: Job? = null
          try {
            longJob =
              when (startKey) {
                "__DEL__" -> {
                  scope.launch {
                    delay(300L)
                    if (!isActive || !currentIsInputActive()) return@launch
                    longTriggered = true
                    backspaceRepeatStarted = true
                    currentOnBackspaceRepeatStart()
                    currentOnBackspaceRepeatFeedback(true)
                    delay(50L)
                    var tick = 1
                    while (isActive && currentIsInputActive()) {
                      currentOnBackspaceRepeatStep(false)
                      currentOnBackspaceRepeatFeedback(tick % 2 == 0)
                      tick++
                      delay(if (tick <= 8) 50L else 42L)
                    }
                  }
                }
                "0", "*", "__ACTION__" -> {
                  scope.launch {
                    delay(420L)
                    longTriggered = true
                    when (startKey) {
                      "0" -> currentOnChar("+")
                      "*", "__ACTION__" -> currentOnAbc()
                    }
                  }
                }
                else -> null
              }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                longJob?.cancel()
                change.consume()
                if (!longTriggered) {
                  val target = bounds.findKeyAt(change.position, maxDistPx) ?: startKey
                  when (target) {
                    "__DEL__" -> currentOnBackspace()
                    "__ACTION__" -> currentOnAction()
                    else -> currentOnChar(target)
                  }
                }
                break
              }
            }
          } finally {
            longJob?.cancel()
            if (backspaceRepeatStarted) {
              currentOnBackspaceRepeatEnd()
            }
            pressedKey = null
          }
        }
      },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(rowGap),
    ) {
      digitRows.forEach { row ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(keyHeight),
          horizontalArrangement = Arrangement.spacedBy(keyGap),
        ) {
          row.forEach { item ->
            when (item) {
              "__DEL__" -> {
                TrackKeyBoundsEffect("__DEL__", bounds)
                Box(
                  modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .onGloballyPositioned { bounds.updateChild("__DEL__", it) }
                    .testTag("numpad_backspace"),
                ) {
                  AppleKeycap(
                    label = "",
                    isSpecial = true,
                    isPressed = pressedKey == "__DEL__",
                    theme = theme,
                    transparency = transparency,
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    AppleDeleteIcon(
                      tint = Color(theme.specialKeyTextColor),
                      modifier = Modifier.size(21.dp),
                    )
                  }
                }
              }
              "__ACTION__" -> {
                val effectiveAction =
                  if (actionType == ImeActionType.RETURN) ImeActionType.DONE else actionType
                val actionFontSp =
                  (if (keyHeight < 38.dp) 13.5f else 15f) *
                    (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
                TrackKeyBoundsEffect("__ACTION__", bounds)
                Box(
                  modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .onGloballyPositioned { bounds.updateChild("__ACTION__", it) }
                    .testTag("numpad_action"),
                ) {
                  AppleKeycap(
                    label = "",
                    isSpecial = true,
                    isPressed = pressedKey == "__ACTION__",
                    isHighlighted = true,
                    theme = theme,
                    transparency = transparency,
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    DynamicEnterKeyContent(
                      actionType = effectiveAction,
                      tint = Color(theme.onAccentColor),
                      fontSizeSp = actionFontSp,
                    )
                  }
                }
              }
              else -> {
                val isSideOp = item in listOf("-", ",", "*", ".")
                val weight = if (item in listOf("-", ",")) 0.85f else 1f
                val sub = NUMPAD_SUBLETTERS[item]
                TrackKeyBoundsEffect(item, bounds)
                Box(
                  modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .onGloballyPositioned { bounds.updateChild(item, it) }
                    .testTag("numpad_$item"),
                ) {
                  val scaledNumSize = (if (isSideOp) 20f else 23f) * charScale.coerceIn(0.75f, 1.35f)
                  AppleKeycap(
                    label = item,
                    isSpecial = isSideOp,
                    isPressed = pressedKey == item,
                    theme = theme,
                    fontSizeSp = scaledNumSize,
                    transparency = transparency,
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(
                        text = item,
                        color = Color(if (isSideOp) theme.specialKeyTextColor else theme.keyTextColor),
                        fontFamily = LocalKeyboardFontFamily.current,
                        fontWeight = FontWeight.Normal,
                        fontSize = scaledNumSize.sp,
                        lineHeight = (scaledNumSize * 1.05f).sp,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                      )
                      if (sub != null && keyHeight >= 40.dp) {
                        Text(
                          text = sub,
                          color = Color(theme.keyTextColor).copy(alpha = 0.55f),
                          fontFamily = LocalKeyboardFontFamily.current,
                          fontWeight = FontWeight.Bold,
                          fontSize = (9f * (1f + (charScale - 1f) * 0.4f).coerceIn(0.85f, 1.15f)).sp,
                          letterSpacing = 0.6.sp,
                          lineHeight = 10.sp,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
