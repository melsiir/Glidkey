// Feature: Offline contextual emoji prediction engine for the keyboard suggestion bar.
package com.example.keyboard.engine

import java.util.Locale

/**
 * Computes fast, offline contextual emoji suggestions for the active word or just-completed word
 * using curated expressive mappings across supported languages plus lazy indexing of the
 * device's [SystemEmojiCatalog].
 */
object ContextualEmojiSuggester {

  private val curatedConcepts: Map<String, List<String>> = mapOf(
    // Greetings & Politeness
    "hi" to listOf("👋"),
    "hello" to listOf("👋", "😊"),
    "hey" to listOf("👋"),
    "welcome" to listOf("🤗", "👋"),
    "bye" to listOf("👋"),
    "goodbye" to listOf("👋"),
    "thanks" to listOf("🙏", "😊"),
    "thank" to listOf("🙏"),
    "thx" to listOf("🙏"),
    "please" to listOf("🙏", "🥺"),
    "pls" to listOf("🙏"),
    "sorry" to listOf("😔", "🙏"),
    "congrats" to listOf("🎉", "👏"),
    "congratulations" to listOf("🎉", "🥳"),
    "bravo" to listOf("👏"),
    "cheers" to listOf("🥂"),

    // Reactions & Agreement
    "ok" to listOf("👌", "👍"),
    "okay" to listOf("👌", "👍"),
    "yes" to listOf("👍"),
    "yep" to listOf("👍"),
    "yeah" to listOf("👍"),
    "nice" to listOf("👍", "😊"),
    "great" to listOf("👍", "🎉"),
    "good" to listOf("👍", "😊"),
    "awesome" to listOf("🤩", "🔥"),
    "amazing" to listOf("🤩", "✨"),
    "cool" to listOf("😎", "👌"),
    "wow" to listOf("😮", "🤩"),
    "omg" to listOf("😱", "🤯"),
    "no" to listOf("🙅", "👎"),
    "nope" to listOf("🙅"),
    "bad" to listOf("👎", "😕"),

    // Emotions & Expressions
    "happy" to listOf("😊", "😄"),
    "glad" to listOf("😊"),
    "joy" to listOf("😄", "✨"),
    "smile" to listOf("😊", "😁"),
    "laugh" to listOf("😂", "🤣"),
    "lol" to listOf("😂", "🤣"),
    "lmao" to listOf("😂", "🤣"),
    "haha" to listOf("😂", "😄"),
    "funny" to listOf("😂", "🤣"),
    "love" to listOf("❤️", "😍"),
    "heart" to listOf("❤️"),
    "adore" to listOf("🥰", "❤️"),
    "cute" to listOf("🥰", "🥺"),
    "kiss" to listOf("😘", "💋"),
    "hug" to listOf("🤗"),
    "miss" to listOf("🥺", "💭"),
    "sad" to listOf("😢", "😔"),
    "cry" to listOf("😭", "😢"),
    "tears" to listOf("😭"),
    "angry" to listOf("😡", "😤"),
    "mad" to listOf("😠", "😤"),
    "tired" to listOf("😴", "😩"),
    "sleep" to listOf("😴"),
    "sleepy" to listOf("🥱", "😴"),
    "think" to listOf("🤔"),
    "thinking" to listOf("🤔"),
    "hmm" to listOf("🤔"),
    "wink" to listOf("😉"),
    "sick" to listOf("🤒"),
    "hurts" to listOf("🤕"),
    "proud" to listOf("🥹", "👏"),
    "scared" to listOf("😨"),
    "shocked" to listOf("😱", "😮"),

    // Celebrations & Vibes
    "party" to listOf("🥳", "🎉"),
    "celebrate" to listOf("🎉", "🥳"),
    "birthday" to listOf("🎂", "🥳"),
    "bday" to listOf("🎂", "🎉"),
    "cake" to listOf("🎂", "🍰"),
    "gift" to listOf("🎁"),
    "present" to listOf("🎁"),
    "fire" to listOf("🔥"),
    "lit" to listOf("🔥"),
    "hot" to listOf("🔥", "🥵"),
    "cold" to listOf("🥶", "❄️"),
    "sparkle" to listOf("✨"),
    "shine" to listOf("✨"),
    "magic" to listOf("✨", "🪄"),
    "star" to listOf("⭐", "🌟"),
    "win" to listOf("🏆", "🎉"),
    "winner" to listOf("🏆"),
    "crown" to listOf("👑"),
    "king" to listOf("👑"),
    "queen" to listOf("👑"),
    "hundred" to listOf("💯"),
    "perfect" to listOf("💯", "👌"),

    // Time, Weather & Nature
    "morning" to listOf("☀️", "🌅"),
    "night" to listOf("🌙", "✨"),
    "sun" to listOf("☀️"),
    "sunny" to listOf("☀️", "😎"),
    "moon" to listOf("🌙"),
    "rain" to listOf("🌧️", "☔"),
    "snow" to listOf("❄️", "☃️"),
    "storm" to listOf("⛈️", "⚡"),
    "lightning" to listOf("⚡"),
    "rainbow" to listOf("🌈"),
    "flower" to listOf("🌸", "🌺"),
    "rose" to listOf("🌹"),
    "tree" to listOf("🌳"),
    "earth" to listOf("🌍"),
    "world" to listOf("🌍"),
    "beach" to listOf("🏖️", "🌊"),
    "ocean" to listOf("🌊"),

    // Animals
    "dog" to listOf("🐶"),
    "puppy" to listOf("🐶"),
    "cat" to listOf("🐱"),
    "kitty" to listOf("🐱"),
    "bird" to listOf("🐦"),
    "bear" to listOf("🐻"),
    "lion" to listOf("🦁"),
    "butterfly" to listOf("🦋"),

    // Food & Drink
    "coffee" to listOf("☕"),
    "espresso" to listOf("☕"),
    "latte" to listOf("☕"),
    "tea" to listOf("🍵"),
    "water" to listOf("💧"),
    "beer" to listOf("🍺"),
    "wine" to listOf("🍷"),
    "pizza" to listOf("🍕"),
    "burger" to listOf("🍔"),
    "fries" to listOf("🍟"),
    "taco" to listOf("🌮"),
    "sushi" to listOf("🍣"),
    "pasta" to listOf("🍝"),
    "salad" to listOf("🥗"),
    "apple" to listOf("🍎"),
    "banana" to listOf("🍌"),
    "strawberry" to listOf("🍓"),
    "chocolate" to listOf("🍫"),
    "cookie" to listOf("🍪"),
    "donut" to listOf("🍩"),
    "hungry" to listOf("😋", "🍽️"),
    "food" to listOf("🍽️", "😋"),
    "dinner" to listOf("🍽️"),
    "lunch" to listOf("🥪", "🍽️"),
    "breakfast" to listOf("🥞", "☕"),
    "yummy" to listOf("😋"),

    // Work, Tech, Travel & Sports
    "work" to listOf("💻", "💼"),
    "laptop" to listOf("💻"),
    "computer" to listOf("💻"),
    "phone" to listOf("📱"),
    "call" to listOf("📞", "📱"),
    "mail" to listOf("📧"),
    "email" to listOf("📧"),
    "book" to listOf("📚"),
    "study" to listOf("📚"),
    "money" to listOf("💰", "💸"),
    "cash" to listOf("💵", "💰"),
    "time" to listOf("⏰"),
    "home" to listOf("🏠"),
    "house" to listOf("🏠"),
    "car" to listOf("🚗"),
    "drive" to listOf("🚗"),
    "plane" to listOf("✈️"),
    "flight" to listOf("✈️"),
    "travel" to listOf("✈️", "🧳"),
    "music" to listOf("🎵", "🎶"),
    "song" to listOf("🎶"),
    "dance" to listOf("💃", "🕺"),
    "camera" to listOf("📸"),
    "photo" to listOf("📸"),
    "gym" to listOf("💪", "🏋️"),
    "strong" to listOf("💪"),
    "workout" to listOf("💪"),
    "soccer" to listOf("⚽"),
    "football" to listOf("⚽"),
    "basketball" to listOf("🏀"),
    "game" to listOf("🎮"),
    "gaming" to listOf("🎮"),
    "idea" to listOf("💡"),
    "check" to listOf("✅"),
    "done" to listOf("✅"),

    // Arabic expressive words
    "حب" to listOf("❤️", "😍"),
    "احب" to listOf("❤️", "😍"),
    "احبك" to listOf("❤️", "🥰"),
    "أحبك" to listOf("❤️", "🥰"),
    "قلب" to listOf("❤️"),
    "سعيد" to listOf("😊", "😄"),
    "فرح" to listOf("😄", "🎉"),
    "مبسوط" to listOf("😊"),
    "ضحك" to listOf("😂", "🤣"),
    "ههه" to listOf("😂"),
    "حزين" to listOf("😢", "😔"),
    "زعلان" to listOf("😔", "🥺"),
    "شكرا" to listOf("🙏", "🌹"),
    "شكراً" to listOf("🙏", "🌹"),
    "يسلمو" to listOf("🙏", "❤️"),
    "مرحبا" to listOf("👋", "😊"),
    "سلام" to listOf("👋", "✌️"),
    "هلا" to listOf("👋", "😊"),
    "اهلا" to listOf("👋", "🤗"),
    "أهلا" to listOf("👋", "🤗"),
    "صباح" to listOf("☀️", "🌅"),
    "مساء" to listOf("🌙", "✨"),
    "شمس" to listOf("☀️"),
    "قمر" to listOf("🌙"),
    "مطر" to listOf("🌧️", "☔"),
    "قهوة" to listOf("☕"),
    "شاي" to listOf("🍵"),
    "مبروك" to listOf("🥳", "🎉"),
    "عيد" to listOf("🎉", "🥳"),
    "ميلاد" to listOf("🎂", "🎈"),
    "نار" to listOf("🔥"),
    "روعة" to listOf("🔥", "🤩"),
    "جميل" to listOf("✨", "😍"),
    "ممتاز" to listOf("👍", "💯"),
    "تمام" to listOf("👌", "👍"),
    "ورد" to listOf("🌹", "🌸"),
    "بيت" to listOf("🏠"),
    "سيارة" to listOf("🚗"),
    "سفر" to listOf("✈️"),
    "عمل" to listOf("💼", "💻"),
    "شغل" to listOf("💻"),
    "فلوس" to listOf("💰"),
    "بيتزا" to listOf("🍕"),
    "أكل" to listOf("🍽️", "😋"),
    "اكل" to listOf("🍽️", "😋"),

    // French / Spanish / German high-frequency expressive words
    "amour" to listOf("❤️", "😍"),
    "amor" to listOf("❤️", "😍"),
    "liebe" to listOf("❤️", "😍"),
    "merci" to listOf("🙏", "😊"),
    "gracias" to listOf("🙏", "😊"),
    "danke" to listOf("🙏", "😊"),
    "bonjour" to listOf("👋", "☀️"),
    "hola" to listOf("👋", "😊"),
    "hallo" to listOf("👋", "😊"),
    "café" to listOf("☕"),
    "kaffee" to listOf("☕"),
    "soleil" to listOf("☀️"),
    "sol" to listOf("☀️"),
    "sonne" to listOf("☀️"),
    "anniversaire" to listOf("🎂", "🥳"),
    "cumpleaños" to listOf("🎂", "🥳"),
    "geburtstag" to listOf("🎂", "🥳"),
    "fuego" to listOf("🔥"),
    "feu" to listOf("🔥"),
    "feuer" to listOf("🔥"),
    "fiesta" to listOf("🥳", "🎉"),
    "fête" to listOf("🥳", "🎉"),
  )

