// iOS-style Emoji picker grid with full-width search bar, bottom category bar, borderless ABC/Delete keys, and inline Emoji Search strip.
package com.example.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.keyboard.engine.EmojiCategory
import com.example.keyboard.engine.EmojiEntry
import com.example.keyboard.engine.SystemEmojiCatalog
import com.example.keyboard.theme.KeyboardThemeSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiKeyboardLayer(
  theme: KeyboardThemeSpec,
  totalHeight: Dp,
  transparency: Float,
  recentEmojis: List<String> = emptyList(),
  charScale: Float = 1f,
  keyGap: Dp = 5.dp,
  cancelToken: Int = 0,
  isInputActive: () -> Boolean = { true },
  selectedCategory: EmojiCategory? = null,
  onSelectCategory: ((EmojiCategory) -> Unit)? = null,
  gridState: LazyGridState = rememberLazyGridState(),
  onOpenSearch: () -> Unit = {},
  onEmojiClick: (String) -> Unit,
  onBackToAbc: () -> Unit,
  onBackspaceDownFeedback: () -> Unit = {},
  onBackspaceTap: () -> Unit,
  onBackspaceRepeatStart: () -> Unit = {},
  onBackspaceRepeatStep: (deleteWholeWord: Boolean) -> Unit = { onBackspaceTap() },
  onBackspaceRepeatEnd: () -> Unit = {},
  onBackspaceRepeatFeedback: (triggerHaptic: Boolean) -> Unit = {},
  onSearchKeyFeedback: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(Unit) {
    SystemEmojiCatalog.ensureLoaded()
  }

  val catalog by SystemEmojiCatalog.snapshot.collectAsState()
  val gridScrollScope = rememberCoroutineScope()
  var internalSelectedCategory by remember {
    mutableStateOf(
      if (recentEmojis.isNotEmpty()) EmojiCategory.RECENT else EmojiCategory.SMILEYS
    )
  }
  val activeCategory = selectedCategory ?: internalSelectedCategory
  var skinToneVariants by remember { mutableStateOf<List<String>?>(null) }

  val recentEntries = remember(recentEmojis, catalog.byEmoji) {
    recentEmojis.map { emoji ->
      catalog.byEmoji[emoji] ?: EmojiEntry(
        emoji = emoji,
        searchText = "",
        category = EmojiCategory.RECENT,
        supportsSkinTone = false,
      )
    }
  }

  val activeEntries by remember(activeCategory, recentEntries, catalog) {
    derivedStateOf {
      if (activeCategory == EmojiCategory.RECENT) {
        recentEntries
      } else {
        catalog.byCategory[activeCategory].orEmpty()
      }
    }
  }

  // Strictly match main keyboard height so switching to Emoji never resizes the tray unexpectedly
  val effectiveHeight = totalHeight
  val compactHeight = effectiveHeight < 216.dp
  val searchFieldBg =
    if (theme.isDark) Color(0xFF3A3A3C).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
    else Color(0xFFE5E5EA).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
  val searchHintTint = Color(theme.keyTextColor).copy(alpha = 0.52f)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(effectiveHeight)
      .padding(horizontal = 6.dp, vertical = 3.dp),
  ) {
      // Top full-width iOS Emoji Search Pill (category tabs moved to bottom bar)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 32.dp else 36.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(searchFieldBg)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              onSearchKeyFeedback()
              skinToneVariants = null
              onOpenSearch()
            },
          )
          .padding(horizontal = 12.dp)
          .testTag("emoji_search_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AppleIosSearchIcon(
          tint = searchHintTint,
          contentDescription = "Search emojis",
          modifier = Modifier.size(16.5.dp),
        )
        Text(
          text = "Search Emoji",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = if (compactHeight) 13.5.sp else 15.sp,
          fontWeight = FontWeight.Normal,
          color = searchHintTint,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (!catalog.isLoaded) {
        LinearProgressIndicator(
          modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .padding(top = 1.dp),
          color = Color(theme.accentColor),
          trackColor = Color.Transparent,
        )
      }

      // Main Scrollable Emoji Grid + Optional Long-Press Skin Tone Overlay
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        if (activeEntries.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text =
                when {
                  !catalog.isLoaded -> "Loading system emojis…"
                  activeCategory == EmojiCategory.RECENT -> "Your recently used emojis will appear here"
                  else -> "No emojis found in ${activeCategory.label}"
                },
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 13.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.58f),
            )
          }
        } else {
          LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(7),
            modifier = Modifier
              .fillMaxSize()
              .padding(vertical = 3.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(
              items = activeEntries,
              key = { "${activeCategory.id}_${it.emoji}" },
            ) { entry ->
              Box(
                modifier = Modifier
                  .height(if (compactHeight) 36.dp else 42.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .combinedClickable(
                    onClick = {
                      skinToneVariants = null
                      onEmojiClick(entry.emoji)
                    },
                    onLongClick = {
                      if (entry.supportsSkinTone) {
                        val variants = SystemEmojiCatalog.skinToneVariantsFor(entry.emoji)
                        if (variants.size > 1) {
                          onSearchKeyFeedback()
                          skinToneVariants = variants
                        }
                      }
                    },
                  )
                  .testTag("emoji_cell_${entry.emoji}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = entry.emoji,
                  fontSize = if (compactHeight) 22.sp else 25.sp,
                )
              }
            }
          }
        }

        // Skin-Tone Variant Selector Overlay
        val variants = skinToneVariants
        androidx.compose.animation.AnimatedVisibility(
          visible = variants != null,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 6.dp)
            .zIndex(10f),
        ) {
          if (variants != null) {
            Row(
              modifier = Modifier
                .shadow(10.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Color(theme.popupBgColor))
                .padding(horizontal = 6.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              variants.forEach { variant ->
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                      skinToneVariants = null
                      onEmojiClick(variant)
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  Text(text = variant, fontSize = 24.sp)
                }
              }
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .clickable { skinToneVariants = null },
                contentAlignment = Alignment.Center,
              ) {
                AppleIosXmarkCircleIcon(
                  tint = Color(theme.popupTextColor).copy(alpha = 0.65f),
                  filled = false,
                  contentDescription = "Close skin tone selector",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      // Bottom Bar: Containerless ABC | Category Icons Row | Containerless Backspace
      val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 36.dp else 42.dp)
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val abcInteraction = remember { MutableInteractionSource() }
        val abcPressed by abcInteraction.collectIsPressedAsState()
        Box(
          modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .semantics { contentDescription = "Return to ABC keyboard" }
            .clickable(
              interactionSource = abcInteraction,
              indication = null,
              onClick = {
                skinToneVariants = null
                onBackToAbc()
              },
            )
            .testTag("emoji_back_abc"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "ABC",
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = ((if (compactHeight) 14f else 15.5f) * modScale).sp,
            fontWeight = FontWeight.Medium,
            color = Color(theme.specialKeyTextColor),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer {
              alpha = if (abcPressed) 0.45f else 0.94f
              val scale = if (abcPressed) 0.94f else 1f
              scaleX = scale
              scaleY = scale
            },
          )
        }

        BoxWithConstraints(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          contentAlignment = Alignment.Center,
        ) {
          val fitsEvenly = maxWidth >= 240.dp
          val pillSize = if (compactHeight) 27.dp else 31.dp
          val iconSize = if (compactHeight) 16.5.dp else 18.5.dp
          Row(
            modifier =
              if (fitsEvenly) Modifier.fillMaxSize()
              else Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
            horizontalArrangement =
              if (fitsEvenly) Arrangement.SpaceEvenly else Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            EmojiCategory.entries.forEach { category ->
              val selected = activeCategory == category
              Box(
                modifier =
                  (if (fitsEvenly) Modifier.weight(1f) else Modifier.width(30.dp))
                    .fillMaxHeight()
                    .semantics { contentDescription = category.label }
                    .clickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      onClick = {
                        onSearchKeyFeedback()
                        skinToneVariants = null
                        internalSelectedCategory = category
                        onSelectCategory?.invoke(category)
                        gridScrollScope.launch { gridState.scrollToItem(0) }
                      },
                    )
                    .testTag("emoji_tab_${category.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .size(pillSize)
                    .clip(CircleShape)
                    .background(
                      if (selected) Color(theme.accentColor).copy(alpha = 0.16f)
                      else Color.Transparent
                    ),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = iconForCategory(category),
                    contentDescription = null,
                    tint =
                      if (selected) Color(theme.accentColor)
                      else Color(theme.specialKeyTextColor).copy(alpha = 0.65f),
                    modifier = Modifier.size(iconSize),
                  )
                }
              }
            }
          }
        }

        SnappyHoldBackspaceKeycap(
          theme = theme,
          transparency = transparency,
          iconSize = if (compactHeight) 19.dp else 22.dp,
          cancelToken = cancelToken,
          isInputActive = isInputActive,
          showContainer = false,
          onDownFeedback = onBackspaceDownFeedback,
          onSingleTap = onBackspaceTap,
          onRepeatStart = onBackspaceRepeatStart,
          onRepeatStep = onBackspaceRepeatStep,
          onRepeatEnd = onBackspaceRepeatEnd,
          onRepeatFeedback = onBackspaceRepeatFeedback,
          modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .semantics { contentDescription = "Delete" }
            .testTag("emoji_backspace"),
        )
      }
  }
}

