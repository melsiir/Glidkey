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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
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

private val SEARCH_ROW_1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val SEARCH_ROW_2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val SEARCH_ROW_3 = listOf("z", "x", "c", "v", "b", "n", "m")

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiKeyboardLayer(
  theme: KeyboardThemeSpec,
  totalHeight: Dp,
  transparency: Float,
  recentEmojis: List<String> = emptyList(),
  charScale: Float = 1f,
  keyGap: Dp = 5.dp,
  rowGap: Dp = 6.dp,
  cancelToken: Int = 0,
  isInputActive: () -> Boolean = { true },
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
  var selectedCategory by remember {
    mutableStateOf(
      if (recentEmojis.isNotEmpty()) EmojiCategory.RECENT else EmojiCategory.SMILEYS
    )
  }
  var isSearching by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var skinToneVariants by remember { mutableStateOf<List<String>?>(null) }

  val gridState = rememberLazyGridState()
  LaunchedEffect(selectedCategory) {
    skinToneVariants = null
    gridState.scrollToItem(0)
  }

  val recentEntries = remember(recentEmojis, catalog.allEntries) {
    val entryMap = catalog.allEntries.associateBy { it.emoji }
    recentEmojis.map { emoji ->
      entryMap[emoji] ?: EmojiEntry(
        emoji = emoji,
        searchText = "",
        category = EmojiCategory.RECENT,
        supportsSkinTone = false,
      )
    }
  }

  val activeEntries by remember(selectedCategory, recentEntries, catalog) {
    derivedStateOf {
      if (selectedCategory == EmojiCategory.RECENT) {
        recentEntries
      } else {
        catalog.byCategory[selectedCategory].orEmpty()
      }
    }
  }

  val searchResults by remember(searchQuery, catalog, recentEntries) {
    derivedStateOf {
      if (searchQuery.isBlank()) {
        (recentEntries + catalog.byCategory[EmojiCategory.SMILEYS].orEmpty().take(30))
          .distinctBy { it.emoji }
      } else {
        SystemEmojiCatalog.search(searchQuery, catalog)
      }
    }
  }

  // Strictly match main keyboard height so toggling Emoji or Emoji Search never resizes the keyboard
  val effectiveHeight = totalHeight
  val compactHeight = effectiveHeight < 216.dp

  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(effectiveHeight)
      .padding(horizontal = 6.dp, vertical = 3.dp),
  ) {
    if (isSearching) {
      EmojiInlineSearchView(
        theme = theme,
        transparency = transparency,
        charScale = charScale,
        keyGap = keyGap,
        rowGap = rowGap,
        compactHeight = compactHeight,
        searchQuery = searchQuery,
        results = searchResults,
        isCatalogLoaded = catalog.isLoaded,
        onQueryChange = { searchQuery = it },
        onEmojiClick = onEmojiClick,
        onKeyFeedback = onSearchKeyFeedback,
        onExitSearch = {
          onSearchKeyFeedback()
          isSearching = false
          searchQuery = ""
        },
        onBackToAbc = {
          onSearchKeyFeedback()
          isSearching = false
          searchQuery = ""
          onBackToAbc()
        },
      )
    } else {
      // Top Search Pill + Scrollable System Emoji Category Tabs
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 32.dp else 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color(theme.specialKeyColor).copy(alpha = (1f - transparency * 0.35f).coerceIn(0.6f, 1f)))
            .clickable {
              onSearchKeyFeedback()
              skinToneVariants = null
              isSearching = true
            }
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("emoji_search_button"),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search emojis",
              tint = Color(theme.keyTextColor).copy(alpha = 0.56f),
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Search",
              fontFamily = LocalKeyboardFontFamily.current,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = Color(theme.keyTextColor).copy(alpha = 0.65f),
            )
          }
        }

        Row(
          modifier = Modifier
            .weight(1f)
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          EmojiCategory.entries.forEach { category ->
            val selected = selectedCategory == category
            Box(
              modifier = Modifier
                .size(width = 34.dp, height = 30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                  if (selected) Color(theme.accentColor).copy(alpha = 0.20f)
                  else Color.Transparent
                )
                .clickable {
                  onSearchKeyFeedback()
                  selectedCategory = category
                }
                .testTag("emoji_tab_${category.id}"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = iconForCategory(category),
                contentDescription = category.label,
                tint =
                  if (selected) Color(theme.accentColor)
                  else Color(theme.keyTextColor).copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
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
                  selectedCategory == EmojiCategory.RECENT -> "Your recently used emojis will appear here"
                  else -> "No emojis found in ${selectedCategory.label}"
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
              key = { "${selectedCategory.id}_${it.emoji}" },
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
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Close skin tone selector",
                  tint = Color(theme.popupTextColor).copy(alpha = 0.65f),
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      // Bottom ABC + Category Info + Snappy Backspace Bar
      val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compactHeight) 36.dp else 42.dp)
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val abcInteraction = remember { MutableInteractionSource() }
        val abcPressed by abcInteraction.collectIsPressedAsState()
        Box(
          modifier = Modifier
            .weight(1.4f)
            .fillMaxHeight()
            .clickable(
              interactionSource = abcInteraction,
              indication = null,
              onClick = {
                skinToneVariants = null
                onBackToAbc()
              },
            )
            .testTag("emoji_back_abc"),
        ) {
          AppleKeycap(
            label = "ABC",
            isSpecial = true,
            isPressed = abcPressed,
            theme = theme,
            fontSizeSp = (if (compactHeight) 13.5f else 15f) * modScale,
            transparency = transparency,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Box(
          modifier = Modifier
            .weight(5.8f)
            .fillMaxHeight(),
          contentAlignment = Alignment.Center,
        ) {
          val subtitle =
            if (activeEntries.isNotEmpty()) "${selectedCategory.label} • ${activeEntries.size}"
            else selectedCategory.label
          Text(
            text = subtitle,
            fontFamily = LocalKeyboardFontFamily.current,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(theme.keyTextColor).copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        SnappyHoldBackspaceKeycap(
          theme = theme,
          transparency = transparency,
          iconSize = if (compactHeight) 17.dp else 20.dp,
          cancelToken = cancelToken,
          isInputActive = isInputActive,
          onDownFeedback = onBackspaceDownFeedback,
          onSingleTap = onBackspaceTap,
          onRepeatStart = onBackspaceRepeatStart,
          onRepeatStep = onBackspaceRepeatStep,
          onRepeatEnd = onBackspaceRepeatEnd,
          onRepeatFeedback = onBackspaceRepeatFeedback,
          modifier = Modifier
            .weight(1.4f)
            .fillMaxHeight()
            .testTag("emoji_backspace"),
        )
      }
    }
  }
}

@Composable
private fun EmojiInlineSearchView(
  theme: KeyboardThemeSpec,
  transparency: Float,
  charScale: Float,
  keyGap: Dp,
  rowGap: Dp,
  compactHeight: Boolean,
  searchQuery: String,
  results: List<EmojiEntry>,
  isCatalogLoaded: Boolean,
  onQueryChange: (String) -> Unit,
  onEmojiClick: (String) -> Unit,
  onKeyFeedback: () -> Unit,
  onExitSearch: () -> Unit,
  onBackToAbc: () -> Unit,
) {
  val currentQuery by rememberUpdatedState(searchQuery)
  val scope = rememberCoroutineScope()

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
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 3.dp else 4.dp),
  ) {
    // 1. iOS-Style Gray Pill Search Bar (zero outline/border, natural blinking caret)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 32.dp else 36.dp)
        .padding(horizontal = 2.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(grayFieldBg)
        .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = "Search Emoji",
        tint = grayTint,
        modifier = Modifier.size(18.dp),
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
              .height(18.dp)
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
              .height(18.dp)
              .clip(RoundedCornerShape(1.dp))
              .background(Color(theme.accentColor).copy(alpha = cursorAlpha))
          )
        }
      }
      if (searchQuery.isNotEmpty()) {
        Box(
          modifier = Modifier
            .size(28.dp)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {
                onKeyFeedback()
                onQueryChange("")
              },
            )
            .testTag("emoji_search_clear"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(Color(theme.keyTextColor).copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = "Clear search",
              tint = Color(theme.backgroundColor),
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }
    }

    // 2. Clean Horizontal Single-Row Emoji Results Strip (iOS Style)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (compactHeight) 34.dp else 40.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (results.isEmpty()) {
        Text(
          text =
            if (!isCatalogLoaded) "Indexing system emojis…"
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
          contentPadding = PaddingValues(horizontal = 6.dp),
        ) {
          items(
            items = results.take(80),
            key = { "sr_${it.emoji}" },
          ) { entry ->
            Box(
              modifier = Modifier
                .size(if (compactHeight) 34.dp else 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onEmojiClick(entry.emoji) }
                .testTag("emoji_search_result_${entry.emoji}"),
              contentAlignment = Alignment.Center,
            ) {
              Text(text = entry.emoji, fontSize = if (compactHeight) 23.sp else 27.sp)
            }
          }
        }
      }
    }

    // 3. Matching-Proportion QWERTY Keys preserving constant keyboard height
    val keyFontSp =
      (if (compactHeight) 16.5f else 19.5f) * charScale.coerceIn(0.82f, 1.2f)
    val modScale = (1f + (charScale - 1f) * 0.45f).coerceIn(0.85f, 1.15f)
    val functionFontSp = (if (compactHeight) 12.5f else 14f) * modScale
    val searchRowGap = (rowGap.value * 0.72f).coerceIn(3f, 7f).dp

    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      verticalArrangement = Arrangement.spacedBy(searchRowGap),
    ) {
      // Row 1: q..p
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
      ) {
        SEARCH_ROW_1.forEach { ch ->
          SearchMiniKey(
            label = ch,
            isSpecial = false,
            theme = theme,
            fontSizeSp = keyFontSp,
            transparency = transparency,
            onClick = {
              onKeyFeedback()
              onQueryChange(currentQuery + ch)
            },
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("emoji_search_key_$ch"),
          )
        }
      }

      // Row 2: a..l
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
      ) {
        SEARCH_ROW_2.forEach { ch ->
          SearchMiniKey(
            label = ch,
            isSpecial = false,
            theme = theme,
            fontSizeSp = keyFontSp,
            transparency = transparency,
            onClick = {
              onKeyFeedback()
              onQueryChange(currentQuery + ch)
            },
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("emoji_search_key_$ch"),
          )
        }
      }

      // Row 3: Left Shift-width Back/Spacer + z..m + Rounded Delete Key
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
      ) {
        Spacer(modifier = Modifier.weight(1.38f))
        SEARCH_ROW_3.forEach { ch ->
          SearchMiniKey(
            label = ch,
            isSpecial = false,
            theme = theme,
            fontSizeSp = keyFontSp,
            transparency = transparency,
            onClick = {
              onKeyFeedback()
              onQueryChange(currentQuery + ch)
            },
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("emoji_search_key_$ch"),
          )
        }
        var delPressed by remember { mutableStateOf(false) }
        Box(
          modifier = Modifier
            .weight(1.38f)
            .fillMaxHeight()
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                delPressed = true
                onKeyFeedback()
                var repeated = false
                val job = scope.launch {
                  delay(250L)
                  repeated = true
                  while (isActive && currentQuery.isNotEmpty()) {
                    onQueryChange(currentQuery.dropLast(1))
                    delay(40L)
                  }
                }
                try {
                  while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Main)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                      ch.consume()
                      break
                    }
                  }
                } finally {
                  job.cancel()
                  delPressed = false
                  if (!repeated && currentQuery.isNotEmpty()) {
                    onQueryChange(currentQuery.dropLast(1))
                  }
                }
              }
            }
            .testTag("emoji_search_backspace"),
        ) {
          AppleKeycap(
            label = "",
            isSpecial = true,
            isPressed = delPressed,
            theme = theme,
            transparency = transparency,
            modifier = Modifier.fillMaxSize(),
          ) {
            AppleDeleteIcon(
              tint = Color(theme.specialKeyTextColor),
              modifier = Modifier.size(if (compactHeight) 18.dp else 20.dp),
            )
          }
        }
      }

      // Row 4: ABC / space / Done
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
      ) {
        SearchMiniKey(
          label = "ABC",
          isSpecial = true,
          theme = theme,
          fontSizeSp = functionFontSp,
          transparency = transparency,
          onClick = onBackToAbc,
          modifier = Modifier
            .weight(1.45f)
            .fillMaxHeight()
            .testTag("emoji_search_back"),
        )
        SearchMiniKey(
          label = "space",
          isSpecial = false,
          theme = theme,
          fontSizeSp = 13f * modScale,
          transparency = transparency,
          onClick = {
            onKeyFeedback()
            if (currentQuery.isNotEmpty() && !currentQuery.endsWith(" ")) {
              onQueryChange("$currentQuery ")
            }
          },
          modifier = Modifier
            .weight(4.8f)
            .fillMaxHeight(),
        )
        SearchMiniKey(
          label = "Done",
          isSpecial = true,
          theme = theme,
          fontSizeSp = functionFontSp,
          transparency = transparency,
          onClick = onExitSearch,
          modifier = Modifier
            .weight(1.45f)
            .fillMaxHeight()
            .testTag("emoji_search_done"),
        )
      }
    }
  }
}

@Composable
private fun SearchMiniKey(
  label: String,
  isSpecial: Boolean,
  theme: KeyboardThemeSpec,
  fontSizeSp: Float,
  transparency: Float,
  isHighlighted: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  Box(
    modifier = modifier.clickable(
      interactionSource = interaction,
      indication = null,
      onClick = onClick,
    ),
  ) {
    AppleKeycap(
      label = label,
      isSpecial = isSpecial,
      isPressed = pressed,
      isHighlighted = isHighlighted,
      theme = theme,
      fontSizeSp = fontSizeSp,
      transparency = transparency,
      modifier = Modifier.fillMaxSize(),
    )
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
  ) {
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
        modifier = Modifier.size(iconSize),
      )
    }
  }
}