  private val ignoredStopWords = setOf(
    "the", "and", "for", "that", "this", "with", "you", "are", "was", "have", "from",
    "not", "but", "what", "all", "were", "when", "can", "said", "there", "use", "an",
    "each", "which", "she", "how", "their", "will", "other", "about", "out", "many",
    "then", "them", "these", "some", "her", "would", "make", "like", "him", "into",
    "has", "more", "two", "way", "could", "my", "than", "first", "been", "who",
    "its", "did", "get", "see", "now", "way", "may", "part", "one", "key", "type",
  )

  @Volatile
  private var indexedEntryCount: Int = -1

  @Volatile
  private var dynamicWordIndex: Map<String, List<String>> = emptyMap()

  /** Drops the derived emoji keyword index so memory can be reclaimed under pressure. */
  fun clearDynamicIndex() {
    indexedEntryCount = -1
    dynamicWordIndex = emptyMap()
  }

  private fun catalogIndex(snapshot: EmojiCatalogSnapshot): Map<String, List<String>> {
    if (!snapshot.isLoaded || snapshot.allEntries.isEmpty()) return emptyMap()
    val count = snapshot.allEntries.size
    if (indexedEntryCount == count && dynamicWordIndex.isNotEmpty()) {
      return dynamicWordIndex
    }
    val built = HashMap<String, MutableList<String>>(count * 2)
    for (entry in snapshot.allEntries) {
      if (entry.category == EmojiCategory.FLAGS) continue
      val words = entry.searchText.split(' ')
      for (w in words) {
        if (w.length < 3 || w in ignoredStopWords) continue
        val list = built.getOrPut(w) { ArrayList(2) }
        if (list.size < 2 && entry.emoji !in list) {
          list.add(entry.emoji)
        }
      }
    }
    dynamicWordIndex = built
    indexedEntryCount = count
    return built
  }

