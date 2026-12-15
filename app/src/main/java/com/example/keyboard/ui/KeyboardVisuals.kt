package com.example.keyboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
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

@Composable
fun AppleShiftIcon(
  shiftState: ShiftState,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(20.dp)) {
    val w = size.width
    val h = size.height
    val isCaps = shiftState == ShiftState.CAPS_LOCK
    val topY = if (isCaps) h * 0.08f else h * 0.14f
    val shoulderY = if (isCaps) h * 0.46f else h * 0.52f
    val bottomY = if (isCaps) h * 0.72f else h * 0.84f

    val arrowPath = Path().apply {
      moveTo(w * 0.50f, topY)
      lineTo(w * 0.88f, shoulderY)
      lineTo(w * 0.67f, shoulderY)
      lineTo(w * 0.67f, bottomY)
      lineTo(w * 0.33f, bottomY)
      lineTo(w * 0.33f, shoulderY)
      lineTo(w * 0.12f, shoulderY)
      close()
    }

    when (shiftState) {
      ShiftState.OFF -> {
        drawPath(
          path = arrowPath,
          color = tint,
          style = Stroke(width = 1.75.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
      }
      ShiftState.SINGLE -> {
        drawPath(path = arrowPath, color = tint, style = Fill)
        drawPath(
          path = arrowPath,
          color = tint,
          style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round),
        )
      }
      ShiftState.CAPS_LOCK -> {
        drawPath(path = arrowPath, color = tint, style = Fill)
        drawPath(
          path = arrowPath,
          color = tint,
          style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round),
        )
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.33f, h * 0.81f),
          size = Size(w * 0.34f, h * 0.11f),
          cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
      }
    }
  }
}

