// Reusable iOS-style drag-to-reorder card for customizing the expanded keyboard toolbar item order.
package com.example.studio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.PanToolAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.keyboard.theme.ToolbarItem
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleEmerald
import com.example.ui.theme.AppleIndigo
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.ApplePink
import com.example.ui.theme.AppleTeal

private val RowHeightDp = 52.dp

private fun ToolbarItem.iconAndTint(): Pair<ImageVector, Color> =
  when (this) {
    ToolbarItem.CLIPBOARD -> Icons.Outlined.ContentPaste to AppleBlue
    ToolbarItem.EMOJI -> Icons.Outlined.Mood to AppleOrange
    ToolbarItem.GLOBE -> Icons.Outlined.Language to AppleIndigo
    ToolbarItem.VOICE -> Icons.Outlined.Mic to ApplePink
    ToolbarItem.ONE_HANDED -> Icons.Outlined.PanToolAlt to AppleTeal
    ToolbarItem.SETTINGS -> Icons.Outlined.Settings to AppleEmerald
  }

@Composable
fun ToolbarOrderSection(
  order: List<ToolbarItem>,
  onOrderChanged: (List<ToolbarItem>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val rowHeightPx = with(density) { RowHeightDp.toPx() }
  val normalizedOrder = remember(order) {
    val distinct = order.distinct()
    distinct + ToolbarItem.DEFAULT_ORDER.filter { it !in distinct }
  }
  val latestOrder by rememberUpdatedState(normalizedOrder)
  val latestOnChanged by rememberUpdatedState(onOrderChanged)

  var draggingItem by remember { mutableStateOf<ToolbarItem?>(null) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  val isDefaultOrder = normalizedOrder == ToolbarItem.DEFAULT_ORDER

  Column(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IosSectionHeader(stringResource(R.string.toolbar_order_section))
      if (!isDefaultOrder) {
        TextButton(
          onClick = { onOrderChanged(ToolbarItem.DEFAULT_ORDER) },
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("toolbar_order_reset"),
        ) {
          Text(
            text = stringResource(R.string.common_reset),
            fontSize = 13.sp,
          )
        }
      }
    }

    IosGroupedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
      normalizedOrder.forEachIndexed { index, item ->
        val isDragging = draggingItem == item
        val elevation by animateDpAsState(
          targetValue = if (isDragging) 6.dp else 0.dp,
          label = "toolbar_drag_elev",
        )
        val (icon, tint) = item.iconAndTint()

        if (index > 0 && !isDragging) {
          IosInsetDivider(insetStartDp = 58)
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(RowHeightDp)
            .zIndex(if (isDragging) 2f else 0f)
            .graphicsLayer {
              translationY = if (isDragging) dragOffsetPx else 0f
              scaleX = if (isDragging) 1.02f else 1f
              scaleY = if (isDragging) 1.02f else 1f
            }
            .shadow(elevation, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (isDragging) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f)
              else Color.Transparent
            )
            .padding(horizontal = 12.dp)
            .testTag("toolbar_order_row_${item.id}"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IosSquircleIcon(icon = icon, containerColor = tint)
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = item.localizedLabel(),
            style = MaterialTheme.typography.bodyLarge.copy(
              fontWeight = FontWeight.Medium,
              letterSpacing = 0.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          // Accessible step buttons complement direct drag-handle reordering
          IconButton(
            onClick = {
              if (index > 0) {
                val mutable = latestOrder.toMutableList()
                val moved = mutable.removeAt(index)
                mutable.add(index - 1, moved)
                latestOnChanged(mutable)
              }
            },
            enabled = index > 0,
            modifier = Modifier.testTag("toolbar_move_up_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowUp,
              contentDescription = stringResource(R.string.toolbar_move_up_cd),
              tint =
                if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = {
              if (index < normalizedOrder.lastIndex) {
                val mutable = latestOrder.toMutableList()
                val moved = mutable.removeAt(index)
                mutable.add(index + 1, moved)
                latestOnChanged(mutable)
              }
            },
            enabled = index < normalizedOrder.lastIndex,
            modifier = Modifier.testTag("toolbar_move_down_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = stringResource(R.string.toolbar_move_down_cd),
              tint =
                if (index < normalizedOrder.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
              modifier = Modifier.size(20.dp),
            )
          }
          Box(
            modifier = Modifier
              .size(48.dp)
              .pointerInput(item) {
                detectVerticalDragGestures(
                  onDragStart = {
                    draggingItem = item
                    dragOffsetPx = 0f
                  },
                  onDragCancel = {
                    draggingItem = null
                    dragOffsetPx = 0f
                  },
                  onDragEnd = {
                    draggingItem = null
                    dragOffsetPx = 0f
                  },
                  onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    dragOffsetPx += dragAmount
                    val currentList = latestOrder
                    val currentIdx = currentList.indexOf(item)
                    if (currentIdx == -1) return@detectVerticalDragGestures
                    val threshold = rowHeightPx * 0.55f
                    if (dragOffsetPx > threshold && currentIdx < currentList.lastIndex) {
                      val mutable = currentList.toMutableList()
                      mutable.removeAt(currentIdx)
                      mutable.add(currentIdx + 1, item)
                      dragOffsetPx -= rowHeightPx
                      latestOnChanged(mutable)
                    } else if (dragOffsetPx < -threshold && currentIdx > 0) {
                      val mutable = currentList.toMutableList()
                      mutable.removeAt(currentIdx)
                      mutable.add(currentIdx - 1, item)
                      dragOffsetPx += rowHeightPx
                      latestOnChanged(mutable)
                    }
                  },
                )
              }
              .testTag("toolbar_drag_handle_${item.id}"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.DragHandle,
              contentDescription = stringResource(R.string.toolbar_drag_cd),
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }
}
