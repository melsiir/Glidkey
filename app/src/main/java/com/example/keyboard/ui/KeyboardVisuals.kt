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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class TrailSample(
  val offset: Offset,
  val timestampMs: Long,
)

/**
 * Reliable low-level tap gesture for IME keys that never stalls on layer changes or micro-jitter,
 * and avoids Material clickable/focusable overhead inside non-focusable IME windows.
 */
@Composable
fun Modifier.keyboardTapGesture(
  key1: Any? = Unit,
  onPressChange: (Boolean) -> Unit = {},
  onTap: () -> Unit,
  onLongPressRepeat: (() -> Unit)? = null,
  onLongPressOnce: (() -> Unit)? = null,
): Modifier {
  val scope = rememberCoroutineScope()
  val currentOnPress by rememberUpdatedState(onPressChange)
  val currentOnTap by rememberUpdatedState(onTap)
  val currentRepeat by rememberUpdatedState(onLongPressRepeat)
  val currentLongOnce by rememberUpdatedState(onLongPressOnce)

  return this.pointerInput(key1) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      down.consume()
      currentOnPress(true)
      var longTriggered = false

      val longJob =
        if (currentRepeat != null || currentLongOnce != null) {
          scope.launch {
            delay(380L)
            longTriggered = true
            if (currentLongOnce != null) {
              currentLongOnce?.invoke()
            } else {
              while (true) {
                currentRepeat?.invoke()
                delay(70L)
              }
            }
          }
        } else {
          null
        }

      while (true) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) {
          longJob?.cancel()
          change.consume()
          currentOnPress(false)
          if (!longTriggered) {
            currentOnTap()
          }
          break
        }
      }
    }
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
fun DynamicEnterKeyContent(
  actionType: ImeActionType,
  tint: Color,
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
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
      )
    }
    ImeActionType.SEND -> {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.Send,
        contentDescription = "Send",
        tint = tint,
        modifier = Modifier.size(19.dp),
      )
    }
    ImeActionType.NEXT -> {
      Text(
        text = "Next",
        color = tint,
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
      )
    }
    ImeActionType.DONE -> {
      Text(
        text = "Done",
        color = tint,
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
      )
    }
    ImeActionType.RETURN -> {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
        contentDescription = "Return",
        tint = tint,
        modifier = Modifier.size(20.dp),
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
        color = Color(theme.keyShadowColor).copy(alpha = 0.35f),
        shape = RoundedCornerShape(10.dp),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = Color(theme.popupTextColor),
      fontFamily = InterFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 30.sp,
      letterSpacing = (-0.4).sp,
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
        color = Color(theme.keyShadowColor).copy(alpha = 0.4f),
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
          fontFamily = InterFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 20.sp,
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

  val bgAlpha = (1f - transparency * 0.78f).coerceIn(0.25f, 1f)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(stripHeight)
      .background(Color(theme.suggestionBarBg).copy(alpha = bgAlpha))
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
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
          .then(
            if (word.isNotBlank()) {
              Modifier.keyboardTapGesture(key1 = word to index, onTap = { onSuggestionClick(word) })
            } else {
              Modifier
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
          fontFamily = InterFamily,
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
    else (1f - transparency * 0.34f).coerceIn(0.62f, 1f)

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
      isHighlighted -> Color.White
      isSpecial -> Color(theme.specialKeyTextColor)
      else -> Color(theme.keyTextColor)
    }

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = tween(durationMillis = 55),
    label = "key_scale",
  )

  val frostedBorder = theme.showKeyBorder || transparency > 0.05f
  val borderColor =
    if (theme.showKeyBorder) Color(theme.keyBorderColor)
    else if (theme.isDark) Color.White.copy(alpha = 0.16f)
    else Color.White.copy(alpha = 0.65f)

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
  ) {
    if (theme.showKeyShadow) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = 1.5.dp)
          .clip(shape)
          .background(
            Color(theme.keyShadowColor).copy(
              alpha = ((if (theme.isDark) 0.85f else 0.72f) * keyAlpha).coerceIn(0.2f, 1f)
            )
          )
      )
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = if (theme.showKeyShadow) 1.5.dp else 0.dp)
        .clip(shape)
        .background(baseBg)
        .then(
          if (frostedBorder) {
            Modifier.border(0.75.dp, borderColor, shape)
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
          fontFamily = InterFamily,
          fontWeight = if (isSpecial) FontWeight.Medium else FontWeight.Normal,
          fontSize = fontSizeSp.sp,
          letterSpacing = (-0.25).sp,
          maxLines = 1,
        )
      }
    }
  }
}

