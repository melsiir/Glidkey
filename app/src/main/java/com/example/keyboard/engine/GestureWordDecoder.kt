package com.example.keyboard.engine

import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class KeyPoint(val x: Float, val y: Float)

data class KeyLayoutCoords(
  val centers: Map<Char, KeyPoint>,
  val keyWidth: Float,
  val keyHeight: Float,
) {
  companion object {
    /**
     * Normalized Apple QWERTY key centers in [0..1] x [0..1] across the 3 letter rows.
     */
    fun appleQwertyNormalized(): KeyLayoutCoords {
      val map = HashMap<Char, KeyPoint>(26)
      val row1 = "qwertyuiop"
      val row2 = "asdfghjkl"
      val row3 = "zxcvbnm"

      row1.forEachIndexed { idx, ch ->
        map[ch] = KeyPoint(x = (idx + 0.5f) * 0.10f, y = 0.1667f)
      }
      row2.forEachIndexed { idx, ch ->
        map[ch] = KeyPoint(x = (idx + 1.0f) * 0.10f, y = 0.5000f)
      }
      row3.forEachIndexed { idx, ch ->
        map[ch] = KeyPoint(x = (idx + 2.0f) * 0.10f, y = 0.8333f)
      }
      return KeyLayoutCoords(centers = map, keyWidth = 0.10f, keyHeight = 0.3333f)
    }
  }
}

class GestureWordDecoder(private val dictionary: WordDictionary) {

  private data class ScoredCandidate(val word: String, val score: Float)

  fun decodeGesture(
    rawPath: List<KeyPoint>,
    layout: KeyLayoutCoords,
    maxResults: Int = 3,
    capitalizeFirst: Boolean = false,
  ): List<String> {
    if (rawPath.size < 2 || layout.centers.isEmpty()) return emptyList()

    val keyW = layout.keyWidth.coerceAtLeast(1f / 100f)
    val userPathLen = polylineLength(rawPath)
    if (userPathLen < keyW * 0.45f) return emptyList()

    val firstPt = rawPath.first()
    val lastPt = rawPath.last()

    // Rank keys nearest to start and end points
    val startSorted =
      layout.centers.entries
        .map { (ch, pt) -> ch to dist(firstPt, pt) }
        .sortedBy { it.second }
    val endSorted =
      layout.centers.entries
        .map { (ch, pt) -> ch to dist(lastPt, pt) }
        .sortedBy { it.second }

    val startRadius = keyW * 2.15f
    val endRadius = keyW * 2.15f

    val validStartChars =
      startSorted
        .filter { it.second <= startRadius }
        .take(5)
        .map { it.first }
        .ifEmpty { startSorted.take(3).map { it.first } }

    val validEndChars =
      endSorted
        .filter { it.second <= endRadius }
        .take(5)
        .map { it.first }
        .ifEmpty { endSorted.take(3).map { it.first } }

    val candidates = dictionary.candidatesForEnds(validStartChars, validEndChars)
    if (candidates.isEmpty()) return emptyList()

    val resampledUser = resamplePath(rawPath, SAMPLE_COUNT)
    val normUser = normalizeShape(resampledUser)
    val userLenInKeys = userPathLen / keyW

    val scored = ArrayList<ScoredCandidate>(candidates.size)

    for (entry in candidates) {
      val collapsed = entry.collapsed
      val idealPts = ArrayList<KeyPoint>(collapsed.length)
      var missingKey = false
      for (ch in collapsed) {
        val kp = layout.centers[ch]
        if (kp == null) {
          missingKey = true
          break
        }
        idealPts.add(kp)
      }
      if (missingKey || idealPts.isEmpty()) continue

      val idealResampled = resamplePath(idealPts, SAMPLE_COUNT)
      val normIdeal = normalizeShape(idealResampled)

      // 1. Spatial location cost along resampled curve
      var locSum = 0f
      var shapeSum = 0f
      for (i in 0 until SAMPLE_COUNT) {
        locSum += dist(resampledUser[i], idealResampled[i])
        shapeSum += dist(normUser[i], normIdeal[i])
      }
      val locationError = (locSum / SAMPLE_COUNT) / keyW
      val shapeError = shapeSum / SAMPLE_COUNT

      // 2. Start & end anchor distance
      val startCenter = idealPts.first()
      val endCenter = idealPts.last()
      val anchorError = (dist(firstPt, startCenter) + dist(lastPt, endCenter)) / keyW

      // 3. Subsequence / visit coverage: every intermediate letter should pass near user path
      var visitPenalty = 0f
      if (idealPts.size > 2) {
        var maxMiss = 0f
        var missSum = 0f
        for (idx in 1 until idealPts.lastIndex) {
          val kp = idealPts[idx]
          var minD = Float.MAX_VALUE
          for (u in resampledUser) {
            val d = dist(kp, u)
            if (d < minD) minD = d
          }
          val dKeys = minD / keyW
          missSum += dKeys
          if (dKeys > maxMiss) maxMiss = dKeys
        }
        val avgVisit = missSum / (idealPts.size - 2)
        visitPenalty = avgVisit + if (maxMiss > 1.45f) (maxMiss - 1.45f) * 1.9f else 0f
      }

      // 4. Path length consistency
      val idealLenInKeys = polylineLength(idealPts) / keyW
      val lengthDiff = kotlin.math.abs(userLenInKeys - idealLenInKeys)
      val lengthError = (lengthDiff / max(2.5f, idealLenInKeys))

      // 5. Frequency bias (more common word = lower cost)
      val freqCost = ln(entry.rank + 2f) * 0.16f

      val totalScore =
        0.58f * locationError +
          0.26f * shapeError +
          1.15f * anchorError +
          0.75f * visitPenalty +
          0.18f * lengthError +
          freqCost

      val formatted = formatCandidate(entry.word, capitalizeFirst)
      scored.add(ScoredCandidate(formatted, totalScore))
    }

    scored.sortBy { it.score }

    val result = ArrayList<String>(maxResults)
    val seen = HashSet<String>()
    for (item in scored) {
      if (seen.add(item.word.lowercase())) {
        result.add(item.word)
        if (result.size >= maxResults) break
      }
    }
    return result
  }

