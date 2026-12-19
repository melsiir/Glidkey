package com.example.keyboard.engine

import android.graphics.Paint
import android.icu.lang.UCharacter
import android.icu.lang.UProperty
import android.icu.text.UnicodeSet
import android.os.Build
import androidx.core.graphics.PaintCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

enum class EmojiCategory(
  val id: String,
  val label: String,
) {
  RECENT("recent", "Recent"),
  SMILEYS("smileys", "Smileys"),
  PEOPLE("people", "People"),
  NATURE("nature", "Nature"),
  FOOD("food", "Food"),
  TRAVEL("travel", "Travel"),
  ACTIVITY("activity", "Activity"),
  OBJECTS("objects", "Objects"),
  SYMBOLS("symbols", "Symbols"),
  FLAGS("flags", "Flags"),
}

data class EmojiEntry(
  val emoji: String,
  val searchText: String,
  val category: EmojiCategory,
  val supportsSkinTone: Boolean = false,
  val searchWords: List<String> = emptyList(),
)

data class EmojiCatalogSnapshot(
  val isLoaded: Boolean = false,
  val allEntries: List<EmojiEntry> = emptyList(),
  val byCategory: Map<EmojiCategory, List<EmojiEntry>> = emptyMap(),
  val byEmoji: Map<String, EmojiEntry> = emptyMap(),
  val defaultSearchPreview: List<EmojiEntry> = emptyList(),
)

/**
 * Dynamically discovers every emoji rendered by the current Android system font via ICU
 * Unicode properties (`UnicodeSet`, `UCharacter`), `Locale.getISOCountries()`, and
 * `PaintCompat.hasGlyph`, with zero hardcoded emoji lists.
 */
object SystemEmojiCatalog {

  private const val VARIATION_SELECTOR_16 = '\uFE0F'
  private const val KEYCAP_COMBINING = '\u20E3'
  private const val ZWJ = '\u200D'
  private val SKIN_TONES = intArrayOf(0x1F3FB, 0x1F3FC, 0x1F3FD, 0x1F3FE, 0x1F3FF)

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val _snapshot = MutableStateFlow(EmojiCatalogSnapshot())
  val snapshot: StateFlow<EmojiCatalogSnapshot> = _snapshot.asStateFlow()

  @Volatile
  private var loadStarted = false
  private var loadJob: kotlinx.coroutines.Job? = null

  fun ensureLoaded() {
    if (loadStarted && _snapshot.value.isLoaded) return
    synchronized(this) {
      if (loadStarted) return
      loadStarted = true
      loadJob = scope.launch {
        val built = buildCatalog()
        synchronized(this@SystemEmojiCatalog) {
          if (loadStarted) {
            _snapshot.value = built
          }
        }
      }
    }
  }

  /**
   * Releases the cached emoji catalog so memory can be reclaimed under pressure.
   * Opening the emoji panel later will transparently reload it in the background.
   */
  fun clearCache() {
    synchronized(this) {
      loadStarted = false
      loadJob?.cancel()
      loadJob = null
      _snapshot.value = EmojiCatalogSnapshot()
    }
  }

  /**
   * Synchronous accessor useful for unit tests and immediate search queries.
   */
  fun getOrBuildBlocking(): EmojiCatalogSnapshot {
    val current = _snapshot.value
    if (current.isLoaded) return current
    return synchronized(this) {
      val again = _snapshot.value
      if (again.isLoaded) again
      else buildCatalog().also {
        loadStarted = true
        _snapshot.value = it
      }
    }
  }

  fun search(query: String, snapshot: EmojiCatalogSnapshot = _snapshot.value): List<EmojiEntry> {
    val clean = query.trim().lowercase(Locale.ROOT)
    if (clean.isEmpty()) return emptyList()
    val queryTokens = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (queryTokens.isEmpty()) return emptyList()

    val exactWordMatches = ArrayList<EmojiEntry>()
    val prefixMatches = ArrayList<EmojiEntry>()
    val substringMatches = ArrayList<EmojiEntry>()

    val firstQuery = queryTokens.first()
    for (entry in snapshot.allEntries) {
      val text = entry.searchText
      val allTokensPresent = queryTokens.all { token -> text.contains(token) }
      if (!allTokensPresent) continue

      val words = entry.searchWords.ifEmpty { text.split(' ') }
      when {
        words.any { it == firstQuery } -> exactWordMatches.add(entry)
        words.any { it.startsWith(firstQuery) } -> prefixMatches.add(entry)
        else -> substringMatches.add(entry)
      }
    }
    return exactWordMatches + prefixMatches + substringMatches
  }

