// Reusable iOS 27-inspired Compose controls, headers, sliders, switches, and grouped card components.
package com.example.studio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.roundToInt

/**
 * Resolves whether the current Studio MaterialTheme is dark using background luminance so
 * custom iOS controls look crisp regardless of whether Material You or Apple preset is active.
 */
@Composable
fun isStudioDarkSurface(): Boolean {
  return MaterialTheme.colorScheme.background.luminance() < 0.5f
}

/**
 * Authentic iOS 27 Toggle Switch with consistent OFF track color across every screen and card.
 * - ON: Apple Green (#34C759 light / #30D158 dark)
 * - OFF: Consistent neutral pill track (#D8D8DF light / #39393D dark)
 * - Pure white elevated thumb with crisp spring slide physics
 */
@Composable
fun IosSwitch(
  checked: Boolean,
  onCheckedChange: ((Boolean) -> Unit)?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val isDark = isStudioDarkSurface()
  val onColor = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
  val offColor = if (isDark) Color(0xFF39393D) else Color(0xFFD5D5DC)
  val offBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

  val trackColor by animateColorAsState(
    targetValue = if (checked) onColor else offColor,
    animationSpec = tween(durationMillis = 180),
    label = "ios_switch_track",
  )

  val thumbOffset by animateDpAsState(
    targetValue = if (checked) 20.dp else 0.dp,
    animationSpec = spring(
      dampingRatio = 0.80f,
      stiffness = Spring.StiffnessMedium,
    ),
    label = "ios_switch_thumb",
  )

  val interactionModifier =
    if (onCheckedChange != null) {
      Modifier
        .minimumInteractiveComponentSize()
        .toggleable(
          value = checked,
          enabled = enabled,
          role = Role.Switch,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onValueChange = onCheckedChange,
        )
    } else {
      Modifier
    }

  Box(
    modifier = modifier
      .then(interactionModifier)
      .alpha(if (enabled) 1f else 0.45f),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(width = 51.dp, height = 31.dp)
        .clip(CircleShape)
        .background(trackColor)
        .then(
          if (!checked) Modifier.border(0.6.dp, offBorder, CircleShape)
          else Modifier
        )
        .padding(2.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(
        modifier = Modifier
          .offset(x = thumbOffset)
          .size(27.dp)
          .shadow(
            elevation = 2.5.dp,
            shape = CircleShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.22f),
            spotColor = Color.Black.copy(alpha = 0.26f),
          )
          .clip(CircleShape)
          .background(Color.White),
      )
    }
  }
}

/**
 * Clean iOS 27 Slider with a 4.dp translucent capsule track, active Apple Blue fill,
 * and a pure white circular thumb that subtly scales up during dragging.
 */