  fun predictForTapPrefix(
    prefix: String,
    previousWord: String? = null,
    layout: KeyLayoutCoords = KeyLayoutCoords.appleQwertyNormalized(),
    capitalizeFirst: Boolean = false,
    maxResults: Int = 3,
    language: KeyboardLanguage = KeyboardLanguage.ENGLISH,
  ): List<String> {
    if (prefix.isBlank()) {
      val prev = previousWord?.lowercase()?.trim()
      val bigrams =
        when (language) {
          KeyboardLanguage.ARABIC -> ARABIC_BIGRAMS[prev] ?: ARABIC_DEFAULT_WORDS
          KeyboardLanguage.FRENCH -> listOf("Bonjour", "Merci", "Oui")
          KeyboardLanguage.SPANISH -> listOf("Hola", "Gracias", "Bien")
          KeyboardLanguage.GERMAN -> listOf("Hallo", "Danke", "Gut")
          KeyboardLanguage.ENGLISH -> BIGRAM_SUGGESTIONS[prev] ?: DEFAULT_START_WORDS
        }
      return bigrams.take(maxResults).map { word ->
        if (language.hasShiftCase && capitalizeFirst && word.isNotEmpty() && word != "I") {
          word.replaceFirstChar { it.uppercaseChar() }
        } else {
          word
        }
      }
    }

    val cleanPrefix = prefix.lowercase()
    val isUpperPrefix = language.hasShiftCase && prefix.firstOrNull()?.isUpperCase() == true
    val isAllCaps = language.hasShiftCase && prefix.length > 1 && prefix.all { it.isUpperCase() }

    val scored = ArrayList<ScoredCandidate>(32)

    for (entry in dictionary.entries) {
      val w = entry.lower
      if (w == cleanPrefix) {
        scored.add(ScoredCandidate(entry.word, -5.0f + ln(entry.rank + 2f) * 0.1f))
        continue
      }
      if (w.startsWith(cleanPrefix) && w.length <= cleanPrefix.length + 7) {
        val lenPenalty = (w.length - cleanPrefix.length) * 0.28f
        val freqCost = ln(entry.rank + 2f) * 0.18f
        scored.add(ScoredCandidate(entry.word, lenPenalty + freqCost))
        continue
      }
      if (cleanPrefix.length >= 2 && kotlin.math.abs(w.length - cleanPrefix.length) <= 1) {
        val editCost = weightedEditDistance(cleanPrefix, w, layout)
        if (editCost <= 1.35f) {
          val freqCost = ln(entry.rank + 2f) * 0.14f
          scored.add(ScoredCandidate(entry.word, 0.7f + editCost * 1.4f + freqCost))
        }
      }
    }

    scored.sortBy { it.score }

    val results = ArrayList<String>(maxResults)
    val seen = HashSet<String>()

    for (item in scored) {
      val formatted =
        when {
          isAllCaps -> item.word.uppercase()
          isUpperPrefix || (language.hasShiftCase && capitalizeFirst) ->
            item.word.replaceFirstChar { it.uppercaseChar() }
          else -> item.word
        }
      if (seen.add(formatted.lowercase())) {
        results.add(formatted)
        if (results.size >= maxResults) break
      }
    }

    if (results.isEmpty()) {
      results.add(prefix)
    }
    return results
  }

  private fun formatCandidate(word: String, capitalizeFirst: Boolean): String {
    if (word == "I") return "I"
    return if (capitalizeFirst) word.replaceFirstChar { it.uppercaseChar() } else word
  }