  fun skinToneVariantsFor(baseEmoji: String): List<String> {
    if (baseEmoji.isEmpty()) return emptyList()
    val firstCp = Character.codePointAt(baseEmoji, 0)
    val charLen = Character.charCount(firstCp)
    val rest = baseEmoji.substring(charLen)
    val paint = createTestPaint()
    val out = ArrayList<String>(6)
    out.add(baseEmoji)
    for (tone in SKIN_TONES) {
      val modified = buildString {
        appendCodePoint(firstCp)
        appendCodePoint(tone)
        if (rest.isNotEmpty() && rest[0] != VARIATION_SELECTOR_16) {
          append(rest)
        } else if (rest.length > 1) {
          append(rest.substring(1))
        }
      }
      if (canRenderGlyph(paint, modified)) {
        out.add(modified)
      }
    }
    return out
  }

  private data class MutableCandidate(
    var preferredEmoji: String,
    val extraKeywords: LinkedHashSet<String> = LinkedHashSet(),
    var forceCategory: EmojiCategory? = null,
    var sortCountryName: String? = null,
  )

  private fun buildCatalog(): EmojiCatalogSnapshot {
    val paint = createTestPaint()
    val candidates = LinkedHashMap<String, MutableCandidate>(4096)

    fun upsertCandidate(
      rawEmoji: String,
      extraKeywords: String = "",
      forceCategory: EmojiCategory? = null,
      sortCountryName: String? = null,
    ) {
      if (rawEmoji.isEmpty()) return
      val normKey = rawEmoji.replace(VARIATION_SELECTOR_16.toString(), "")
      val existing = candidates[normKey]
      if (existing != null) {
        if (extraKeywords.isNotBlank()) {
          existing.extraKeywords.add(extraKeywords)
        }
        if (forceCategory != null) {
          existing.forceCategory = forceCategory
        }
        if (sortCountryName != null) {
          existing.sortCountryName = sortCountryName
        }
        // Prefer presentation form with VS16 / keycap combiner if newly supplied and renderable
        if (rawEmoji.length > existing.preferredEmoji.length && canRenderGlyph(paint, rawEmoji)) {
          existing.preferredEmoji = rawEmoji
        }
        return
      }
      if (!canRenderGlyph(paint, rawEmoji)) return
      candidates[normKey] = MutableCandidate(
        preferredEmoji = rawEmoji,
        extraKeywords = LinkedHashSet<String>().apply {
          if (extraKeywords.isNotBlank()) add(extraKeywords)
        },
        forceCategory = forceCategory,
        sortCountryName = sortCountryName,
      )
    }

    // 1. Discover RGI (single + ZWJ + sequence) emojis supported by Android ICU
    val discoveredPatterns = discoverIcuEmojiStrings(paint)
    for (item in discoveredPatterns) {
      upsertCandidate(item)
    }

    // 2. Discover keycap emojis dynamically (0..9, *, # + FE0F + 20E3) and merge keywords
    for (ch in listOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '#')) {
      val keycap = "$ch$VARIATION_SELECTOR_16$KEYCAP_COMBINING"
      val label =
        when (ch) {
          '*' -> "keycap asterisk star"
          '#' -> "keycap number sign hash pound"
          else -> "keycap digit number $ch"
        }
      upsertCandidate(keycap, extraKeywords = label, forceCategory = EmojiCategory.SYMBOLS)
    }