@Composable
fun IosSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  onValueChangeFinished: (() -> Unit)? = null,
  enabled: Boolean = true,
) {
  val isDark = isStudioDarkSurface()
  val activeColor = MaterialTheme.colorScheme.primary
  val inactiveColor = if (isDark) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
  val thumbBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
  val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
  val fraction = ((clampedValue - valueRange.start) / span).coerceIn(0f, 1f)

  var isDragging by remember { mutableStateOf(false) }
  var widthPx by remember { mutableFloatStateOf(0f) }
  val density = LocalDensity.current
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val thumbRadiusPx = with(density) { 12.dp.toPx() }

  val latestOnChange by rememberUpdatedState(onValueChange)
  val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

  val thumbScale by animateFloatAsState(
    targetValue = if (isDragging) 1.14f else 1.0f,
    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
    label = "ios_slider_thumb_scale",
  )

  fun snapValue(rawFraction: Float): Float {
    val f = rawFraction.coerceIn(0f, 1f)
    val snappedF =
      if (steps > 0) {
        val segments = steps + 1
        (f * segments).roundToInt().toFloat() / segments.toFloat()
      } else {
        f
      }
    return (valueRange.start + snappedF * span).coerceIn(valueRange.start, valueRange.endInclusive)
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .alpha(if (enabled) 1f else 0.45f)
      .semantics {
        progressBarRangeInfo = ProgressBarRangeInfo(clampedValue, valueRange, steps)
        setProgress { target ->
          val snapped = snapValue(((target - valueRange.start) / span))
          latestOnChange(snapped)
          true
        }
      }
      .onSizeChanged { widthPx = it.width.toFloat() }
      .pointerInput(enabled, valueRange, steps, isRtl) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          down.consume()
          isDragging = true
          val usable = (widthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
          val rawStart = ((down.position.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
          val startFraction = if (isRtl) 1f - rawStart else rawStart
          latestOnChange(snapValue(startFraction))

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
              change.consume()
              break
            }
            change.consume()
            val rawMove = ((change.position.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
            val moveFraction = if (isRtl) 1f - rawMove else rawMove
            latestOnChange(snapValue(moveFraction))
          }
          isDragging = false
          latestOnFinished?.invoke()
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val usable = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
      val centerY = size.height / 2f
      val trackHeight = 4.dp.toPx()
      val trackLeft = thumbRadiusPx
      val trackRight = size.width - thumbRadiusPx
      val knobX = if (isRtl) trackRight - usable * fraction else trackLeft + usable * fraction
      val activeLeft = if (isRtl) knobX else trackLeft
      val activeWidth = if (isRtl) (trackRight - knobX) else (knobX - trackLeft)
      val radius = trackHeight / 2f

      // Inactive track
      drawRoundRect(
        color = inactiveColor,
        topLeft = Offset(trackLeft, centerY - radius),
        size = Size((trackRight - trackLeft).coerceAtLeast(0f), trackHeight),
        cornerRadius = CornerRadius(radius, radius),
      )

      // Active track
      if (activeWidth > 0f) {
        drawRoundRect(
          color = activeColor,
          topLeft = Offset(activeLeft, centerY - radius),
          size = Size(activeWidth, trackHeight),
          cornerRadius = CornerRadius(radius, radius),
        )
      }

      // Subtle notch ticks if discrete steps <= 12
      if (steps in 1..12) {
        val segments = steps + 1
        for (i in 1 until segments) {
          val ratio = i.toFloat() / segments.toFloat()
          val tickX = if (isRtl) trackRight - usable * ratio else trackLeft + usable * ratio
          val isTickActive = if (isRtl) tickX >= knobX else tickX <= knobX
          drawCircle(
            color =
              if (isTickActive) Color.White.copy(alpha = 0.55f)
              else Color.Gray.copy(alpha = 0.45f),
            radius = 1.4.dp.toPx(),
            center = Offset(tickX, centerY),
          )
        }
      }

      // Soft thumb shadow + pure white iOS knob
      val knobR = 11.5.dp.toPx() * thumbScale
      drawCircle(
        color = Color.Black.copy(alpha = if (isDark) 0.45f else 0.16f),
        radius = knobR + 1.5.dp.toPx(),
        center = Offset(knobX, centerY + 1.2.dp.toPx()),
      )
      drawCircle(
        color = Color.White,
        radius = knobR,
        center = Offset(knobX, centerY),
      )
      drawCircle(
        color = thumbBorder,
        radius = knobR,
        center = Offset(knobX, centerY),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.75.dp.toPx()),
      )
    }
  }
}

/**
 * Apple iOS 27 Segmented Picker with an animated sliding pill indicator.
 */
@Composable
fun <T> IosSegmentedControl(
  items: List<T>,
  selectedItem: T,
  onSelect: (T) -> Unit,
  labelProvider: (T) -> String,
  modifier: Modifier = Modifier,
  itemTestTag: ((T) -> String)? = null,
) {
  val isDark = isStudioDarkSurface()
  val trackBg = if (isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
  val thumbBg = if (isDark) Color(0xFF48484A) else Color.White
  val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(trackBg)
      .padding(3.dp),
  ) {
    val count = items.size.coerceAtLeast(1)
    val segmentWidth = maxWidth / count
    val pillOffset by animateDpAsState(
      targetValue = segmentWidth * selectedIndex,
      animationSpec = spring(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium,
      ),
      label = "ios_segment_pill",
    )

    Box(
      modifier = Modifier
        .offset(x = pillOffset)
        .width(segmentWidth)
        .fillMaxHeight()
        .shadow(
          elevation = if (isDark) 1.dp else 2.dp,
          shape = RoundedCornerShape(11.dp),
          clip = false,
          ambientColor = Color.Black.copy(alpha = 0.14f),
          spotColor = Color.Black.copy(alpha = 0.16f),
        )
        .clip(RoundedCornerShape(11.dp))
        .background(thumbBg),
    )

    Row(modifier = Modifier.fillMaxSize()) {
      items.forEach { item ->
        val isSelected = item == selectedItem
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(11.dp))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { onSelect(item) },
            )
            .then(if (itemTestTag != null) Modifier.testTag(itemTestTag(item)) else Modifier),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = labelProvider(item),
            style = MaterialTheme.typography.labelLarge.copy(
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              fontSize = 13.sp,
            ),
            color =
              if (isSelected) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
      }
    }
  }
}

