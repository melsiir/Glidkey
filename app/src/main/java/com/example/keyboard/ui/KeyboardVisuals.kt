package com.example.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.TrailStyle
import com.example.ui.theme.InterFamily
import com.example.ui.theme.PlusJakartaSansFamily
import kotlin.math.roundToInt

data class TrailSample(
  val offset: Offset,
  val timestampMs: Long,
)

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
        // Smooth bright tip cap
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
  val bubbleHeightDp = 62.dp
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
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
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
      fontFamily = PlusJakartaSansFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 28.sp,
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
          fontFamily = PlusJakartaSansFamily,
          fontWeight = FontWeight.Medium,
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
  onSuggestionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val slots = remember(suggestions, liveSwipeWord) {
    val s0 = suggestions.getOrNull(1) ?: ""
    val s1 = liveSwipeWord ?: suggestions.getOrNull(0) ?: ""
    val s2 = suggestions.getOrNull(2) ?: ""
    listOf(s0, s1, s2)
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(40.dp)
      .background(Color(theme.suggestionBarBg))
      .padding(horizontal = 6.dp, vertical = 4.dp),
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
              Color(theme.accentColor).copy(alpha = 0.14f)
            } else {
              Color.Transparent
            }
          )
          .clickable(enabled = word.isNotBlank()) { onSuggestionClick(word) }
          .testTag("suggestion_slot_$index"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isCenter && liveSwipeWord != null) word else word,
          color =
            if (isCenter && (liveSwipeWord != null || word.isNotBlank())) {
              if (liveSwipeWord != null) Color(theme.suggestionHighlightColor)
              else Color(theme.suggestionTextColor)
            } else {
              Color(theme.suggestionTextColor).copy(alpha = 0.88f)
            },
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
            .height(18.dp)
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
  theme: KeyboardThemeSpec,
  fontSizeSp: Float = 21f,
  modifier: Modifier = Modifier,
  content: (@Composable () -> Unit)? = null,
) {
  val shape = RoundedCornerShape(theme.keyCornerRadiusDp.dp)
  val baseBg =
    when {
      isHighlighted -> Color(theme.accentColor)
      isPressed && isSpecial -> Color(theme.specialKeyPressedColor)
      isPressed -> Color(theme.keyPressedColor)
      isSpecial -> Color(theme.specialKeyColor)
      else -> Color(theme.keyColor)
    }

  val textColor =
    when {
      isHighlighted -> Color.White
      isSpecial -> Color(theme.specialKeyTextColor)
      else -> Color(theme.keyTextColor)
    }

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = tween(durationMillis = 55),
    label = "key_scale",
  )

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
  ) {
    // Classic Apple 1dp drop-shadow lip beneath keycap
    if (theme.showKeyShadow) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = 1.5.dp)
          .clip(shape)
          .background(Color(theme.keyShadowColor).copy(alpha = if (theme.isDark) 0.85f else 0.72f))
      )
    }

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
          fontFamily = PlusJakartaSansFamily,
          fontWeight = if (isSpecial) FontWeight.Medium else FontWeight.Normal,
          fontSize = fontSizeSp.sp,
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
      .height(234.dp)
      .padding(horizontal = 6.dp, vertical = 4.dp),
  ) {
    ScrollableTabRow(
      selectedTabIndex = selectedCategory,
      containerColor = Color.Transparent,
      contentColor = Color(theme.accentColor),
      edgePadding = 4.dp,
      divider = {},
      modifier = Modifier.height(34.dp),
    ) {
      EMOJI_CATEGORIES.forEachIndexed { index, (title, _) ->
        Tab(
          selected = selectedCategory == index,
          onClick = { selectedCategory = index },
          modifier = Modifier.height(34.dp),
          text = {
            Text(
              text = title,
              fontFamily = InterFamily,
              fontSize = 12.sp,
              fontWeight = if (selectedCategory == index) FontWeight.SemiBold else FontWeight.Normal,
              color = if (selectedCategory == index) Color(theme.accentColor) else Color(theme.keyTextColor).copy(alpha = 0.7f),
            )
          },
        )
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
      items(emojis) { emoji ->
        Box(
          modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onEmojiClick(emoji) },
          contentAlignment = Alignment.Center,
        ) {
          Text(text = emoji, fontSize = 24.sp)
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .padding(top = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .width(74.dp)
          .fillMaxHeight()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { onBackToAbc() }
          .testTag("emoji_back_abc"),
      ) {
        AppleKeycap(
          label = "ABC",
          isSpecial = true,
          isPressed = false,
          theme = theme,
          fontSizeSp = 15f,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      Box(
        modifier = Modifier
          .width(56.dp)
          .fillMaxHeight()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { onBackspace() }
          .testTag("emoji_backspace"),
      ) {
        AppleKeycap(
          label = "",
          isSpecial = true,
          isPressed = false,
          theme = theme,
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