    // 3. Discover all ISO country flags dynamically from java.util.Locale and merge country names
    // even when UnicodeSet("[:RGI_Emoji:]") already discovered the flag codepoints.
    val isoCountries = Locale.getISOCountries()
    val defaultLocale = Locale.getDefault()
    for (iso in isoCountries) {
      if (iso.length != 2) continue
      val c0 = iso[0].uppercaseChar()
      val c1 = iso[1].uppercaseChar()
      if (c0 !in 'A'..'Z' || c1 !in 'A'..'Z') continue
      val flag = buildString {
        appendCodePoint(0x1F1E6 + (c0 - 'A'))
        appendCodePoint(0x1F1E6 + (c1 - 'A'))
      }
      val locale = Locale("", iso)
      val enName = locale.getDisplayCountry(Locale.ENGLISH)
      val localName = locale.getDisplayCountry(defaultLocale)
      upsertCandidate(
        rawEmoji = flag,
        extraKeywords = "flag country $enName $localName $iso",
        forceCategory = EmojiCategory.FLAGS,
        sortCountryName = enName,
      )
    }

    // Build finalized entries
    val builtEntries = ArrayList<EmojiEntry>(candidates.size)
    val sortMetadata = HashMap<String, String?>(candidates.size)
    for (candidate in candidates.values) {
      val rawEmoji = candidate.preferredEmoji
      val mergedExtra = candidate.extraKeywords.joinToString(" ")
      val category = candidate.forceCategory ?: classifyEmoji(rawEmoji, mergedExtra)
      val searchText = buildSearchText(rawEmoji, mergedExtra, category)
      val baseCp = Character.codePointAt(rawEmoji, 0)
      val hasSkinTone = !rawEmoji.contains(ZWJ) && isSkinToneBase(baseCp)
      builtEntries.add(
        EmojiEntry(
          emoji = rawEmoji,
          searchText = searchText,
          category = category,
          supportsSkinTone = hasSkinTone,
          searchWords = searchText.split(' ').filter { it.isNotEmpty() },
        )
      )
      sortMetadata[rawEmoji] = candidate.sortCountryName
    }

    // Group and sort each category into canonical iOS/Gboard order
    val byCategory = HashMap<EmojiCategory, List<EmojiEntry>>()
    for (cat in EmojiCategory.entries) {
      if (cat == EmojiCategory.RECENT) continue
      val catEntries = builtEntries.filter { it.category == cat }
      byCategory[cat] = sortCategoryEntries(cat, catEntries, sortMetadata)
    }

    val orderedAll =
      listOf(
        EmojiCategory.SMILEYS,
        EmojiCategory.PEOPLE,
        EmojiCategory.NATURE,
        EmojiCategory.FOOD,
        EmojiCategory.ACTIVITY,
        EmojiCategory.TRAVEL,
        EmojiCategory.OBJECTS,
        EmojiCategory.SYMBOLS,
        EmojiCategory.FLAGS,
      ).flatMap { byCategory[it].orEmpty() }

    val byEmoji = HashMap<String, EmojiEntry>(orderedAll.size)
    for (entry in orderedAll) {
      byEmoji[entry.emoji] = entry
    }

