// Google ML Kit on-device translation engine, language registry, model manager, and testable backend abstraction.
package com.example.keyboard.engine

// Temporarily disabled to reduce APK size; uncomment together with libs.mlkit.translate & libs.mlkit.language.id in app/build.gradle.kts.
/*
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentifier
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
*/

data class TranslationLanguage(
  val code: String,
  val displayName: String,
  val nativeName: String,
  val packSizeMb: Int = DEFAULT_PACK_SIZE_MB,
) {
  val shortTag: String
    get() = if (code == AUTO_CODE) "Auto" else code.uppercase()

  companion object {
    const val AUTO_CODE = "auto"
    const val DEFAULT_PACK_SIZE_MB = 30
  }
}

/*
object SupportedTranslationLanguages {
  val AUTO = TranslationLanguage(TranslationLanguage.AUTO_CODE, "Auto-detect", "Detect", packSizeMb = 0)

  val ALL_LANGUAGES: List<TranslationLanguage> = listOf(
    TranslationLanguage(TranslateLanguage.ENGLISH, "English", "English"),
    TranslationLanguage(TranslateLanguage.ARABIC, "Arabic", "العربية"),
    TranslationLanguage(TranslateLanguage.SPANISH, "Spanish", "Español"),
    TranslationLanguage(TranslateLanguage.FRENCH, "French", "Français"),
    TranslationLanguage(TranslateLanguage.GERMAN, "German", "Deutsch"),
    TranslationLanguage(TranslateLanguage.ITALIAN, "Italian", "Italiano"),
    TranslationLanguage(TranslateLanguage.PORTUGUESE, "Portuguese", "Português"),
    TranslationLanguage(TranslateLanguage.RUSSIAN, "Russian", "Русский"),
    TranslationLanguage(TranslateLanguage.TURKISH, "Turkish", "Türkçe"),
    TranslationLanguage(TranslateLanguage.CHINESE, "Chinese", "中文"),
    TranslationLanguage(TranslateLanguage.JAPANESE, "Japanese", "日本語"),
    TranslationLanguage(TranslateLanguage.KOREAN, "Korean", "한국어"),
    TranslationLanguage(TranslateLanguage.HINDI, "Hindi", "हिन्दी"),
    TranslationLanguage(TranslateLanguage.URDU, "Urdu", "اردو"),
    TranslationLanguage(TranslateLanguage.PERSIAN, "Persian", "فارسی"),
    TranslationLanguage(TranslateLanguage.DUTCH, "Dutch", "Nederlands"),
    TranslationLanguage(TranslateLanguage.POLISH, "Polish", "Polski"),
    TranslationLanguage(TranslateLanguage.UKRAINIAN, "Ukrainian", "Українська"),
    TranslationLanguage(TranslateLanguage.INDONESIAN, "Indonesian", "Bahasa Indonesia"),
    TranslationLanguage(TranslateLanguage.MALAY, "Malay", "Bahasa Melayu"),
    TranslationLanguage(TranslateLanguage.GREEK, "Greek", "Ελληνικά"),
    TranslationLanguage(TranslateLanguage.HEBREW, "Hebrew", "עברית"),
    TranslationLanguage(TranslateLanguage.SWEDISH, "Swedish", "Svenska"),
    TranslationLanguage(TranslateLanguage.VIETNAMESE, "Vietnamese", "Tiếng Việt"),
    TranslationLanguage(TranslateLanguage.THAI, "Thai", "ไทย"),
    TranslationLanguage(TranslateLanguage.BENGALI, "Bengali", "বাংলা"),
  )

  private val byCode: Map<String, TranslationLanguage> =
    (ALL_LANGUAGES + AUTO).associateBy { it.code }

  fun find(code: String): TranslationLanguage =
    byCode[code] ?: TranslationLanguage(code, code.uppercase(), code.uppercase())

  fun displayName(code: String): String = find(code).displayName

  fun packSizeLabel(code: String): String = "~${find(code).packSizeMb} MB"

  fun totalPackSizeLabel(codes: List<String>): String =
    "~${codes.sumOf { find(it).packSizeMb }} MB"

  fun sourceOptions(): List<TranslationLanguage> = listOf(AUTO) + ALL_LANGUAGES

  fun targetOptions(): List<TranslationLanguage> = ALL_LANGUAGES
}
*/