/**
 * iOS Inset Grouped Section Header (small uppercase tracked caption above grouped white cards).
 */
@Composable
fun IosSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  Text(
    text = if (isRtl) title else title.uppercase(),
    style = MaterialTheme.typography.labelMedium.copy(
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      letterSpacing = if (isRtl) 0.sp else 0.6.sp,
    ),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.padding(start = 16.dp, bottom = 6.dp, top = 4.dp),
  )
}

/**
 * iOS Inset Grouped Section Footer caption.
 */
@Composable
fun IosSectionFooter(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
  )
}

/**
 * Apple iOS 27 Inset Grouped Card container with crisp 20.dp rounded corners and subtle hairline border.
 */
@Composable
fun IosGroupedCard(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = isStudioDarkSurface()
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shadowElevation = if (isDark) 0.dp else 1.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.55f else 0.35f),
        shape = RoundedCornerShape(20.dp),
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(contentPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      content = content,
    )
  }
}

@Composable
fun IosInsetDivider(
  insetStartDp: Int = 0,
  modifier: Modifier = Modifier,
) {
  HorizontalDivider(
    thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
    modifier = modifier.padding(start = insetStartDp.dp),
  )
}

/**
 * Colorful iOS Settings Squircle Icon Badge (29.dp rounded square like Apple Settings).
 */
@Composable
fun IosSquircleIcon(
  icon: ImageVector,
  containerColor: Color,
  modifier: Modifier = Modifier,
  iconTint: Color = Color.White,
) {
  Box(
    modifier = modifier
      .size(30.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(
        Brush.verticalGradient(
          colors = listOf(
            containerColor.copy(alpha = 0.92f),
            containerColor,
          )
        )
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = iconTint,
      modifier = Modifier.size(18.dp),
    )
  }
}

/**
 * iOS Settings Hub Navigation Row with squircle icon, title, subtitle/summary value, and chevron.
 */
@Composable
fun IosSettingsNavRow(
  icon: ImageVector,
  iconBg: Color,
  title: String,
  subtitle: String? = null,
  valueSummary: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    IosSquircleIcon(icon = icon, containerColor = iconBg)
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(
          fontWeight = FontWeight.Medium,
          letterSpacing = 0.sp,
        ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!valueSummary.isNullOrBlank()) {
      Text(
        text = valueSummary,
        style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .widthIn(max = 108.dp)
          .padding(end = 2.dp),
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun IosToggleRow(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 48.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
      ) { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    IosSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
fun IosSliderRow(
  title: String,
  valueLabel: String,
  value: Float,
  onValueChange: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  helperText: String? = null,
  onReset: (() -> Unit)? = null,
  onValueChangeFinished: (() -> Unit)? = null,
  sliderTestTag: String? = null,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .weight(1f)
          .padding(end = 8.dp),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (onReset != null) {
          TextButton(
            onClick = onReset,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
          ) {
            Text(stringResource(R.string.common_reset), fontSize = 12.sp)
          }
        }
        Text(
          text = valueLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
    IosSlider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      steps = steps,
      onValueChangeFinished = onValueChangeFinished,
      modifier = if (sliderTestTag != null) Modifier.testTag(sliderTestTag) else Modifier,
    )
    if (!helperText.isNullOrBlank()) {
      Text(
        text = helperText,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * iOS Large Title header (or Sub-screen compact bar with "< Back" action).
 */
@Composable
fun IosTopBar(
  title: String,
  subtitle: String? = null,
  backLabel: String? = null,
  onBack: (() -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onBack)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("ios_back_button"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.common_back),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp),
          )
          Text(
            text = backLabel ?: stringResource(R.string.settings_title),
            style = MaterialTheme.typography.bodyLarge.copy(
              fontWeight = FontWeight.Medium,
              letterSpacing = 0.sp,
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (trailingContent != null) {
          trailingContent()
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.displaySmall.copy(
          fontSize = 28.sp,
          lineHeight = 34.sp,
          letterSpacing = 0.sp,
        ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 2.dp),
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
      }
    }
  } else {
    Row(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.displaySmall.copy(
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp,
          ),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (trailingContent != null) {
        Spacer(modifier = Modifier.width(8.dp))
        trailingContent()
      }
    }
  }
}

@Composable
fun IosRadioOptionRow(
  title: String,
  subtitle: String? = null,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .semantics { role = Role.RadioButton }
      .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        ),
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (selected) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = stringResource(R.string.common_selected),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}