    return EmojiCatalogSnapshot(
      isLoaded = true,
      allEntries = orderedAll,
      byCategory = byCategory,
      byEmoji = byEmoji,
      defaultSearchPreview = byCategory[EmojiCategory.SMILEYS].orEmpty().take(30),
    )
  }

  private fun sortCategoryEntries(
    category: EmojiCategory,
    entries: List<EmojiEntry>,
    countryNames: Map<String, String?>,
  ): List<EmojiEntry> {
    if (category == EmojiCategory.FLAGS) {
      return entries.sortedWith(
        compareBy<EmojiEntry>(
          { if (Character.codePointAt(it.emoji, 0) in 0x1F1E6..0x1F1FF) 1 else 0 },
          { countryNames[it.emoji]?.lowercase(Locale.ROOT) ?: it.emoji },
        )
      )
    }
    return entries.sortedWith(
      compareBy<EmojiEntry>(
        { categorySubgroupRank(category, it) },
        {
          val cp = Character.codePointAt(it.emoji, 0)
          // Keep BMP symbols/faces after primary 0x1Fxxx emoji block unless boosted by subgroup rank
          if (cp < 0x1F000) 1 else 0
        },
        { Character.codePointAt(it.emoji, 0) },
        { it.emoji.length },
        { it.emoji },
      )
    )
  }

  private fun categorySubgroupRank(category: EmojiCategory, entry: EmojiEntry): Int {
    val emoji = entry.emoji
    val cp = Character.codePointAt(emoji, 0)
    val text = entry.searchText
    return when (category) {
      EmojiCategory.SMILEYS -> {
        when {
          // Tier 0: Joyful / Smiling / Grinning yellow faces first (😀 😃 😄 😁 😆 😅 😂 🤣 ...)
          cp in 0x1F600..0x1F60F || cp == 0x1F970 || cp == 0x1F929 ||
            cp in 0x1F617..0x1F61A || cp == 0x1F642 || cp == 0x1F643 ||
            cp == 0x1FAE0 || cp == 0x1F923 -> 0
          // Tier 1: Remaining yellow expressive faces (playful, neutral, sleepy, worried, angry)
          (cp in 0x1F610..0x1F637 || cp in 0x1F641..0x1F644 ||
            cp in 0x1F910..0x1F915 || cp in 0x1F917..0x1F928 || cp in 0x1F92A..0x1F92F ||
            cp in 0x1F971..0x1F97A || cp in 0x1FAE1..0x1FAE9 || cp == 0x263A || cp == 0x2639) &&
            !text.contains("cat") && !text.contains("monkey") -> 1
          // Tier 2: Cat faces & Monkey faces
          cp in 0x1F638..0x1F640 || cp in 0x1F648..0x1F64A -> 2
          // Tier 3: Playful characters (poop, clown, ogre, goblin, ghost, alien, robot, skulls)
          cp in 0x1F479..0x1F480 || cp == 0x1F4A9 || cp == 0x1F916 ||
            cp == 0x1F921 || cp == 0x2620 -> 3
          // Tier 4: Kiss mark, love letters & hearts
          else -> 4
        }
      }
      EmojiCategory.PEOPLE -> {
        when {
          // Hand gestures first (👋 🤝 👍 👎 👏 🙏)
          cp in 0x1F44A..0x1F450 || cp in 0x1F590..0x1F596 ||
            cp in 0x1F918..0x1F91F || cp in 0x1FAF0..0x1FAF8 ||
            cp in 0x270A..0x270D || cp == 0x261D -> 0
          // People & gestures
          cp in 0x1F466..0x1F487 || cp in 0x1F645..0x1F64F ||
            cp in 0x1F930..0x1F93E || cp in 0x1F9D1..0x1F9DD -> 1
          // Body parts
          else -> 2
        }
      }
      EmojiCategory.NATURE -> {
        when {
          // Animals before plants and weather
          cp in 0x1F400..0x1F43F || cp in 0x1F980..0x1F9AE -> 0
          cp in 0x1F330..0x1F343 || cp in 0x1FAB0..0x1FABF -> 1
          else -> 2
        }
      }
      EmojiCategory.SYMBOLS -> {
        when {
          // Keycaps grouped together cleanly, checkmarks/warning symbols next, math/arrows/misc
          emoji.contains(KEYCAP_COMBINING) -> 2
          cp in 0x2700..0x27BF || cp in 0x26A0..0x26FF -> 0
          else -> 1
        }
      }
      else -> 0
    }
  }

  private fun discoverIcuEmojiStrings(paint: Paint?): List<String> {
    val result = LinkedHashSet<String>(3000)

    // Pass A: RGI_Emoji set (Android 14+ / newer ICU includes all ZWJ sequences cleanly)
    runCatching {
      val rgiSet = UnicodeSet("[:RGI_Emoji:]")
      if (!rgiSet.isEmpty) {
        val iter = rgiSet.iterator()
        while (iter.hasNext()) {
          val raw = iter.next()
          if (shouldKeepIcuString(raw)) {
            val normalized = normalizeSingleEmojiIfNeeded(raw, paint)
            result.add(normalized)
          }
        }
      }
    }

    // Pass B: Single codepoints with Emoji_Presentation & Emoji property
    runCatching {
      val presSet = UnicodeSet("[:Emoji_Presentation:]")
      if (!presSet.isEmpty) {
        val iter = presSet.iterator()
        while (iter.hasNext()) {
          val raw = iter.next()
          if (shouldKeepIcuString(raw)) {
            result.add(raw)
          }
        }
      }
    }

    runCatching {
      val emojiSet = UnicodeSet("[:Emoji:]")
      if (!emojiSet.isEmpty) {
        val iter = emojiSet.iterator()
        while (iter.hasNext()) {
          val raw = iter.next()
          if (shouldKeepIcuString(raw)) {
            val cp = Character.codePointAt(raw, 0)
            if (raw.length == Character.charCount(cp)) {
              if (!isExcludedBaseCodePoint(cp)) {
                val normalized = normalizeSingleEmojiIfNeeded(raw, paint)
                result.add(normalized)
              }
            }
          }
        }
      }
    }

    // Pass C: Fallback Unicode block scan (covers older ICU builds or host JVM environments)
    if (result.size < 200) {
      val ranges = listOf(0x203C..0x3299, 0x1F000..0x1FAFF)
      for (range in ranges) {
        for (cp in range) {
          if (isExcludedBaseCodePoint(cp)) continue
          val defined =
            runCatching { UCharacter.isDefined(cp) }.getOrElse { Character.isDefined(cp) }
          if (!defined) continue
          val isEmojiProp =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              runCatching {
                UCharacter.hasBinaryProperty(cp, UProperty.EMOJI) ||
                  UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_PRESENTATION)
              }.getOrDefault(false)
            } else {
              val type = Character.getType(cp)
              type == Character.OTHER_SYMBOL.toInt()
            }
          if (!isEmojiProp) continue
          val str = String(Character.toChars(cp))
          result.add(normalizeSingleEmojiIfNeeded(str, paint))
        }
      }
    }

    return result.toList()
  }

  private fun shouldKeepIcuString(s: String): Boolean {
    if (s.isEmpty()) return false
    var i = 0
    while (i < s.length) {
      val cp = Character.codePointAt(s, i)
      // Exclude Fitzpatrick skin tone variants from primary grid (long-press handles skin tones)
      if (cp in 0x1F3FB..0x1F3FF) return false
      i += Character.charCount(cp)
    }
    val firstCp = Character.codePointAt(s, 0)
    if (s.length == Character.charCount(firstCp)) {
      if (isExcludedBaseCodePoint(firstCp)) return false
    }
    return true
  }

  private fun isExcludedBaseCodePoint(cp: Int): Boolean {
    return cp < 0x80 || // ASCII digits, *, #
      cp in 0x1F1E6..0x1F1FF || // Regional indicators alone (paired flags added via Locale)
      cp in 0x1F3FB..0x1F3FF || // Skin tone modifiers alone
      cp == 0x200D || // ZWJ
      cp == 0xFE0E ||
      cp == 0xFE0F ||
      cp == 0x20E3 ||
      cp in 0xE0020..0xE007F // Tag characters
  }

  private fun normalizeSingleEmojiIfNeeded(raw: String, paint: Paint?): String {
    if (raw.contains(VARIATION_SELECTOR_16) || raw.contains(ZWJ)) return raw
    val cp = Character.codePointAt(raw, 0)
    if (raw.length != Character.charCount(cp)) return raw
    val hasDefaultPres =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        runCatching { UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_PRESENTATION) }.getOrDefault(cp > 0xFFFF)
      } else {
        cp > 0xFFFF
      }
    if (hasDefaultPres) return raw
    val withVs16 = "$raw$VARIATION_SELECTOR_16"
    return if (canRenderGlyph(paint, withVs16)) withVs16 else raw
  }

  private fun isSkinToneBase(cp: Int): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      return runCatching { UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_MODIFIER_BASE) }
        .getOrDefault(false)
    }
    return cp in 0x1F466..0x1F487 || cp in 0x1F574..0x1F596 || cp in 0x1F645..0x1F64F ||
      cp in 0x1F918..0x1F93E
  }

  private fun buildSearchText(
    emoji: String,
    extraKeywords: String,
    category: EmojiCategory,
  ): String {
    val parts = LinkedHashSet<String>()
    parts.add(category.label.lowercase(Locale.ROOT))
    if (extraKeywords.isNotBlank()) {
      parts.add(normalizeKeywordText(extraKeywords))
    }

    var i = 0
    while (i < emoji.length) {
      val cp = Character.codePointAt(emoji, i)
      i += Character.charCount(cp)
      if (cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3) continue
      val icuName = runCatching { UCharacter.getName(cp) }.getOrNull()
      val jvmName = runCatching { Character.getName(cp) }.getOrNull()
      val name = icuName ?: jvmName
      if (!name.isNullOrBlank()) {
        val clean = normalizeKeywordText(name)
        parts.add(clean)
        // Add helpful everyday synonyms matching common search terms
        if (clean.contains("grinning") || clean.contains("smiling")) parts.add("happy smile laugh")
        if (clean.contains("tears of joy") || clean.contains("rolling on the floor")) parts.add("lol funny laugh crying")
        if (clean.contains("crying") || clean.contains("sobbing")) parts.add("sad cry")
        if (clean.contains("heart") && !clean.contains("suit")) parts.add("love")
        if (clean.contains("thumbs up")) parts.add("like yes good ok")
        if (clean.contains("pile of poo")) parts.add("poop")
        if (clean.contains("sunglasses")) parts.add("cool")
      }
      val alias = runCatching { UCharacter.getNameAlias(cp) }.getOrNull()
      if (!alias.isNullOrBlank()) {
        parts.add(normalizeKeywordText(alias))
      }
    }
    return parts.joinToString(" ")
  }

  private fun normalizeKeywordText(raw: String): String {
    return raw.lowercase(Locale.ROOT)
      .replace('-', ' ')
      .replace('_', ' ')
      .replace('.', ' ')
      .replace('\'', ' ')
      .replace('’', ' ')
  }

  private fun classifyEmoji(emoji: String, extraKeywords: String): EmojiCategory {
    val firstCp = Character.codePointAt(emoji, 0)
    if (firstCp in 0x1F1E6..0x1F1FF || emoji.startsWith("🏳") || emoji.startsWith("🏴") ||
      firstCp == 0x1F3C1 || firstCp == 0x1F6A9 || firstCp == 0x1F38C
    ) {
      return EmojiCategory.FLAGS
    }

    val name =
      (runCatching { UCharacter.getName(firstCp) }.getOrNull()
        ?: runCatching { Character.getName(firstCp) }.getOrNull()
        ?: extraKeywords).lowercase(Locale.ROOT)

    if (firstCp in 0x1F600..0x1F644 || firstCp in 0x1F910..0x1F92F ||
      firstCp in 0x1F970..0x1F97A || firstCp in 0x1FAE0..0x1FAE9 ||
      firstCp in 0x1F648..0x1F64A || firstCp in 0x1F493..0x1F49F ||
      firstCp in 0x1FA75..0x1FA77 || firstCp == 0x2764 || firstCp == 0x2763 ||
      firstCp == 0x1F90D || firstCp == 0x1F90E || firstCp == 0x1F9E1 ||
      firstCp == 0x1F5A4 || firstCp == 0x1F48B || firstCp == 0x1F48C ||
      firstCp == 0x263A || firstCp == 0x2639 || firstCp == 0x2620 ||
      firstCp == 0x1F4A9 || firstCp in 0x1F479..0x1F480 ||
      name.contains("face") || name.contains("smile") || name.contains("grin") ||
      name.contains("kiss") || name.contains("skull") || name.contains("ghost") ||
      name.contains("alien") || name.contains("robot") || name.contains("pile of poo")
    ) {
      if (!name.contains("clock") && !name.contains("watch") && !name.contains("suit") &&
        !name.contains("anatomical") && !name.contains("sun with face") &&
        !name.contains("moon") && !name.contains("wind face")
      ) {
        return EmojiCategory.SMILEYS
      }
    }

    if (isSkinToneBase(firstCp) || firstCp in 0x1F645..0x1F64F ||
      firstCp in 0x1F440..0x1F4AA || firstCp in 0x1F930..0x1F93E ||
      firstCp in 0x1FAF0..0x1FAF8 ||
      name.contains("hand") || name.contains("finger") || name.contains("person") ||
      name.contains("man") || name.contains("woman") || name.contains("family") ||
      name.contains("baby") || name.contains("eye") || name.contains("brain") ||
      name.contains("flexed") || name.contains("clapping") || name.contains("folded")
    ) {
      return EmojiCategory.PEOPLE
    }

    if (firstCp in 0x1F400..0x1F43F || firstCp in 0x1F330..0x1F343 ||
      firstCp in 0x1F980..0x1F9AF || firstCp in 0x1FAB0..0x1FABF ||
      name.contains("dog") || name.contains("cat") || name.contains("bird") ||
      name.contains("animal") || name.contains("fish") || name.contains("bug") ||
      name.contains("flower") || name.contains("tree") || name.contains("plant") ||
      name.contains("leaf") || name.contains("sun") || name.contains("moon") ||
      name.contains("cloud") || name.contains("rain") || name.contains("snow") ||
      (name.contains("star") && firstCp > 0x1F300) || name.contains("fire") ||
      name.contains("earth") || name.contains("volcano") || name.contains("wave")
    ) {
      return EmojiCategory.NATURE
    }

    if (firstCp in 0x1F344..0x1F37F || firstCp in 0x1F950..0x1F96F ||
      firstCp in 0x1F9C0..0x1F9CB || firstCp in 0x1FAD0..0x1FADB ||
      name.contains("food") || name.contains("fruit") || name.contains("pizza") ||
      name.contains("burger") || name.contains("cake") || name.contains("coffee") ||
      name.contains("tea") || name.contains("drink") || name.contains("cup") ||
      name.contains("bread") || name.contains("apple") || name.contains("meat")
    ) {
      return EmojiCategory.FOOD
    }

    if (firstCp in 0x1F680..0x1F6FF || firstCp in 0x1F3D4..0x1F3E6 ||
      name.contains("car") || name.contains("bus") || name.contains("train") ||
      name.contains("airplane") || name.contains("rocket") || name.contains("ship") ||
      name.contains("house") || name.contains("building") || name.contains("bridge") ||
      name.contains("mountain") || name.contains("beach") || name.contains("compass")
    ) {
      return EmojiCategory.TRAVEL
    }

    if (firstCp in 0x1F380..0x1F3CF || firstCp in 0x1F3A0..0x1F3CC ||
      name.contains("ball") || name.contains("sport") || name.contains("trophy") ||
      name.contains("medal") || name.contains("music") || name.contains("game") ||
      name.contains("party") || name.contains("gift") || name.contains("balloon") ||
      name.contains("guitar") || name.contains("palette")
    ) {
      return EmojiCategory.ACTIVITY
    }

    if (firstCp in 0x1F450..0x1F4FF || firstCp in 0x1F500..0x1F5FF ||
      firstCp in 0x1FA70..0x1FACF ||
      name.contains("phone") || name.contains("computer") || name.contains("keyboard") ||
      name.contains("book") || name.contains("pen") || name.contains("lock") ||
      name.contains("key") || name.contains("clock") || name.contains("watch") ||
      name.contains("money") || name.contains("light") || name.contains("hammer") ||
      name.contains("scissors") || name.contains("camera") || name.contains("shirt")
    ) {
      return EmojiCategory.OBJECTS
    }

    return EmojiCategory.SYMBOLS
  }

  private fun createTestPaint(): Paint? {
    return runCatching {
      Paint().apply { textSize = 36f }.takeIf { PaintCompat.hasGlyph(it, "😀") }
    }.getOrNull()
  }

  private fun canRenderGlyph(paint: Paint?, emoji: String): Boolean {
    if (paint == null) return true
    return runCatching { PaintCompat.hasGlyph(paint, emoji) }.getOrDefault(true)
  }
}