@Composable
fun AppleReturnIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(width = 20.dp, height = 15.dp),
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokePx = 1.85.dp.toPx()
    val tailTopY = h * 0.16f
    val shaftY = h * 0.60f
    val hookStartX = w * 0.56f
    val tailX = w * 0.88f
    val tipX = w * 0.12f
    val r = minOf(2.2.dp.toPx(), (shaftY - tailTopY) * 0.45f)
    val chevronW = w * 0.22f
    val chevronH = h * 0.28f

    val returnPath =
      Path().apply {
        moveTo(hookStartX, tailTopY)
        lineTo(tailX - r, tailTopY)
        arcTo(
          rect = Rect(
            left = tailX - 2f * r,
            top = tailTopY,
            right = tailX,
            bottom = tailTopY + 2f * r,
          ),
          startAngleDegrees = 270f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(tailX, shaftY - r)
        arcTo(
          rect = Rect(
            left = tailX - 2f * r,
            top = shaftY - 2f * r,
            right = tailX,
            bottom = shaftY,
          ),
          startAngleDegrees = 0f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
        lineTo(tipX, shaftY)
      }

    val chevronPath =
      Path().apply {
        moveTo(tipX + chevronW, shaftY - chevronH)
        lineTo(tipX, shaftY)
        lineTo(tipX + chevronW, shaftY + chevronH)
      }

    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(path = returnPath, color = tint, style = stroke)
    drawPath(path = chevronPath, color = tint, style = stroke)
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

  val bubbleWidthDp = 52.dp
  val bubbleHeightDp = 60.dp
  val bubbleWidthPx = with(density) { bubbleWidthDp.toPx() }
  val bubbleHeightPx = with(density) { bubbleHeightDp.toPx() }
  val liftOffsetPx = with(density) { 8.dp.toPx() }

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
      .shadow(8.dp, RoundedCornerShape(10.dp))
      .clip(RoundedCornerShape(10.dp))
      .background(Color(theme.popupBgColor))
      .border(
        width = 0.75.dp,
        color = Color(theme.keyShadowColor).copy(alpha = 0.28f),
        shape = RoundedCornerShape(10.dp),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = Color(theme.popupTextColor),
      fontFamily = LocalKeyboardFontFamily.current,
      fontWeight = FontWeight.Normal,
      fontSize = fontSizeSp.sp,
      letterSpacing = (-0.4).sp,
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
      .border(
        width = 0.75.dp,
        color = Color(theme.keyShadowColor).copy(alpha = 0.35f),
        shape = RoundedCornerShape(12.dp),
      )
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
  onSuggestionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val slots = remember(suggestions, liveSwipeWord) {
    val s0 = suggestions.getOrNull(1) ?: ""
    val s1 = liveSwipeWord ?: suggestions.getOrNull(0) ?: ""
    val s2 = suggestions.getOrNull(2) ?: ""
    listOf(s0, s1, s2)
  }

  val currentSlots by rememberUpdatedState(slots)
  val currentOnClick by rememberUpdatedState(onSuggestionClick)
  val bounds = remember { KeyBoundsTracker() }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(stripHeight)
      .background(Color.Transparent)
      .onGloballyPositioned { bounds.updateRoot(it) }
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          down.consume()
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
              change.consume()
              val pos = change.position
              bounds.recomputeAll()
              val hitIdx = bounds.rects.entries.firstOrNull { (_, r) -> r.contains(pos) }?.key?.toIntOrNull()
              val word = hitIdx?.let { currentSlots.getOrNull(it) }.orEmpty()
              if (word.isNotBlank()) {
                currentOnClick(word)
              }
              break
            }
          }
        }
      }
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    slots.forEachIndexed { index, word ->
      val isCenter = index == 1
      val slotId = index.toString()
      TrackKeyBoundsEffect(slotId, bounds)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .onGloballyPositioned { bounds.updateChild(slotId, it) }
          .clip(RoundedCornerShape(7.dp))
          .background(
            if (isCenter && liveSwipeWord != null) {
              Color(theme.accentColor).copy(alpha = 0.16f)
            } else {
              Color.Transparent
            }
          )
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

private val EMOJI_CATEGORIES = listOf(
  "Smileys" to listOf(
    "😀", "😃", "😄", "😁", "😅", "😂", "🤣",
    "😊", "😇", "🙂", "😉", "😍", "🥰", "😘",
    "😋", "😜", "🤪", "😎", "🤩", "🥳", "🤔",
    "🤗", "😴", "😌", "😢", "😭", "🤯", "🥺",
  ),
  "Hands" to listOf(
    "👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️",
    "🤞", "🤟", "🤘", "👌", "🤌", "👋", "🫶",
    "💪", "☝️", "👆", "👇", "👈", "👉", "✍️",
    "🫡", "🫲", "🖐️", "✋", "👊", "✊", "🫂",
  ),
  "Hearts" to listOf(
    "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤",
    "🤍", "💖", "✨", "🔥", "💫", "⭐", "🌟",
    "💥", "💯", "🎉", "🎊", "🏆", "🎯", "💎",
    "⚡", "🌈", "☀️", "🌙", "❄️", "🍀", "🌹",
  ),
  "Food" to listOf(
    "☕", "🍵", "🍕", "🍔", "🍟", "🌮", "🍣",
    "🍎", "🍓", "🍉", "🍇", "🍑", "🥑", "🥐",
    "🍰", "🎂", "🍫", "🍩", "🍪", "🍦", "🍿",
    "🥤", "🧃", "🍯", "🥗", "🍜", "🍝", "🧁",
  ),
  "Travel" to listOf(
    "📱", "💻", "⌨️", "🎧", "📸", "⌚", "💡",
    "🔑", "🎨", "🎮", "⚽", "🏀", "🎵", "📚",
    "🚀", "✈️", "🚗", "🚲", "🏡", "🏖️", "⛰️",
    "🌍", "🛸", "⛵", "🎁", "🛍️", "📌", "🔔",
  ),
)

private const val EMOJI_BACK_ABC = "__emoji_abc__"
private const val EMOJI_BACKSPACE = "__emoji_del__"
private const val EMOJI_CAT_PREFIX = "__emoji_cat_"

@Composable
fun EmojiKeyboardLayer(
  theme: KeyboardThemeSpec,
  totalHeight: Dp,
  transparency: Float,
  charScale: Float = 1f,
  keyGap: Dp = 5.dp,
  cancelToken: Int = 0,
  isInputActive: () -> Boolean = { true },
  onEmojiClick: (String) -> Unit,
  onBackToAbc: () -> Unit,
  onBackspace: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  var selectedCategory by remember { mutableIntStateOf(0) }
  val emojis = EMOJI_CATEGORIES[selectedCategory].second
  val emojiRows = remember(selectedCategory) { emojis.chunked(7) }
  val compactHeight = totalHeight < 210.dp

  val bounds = remember { KeyBoundsTracker() }
  var pressedId by remember { mutableStateOf<String?>(null) }

  val currentOnEmoji by rememberUpdatedState(onEmojiClick)
  val currentOnBack by rememberUpdatedState(onBackToAbc)
  val currentOnBackspace by rememberUpdatedState(onBackspace)
  val currentIsInputActive by rememberUpdatedState(isInputActive)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(totalHeight)
      .padding(horizontal = 6.dp, vertical = 4.dp)
      .onGloballyPositioned { bounds.updateRoot(it) }
      .pointerInput(cancelToken) {
        val maxDistPx = with(density) { 20.dp.toPx() }
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startHit = bounds.findKeyAt(down.position, maxDistPx) ?: return@awaitEachGesture
          down.consume()
          pressedId = startHit

          var longTriggered = false
          var repeatJob: Job? = null
          try {
            if (startHit == EMOJI_BACKSPACE) {
              repeatJob =
                scope.launch {
                  delay(380L)
                  longTriggered = true
                  while (isActive && currentIsInputActive()) {
                    currentOnBackspace(true)
                    delay(70L)
                  }
                }
            }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                repeatJob?.cancel()
                change.consume()
                if (!longTriggered) {
                  val target = bounds.findKeyAt(change.position, maxDistPx) ?: startHit
                  when {
                    target == EMOJI_BACK_ABC -> currentOnBack()
                    target == EMOJI_BACKSPACE -> currentOnBackspace(false)
                    target.startsWith(EMOJI_CAT_PREFIX) -> {
                      val idx = target.removePrefix(EMOJI_CAT_PREFIX).toIntOrNull()
                      if (idx != null && idx in EMOJI_CATEGORIES.indices) {
                        selectedCategory = idx
                      }
                    }
                    target.startsWith("em_") -> {
                      val emoji = target.removePrefix("em_")
                      if (emoji.isNotEmpty()) currentOnEmoji(emoji)
                    }
                  }
                }
                break
              }
            }
          } finally {
            repeatJob?.cancel()
            pressedId = null
          }
        }
      },
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Category Pills Row (non-scrolling, zero touch contention)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 26.dp else 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EMOJI_CATEGORIES.forEachIndexed { index, (title, _) ->
          val selected = selectedCategory == index
          val catId = "$EMOJI_CAT_PREFIX$index"
          TrackKeyBoundsEffect(catId, bounds)
          Box(
            modifier = Modifier
              .weight(1f)
              .height(if (compactHeight) 24.dp else 28.dp)
              .onGloballyPositioned { bounds.updateChild(catId, it) }
              .clip(RoundedCornerShape(14.dp))
              .background(
                if (selected) Color(theme.accentColor).copy(alpha = 0.20f)
                else if (pressedId == catId) Color(theme.specialKeyPressedColor).copy(alpha = 0.5f)
                else Color.Transparent
              ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = title,
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = if (compactHeight) 10.5.sp else 11.5.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color =
                if (selected) Color(theme.accentColor)
                else Color(theme.keyTextColor).copy(alpha = 0.78f),
            )
          }
        }
      }

      // 4x7 Crisp Emoji Grid
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(vertical = if (compactHeight) 2.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        emojiRows.forEach { rowEmojis ->
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            rowEmojis.forEach { emoji ->
              androidx.compose.runtime.key(selectedCategory, emoji) {
                val id = "em_$emoji"
                val isPressed = pressedId == id
                TrackKeyBoundsEffect(id, bounds)
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { bounds.updateChild(id, it) }
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      if (isPressed) Color(theme.keyPressedColor).copy(alpha = 0.75f)
                      else Color.Transparent
                    )
                    .testTag("emoji_cell_$emoji"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(text = emoji, fontSize = if (compactHeight) 18.sp else 23.sp)
                }
              }
            }
          }
        }
      }

      // Bottom ABC + Backspace Bar
      val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 34.dp else 42.dp)
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackKeyBoundsEffect(EMOJI_BACK_ABC, bounds)
        Box(
          modifier = Modifier
            .weight(1.3f)
            .fillMaxHeight()
            .onGloballyPositioned { bounds.updateChild(EMOJI_BACK_ABC, it) }
            .testTag("emoji_back_abc"),
        ) {
          AppleKeycap(
            label = "ABC",
            isSpecial = true,
            isPressed = pressedId == EMOJI_BACK_ABC,
            theme = theme,
            fontSizeSp = (if (compactHeight) 13.5f else 15f) * modScale,
            transparency = transparency,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Spacer(modifier = Modifier.weight(6.2f))
        TrackKeyBoundsEffect(EMOJI_BACKSPACE, bounds)
        Box(
          modifier = Modifier
            .weight(1.3f)
            .fillMaxHeight()
            .onGloballyPositioned { bounds.updateChild(EMOJI_BACKSPACE, it) }
            .testTag("emoji_backspace"),
        ) {
          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = pressedId == EMOJI_BACKSPACE,
            theme = theme,
            transparency = transparency,
            modifier = Modifier.fillMaxSize(),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Backspace,
              contentDescription = "Delete",
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(if (compactHeight) 17.dp else 20.dp),
            )
          }
        }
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
  onBackspaceTap: (Boolean) -> Unit,
  onActionTap: () -> Unit,
  onSwitchToAbc: () -> Unit,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val bounds = remember { KeyBoundsTracker() }
  var pressedKey by remember { mutableStateOf<String?>(null) }

  val currentOnChar by rememberUpdatedState(onCharacterTap)
  val currentOnBackspace by rememberUpdatedState(onBackspaceTap)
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
          var longTriggered = false

          var longJob: Job? = null
          try {
            longJob =
              when (startKey) {
                "__DEL__" -> {
                  scope.launch {
                    delay(380L)
                    longTriggered = true
                    while (isActive && currentIsInputActive()) {
                      currentOnBackspace(true)
                      delay(70L)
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
                    "__DEL__" -> currentOnBackspace(false)
                    "__ACTION__" -> currentOnAction()
                    else -> currentOnChar(target)
                  }
                }
                break
              }
            }
          } finally {
            longJob?.cancel()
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
                    Icon(
                      imageVector = Icons.AutoMirrored.Outlined.Backspace,
                      contentDescription = "Delete",
                      tint = Color(theme.specialKeyTextColor),
                      modifier = Modifier.size(20.dp),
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