private val EMOJI_CATEGORIES = listOf(
  "Smileys" to listOf(
    "😀", "😃", "😄", "😁", "😅", "😂", "🤣", "😊", "😇", "🙂",
    "😉", "😍", "🥰", "😘", "😋", "😜", "🤪", "😎", "🤩", "🥳",
    "🤔", "🤫", "🤗", "😴", "😌", "😢", "😭", "😤", "🤯", "🥺",
  ),
  "Gestures" to listOf(
    "👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞", "🤟", "🤘",
    "👌", "🤌", "👋", "🫶", "💪", "☝️", "👆", "👇", "👈", "👉",
  ),
  "Hearts" to listOf(
    "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "💖", "✨",
    "🔥", "💫", "⭐", "🌟", "💥", "💯", "🎉", "🎊", "🏆", "🎯",
  ),
  "Nature" to listOf(
    "🌸", "🌺", "🌻", "🌹", "🌿", "🍀", "🍁", "🌊", "🌈", "☀️",
    "🌙", "⛅", "❄️", "⚡", "🐶", "🐱", "🦊", "🦋", "🐝", "🐼",
  ),
  "Objects" to listOf(
    "☕", "🍵", "🍕", "🍔", "🍎", "🍓", "🍰", "🎧", "📱", "💻",
    "⌨️", "🎨", "📸", "🚀", "✈️", "🚗", "🏡", "⌚", "💡", "🔑",
  ),
)