  private fun weightedEditDistance(
    a: String,
    b: String,
    layout: KeyLayoutCoords,
  ): Float {
    if (a == b) return 0f
    // Check adjacent transposition (e.g. "teh" -> "the")
    if (a.length == b.length) {
      var diffCount = 0
      val diffIndices = IntArray(2)
      for (i in a.indices) {
        if (a[i] != b[i]) {
          if (diffCount < 2) diffIndices[diffCount] = i
          diffCount++
        }
      }
      if (diffCount == 2 &&
        diffIndices[1] == diffIndices[0] + 1 &&
        a[diffIndices[0]] == b[diffIndices[1]] &&
        a[diffIndices[1]] == b[diffIndices[0]]
      ) {
        return 0.65f
      }
      if (diffCount == 1) {
        val idx = diffIndices[0]
        val p1 = layout.centers[a[idx]]
        val p2 = layout.centers[b[idx]]
        if (p1 != null && p2 != null) {
          val keyDist = dist(p1, p2) / layout.keyWidth.coerceAtLeast(0.01f)
          return if (keyDist <= 1.6f) 0.55f + keyDist * 0.25f else 1.25f
        }
        return 1.1f
      }
      return 99f
    }

    // Check single insertion/deletion
    val longer = if (a.length > b.length) a else b
    val shorter = if (a.length > b.length) b else a
    if (longer.length - shorter.length != 1) return 99f

    var i = 0
    var j = 0
    var skipped = false
    while (i < longer.length && j < shorter.length) {
      if (longer[i] == shorter[j]) {
        i++
        j++
      } else if (!skipped) {
        skipped = true
        i++
      } else {
        return 99f
      }
    }
    return 0.85f
  }

  companion object {
    private const val SAMPLE_COUNT = 24

    private val DEFAULT_START_WORDS = listOf("I", "The", "Hello")

    private val BIGRAM_SUGGESTIONS =
      mapOf(
        "thank" to listOf("you", "goodness", "everyone"),
        "thanks" to listOf("for", "so", "again"),
        "good" to listOf("morning", "night", "idea"),
        "how" to listOf("are", "is", "about"),
        "i" to listOf("am", "love", "think"),
        "see" to listOf("you", "the", "what"),
        "have" to listOf("a", "to", "been"),
        "on" to listOf("my", "the", "time"),
        "let" to listOf("me", "us", "know"),
        "happy" to listOf("to", "birthday", "new"),
        "want" to listOf("to", "some", "more"),
        "need" to listOf("to", "help", "some"),
        "what" to listOf("is", "are", "do"),
        "hello" to listOf("world", "there", "friend"),
      )

    private val ARABIC_DEFAULT_WORDS = listOf("مرحبا", "السلام", "شكرا")

    private val ARABIC_BIGRAMS =
      mapOf(
        "السلام" to listOf("عليكم", "ورحمة", "و"),
        "صباح" to listOf("الخير", "النور", "سعيد"),
        "مساء" to listOf("الخير", "النور", "سعيد"),
        "كيف" to listOf("حالك", "الحال", "الأخبار"),
        "الحمد" to listOf("لله", "على", "دائما"),
        "شكرا" to listOf("جزيلا", "لك", "على"),
        "أهلا" to listOf("وسهلا", "بك", "مرحبا"),
        "إن" to listOf("شاء", "الله", "كان"),
        "شاء" to listOf("الله", "في", "العمل"),
        "لوحة" to listOf("المفاتيح", "رائعة", "سلسة"),
      )

    fun dist(a: KeyPoint, b: KeyPoint): Float = hypot(a.x - b.x, a.y - b.y)

    fun polylineLength(points: List<KeyPoint>): Float {
      var len = 0f
      for (i in 1 until points.size) {
        len += dist(points[i - 1], points[i])
      }
      return len
    }

    fun resamplePath(points: List<KeyPoint>, count: Int): List<KeyPoint> {
      if (points.isEmpty()) return emptyList()
      if (points.size == 1 || count <= 1) return List(count) { points.first() }

      val totalLen = polylineLength(points)
      if (totalLen <= 1e-5f) return List(count) { points.first() }

      val step = totalLen / (count - 1)
      val out = ArrayList<KeyPoint>(count)
      out.add(points.first())

      var accum = 0f
      var prev = points.first()
      var i = 1
      while (i < points.size && out.size < count) {
        val curr = points[i]
        val seg = dist(prev, curr)
        if (accum + seg >= step) {
          val t = if (seg > 1e-6f) (step - accum) / seg else 0f
          val nx = prev.x + t * (curr.x - prev.x)
          val ny = prev.y + t * (curr.y - prev.y)
          val newPt = KeyPoint(nx, ny)
          out.add(newPt)
          prev = newPt
          accum = 0f
        } else {
          accum += seg
          prev = curr
          i++
        }
      }
      while (out.size < count) {
        out.add(points.last())
      }
      return out
    }

    fun normalizeShape(points: List<KeyPoint>): List<KeyPoint> {
      if (points.isEmpty()) return emptyList()
      var cx = 0f
      var cy = 0f
      for (p in points) {
        cx += p.x
        cy += p.y
      }
      cx /= points.size
      cy /= points.size

      var sqSum = 0f
      for (p in points) {
        val dx = p.x - cx
        val dy = p.y - cy
        sqSum += dx * dx + dy * dy
      }
      val rms = sqrt(sqSum / points.size).coerceAtLeast(1e-4f)
      return points.map { KeyPoint((it.x - cx) / rms, (it.y - cy) / rms) }
    }
  }
}
