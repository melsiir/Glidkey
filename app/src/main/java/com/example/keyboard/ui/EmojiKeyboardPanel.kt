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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.keyboard.engine.EmojiCategory
import com.example.keyboard.engine.EmojiEntry
import com.example.keyboard.engine.SystemEmojiCatalog
import com.example.keyboard.theme.KeyboardThemeSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
  var showingEmptyRecent by remember {
    mutableStateOf(activeCategory == EmojiCategory.RECENT && recentEmojis.isEmpty())
  }

  val enterProgress = remember { androidx.compose.animation.core.Animatable(0f) }
  LaunchedEffect(Unit) {
    enterProgress.animateTo(
      targetValue = 1f,
      animationSpec =
        androidx.compose.animation.core.tween(
          durationMillis = 120,
          easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
    )
  }

  // Strictly match main keyboard height so switching to Emoji never resizes the IME window
  val effectiveHeight = totalHeight
  val compactHeight = effectiveHeight < 216.dp
  val searchPillHeight = if (compactHeight) 32.dp else 36.dp
  val bottomBarHeight = if (compactHeight) 36.dp else 42.dp
  val gridAreaHeight = (effectiveHeight - 6.dp - searchPillHeight - bottomBarHeight).coerceAtLeast(100.dp)
  val rowCount =
    when {
      gridAreaHeight < 130.dp -> 3
      gridAreaHeight >= 186.dp -> 5
      else -> 4
    }
  val rowGapDp = 3.dp
  val cellSize =
    ((gridAreaHeight - 6.dp - rowGapDp * (rowCount - 1)) / rowCount)
      .coerceIn(32.dp, 46.dp)
  val emojiFontSp =
    when {
      cellSize < 35.dp -> 21.sp
      cellSize < 40.dp -> 24.sp
      else -> 26.sp
    }

  val recentEntries = remember(recentEmojis, catalog.byEmoji) {
    recentEmojis.distinct().map { emoji ->
      catalog.byEmoji[emoji] ?: EmojiEntry(
        emoji = emoji,
        searchText = "",
        category = EmojiCategory.RECENT,
        supportsSkinTone = false,
      )
    }
  }

  val gridModel = remember(catalog, recentEmojis, rowCount) {
    getOrBuildHorizontalEmojiGridModel(
      catalog = catalog,
      recentEmojis = recentEmojis,
      recentEntries = recentEntries,
      rowCount = rowCount,
    )
  }

  LaunchedEffect(recentEntries.size) {
    if (recentEntries.isNotEmpty()) {
      showingEmptyRecent = false
    } else if (activeCategory == EmojiCategory.RECENT && catalog.isLoaded) {
      val fallback = EmojiCategory.SMILEYS
      internalSelectedCategory = fallback
      onSelectCategory?.invoke(fallback)
      showingEmptyRecent = false
    }
  }

  val searchFieldBg =
    if (theme.isDark) Color(0xFF3A3A3C).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
    else Color(0xFFE5E5EA).copy(alpha = (0.94f - transparency * 0.25f).coerceIn(0.68f, 0.96f))
  val searchHintTint = Color(theme.keyTextColor).copy(alpha = 0.52f)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(effectiveHeight)
      .graphicsLayer {
        val p = enterProgress.value
        alpha = p
        translationY = (1f - p) * 5.dp.toPx()
      }
      .padding(horizontal = 6.dp, vertical = 3.dp),
  ) {
      // Top full-width iOS Emoji Search Pill (category tabs moved to bottom bar)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(searchPillHeight)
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

      // Main Horizontally Scrollable iOS Emoji Grid + Optional Long-Press Skin Tone Overlay
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {

        LaunchedEffect(gridModel, gridState) {
          snapshotFlow {
            if (gridState.isScrollInProgress) {
              gridModel.indexToCategory.getOrNull(gridState.firstVisibleItemIndex)
            } else {
              null
            }
          }.collectLatest { scrolledCat ->
            if (scrolledCat != null) {
              showingEmptyRecent = false
              if (scrolledCat != activeCategory) {
                internalSelectedCategory = scrolledCat
                onSelectCategory?.invoke(scrolledCat)
              }
            }
          }
        }

        if (showingEmptyRecent || gridModel.items.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text =
                when {
                  !catalog.isLoaded -> "Loading system emojis…"
                  showingEmptyRecent || activeCategory == EmojiCategory.RECENT ->
                    "Your recently used emojis will appear here"
                  else -> "No emojis found in ${activeCategory.label}"
                },
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 13.sp,
              color = Color(theme.keyTextColor).copy(alpha = 0.58f),
            )
          }
        } else {
          LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rowCount),
            modifier = Modifier
              .fillMaxSize()
              .testTag("emoji_horizontal_grid"),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(rowGapDp),
          ) {
            items(
              items = gridModel.items,
              key = { it.key },
              span = { item ->
                if (item is HorizontalEmojiItem.CategoryGap) GridItemSpan(maxLineSpan)
                else GridItemSpan(1)
              },
            ) { item ->
              when (item) {
                is HorizontalEmojiItem.EmojiCell -> {
                  val entry = item.entry
                  Box(
                    modifier = Modifier
                      .width(cellSize)
                      .fillMaxHeight()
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
                      fontSize = emojiFontSp,
                    )
                  }
                }
                is HorizontalEmojiItem.SpacerSlot -> {
                  Spacer(
                    modifier = Modifier
                      .width(cellSize)
                      .fillMaxHeight()
                  )
                }
                is HorizontalEmojiItem.CategoryGap -> {
                  Spacer(
                    modifier = Modifier
                      .width(if (compactHeight) 20.dp else 26.dp)
                      .fillMaxHeight()
                      .testTag("emoji_category_gap_${item.previousCategory.id}")
                  )
                }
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
          .height(bottomBarHeight)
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
          val fitsEvenly = maxWidth >= 220.dp
          val pillSize = if (compactHeight) 27.dp else 31.dp
          val selectedTab =
            if (activeCategory == EmojiCategory.PEOPLE) EmojiCategory.SMILEYS
            else activeCategory
          Row(
            modifier =
              if (fitsEvenly) Modifier.fillMaxSize()
              else Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
            horizontalArrangement =
              if (fitsEvenly) Arrangement.SpaceEvenly else Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            EMOJI_CATEGORY_TABS.forEach { category ->
              val selected = selectedTab == category
              val iconDrawSize =
                if (category == EmojiCategory.RECENT) {
                  if (compactHeight) 14.5.dp else 16.5.dp
                } else {
                  if (compactHeight) 26.dp else 30.dp
                }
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
                        if (category == EmojiCategory.RECENT && recentEntries.isEmpty()) {
                          showingEmptyRecent = true
                        } else {
                          showingEmptyRecent = false
                          val startIdx = gridModel.categoryStartIndices[category] ?: 0
                          gridScrollScope.launch { gridState.scrollToItem(startIdx) }
                        }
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
                    painter = painterResource(drawableResForCategory(category)),
                    contentDescription = null,
                    tint =
                      if (selected) Color(theme.accentColor)
                      else Color(theme.specialKeyTextColor).copy(alpha = 0.65f),
                    modifier = Modifier.size(iconDrawSize),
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

private val EMOJI_CATEGORY_TABS: List<EmojiCategory> = listOf(
  EmojiCategory.RECENT,
  EmojiCategory.SMILEYS,
  EmojiCategory.NATURE,
  EmojiCategory.FOOD,
  EmojiCategory.ACTIVITY,
  EmojiCategory.TRAVEL,
  EmojiCategory.OBJECTS,
  EmojiCategory.SYMBOLS,
  EmojiCategory.FLAGS,
)

private val EMOJI_GRID_CATEGORY_ORDER: List<EmojiCategory> = listOf(
  EmojiCategory.SMILEYS,
  EmojiCategory.PEOPLE,
  EmojiCategory.NATURE,
  EmojiCategory.FOOD,
  EmojiCategory.ACTIVITY,
  EmojiCategory.TRAVEL,
  EmojiCategory.OBJECTS,
  EmojiCategory.SYMBOLS,
  EmojiCategory.FLAGS,
)

@DrawableRes
private fun drawableResForCategory(category: EmojiCategory): Int {
  return when (category) {
    EmojiCategory.RECENT -> R.drawable.ic_emoji_cat_1_recent
    EmojiCategory.SMILEYS, EmojiCategory.PEOPLE -> R.drawable.ic_emoji_cat_2_smileys
    EmojiCategory.NATURE -> R.drawable.ic_emoji_cat_3_nature
    EmojiCategory.FOOD -> R.drawable.ic_emoji_cat_4_food
    EmojiCategory.ACTIVITY -> R.drawable.ic_emoji_cat_5_activity
    EmojiCategory.TRAVEL -> R.drawable.ic_emoji_cat_6_travel
    EmojiCategory.OBJECTS -> R.drawable.ic_emoji_cat_7_objects
    EmojiCategory.SYMBOLS -> R.drawable.ic_emoji_cat_8_symbols
    EmojiCategory.FLAGS -> R.drawable.ic_emoji_cat_9_flags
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
  val visibleResults = remember(results) { results.take(80) }
  val resultsRowState = rememberLazyListState()
  LaunchedEffect(searchQuery) {
    resultsRowState.scrollToItem(0)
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
    // 1. Edge-to-Edge iOS-Style Gray Pill Search Bar (escape via Done key)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 32.dp else 36.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(grayFieldBg)
        .testTag("emoji_search_pill")
        .padding(start = 12.dp, end = 3.dp),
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
            .width(48.dp)
            .fillMaxHeight()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {
                onKeyFeedback()
                onQueryChange("")
              },
            )
            .padding(end = 5.dp)
            .testTag("emoji_search_clear"),
          contentAlignment = Alignment.CenterEnd,
        ) {
          AppleIosXmarkCircleIcon(
            tint = Color(theme.keyTextColor).copy(alpha = 0.40f),
            filled = true,
            contentDescription = "Clear search",
            modifier = Modifier.size(18.dp),
          )
        }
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
          state = resultsRowState,
          modifier = Modifier
            .fillMaxSize()
            .testTag("emoji_search_results_row"),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
          items(
            items = visibleResults,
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

private sealed interface HorizontalEmojiItem {
  val key: String

  data class EmojiCell(
    val category: EmojiCategory,
    val entry: EmojiEntry,
  ) : HorizontalEmojiItem {
    override val key: String = "emoji_${category.id}_${entry.emoji}"
  }

  data class SpacerSlot(override val key: String) : HorizontalEmojiItem

  data class CategoryGap(
    val previousCategory: EmojiCategory,
    override val key: String,
  ) : HorizontalEmojiItem
}

private data class HorizontalEmojiGridModel(
  val items: List<HorizontalEmojiItem>,
  val categoryStartIndices: Map<EmojiCategory, Int>,
  val indexToCategory: List<EmojiCategory>,
)

private data class EmojiGridCacheEntry(
  val catalog: com.example.keyboard.engine.EmojiCatalogSnapshot,
  val recentEmojis: List<String>,
  val rowCount: Int,
  val model: HorizontalEmojiGridModel,
)

@Volatile
private var cachedEmojiGridEntry: EmojiGridCacheEntry? = null

private fun getOrBuildHorizontalEmojiGridModel(
  catalog: com.example.keyboard.engine.EmojiCatalogSnapshot,
  recentEmojis: List<String>,
  recentEntries: List<EmojiEntry>,
  rowCount: Int,
): HorizontalEmojiGridModel {
  val existing = cachedEmojiGridEntry
  if (
    existing != null &&
    existing.catalog === catalog &&
    existing.rowCount == rowCount &&
    existing.recentEmojis == recentEmojis
  ) {
    return existing.model
  }
  val built = buildHorizontalEmojiGridModel(
    catalog = catalog,
    recentEntries = recentEntries,
    rowCount = rowCount,
  )
  cachedEmojiGridEntry = EmojiGridCacheEntry(
    catalog = catalog,
    recentEmojis = recentEmojis,
    rowCount = rowCount,
    model = built,
  )
  return built
}

private fun buildHorizontalEmojiGridModel(
  catalog: com.example.keyboard.engine.EmojiCatalogSnapshot,
  recentEntries: List<EmojiEntry>,
  rowCount: Int,
): HorizontalEmojiGridModel {
  val safeRows = rowCount.coerceAtLeast(1)
  val items = ArrayList<HorizontalEmojiItem>(catalog.allEntries.size + 64)
  val startIndices = HashMap<EmojiCategory, Int>(EmojiCategory.entries.size)
  val indexToCategory = ArrayList<EmojiCategory>(catalog.allEntries.size + 64)

  var hasPreviousSection = false

  fun appendSection(category: EmojiCategory, entries: List<EmojiEntry>) {
    if (entries.isEmpty()) return
    if (hasPreviousSection) {
      val prevCat = indexToCategory.lastOrNull() ?: category
      items.add(
        HorizontalEmojiItem.CategoryGap(
          previousCategory = prevCat,
          key = "gap_before_${category.id}",
        )
      )
      indexToCategory.add(prevCat)
    }
    startIndices[category] = items.size
    for (entry in entries) {
      items.add(HorizontalEmojiItem.EmojiCell(category = category, entry = entry))
      indexToCategory.add(category)
    }
    val rem = entries.size % safeRows
    if (rem != 0) {
      val pads = safeRows - rem
      for (i in 0 until pads) {
        items.add(HorizontalEmojiItem.SpacerSlot("pad_${category.id}_$i"))
        indexToCategory.add(category)
      }
    }
    hasPreviousSection = true
  }

  if (recentEntries.isNotEmpty()) {
    appendSection(EmojiCategory.RECENT, recentEntries)
  }
  for (cat in EMOJI_GRID_CATEGORY_ORDER) {
    appendSection(cat, catalog.byCategory[cat].orEmpty())
  }

  return HorizontalEmojiGridModel(
    items = items,
    categoryStartIndices = startIndices,
    indexToCategory = indexToCategory,
  )
}
