package com.example.keyboard.engine

import android.content.Context
import com.example.R
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

enum class KeyboardLanguage(
  val code: String,
  val displayName: String,
  val nativeName: String,
  val isRtlText: Boolean,
  val hasShiftCase: Boolean,
  val shortBadge: String,
) {
  ENGLISH("en", "English", "English", isRtlText = false, hasShiftCase = true, shortBadge = "EN"),
  ARABIC("ar", "Arabic", "العربية", isRtlText = true, hasShiftCase = false, shortBadge = "ع"),
  FRENCH("fr", "French", "Français", isRtlText = false, hasShiftCase = true, shortBadge = "FR"),
  SPANISH("es", "Spanish", "Español", isRtlText = false, hasShiftCase = true, shortBadge = "ES"),
  GERMAN("de", "German", "Deutsch", isRtlText = false, hasShiftCase = true, shortBadge = "DE");

  companion object {
    fun fromCode(code: String): KeyboardLanguage =
      entries.firstOrNull { it.code == code } ?: ENGLISH
  }
}

data class DictEntry(
  val word: String,
  val lower: String,
  val rank: Int,
  val collapsed: String,
)

class WordDictionary(words: List<String>) {

  val entries: List<DictEntry>
  private val wordMap: Map<String, DictEntry>
  private val byFirstAndLast: Map<Long, List<DictEntry>>

  init {
    val seen = HashSet<String>(words.size)
    val list = ArrayList<DictEntry>(words.size)
    val map = HashMap<String, DictEntry>(words.size)
    val buckets = HashMap<Long, MutableList<DictEntry>>()

    var rank = 0
    for (raw in words) {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) continue
      val lower = trimmed.lowercase()
      if (!lower.all { it.isLetter() }) continue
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
    private fun bucketKey(first: Char, last: Char): Long =
      ((first.code.toLong()) shl 16) or (last.code.toLong() and 0xFFFFL)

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

    private val cachedByLang = ConcurrentHashMap<KeyboardLanguage, WordDictionary>()

    fun getInstance(context: Context, language: KeyboardLanguage = KeyboardLanguage.ENGLISH): WordDictionary {
      return cachedByLang.getOrPut(language) {
        when (language) {
          KeyboardLanguage.ENGLISH -> loadRawWords(context, R.raw.english_words)
          KeyboardLanguage.ARABIC -> loadRawWords(context, R.raw.arabic_words)
          KeyboardLanguage.FRENCH -> WordDictionary(FRENCH_CORE_WORDS)
          KeyboardLanguage.SPANISH -> WordDictionary(SPANISH_CORE_WORDS)
          KeyboardLanguage.GERMAN -> WordDictionary(GERMAN_CORE_WORDS)
        }
      }
    }

    /** Releases all cached dictionaries except [keepLanguage]. */
    fun evictExcept(keepLanguage: KeyboardLanguage) {
      cachedByLang.keys.removeAll { it != keepLanguage }
    }

    /** Releases all cached dictionaries under severe memory pressure. */
    fun clearCache() {
      cachedByLang.clear()
    }

    private fun loadRawWords(context: Context, resId: Int): WordDictionary {
      val words = ArrayList<String>(2400)
      context.resources.openRawResource(resId).use { stream ->
        BufferedReader(InputStreamReader(stream)).useLines { lines ->
          lines.forEach { line ->
            val w = line.trim()
            if (w.isNotEmpty()) words.add(w)
          }
        }
      }
      return WordDictionary(words)
    }

    private val FRENCH_CORE_WORDS = listOf(
      "bonjour", "salut", "merci", "oui", "non", "bien", "très", "avec", "pour", "dans",
      "sur", "sous", "entre", "vous", "nous", "elles", "ils", "elle", "suis", "est",
      "sont", "être", "avoir", "faire", "aller", "venir", "voir", "savoir", "pouvoir",
      "vouloir", "dire", "prendre", "donner", "parler", "aimer", "penser", "croire",
      "trouver", "demander", "répondre", "attendre", "comprendre", "écrire", "lire",
      "clavier", "message", "temps", "jour", "matin", "soir", "nuit", "demain",
      "aujourd", "maintenant", "toujours", "jamais", "souvent", "parfois", "beau",
      "belle", "grand", "petit", "nouveau", "nouvelle", "bon", "bonne", "super",
      "génial", "parfait", "rapide", "facile", "simple", "maison", "travail", "école",
      "ami", "amie", "famille", "monde", "ville", "rue", "café", "eau", "pain",
      "amour", "coeur", "sourire", "heureux", "content", "triste", "fatigué",
      "pardon", "excusez", "voilà", "alors", "donc", "mais", "comme", "quand",
      "comment", "pourquoi", "combien", "où", "qui", "quoi", "quel", "quelle",
    )

    private val SPANISH_CORE_WORDS = listOf(
      "hola", "buenos", "días", "tardes", "noches", "gracias", "por", "favor", "sí", "no",
      "bien", "muy", "mucho", "poco", "todo", "nada", "algo", "alguien", "nadie",
      "para", "con", "sin", "sobre", "entre", "hasta", "desde", "cuando", "donde",
      "como", "porque", "qué", "quién", "cuál", "cuánto", "soy", "eres", "es", "somos",
      "son", "estoy", "está", "están", "tengo", "tiene", "tienen", "hacer", "ir", "ver",
      "decir", "saber", "poder", "querer", "venir", "dar", "hablar", "escribir", "leer",
      "teclado", "mensaje", "amigo", "amiga", "familia", "casa", "trabajo", "escuela",
      "ciudad", "tiempo", "hoy", "mañana", "ayer", "ahora", "siempre", "nunca",
      "hermoso", "bonito", "bueno", "malo", "grande", "pequeño", "nuevo", "rápido",
      "fácil", "suave", "perfecto", "genial", "excelente", "amor", "feliz", "alegre",
      "café", "agua", "comida", "música", "foto", "color", "tema", "claro", "oscuro",
    )

    private val GERMAN_CORE_WORDS = listOf(
      "hallo", "guten", "morgen", "tag", "abend", "nacht", "danke", "bitte", "ja", "nein",
      "gut", "sehr", "viel", "wenig", "alles", "nichts", "etwas", "immer", "nie", "oft",
      "heute", "morgen", "gestern", "jetzt", "bald", "später", "hier", "dort", "warum",
      "wann", "wie", "was", "wer", "wo", "ich", "du", "er", "sie", "wir", "ihr",
      "bin", "bist", "ist", "sind", "habe", "hat", "haben", "kann", "will", "muss",
      "machen", "gehen", "kommen", "sehen", "sagen", "wissen", "geben", "nehmen",
      "schreiben", "lesen", "sprechen", "lernen", "arbeiten", "spielen", "lieben",
      "tastatur", "nachricht", "freund", "familie", "haus", "stadt", "zeit", "welt",
      "schön", "groß", "klein", "neu", "schnell", "einfach", "leicht", "perfekt",
      "super", "toll", "farbe", "hell", "dunkel", "kaffee", "wasser", "musik",
    )
  }
}
