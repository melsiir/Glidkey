package com.example.keyboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.keyboard.engine.ImeActionType
import com.example.keyboard.engine.ShiftState
import com.example.keyboard.theme.KeyPopupAnimation
import com.example.keyboard.theme.KeyboardThemeSpec
import com.example.keyboard.theme.ToolbarItem
import com.example.keyboard.theme.TrailStyle
import com.example.ui.theme.InterFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

val LocalKeyboardFontFamily = staticCompositionLocalOf<FontFamily> { InterFamily }
val LocalKeycapContentAlpha = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(1f) }
val LocalSpaceTrackpadActive = compositionLocalOf { false }

val KeycapContentAlphaSemanticsKey = SemanticsPropertyKey<Float>("KeycapContentAlpha")
var SemanticsPropertyReceiver.keycapContentAlpha by KeycapContentAlphaSemanticsKey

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
  modifier: Modifier = Modifier.size(22.dp),
) {
  when (shiftState) {
    ShiftState.OFF -> {
      Icon(
        painter = painterResource(R.drawable.ic_sf_shift),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
      )
    }
    ShiftState.SINGLE -> {
      Icon(
        painter = painterResource(R.drawable.ic_sf_shift_fill),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
      )
    }
    ShiftState.CAPS_LOCK -> {
      Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_sf_shift_fill),
          contentDescription = null,
          tint = tint,
          modifier = Modifier
            .fillMaxSize(0.86f)
            .offset(y = (-1.5).dp),
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 0.5.dp)
            .fillMaxWidth(0.42f)
            .height(2.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(tint),
        )
      }
    }
  }
}