@Composable
fun EmojiKeyboardLayer(
  theme: KeyboardThemeSpec,
  totalHeight: Dp,
  transparency: Float,
  onEmojiClick: (String) -> Unit,
  onBackToAbc: () -> Unit,
  onBackspace: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedCategory by remember { mutableIntStateOf(0) }
  val emojis = EMOJI_CATEGORIES[selectedCategory].second

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(totalHeight)
      .padding(horizontal = 6.dp, vertical = 4.dp),
  ) {
    // Non-focusable category pills (prevents IME touch/focus stalls)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(32.dp)
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      EMOJI_CATEGORIES.forEachIndexed { index, (title, _) ->
        val selected = selectedCategory == index
        Box(
          modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              if (selected) Color(theme.accentColor).copy(alpha = 0.18f) else Color.Transparent
            )
            .keyboardTapGesture(key1 = "cat_$index", onTap = { selectedCategory = index })
            .padding(horizontal = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = title,
            fontFamily = InterFamily,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color =
              if (selected) Color(theme.accentColor)
              else Color(theme.keyTextColor).copy(alpha = 0.72f),
          )
        }
      }
    }

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 42.dp),
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      items(emojis, key = { it }) { emoji ->
        Box(
          modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .keyboardTapGesture(key1 = emoji, onTap = { onEmojiClick(emoji) }),
          contentAlignment = Alignment.Center,
        ) {
          Text(text = emoji, fontSize = 23.sp)
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .padding(top = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      var abcPressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .width(74.dp)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "emoji_abc",
            onPressChange = { abcPressed = it },
            onTap = onBackToAbc,
          )
          .testTag("emoji_back_abc"),
      ) {
        AppleKeycap(
          label = "ABC",
          isSpecial = true,
          isPressed = abcPressed,
          theme = theme,
          fontSizeSp = 15f,
          transparency = transparency,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      var delPressed by remember { mutableStateOf(false) }
      Box(
        modifier = Modifier
          .width(56.dp)
          .fillMaxHeight()
          .keyboardTapGesture(
            key1 = "emoji_del",
            onPressChange = { delPressed = it },
            onTap = onBackspace,
            onLongPressRepeat = onBackspace,
          )
          .testTag("emoji_backspace"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = delPressed,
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
)

@Composable
fun NumberPadLayer(
  theme: KeyboardThemeSpec,
  actionType: ImeActionType,
  keyHeight: Dp,
  rowGap: Dp,
  transparency: Float,
  onCharacterTap: (String) -> Unit,
  onBackspaceTap: () -> Unit,
  onActionTap: () -> Unit,
  onSwitchToAbc: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(rowGap),
  ) {
    val digitRows = listOf(
      listOf("1", "2", "3", "-"),
      listOf("4", "5", "6", ","),
      listOf("7", "8", "9", "__DEL__"),
      listOf("*", "0", ".", "__ACTION__"),
    )

    digitRows.forEach { row ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(keyHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        row.forEach { item ->
          when (item) {
            "__DEL__" -> {
              var pressed by remember { mutableStateOf(false) }
              Box(
                modifier = Modifier
                  .weight(0.85f)
                  .fillMaxHeight()
                  .keyboardTapGesture(
                    key1 = "numpad_del",
                    onPressChange = { pressed = it },
                    onTap = onBackspaceTap,
                    onLongPressRepeat = onBackspaceTap,
                  )
                  .testTag("numpad_backspace"),
              ) {
                AppleKeycap(
                  label = "",
                  isSpecial = true,
                  isPressed = pressed,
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
              var pressed by remember { mutableStateOf(false) }
              val effectiveAction =
                if (actionType == ImeActionType.RETURN) ImeActionType.DONE else actionType
              Box(
                modifier = Modifier
                  .weight(0.85f)
                  .fillMaxHeight()
                  .keyboardTapGesture(
                    key1 = "numpad_action",
                    onPressChange = { pressed = it },
                    onTap = onActionTap,
                    onLongPressOnce = onSwitchToAbc,
                  )
                  .testTag("numpad_action"),
              ) {
                AppleKeycap(
                  label = "",
                  isSpecial = true,
                  isPressed = pressed,
                  isHighlighted = true,
                  theme = theme,
                  transparency = transparency,
                  modifier = Modifier.fillMaxSize(),
                ) {
                  DynamicEnterKeyContent(actionType = effectiveAction, tint = Color.White)
                }
              }
            }
            else -> {
              val isSideOp = item in listOf("-", ",", "*", ".")
              val weight = if (item in listOf("-", ",")) 0.85f else 1f
              var pressed by remember { mutableStateOf(false) }
              val sub = NUMPAD_SUBLETTERS[item]
              Box(
                modifier = Modifier
                  .weight(weight)
                  .fillMaxHeight()
                  .keyboardTapGesture(
                    key1 = "numpad_$item",
                    onPressChange = { pressed = it },
                    onTap = { onCharacterTap(item) },
                    onLongPressOnce =
                      if (item == "0") ({ onCharacterTap("+") })
                      else if (item == "*") ({ onSwitchToAbc() })
                      else null,
                  )
                  .testTag("numpad_$item"),
              ) {
                AppleKeycap(
                  label = item,
                  isSpecial = isSideOp,
                  isPressed = pressed,
                  theme = theme,
                  fontSizeSp = if (isSideOp) 20f else 23f,
                  transparency = transparency,
                  modifier = Modifier.fillMaxSize(),
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                      text = item,
                      color = Color(if (isSideOp) theme.specialKeyTextColor else theme.keyTextColor),
                      fontFamily = InterFamily,
                      fontWeight = FontWeight.Normal,
                      fontSize = if (isSideOp) 20.sp else 23.sp,
                      lineHeight = 24.sp,
                    )
                    if (sub != null && keyHeight >= 40.dp) {
                      Text(
                        text = sub,
                        color = Color(theme.keyTextColor).copy(alpha = 0.55f),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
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
