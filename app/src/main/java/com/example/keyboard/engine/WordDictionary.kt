package com.example.keyboard.engine

import android.content.Context
import com.example.R
import java.io.BufferedReader
import java.io.InputStreamReader

data class DictEntry(
  val word: String,
  val lower: String,
  val rank: Int,
  val collapsed: String,
)

class WordDictionary(words: List<String>) {

  val entries: List<DictEntry>
  private val wordMap: Map<String, DictEntry>
  private val byFirstAndLast: Map<Int, List<DictEntry>>

  init {
    val seen = HashSet<String>(words.size)
    val list = ArrayList<DictEntry>(words.size)
    val map = HashMap<String, DictEntry>(words.size)
    val buckets = HashMap<Int, MutableList<DictEntry>>()

    var rank = 0
    for (raw in words) {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) continue
      val lower = trimmed.lowercase()
      if (!lower.all { it in 'a'..'z' }) continue
      if (seen.add(lower)) {
        val entry =
          DictEntry(
            word = if (trimmed == "I") "I" else lower,
            lower = lower,
            rank = rank++,
            collapsed = collapseConsecutive(lower),
          )
        list.add(entry)
        map[lower] = entry
        if (lower.length >= 2) {
          val key = bucketKey(lower.first(), lower.last())
          buckets.getOrPut(key) { ArrayList() }.add(entry)
        }
      }
    }
    entries = list
    wordMap = map
    byFirstAndLast = buckets
  }

  fun candidatesForEnds(firstChars: List<Char>, lastChars: List<Char>): List<DictEntry> {
    val result = ArrayList<DictEntry>(96)
    for (f in firstChars) {
      for (l in lastChars) {
        val bucket = byFirstAndLast[bucketKey(f, l)]
        if (bucket != null) {
          result.addAll(bucket)
        }
      }
    }
    return result
  }

  fun contains(word: String): Boolean = wordMap.containsKey(word.lowercase())

  fun rankOf(word: String): Int = wordMap[word.lowercase()]?.rank ?: Int.MAX_VALUE

  companion object {
    private fun bucketKey(first: Char, last: Char): Int = ((first - 'a') shl 5) or (last - 'a')

    fun collapseConsecutive(word: String): String {
      if (word.length <= 1) return word
      val sb = StringBuilder(word.length)
      var prev = '\u0000'
      for (c in word) {
        if (c != prev) {
          sb.append(c)
          prev = c
        }
      }
      return sb.toString()
    }

    @Volatile private var cachedInstance: WordDictionary? = null

    fun getInstance(context: Context): WordDictionary {
      return cachedInstance
        ?: synchronized(this) {
          cachedInstance
            ?: run {
              val words = ArrayList<String>(2400)
              context.resources.openRawResource(R.raw.english_words).use { stream ->
                BufferedReader(InputStreamReader(stream)).useLines { lines ->
                  lines.forEach { line ->
                    val w = line.trim()
                    if (w.isNotEmpty()) words.add(w)
                  }
                }
              }
              WordDictionary(words).also { cachedInstance = it }
            }
        }
    }
  }
}