private fun Modifier.drawBehindCachedKeyShadow(
  showKeyShadow: Boolean,
  cornerRadiusDp: Float,
  shadowColor: Color,
  isDark: Boolean,
  transparency: Float,
): Modifier {
  if (!showKeyShadow) return this
  return this.drawWithCache {
    val radiusPx = cornerRadiusDp.dp.toPx()
    val shadowDropPx = 1.dp.toPx()
    val keyHeightPx = (size.height - shadowDropPx).coerceAtLeast(1f)
    val outerSpread = 0.75.dp.toPx()
    val outerDrop = 2.0.dp.toPx()
    val innerSpread = 0.35.dp.toPx()
    val innerDrop = 1.4.dp.toPx()

    val transFactor = (1f - transparency * 0.60f).coerceIn(0.20f, 1f)
    val lipAlpha = ((if (isDark) 0.44f else 0.24f) * transFactor).coerceIn(0.08f, 0.55f)
    val ambientOuterAlpha = ((if (isDark) 0.16f else 0.07f) * transFactor).coerceIn(0.02f, 0.22f)
    val ambientInnerAlpha = ((if (isDark) 0.24f else 0.11f) * transFactor).coerceIn(0.04f, 0.30f)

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
    onDrawBehind {
      // Clip out the keycap body so shadows never muddy translucent keycaps,
      // then render a soft ambient spread + delicate 1dp bottom lip like modern iOS keys.
      clipPath(keyPath, clipOp = ClipOp.Difference) {
        drawRoundRect(
          color = shadowColor.copy(alpha = ambientOuterAlpha),
          topLeft = Offset(-outerSpread, outerDrop),
          size = Size(size.width + outerSpread * 2f, keyHeightPx),
          cornerRadius = CornerRadius(radiusPx + outerSpread, radiusPx + outerSpread),
        )
        drawRoundRect(
          color = shadowColor.copy(alpha = ambientInnerAlpha),
          topLeft = Offset(-innerSpread, innerDrop),
          size = Size(size.width + innerSpread * 2f, keyHeightPx),
          cornerRadius = CornerRadius(radiusPx + innerSpread, radiusPx + innerSpread),
        )
        drawRoundRect(
          color = shadowColor.copy(alpha = lipAlpha),
          topLeft = Offset(0f, shadowDropPx),
          size = Size(size.width, keyHeightPx),
          cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
      }
    }
  }
}

@Composable
fun AppleDeleteIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(23.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_delete_backward),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleStripChevronIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(18.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_chevron_forward),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleReturnIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(21.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_return),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosPinIcon(
  tint: Color,
  isPinned: Boolean = false,
  isDark: Boolean = false,
  isStatusBadge: Boolean = false,
  modifier: Modifier = Modifier.size(16.dp),
) {
  val resId =
    when {
      isStatusBadge -> if (isDark) R.drawable.ic_sf_pin_fill else R.drawable.ic_sf_pin
      isPinned -> if (isDark) R.drawable.ic_sf_pin_slash_fill else R.drawable.ic_sf_pin_slash
      else -> if (isDark) R.drawable.ic_sf_pin_fill else R.drawable.ic_sf_pin
    }
  Icon(
    painter = painterResource(resId),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosTrashIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(16.dp),
) {
  Icon(
    painter = painterResource(if (isDark) R.drawable.ic_sf_trash_fill else R.drawable.ic_sf_trash),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosMoveArrowsIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(16.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_arrow_4way),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosEmojiIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(21.5.dp),
) {
  // Uploaded WebP glyphs fill 100% of their 54x54 bounds; 83% inner ratio aligns visually with ic_sf_globe.
  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(
        if (isDark) R.drawable.ic_keyboard_emoji_dark else R.drawable.ic_keyboard_emoji_light
      ),
      contentDescription = null,
      tint = tint,
      modifier = Modifier.fillMaxSize(0.83f),
    )
  }
}

@Composable
fun AppleIosGlobeIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(21.5.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_globe),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosClipboardIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Icon(
    painter = painterResource(
      if (isDark) R.drawable.ic_sf_clipboard_fill else R.drawable.ic_sf_clipboard
    ),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosGearIcon(
  tint: Color,
  isDark: Boolean = false,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Icon(
    painter = painterResource(
      if (isDark) R.drawable.ic_sf_gearshape_fill else R.drawable.ic_sf_gearshape
    ),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosOneHandedIcon(
  tint: Color,
  isDark: Boolean = false,
  isLeftAligned: Boolean = false,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(48f / 38f)
    val l = box.left
    val t = box.top
    val bw = box.width
    val bh = box.height

    val strokePx = bh * 0.10f
    val outerR = bh * 0.18f

    // Outer keyboard bezel
    drawRoundRect(
      color = tint,
      topLeft = Offset(l + bw * 0.04f, t + bh * 0.08f),
      size = Size(bw * 0.92f, bh * 0.84f),
      cornerRadius = CornerRadius(outerR, outerR),
      style = Stroke(width = strokePx),
    )

    // Docked compact key block on left or right side
    val dockLeft = if (isLeftAligned) l + bw * 0.12f else l + bw * 0.36f
    val dockW = bw * 0.52f
    val dockR = bh * 0.10f
    drawRoundRect(
      color = tint.copy(alpha = if (isDark) 0.95f else 0.90f),
      topLeft = Offset(dockLeft, t + bh * 0.22f),
      size = Size(dockW, bh * 0.56f),
      cornerRadius = CornerRadius(dockR, dockR),
      style = if (isDark) Fill else Stroke(width = strokePx * 0.9f),
    )

    // Directional thumb-shift chevron in the empty margin
    val arrowCenterX = if (isLeftAligned) l + bw * 0.78f else l + bw * 0.22f
    val arrowDir = if (isLeftAligned) 1f else -1f
    val midY = t + bh * 0.50f
    val chevronPath = Path().apply {
      moveTo(arrowCenterX - arrowDir * bw * 0.05f, midY - bh * 0.13f)
      lineTo(arrowCenterX + arrowDir * bw * 0.06f, midY)
      lineTo(arrowCenterX - arrowDir * bw * 0.05f, midY + bh * 0.13f)
    }
    drawPath(
      path = chevronPath,
      color = tint,
      style = Stroke(width = strokePx * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
fun AppleIosTashkeelIcon(
  tint: Color,
  modifier: Modifier = Modifier.size(22.dp),
) {
  Canvas(modifier = modifier) {
    val box = aspectFitRect(22f / 26f)
    val cx = box.center.x
    val top = box.top
    val bw = box.width
    val bh = box.height

    val strokePx = (bh * 0.045f).coerceAtLeast(1.2f)
    val dx = bw * 0.105f
    val slantDrop = bh * 0.042f

    // Compact parallel slanted Tanween Fath strokes (top-right down to bottom-left)
    val upperCenterY = top + bh * 0.18f
    drawLine(
      color = tint,
      start = Offset(cx + dx, upperCenterY - slantDrop * 0.5f),
      end = Offset(cx - dx, upperCenterY + slantDrop * 0.5f),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )

    val lowerCenterY = top + bh * 0.285f
    drawLine(
      color = tint,
      start = Offset(cx + dx, lowerCenterY - slantDrop * 0.5f),
      end = Offset(cx - dx, lowerCenterY + slantDrop * 0.5f),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )

    // Delicate compact dotted circle (◌) beneath Tanween Fath matching iOS proportions
    val circleCenterY = top + bh * 0.61f
    val circleRadius = bh * 0.195f
    val dotRadius = (bh * 0.020f).coerceAtLeast(0.8f)
    val dotCount = 12
    for (i in 0 until dotCount) {
      val angleRad = (i * (2.0 * PI / dotCount)) - (PI / 2.0)
      val dotX = cx + (circleRadius * cos(angleRad)).toFloat()
      val dotY = circleCenterY + (circleRadius * sin(angleRad)).toFloat()
      drawCircle(
        color = tint,
        radius = dotRadius,
        center = Offset(dotX, dotY),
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
  Icon(
    painter = painterResource(
      if (isDark) R.drawable.ic_sf_microphone_fill else R.drawable.ic_sf_microphone
    ),
    contentDescription = null,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosSearchIcon(
  tint: Color,
  contentDescription: String? = null,
  modifier: Modifier = Modifier.size(20.dp),
) {
  Icon(
    painter = painterResource(R.drawable.ic_sf_magnifyingglass),
    contentDescription = contentDescription,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun AppleIosXmarkCircleIcon(
  tint: Color,
  filled: Boolean = false,
  contentDescription: String? = null,
  modifier: Modifier = Modifier.size(18.dp),
) {
  Icon(
    painter = painterResource(
      if (filled) R.drawable.ic_sf_xmark_circle_fill else R.drawable.ic_sf_xmark_circle
    ),
    contentDescription = contentDescription,
    tint = tint,
    modifier = modifier,
  )
}

@Composable
fun DynamicEnterKeyContent(
  actionType: ImeActionType,
  tint: Color,
  fontSizeSp: Float = 15f,
) {
  when (actionType) {
    ImeActionType.SEARCH -> {
      AppleIosSearchIcon(
        tint = tint,
        contentDescription = "Search",
        modifier = Modifier.size(20.dp),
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

internal data class AccentSelectorMetrics(
  val cellWidthPx: Float,
  val barWidthPx: Float,
  val barLeftPx: Float,
)

internal fun computeAccentSelectorMetrics(
  optionCount: Int,
  keyCenterX: Float,
  containerWidthPx: Float,
  desiredCellPx: Float,
  barPaddingPx: Float,
): AccentSelectorMetrics {
  val safeCount = optionCount.coerceAtLeast(1)
  val maxAvailableBarPx = (containerWidthPx - 12f).coerceAtLeast(desiredCellPx)
  val idealBarPx = safeCount * desiredCellPx + barPaddingPx * 2f
  val barWidthPx = idealBarPx.coerceAtMost(maxAvailableBarPx)
  val cellWidthPx = ((barWidthPx - barPaddingPx * 2f) / safeCount).coerceAtLeast(1f)
  val barLeftPx =
    (keyCenterX - barWidthPx / 2f)
      .coerceIn(6f, (containerWidthPx - barWidthPx - 6f).coerceAtLeast(6f))
  return AccentSelectorMetrics(
    cellWidthPx = cellWidthPx,
    barWidthPx = barWidthPx,
    barLeftPx = barLeftPx,
  )
}

internal fun computeAccentSelectorPivotX(
  keyCenterX: Float,
  barLeftPx: Float,
  barWidthPx: Float,
): Float {
  if (barWidthPx <= 1f) return 0.5f
  return ((keyCenterX - barLeftPx) / barWidthPx).coerceIn(0.06f, 0.94f)
}

internal fun resolveAccentSelectionIndex(
  pointerX: Float,
  optionCount: Int,
  keyCenterX: Float,
  containerWidthPx: Float,
  desiredCellPx: Float,
  barPaddingPx: Float,
): Int {
  val metrics =
    computeAccentSelectorMetrics(
      optionCount = optionCount,
      keyCenterX = keyCenterX,
      containerWidthPx = containerWidthPx,
      desiredCellPx = desiredCellPx,
      barPaddingPx = barPaddingPx,
    )
  return ((pointerX - (metrics.barLeftPx + barPaddingPx)) / metrics.cellWidthPx)
    .toInt()
    .coerceIn(0, (optionCount - 1).coerceAtLeast(0))
}

@Composable
fun KeyboardOverlayPopupHost(
  popupLabel: String?,
  popupKeyRect: Rect?,
  popupAnimation: KeyPopupAnimation,
  popupFontSizeSp: Float,
  accentAlternates: List<String>?,
  accentSelectedIndex: Int,
  accentKeyRect: Rect?,
  accentCharScale: Float,
  theme: KeyboardThemeSpec,
  containerWidthPx: Float,
  gridCoordinates: LayoutCoordinates?,
  popupIcon: (@Composable () -> Unit)? = null,
) {
  val hostView = LocalView.current
  val density = LocalDensity.current
  val parentContext = rememberCompositionContext()
  val fontFamily = LocalKeyboardFontFamily.current

  val showAccent = accentAlternates != null && accentKeyRect != null
  val showPopup = !showAccent && popupLabel != null && popupKeyRect != null
  val visible = showAccent || showPopup

  val shadowPaddingDp = 18.dp
  val shadowPadPx = with(density) { shadowPaddingDp.toPx() }

  var contentWidthDp = 58.dp
  var contentHeightDp = 64.dp
  var localX = 0f
  var localY = 0f
  var accentCellWidthDp = 38.dp
  var accentPivotX = 0.5f

  if (accentAlternates != null && accentKeyRect != null) {
    val desiredCellPx = with(density) { 38.dp.toPx() }
    val barPaddingPx = with(density) { 4.dp.toPx() }
    val metrics =
      computeAccentSelectorMetrics(
        optionCount = accentAlternates.size,
        keyCenterX = accentKeyRect.center.x,
        containerWidthPx = containerWidthPx.coerceAtLeast(desiredCellPx + 12f),
        desiredCellPx = desiredCellPx,
        barPaddingPx = barPaddingPx,
      )
    val barHeightDp = 48.dp
    val barHeightPx = with(density) { barHeightDp.toPx() }
    accentCellWidthDp = with(density) { metrics.cellWidthPx.toDp() }
    contentWidthDp = with(density) { metrics.barWidthPx.toDp() }
    contentHeightDp = barHeightDp
    localX = metrics.barLeftPx
    localY = accentKeyRect.top - barHeightPx - with(density) { 6.dp.toPx() }
    accentPivotX =
      computeAccentSelectorPivotX(
        keyCenterX = accentKeyRect.center.x,
        barLeftPx = metrics.barLeftPx,
        barWidthPx = metrics.barWidthPx,
      )
  } else if (popupLabel != null && popupKeyRect != null) {
    val keyWidthDp = with(density) { popupKeyRect.width.toDp() }
    val keyHeightDp = with(density) { popupKeyRect.height.toDp() }
    val bubbleWidthDp = (keyWidthDp * 1.30f).coerceIn(52.dp, 64.dp)
    val bubbleHeightDp = (keyHeightDp * 1.32f).coerceIn(58.dp, 72.dp)
    val bubbleWidthPx = with(density) { bubbleWidthDp.toPx() }
    val bubbleHeightPx = with(density) { bubbleHeightDp.toPx() }
    val liftOffsetPx = with(density) { 10.dp.toPx() }
    contentWidthDp = bubbleWidthDp
    contentHeightDp = bubbleHeightDp
    localX = (popupKeyRect.center.x - bubbleWidthPx / 2f)
      .coerceIn(4f, (containerWidthPx - bubbleWidthPx - 4f).coerceAtLeast(4f))
    localY = popupKeyRect.top - bubbleHeightPx + liftOffsetPx
  }

  val totalWidthDp = contentWidthDp + shadowPaddingDp * 2
  val totalHeightDp = contentHeightDp + shadowPaddingDp * 2
  val windowWidthPx = with(density) { ceil(totalWidthDp.toPx()).toInt().coerceAtLeast(1) }
  val windowHeightPx = with(density) { ceil(totalHeightDp.toPx()).toInt().coerceAtLeast(1) }

  val latestVisible = rememberUpdatedState(visible)
  val latestShowAccent = rememberUpdatedState(showAccent)
  val latestShowPopup = rememberUpdatedState(showPopup)
  val latestPopupLabel = rememberUpdatedState(popupLabel)
  val latestPopupIcon = rememberUpdatedState(popupIcon)
  val latestPopupKeyRect = rememberUpdatedState(popupKeyRect)
  val latestPopupAnimation = rememberUpdatedState(popupAnimation)
  val latestPopupFontSizeSp = rememberUpdatedState(popupFontSizeSp)
  val latestAccentAlternates = rememberUpdatedState(accentAlternates)
  val latestAccentSelectedIndex = rememberUpdatedState(accentSelectedIndex)
  val latestAccentKeyRect = rememberUpdatedState(accentKeyRect)
  val latestAccentCellWidthDp = rememberUpdatedState(accentCellWidthDp)
  val latestAccentPivotX = rememberUpdatedState(accentPivotX)
  val latestAccentCharScale = rememberUpdatedState(accentCharScale)
  val latestTheme = rememberUpdatedState(theme)
  val latestFontFamily = rememberUpdatedState(fontFamily)
  val latestWidthDp = rememberUpdatedState(totalWidthDp)
  val latestHeightDp = rememberUpdatedState(totalHeightDp)
  val latestContentWidthDp = rememberUpdatedState(contentWidthDp)
  val latestContentHeightDp = rememberUpdatedState(contentHeightDp)

  var popupWindowFailed by remember(hostView) { mutableStateOf(false) }

  val popupHolder = remember(hostView) {
    val lifecycleOwner = hostView.findViewTreeLifecycleOwner()
    val viewModelStoreOwner = hostView.findViewTreeViewModelStoreOwner()
    val savedStateOwner = hostView.findViewTreeSavedStateRegistryOwner()

    val composeView = ComposeView(hostView.context).apply {
      layoutDirection = View.LAYOUT_DIRECTION_LTR
      setViewTreeLifecycleOwner(lifecycleOwner)
      setViewTreeViewModelStoreOwner(viewModelStoreOwner)
      setViewTreeSavedStateRegistryOwner(savedStateOwner)
      setParentCompositionContext(parentContext)
      if (lifecycleOwner != null) {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
      } else {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
      }
      setContent {
        if (latestVisible.value) {
          CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalKeyboardFontFamily provides latestFontFamily.value,
          ) {
            Box(
              modifier = Modifier
                .size(width = latestWidthDp.value, height = latestHeightDp.value)
                .padding(shadowPaddingDp),
            ) {
              val alts = latestAccentAlternates.value
              val aRect = latestAccentKeyRect.value
              val pLabel = latestPopupLabel.value
              val pRect = latestPopupKeyRect.value
              if (latestShowAccent.value && alts != null) {
                AccentSelectorBarCard(
                  alternates = alts,
                  selectedIndex = latestAccentSelectedIndex.value,
                  barHeightDp = latestContentHeightDp.value,
                  cellWidthDp = latestAccentCellWidthDp.value,
                  pivotX = latestAccentPivotX.value,
                  animKey = aRect ?: alts,
                  theme = latestTheme.value,
                  charScale = latestAccentCharScale.value,
                )
              } else if (latestShowPopup.value && pLabel != null && pRect != null) {
                KeyPopupBubbleCard(
                  label = pLabel,
                  keyRect = pRect,
                  bubbleWidthDp = latestContentWidthDp.value,
                  bubbleHeightDp = latestContentHeightDp.value,
                  theme = latestTheme.value,
                  animation = latestPopupAnimation.value,
                  fontSizeSp = latestPopupFontSizeSp.value,
                  icon = latestPopupIcon.value,
                )
              }
            }
          }
        }
      }
    }

    val container = FrameLayout(hostView.context).apply {
      id = android.R.id.content
      layoutDirection = View.LAYOUT_DIRECTION_LTR
      setViewTreeLifecycleOwner(lifecycleOwner)
      setViewTreeViewModelStoreOwner(viewModelStoreOwner)
      setViewTreeSavedStateRegistryOwner(savedStateOwner)
      addView(
        composeView,
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
        ),
      )
    }

    val window = PopupWindow(container, windowWidthPx, windowHeightPx, false).apply {
      isTouchable = false
      isFocusable = false
      isOutsideTouchable = false
      isClippingEnabled = false
      inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
        isAttachedInDecor = false
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        windowLayoutType = WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL
      }
      setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
      elevation = 0f
      animationStyle = 0
    }
    composeView to window
  }

  val (popupComposeView, popupWindow) = popupHolder
  popupComposeView.setParentCompositionContext(parentContext)
  val hostLoc = remember { IntArray(2) }

  androidx.compose.runtime.SideEffect {
    val coords = gridCoordinates
    val canShow =
      visible &&
        hostView.isAttachedToWindow &&
        hostView.windowToken != null &&
        coords != null &&
        coords.isAttached
    if (canShow) {
      hostView.getLocationInWindow(hostLoc)
      val gridInRoot = coords.positionInRoot()
      val winX = (hostLoc[0] + gridInRoot.x + localX - shadowPadPx).roundToInt()
      val winY = (hostLoc[1] + gridInRoot.y + localY - shadowPadPx).roundToInt()
      if (!popupWindow.isShowing) {
        popupWindow.width = windowWidthPx
        popupWindow.height = windowHeightPx
        val shown = runCatching {
          popupWindow.showAtLocation(
            hostView,
            Gravity.TOP or Gravity.LEFT,
            winX,
            winY,
          )
        }.onFailure { err ->
          Log.w("GlideKeyPopup", "PopupWindow.showAtLocation failed", err)
        }
        popupWindowFailed = shown.isFailure
      } else {
        popupWindowFailed = false
        runCatching {
          popupWindow.update(winX, winY, windowWidthPx, windowHeightPx)
        }.onFailure { err ->
          Log.w("GlideKeyPopup", "PopupWindow.update failed", err)
        }
      }
    } else {
      if (popupWindow.isShowing) {
        runCatching { popupWindow.dismiss() }
      }
      if (!visible) {
        popupWindowFailed = false
      }
    }
  }

  if (popupWindowFailed && visible) {
    if (accentAlternates != null && accentKeyRect != null) {
      AccentSelectorBarCard(
        alternates = accentAlternates,
        selectedIndex = accentSelectedIndex,
        barHeightDp = contentHeightDp,
        cellWidthDp = accentCellWidthDp,
        pivotX = accentPivotX,
        animKey = accentKeyRect,
        theme = theme,
        charScale = accentCharScale,
        modifier = Modifier
          .zIndex(20f)
          .offset { IntOffset(localX.roundToInt(), localY.roundToInt()) },
      )
    } else if (popupLabel != null && popupKeyRect != null) {
      KeyPopupBubbleCard(
        label = popupLabel,
        keyRect = popupKeyRect,
        bubbleWidthDp = contentWidthDp,
        bubbleHeightDp = contentHeightDp,
        theme = theme,
        animation = popupAnimation,
        fontSizeSp = popupFontSizeSp,
        icon = popupIcon,
        modifier = Modifier
          .zIndex(20f)
          .offset { IntOffset(localX.roundToInt(), localY.roundToInt()) },
      )
    }
  }

  DisposableEffect(hostView, popupHolder) {
    val attachListener = object : View.OnAttachStateChangeListener {
      override fun onViewAttachedToWindow(v: View) = Unit

      override fun onViewDetachedFromWindow(v: View) {
        runCatching {
          if (popupWindow.isShowing) {
            popupWindow.dismiss()
          }
        }
      }
    }
    hostView.addOnAttachStateChangeListener(attachListener)
    onDispose {
      hostView.removeOnAttachStateChangeListener(attachListener)
      runCatching {
        if (popupWindow.isShowing) {
          popupWindow.dismiss()
        }
      }
      popupComposeView.disposeComposition()
    }
  }
}

@Composable
private fun KeyPopupBubbleCard(
  label: String,
  keyRect: Rect,
  bubbleWidthDp: Dp,
  bubbleHeightDp: Dp,
  theme: KeyboardThemeSpec,
  animation: KeyPopupAnimation,
  fontSizeSp: Float,
  modifier: Modifier = Modifier,
  icon: (@Composable () -> Unit)? = null,
) {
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

  Box(
    modifier = modifier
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
      .background(Color(theme.popupBgColor))
      .testTag("key_popup_bubble"),
    contentAlignment = Alignment.Center,
  ) {
    if (icon != null) {
      icon()
    } else {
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
}

@Composable
private fun AccentSelectorBarCard(
  alternates: List<String>,
  selectedIndex: Int,
  barHeightDp: Dp,
  cellWidthDp: Dp,
  pivotX: Float,
  animKey: Any,
  theme: KeyboardThemeSpec,
  charScale: Float,
  modifier: Modifier = Modifier,
) {
  // Smooth vertical pop straight up from the held keycap's X position
  val popProgress = remember(animKey) { Animatable(0f) }
  LaunchedEffect(animKey) {
    popProgress.snapTo(0f)
    popProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 125, easing = FastOutSlowInEasing),
    )
  }

  val density = LocalDensity.current
  val risePx = with(density) { 8.dp.toPx() }
  val scaleFactor = 0.72f + 0.28f * popProgress.value

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      modifier = modifier
        .height(barHeightDp)
        .graphicsLayer {
          scaleX = scaleFactor
          scaleY = scaleFactor
          alpha = popProgress.value.coerceIn(0f, 1f)
          translationY = (1f - popProgress.value) * risePx
          transformOrigin = TransformOrigin(pivotX, 1f)
        }
        .shadow(10.dp, RoundedCornerShape(12.dp), clip = false)
        .clip(RoundedCornerShape(12.dp))
        .background(Color(theme.popupBgColor))
        .testTag("accent_selector_bar")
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
            .background(if (active) Color(theme.accentColor) else Color.Transparent)
            .testTag("accent_cell_$idx"),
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
}

@Composable
fun KeyPopupBubble(
  label: String,
  keyRect: Rect,
  theme: KeyboardThemeSpec,
  animation: KeyPopupAnimation,
  containerWidthPx: Float,
  gridCoordinates: LayoutCoordinates? = null,
  fontSizeSp: Float = 30f,
  icon: (@Composable () -> Unit)? = null,
) {
  val density = LocalDensity.current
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

  if (gridCoordinates != null && gridCoordinates.isAttached) {
    KeyboardOverlayPopupHost(
      popupLabel = label,
      popupKeyRect = keyRect,
      popupAnimation = animation,
      popupFontSizeSp = fontSizeSp,
      accentAlternates = null,
      accentSelectedIndex = 0,
      accentKeyRect = null,
      accentCharScale = 1f,
      theme = theme,
      containerWidthPx = containerWidthPx,
      gridCoordinates = gridCoordinates,
      popupIcon = icon,
    )
  } else {
    KeyPopupBubbleCard(
      label = label,
      keyRect = keyRect,
      bubbleWidthDp = bubbleWidthDp,
      bubbleHeightDp = bubbleHeightDp,
      theme = theme,
      animation = animation,
      fontSizeSp = fontSizeSp,
      icon = icon,
      modifier = Modifier
        .zIndex(20f)
        .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) },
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
  gridCoordinates: LayoutCoordinates? = null,
  charScale: Float = 1f,
) {
  val density = LocalDensity.current
  val desiredCellPx = with(density) { 38.dp.toPx() }
  val barPaddingPx = with(density) { 4.dp.toPx() }
  val metrics =
    computeAccentSelectorMetrics(
      optionCount = alternates.size,
      keyCenterX = keyRect.center.x,
      containerWidthPx = containerWidthPx.coerceAtLeast(desiredCellPx + 12f),
      desiredCellPx = desiredCellPx,
      barPaddingPx = barPaddingPx,
    )
  val barHeightDp = 48.dp
  val barHeightPx = with(density) { barHeightDp.toPx() }
  val cellWidthDp = with(density) { metrics.cellWidthPx.toDp() }
  val pivotX =
    computeAccentSelectorPivotX(
      keyCenterX = keyRect.center.x,
      barLeftPx = metrics.barLeftPx,
      barWidthPx = metrics.barWidthPx,
    )

  val x = metrics.barLeftPx
  val y = keyRect.top - barHeightPx - with(density) { 6.dp.toPx() }

  if (gridCoordinates != null && gridCoordinates.isAttached) {
    KeyboardOverlayPopupHost(
      popupLabel = null,
      popupKeyRect = null,
      popupAnimation = KeyPopupAnimation.NONE,
      popupFontSizeSp = 30f,
      accentAlternates = alternates,
      accentSelectedIndex = selectedIndex,
      accentKeyRect = keyRect,
      accentCharScale = charScale,
      theme = theme,
      containerWidthPx = containerWidthPx,
      gridCoordinates = gridCoordinates,
    )
  } else {
    AccentSelectorBarCard(
      alternates = alternates,
      selectedIndex = selectedIndex,
      barHeightDp = barHeightDp,
      cellWidthDp = cellWidthDp,
      pivotX = pivotX,
      animKey = keyRect,
      theme = theme,
      charScale = charScale,
      modifier = Modifier
        .zIndex(20f)
        .offset { IntOffset(x.roundToInt(), y.roundToInt()) },
    )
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
  isTranslateActive: Boolean = false,
  isOneHandedActive: Boolean = false,
  showVoiceKey: Boolean = false,
  horizontalInset: Dp = 6.dp,
  quickPasteText: String? = null,
  pinnedQuickSnippet: String? = null,
  contextualEmojis: List<String> = emptyList(),
  toolbarItemOrder: List<ToolbarItem> = ToolbarItem.DEFAULT_ORDER,
  inlineAutofillViews: List<View> = emptyList(),
  onToggleTools: () -> Unit = {},
  onOpenClipboard: () -> Unit = {},
  onOpenEmoji: (() -> Unit)? = null,
  onGlobeClick: (() -> Unit)? = null,
  onOpenTranslate: () -> Unit = {},
  onToggleOneHanded: (() -> Unit)? = null,
  onOpenVoice: (() -> Unit)? = null,
  onOpenSettings: () -> Unit = {},
  onQuickPasteClick: (String) -> Unit = {},
  onDismissQuickPaste: () -> Unit = {},
  onContextualEmojiClick: ((String) -> Unit)? = null,
  onSuggestionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val chevronRotation by animateFloatAsState(
    targetValue = if (isToolsExpanded) 180f else 0f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
    label = "strip_chevron_rot",
  )

  val functionKeyIconColor = Color(theme.specialKeyTextColor)
  val chevronIconColor = Color(theme.chevronTintArgb())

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

  val contentAlphaState = LocalKeycapContentAlpha.current
  val isTrackpadActive = LocalSpaceTrackpadActive.current

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(stripHeight)
      .background(Color.Transparent)
      .graphicsLayer { alpha = contentAlphaState.value }
      .semantics { keycapContentAlpha = contentAlphaState.value }
      .padding(horizontal = horizontalInset, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // Left '>' arrow toggle: sleek muted gray Apple-style chevron
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .width(30.dp)
        .fillMaxHeight()
        .clickable(
          enabled = !isTrackpadActive,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onToggleTools,
        )
        .testTag("strip_tools_toggle"),
      contentAlignment = Alignment.Center,
    ) {
      AppleStripChevronIcon(
        tint = chevronIconColor,
        modifier = Modifier
          .size(17.dp)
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
        // Expanded minimal iOS icon toolbar rendered in the user's configured order
        val orderedItems = remember(toolbarItemOrder) {
          val distinct = toolbarItemOrder.distinct()
          distinct + ToolbarItem.DEFAULT_ORDER.filter { it !in distinct }
        }
        val clipboardCd = stringResource(R.string.toolbar_item_clipboard)
        val emojiCd = stringResource(R.string.toolbar_item_emoji)
        val globeCd = stringResource(R.string.toolbar_item_language)
        val voiceCd = stringResource(R.string.toolbar_item_voice)
        val oneHandedCd = stringResource(R.string.toolbar_item_one_handed)
        val settingsCd = stringResource(R.string.toolbar_item_settings)

        Row(
          modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          orderedItems.forEach { item ->
            when (item) {
              ToolbarItem.CLIPBOARD -> {
                IosStripIconTool(
                  contentDescription = clipboardCd,
                  active = isClipboardActive,
                  tint = functionKeyIconColor,
                  onClick = onOpenClipboard,
                  modifier = Modifier
                    .width(40.dp)
                    .fillMaxHeight()
                    .testTag("strip_clipboard_button"),
                ) {
                  AppleIosClipboardIcon(
                    tint = if (isClipboardActive) Color(theme.accentColor) else functionKeyIconColor,
                    isDark = theme.isDark || isClipboardActive,
                  )
                }
              }
              ToolbarItem.EMOJI -> {
                if (onOpenEmoji != null) {
                  IosStripIconTool(
                    contentDescription = emojiCd,
                    active = false,
                    tint = functionKeyIconColor,
                    onClick = onOpenEmoji,
                    modifier = Modifier
                      .width(40.dp)
                      .fillMaxHeight()
                      .testTag("strip_tools_emoji_button"),
                  ) {
                    AppleIosEmojiIcon(
                      tint = functionKeyIconColor,
                      isDark = theme.isDark,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
              ToolbarItem.GLOBE -> {
                if (onGlobeClick != null) {
                  IosStripIconTool(
                    contentDescription = globeCd,
                    active = false,
                    tint = functionKeyIconColor,
                    onClick = onGlobeClick,
                    modifier = Modifier
                      .width(40.dp)
                      .fillMaxHeight()
                      .testTag("strip_tools_globe_button"),
                  ) {
                    AppleIosGlobeIcon(
                      tint = functionKeyIconColor,
                      isDark = theme.isDark,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
              ToolbarItem.VOICE -> {
                if (showVoiceKey && onOpenVoice != null) {
                  IosStripIconTool(
                    contentDescription = voiceCd,
                    active = false,
                    tint = functionKeyIconColor,
                    onClick = onOpenVoice,
                    modifier = Modifier
                      .width(40.dp)
                      .fillMaxHeight()
                      .testTag("strip_tools_voice_button"),
                  ) {
                    AppleIosMicIcon(
                      tint = functionKeyIconColor,
                      isDark = theme.isDark,
                    )
                  }
                }
              }
              ToolbarItem.ONE_HANDED -> {
                if (onToggleOneHanded != null) {
                  IosStripIconTool(
                    contentDescription = oneHandedCd,
                    active = isOneHandedActive,
                    tint = functionKeyIconColor,
                    onClick = onToggleOneHanded,
                    modifier = Modifier
                      .width(40.dp)
                      .fillMaxHeight()
                      .testTag("strip_one_handed_button"),
                  ) {
                    AppleIosOneHandedIcon(
                      tint =
                        if (isOneHandedActive) Color(theme.accentColor)
                        else functionKeyIconColor,
                      isDark = theme.isDark,
                    )
                  }
                }
              }
              ToolbarItem.SETTINGS -> {
                IosStripIconTool(
                  contentDescription = settingsCd,
                  active = false,
                  tint = functionKeyIconColor,
                  onClick = onOpenSettings,
                  modifier = Modifier
                    .width(40.dp)
                    .fillMaxHeight()
                    .testTag("strip_settings_button"),
                ) {
                  AppleIosGearIcon(
                    tint = functionKeyIconColor,
                    isDark = theme.isDark,
                  )
                }
              }
            }
          }
        }
      } else if (inlineAutofillViews.isNotEmpty()) {
        // Secure isolated inline autofill chips from password managers (Google Password Manager, Bitwarden, etc.)
        Row(
          modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(rememberScrollState())
            .testTag("strip_inline_autofill_row"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          inlineAutofillViews.forEach { autofillView ->
            key(autofillView) {
              AndroidView(
                factory = {
                  (autofillView.parent as? ViewGroup)?.removeView(autofillView)
                  autofillView
                },
                update = { view ->
                  if (view.parent == null) {
                    view.visibility = View.VISIBLE
                  }
                },
                onRelease = { view ->
                  (view.parent as? ViewGroup)?.removeView(view)
                },
                modifier = Modifier.height((stripHeight - 6.dp).coerceAtLeast(30.dp)),
              )
            }
          }
        }
      } else {
        // Normal Suggestions (with optional Quick-Paste and contextual emoji pills)
        val visibleEmojis =
          if (onContextualEmojiClick != null) {
            contextualEmojis.take(if (activeQuickClip != null) 1 else 2)
          } else {
            emptyList()
          }
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (activeQuickClip != null) {
            val (clipText, isPinned) = activeQuickClip
            Row(
              modifier = Modifier
                .widthIn(max = 175.dp)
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
                  AppleIosPinIcon(
                    tint = Color(theme.suggestionTextColor).copy(alpha = 0.68f),
                    isPinned = true,
                    isDark = theme.isDark,
                    isStatusBadge = true,
                    modifier = Modifier
                      .size(13.dp)
                      .semantics { contentDescription = "Pinned snippet" },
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
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      onClick = onDismissQuickPaste,
                    )
                    .testTag("strip_quick_paste_dismiss"),
                  contentAlignment = Alignment.Center,
                ) {
                  AppleIosXmarkCircleIcon(
                    tint = Color(theme.keyTextColor).copy(alpha = if (theme.isDark) 0.56f else 0.45f),
                    filled = theme.isDark,
                    contentDescription = "Dismiss copied suggestion",
                    modifier = Modifier.size(19.dp),
                  )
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
            val shownSlots = if (visibleEmojis.size >= 2) slots.take(2) else slots
            val lastSlotIdx = shownSlots.lastIndex
            shownSlots.forEachIndexed { index, word ->
              val isCenter = (shownSlots.size == 3 && index == 1) || (shownSlots.size == 2 && index == 1)
              val displayWord =
                if (shownSlots.size == 2) {
                  if (index == 0) slots[1] else slots[0]
                } else {
                  word
                }
              val isPrimary = if (shownSlots.size == 2) index == 0 else index == 1
              val slotTag =
                if (shownSlots.size == 2) {
                  if (index == 0) "suggestion_slot_1" else "suggestion_slot_0"
                } else {
                  "suggestion_slot_$index"
                }
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(7.dp))
                  .background(
                    if (isPrimary && liveSwipeWord != null) {
                      Color(theme.accentColor).copy(alpha = 0.16f)
                    } else {
                      Color.Transparent
                    }
                  )
                  .clickable(enabled = displayWord.isNotBlank()) { onSuggestionClick(displayWord) }
                  .testTag(slotTag),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = displayWord,
                  color =
                    if (isPrimary && liveSwipeWord != null) Color(theme.suggestionHighlightColor)
                    else Color(theme.suggestionTextColor).copy(alpha = if (isCenter || isPrimary) 0.96f else 0.86f),
                  fontFamily = LocalKeyboardFontFamily.current,
                  fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                  fontSize = 15.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
              if (index < lastSlotIdx) {
                Box(
                  modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
                )
              }
            }
          }

          if (visibleEmojis.isNotEmpty() && onContextualEmojiClick != null) {
            Box(
              modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .background(Color(theme.suggestionTextColor).copy(alpha = 0.15f))
            )
            Row(
              modifier = Modifier.padding(start = 4.dp, end = 2.dp),
              horizontalArrangement = Arrangement.spacedBy(2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              visibleEmojis.forEachIndexed { idx, emoji ->
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = 32.dp, height = 30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .semantics { contentDescription = "Insert emoji $emoji" }
                    .clickable { onContextualEmojiClick(emoji) }
                    .testTag("strip_contextual_emoji_$idx"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = emoji,
                    fontSize = 19.5.sp,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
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

  val shadowBaseColor = Color(theme.keyShadowColor)
  val contentAlphaState = LocalKeycapContentAlpha.current

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .drawBehindCachedKeyShadow(
        showKeyShadow = theme.showKeyShadow,
        cornerRadiusDp = theme.keyCornerRadiusDp,
        shadowColor = shadowBaseColor,
        isDark = theme.isDark,
        transparency = transparency,
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = if (theme.showKeyShadow) 1.dp else 0.dp)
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
      Box(
        modifier = Modifier
          .graphicsLayer { alpha = contentAlphaState.value }
          .semantics { keycapContentAlpha = contentAlphaState.value },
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
  totalHeight: Dp? = null,
  animateEnter: Boolean = false,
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
  val shouldAnimateEnter = remember { animateEnter }
  val enterProgress = remember { Animatable(if (shouldAnimateEnter) 0f else 1f) }
  LaunchedEffect(shouldAnimateEnter) {
    if (shouldAnimateEnter) {
      enterProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
      )
    }
  }

  val verticalPad = if (totalHeight != null) 5.dp else 4.dp
  val resolvedKeyHeight =
    if (totalHeight != null) {
      ((totalHeight - verticalPad * 2 - rowGap * 3) / 4f).coerceAtLeast(32.dp)
    } else {
      keyHeight
    }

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
      .then(if (totalHeight != null) Modifier.height(totalHeight) else Modifier)
      .testTag("number_pad_layer")
      .graphicsLayer {
        if (shouldAnimateEnter) {
          val p = enterProgress.value
          alpha = p
          translationY = (1f - p) * 5.dp.toPx()
        }
      }
      .padding(horizontal = 6.dp, vertical = verticalPad)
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
            .height(resolvedKeyHeight),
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