sealed interface TranslationResultState {
  data object Idle : TranslationResultState
  data object Translating : TranslationResultState
  data class Downloading(
    val languageCode: String,
    val languageLabel: String,
    val packSizeLabel: String,
    val currentIndex: Int = 1,
    val totalCount: Int = 1,
  ) : TranslationResultState
  data class Ready(
    val translatedText: String,
    val resolvedSourceCode: String,
  ) : TranslationResultState
  data class ModelMissing(
    val missingCodes: List<String>,
    val missingLabel: String,
    val packSizeLabel: String,
  ) : TranslationResultState
  data class Error(val message: String) : TranslationResultState
}

interface TranslateBackend {
  suspend fun getDownloadedLanguageCodes(): Set<String>
  suspend fun downloadLanguageModel(code: String): Result<Unit>
  suspend fun deleteLanguageModel(code: String): Result<Unit>
  suspend fun identifyLanguage(text: String): String?
  suspend fun translate(text: String, sourceCode: String, targetCode: String): Result<String>
  fun close() {}
}

/*
class MlKitTranslateBackend : TranslateBackend {
  private val modelManager = RemoteModelManager.getInstance()
  private var languageIdentifier: LanguageIdentifier? = null
  private val translatorLock = Any()

  private var cachedPair: Pair<String, String>? = null
  private var cachedTranslator: Translator? = null

  override suspend fun getDownloadedLanguageCodes(): Set<String> {
    return runCatching {
      modelManager
        .getDownloadedModels(TranslateRemoteModel::class.java)
        .awaitTask()
        .map { it.language }
        .toSet()
    }.getOrDefault(emptySet())
  }

  override suspend fun downloadLanguageModel(code: String): Result<Unit> {
    val validCode = TranslateLanguage.fromLanguageTag(code)
      ?: return Result.failure(IllegalArgumentException("Unsupported language: $code"))
    return runCatching {
      val model = TranslateRemoteModel.Builder(validCode).build()
      val conditions = DownloadConditions.Builder().build()
      modelManager.download(model, conditions).awaitTask()
    }.map {}
  }

  override suspend fun deleteLanguageModel(code: String): Result<Unit> {
    val validCode = TranslateLanguage.fromLanguageTag(code)
      ?: return Result.failure(IllegalArgumentException("Unsupported language: $code"))
    return runCatching {
      val model = TranslateRemoteModel.Builder(validCode).build()
      modelManager.deleteDownloadedModel(model).awaitTask()
    }.map {}
  }

  override suspend fun identifyLanguage(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.length < 2) return null
    return runCatching {
      val client = languageIdentifier ?: LanguageIdentification.getClient().also {
        languageIdentifier = it
      }
      val tag = client.identifyLanguage(trimmed).awaitTask()
      if (tag == "und") null else TranslateLanguage.fromLanguageTag(tag)
    }.getOrNull()
  }

  override suspend fun translate(
    text: String,
    sourceCode: String,
    targetCode: String,
  ): Result<String> {
    val src = TranslateLanguage.fromLanguageTag(sourceCode)
      ?: return Result.failure(IllegalArgumentException("Unsupported source: $sourceCode"))
    val dst = TranslateLanguage.fromLanguageTag(targetCode)
      ?: return Result.failure(IllegalArgumentException("Unsupported target: $targetCode"))
    if (src == dst) return Result.success(text)

    val translator = getOrCreateTranslator(src, dst)
    return runCatching {
      translator.translate(text).awaitTask()
    }
  }

  private fun getOrCreateTranslator(src: String, dst: String): Translator {
    synchronized(translatorLock) {
      val pair = src to dst
      val existing = cachedTranslator
      if (cachedPair == pair && existing != null) {
        return existing
      }
      existing?.close()
      val options = TranslatorOptions.Builder()
        .setSourceLanguage(src)
        .setTargetLanguage(dst)
        .build()
      val created = Translation.getClient(options)
      cachedPair = pair
      cachedTranslator = created
      return created
    }
  }

  override fun close() {
    synchronized(translatorLock) {
      cachedTranslator?.close()
      cachedTranslator = null
      cachedPair = null
    }
    runCatching { languageIdentifier?.close() }
    languageIdentifier = null
  }
}

private suspend fun <T> Task<T>.awaitTask(): T =
  suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
      if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener { error ->
      if (continuation.isActive) continuation.resumeWithException(error)
    }
    addOnCanceledListener {
      continuation.cancel()
    }
  }
*/