private fun iconForCategory(category: EmojiCategory): ImageVector {
  return when (category) {
    EmojiCategory.RECENT -> Icons.Outlined.Schedule
    EmojiCategory.SMILEYS -> Icons.Outlined.SentimentSatisfied
    EmojiCategory.PEOPLE -> Icons.Outlined.Person
    EmojiCategory.NATURE -> Icons.Outlined.Eco
    EmojiCategory.FOOD -> Icons.Outlined.Restaurant
    EmojiCategory.TRAVEL -> Icons.Outlined.DirectionsCar
    EmojiCategory.ACTIVITY -> Icons.Outlined.SportsSoccer
    EmojiCategory.OBJECTS -> Icons.Outlined.Lightbulb
    EmojiCategory.SYMBOLS -> Icons.Outlined.Tag
    EmojiCategory.FLAGS -> Icons.Outlined.Flag
  }
}

/**
 * Compact iOS-style Emoji Search bar + single horizontal emoji results strip displayed above
 * the standard main keyboard layout when searching for emojis.
 */
@Composable
fun EmojiSearchHeaderStrip(
  theme: KeyboardThemeSpec,
  transparency: Float,
  searchQuery: String,
  recentEmojis: List<String>,
  compactHeight: Boolean,
  onQueryChange: (String) -> Unit,
  onEmojiClick: (String) -> Unit,
  onCancelSearch: () -> Unit,
  onKeyFeedback: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(Unit) {
    SystemEmojiCatalog.ensureLoaded()
  }

  val catalog by SystemEmojiCatalog.snapshot.collectAsState()
  val recentEntries = remember(recentEmojis, catalog.byEmoji) {
    recentEmojis.map { emoji ->
      catalog.byEmoji[emoji] ?: EmojiEntry(
        emoji = emoji,
        searchText = "",
        category = EmojiCategory.RECENT,
        supportsSkinTone = false,
      )
    }
  }
  val results by remember(searchQuery, catalog, recentEntries) {
    derivedStateOf {
      if (searchQuery.isBlank()) {
        if (recentEntries.isEmpty()) catalog.defaultSearchPreview
        else (recentEntries + catalog.defaultSearchPreview).distinctBy { it.emoji }
      } else {
        SystemEmojiCatalog.search(searchQuery, catalog)
      }
    }
  }

  val cursorAlpha by rememberInfiniteTransition(label = "emoji_search_cursor_blink").animateFloat(
    initialValue = 1f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = keyframes {
        durationMillis = 1000
        1f at 0
        1f at 480
        0f at 530
        0f at 950
      },
      repeatMode = RepeatMode.Restart,
    ),
    label = "emoji_cursor_alpha",
  )

  val grayFieldBg =
    if (theme.isDark) Color(0xFF3A3A3C).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
    else Color(0xFFE5E5EA).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
  val grayTint = Color(theme.keyTextColor).copy(alpha = 0.50f)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 3.dp else 4.dp),
  ) {
    // 1. iOS-Style Gray Pill Search Bar + Borderless Cancel Action
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 32.dp else 36.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .clip(RoundedCornerShape(18.dp))
          .background(grayFieldBg)
          .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AppleIosSearchIcon(
          tint = grayTint,
          contentDescription = "Search Emoji",
          modifier = Modifier.size(16.5.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (searchQuery.isEmpty()) {
            Box(
              modifier = Modifier
                .width(2.dp)
                .height(17.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(Color(theme.accentColor).copy(alpha = cursorAlpha))
            )
            Spacer(modifier = Modifier.width(1.dp))
          }
          Text(
            text = searchQuery.ifEmpty { "Search Emoji" },
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 15.sp,
            color =
              if (searchQuery.isEmpty()) grayTint
              else Color(theme.keyTextColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("emoji_search_query_text"),
          )
          if (searchQuery.isNotEmpty()) {
            Spacer(modifier = Modifier.width(1.dp))
            Box(
              modifier = Modifier
                .width(2.dp)
                .height(17.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(Color(theme.accentColor).copy(alpha = cursorAlpha))
            )
          }
        }
        if (searchQuery.isNotEmpty()) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(width = 34.dp, height = 36.dp)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                  onKeyFeedback()
                  onQueryChange("")
                },
              )
              .padding(end = 2.dp)
              .testTag("emoji_search_clear"),
            contentAlignment = Alignment.CenterEnd,
          ) {
            AppleIosXmarkCircleIcon(
              tint = Color(theme.keyTextColor).copy(alpha = 0.38f),
              filled = true,
              contentDescription = "Clear search",
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .defaultMinSize(minWidth = 48.dp)
          .fillMaxHeight()
          .clip(RoundedCornerShape(10.dp))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              onKeyFeedback()
              onCancelSearch()
            },
          )
          .padding(horizontal = 8.dp)
          .testTag("emoji_search_cancel"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Cancel",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Medium,
          color = Color(theme.accentColor),
          maxLines = 1,
        )
      }
    }

    // 2. Clean Horizontal Single-Row Emoji Results Strip (iOS Style)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 34.dp else 38.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (results.isEmpty()) {
        Text(
          text =
            if (!catalog.isLoaded) "Indexing system emojis…"
            else "No Results",
          fontFamily = LocalKeyboardFontFamily.current,
          fontSize = 13.5.sp,
          color = grayTint,
          modifier = Modifier.padding(horizontal = 10.dp),
        )
      } else {
        LazyRow(
          modifier = Modifier
            .fillMaxSize()
            .testTag("emoji_search_results_row"),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
          items(
            items = results.take(80),
            key = { "sr_${it.emoji}" },
          ) { entry ->
            Box(
              modifier = Modifier
                .size(if (compactHeight) 34.dp else 38.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onEmojiClick(entry.emoji) }
                .testTag("emoji_search_result_${entry.emoji}"),
              contentAlignment = Alignment.Center,
            ) {
              Text(text = entry.emoji, fontSize = if (compactHeight) 23.sp else 26.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
fun SnappyHoldBackspaceKeycap(
  theme: KeyboardThemeSpec,
  transparency: Float,
  iconSize: Dp,
  cancelToken: Int,
  isInputActive: () -> Boolean,
  onDownFeedback: () -> Unit,
  onSingleTap: () -> Unit,
  onRepeatStart: () -> Unit,
  onRepeatStep: (deleteWholeWord: Boolean) -> Unit,
  onRepeatEnd: () -> Unit,
  onRepeatFeedback: (triggerHaptic: Boolean) -> Unit,
  modifier: Modifier = Modifier,
  showContainer: Boolean = true,
) {
  val scope = rememberCoroutineScope()
  var isPressed by remember { mutableStateOf(false) }

  val currentIsInputActive by rememberUpdatedState(isInputActive)
  val currentOnDownFeedback by rememberUpdatedState(onDownFeedback)
  val currentOnSingleTap by rememberUpdatedState(onSingleTap)
  val currentOnRepeatStart by rememberUpdatedState(onRepeatStart)
  val currentOnRepeatStep by rememberUpdatedState(onRepeatStep)
  val currentOnRepeatEnd by rememberUpdatedState(onRepeatEnd)
  val currentOnRepeatFeedback by rememberUpdatedState(onRepeatFeedback)

  Box(
    modifier = modifier.pointerInput(cancelToken) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        isPressed = true
        currentOnDownFeedback()

        var repeatStarted = false
        var releasedInside = true
        val repeatJob: Job =
          scope.launch {
            delay(300L)
            if (!isActive || !currentIsInputActive()) return@launch
            repeatStarted = true
            currentOnRepeatStart()
            currentOnRepeatFeedback(true)
            delay(50L)
            var tick = 1
            while (isActive && currentIsInputActive()) {
              currentOnRepeatStep(false)
              currentOnRepeatFeedback(tick % 2 == 0)
              tick++
              delay(if (tick <= 8) 50L else 42L)
            }
          }

        try {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
              change.consume()
              val margin = 20.dp.toPx()
              releasedInside =
                change.position.x in -margin..(size.width + margin) &&
                  change.position.y in -margin..(size.height + margin)
              break
            }
          }
        } finally {
          repeatJob.cancel()
          isPressed = false
          if (repeatStarted) {
            currentOnRepeatEnd()
          } else if (releasedInside) {
            currentOnSingleTap()
          }
        }
      }
    },
    contentAlignment = Alignment.Center,
  ) {
    if (showContainer) {
      AppleKeycap(
        label = "",
        isSpecial = true,
        isPressed = isPressed,
        theme = theme,
        transparency = transparency,
        modifier = Modifier.fillMaxSize(),
      ) {
        AppleDeleteIcon(
          tint = Color(theme.specialKeyTextColor),
          modifier = Modifier.size(if (iconSize < 19.dp) 18.dp else 21.5.dp),
        )
      }
    } else {
      AppleDeleteIcon(
        tint = Color(theme.specialKeyTextColor),
        modifier = Modifier
          .size(iconSize)
          .graphicsLayer {
            alpha = if (isPressed) 0.45f else 0.94f
            val scale = if (isPressed) 0.92f else 1f
            scaleX = scale
            scaleY = scale
          },
      )
    }
  }
}