  /**
   * Returns up to [maxResults] contextual emoji suggestions relevant to the active typing
   * token, completed previous word, or top word prediction when word length meets [minWordLength] (at least 3).
   */
  fun suggest(
    activeToken: String,
    previousWord: String? = null,
    topWordSuggestion: String? = null,
    recentEmojis: List<String> = emptyList(),
    catalogSnapshot: EmojiCatalogSnapshot = SystemEmojiCatalog.snapshot.value,
    maxResults: Int = 2,
    minWordLength: Int = 3,
  ): List<String> {
    if (maxResults <= 0) return emptyList()
    val effectiveMinChars = minWordLength.coerceAtLeast(3)

    val cleanToken = activeToken.trim().lowercase(Locale.ROOT)
    val cleanPrev = previousWord?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val cleanTop = topWordSuggestion?.trim()?.lowercase(Locale.ROOT).orEmpty()

    val candidates = LinkedHashSet<String>()

    fun addForExact(word: String) {
      if (word.length < effectiveMinChars || word in ignoredStopWords) return
      curatedConcepts[word]?.let { candidates.addAll(it) }
      if (candidates.isEmpty()) {
        catalogIndex(catalogSnapshot)[word]?.let { candidates.addAll(it) }
      }
    }

    if (cleanToken.isNotEmpty()) {
      if (cleanToken.length < effectiveMinChars) return emptyList()

      // 1. Exact match on active token being typed
      addForExact(cleanToken)

      // 2. Exact match on top predicted completion
      if (cleanTop.isNotEmpty() && cleanTop.startsWith(cleanToken)) {
        addForExact(cleanTop)
      }

      // 3. Curated prefix match once minimum character length is reached
      if (candidates.isEmpty()) {
        for ((concept, emojis) in curatedConcepts) {
          if (concept.startsWith(cleanToken)) {
            candidates.addAll(emojis)
            if (candidates.size >= maxResults) break
          }
        }
      }
    } else if (cleanPrev.length >= effectiveMinChars) {
      // Right after tapping space or committing a gesture word, keep contextual emoji ready
      addForExact(cleanPrev)
    }

    if (candidates.isEmpty()) return emptyList()

    // Gently prioritize any matching emoji that the user recently picked
    val ordered =
      if (recentEmojis.isEmpty()) {
        candidates.toList()
      } else {
        candidates.sortedBy { emoji ->
          val recentIdx = recentEmojis.indexOf(emoji)
          if (recentIdx >= 0) recentIdx else Int.MAX_VALUE
        }
      }
    return ordered.take(maxResults)
  }
}
