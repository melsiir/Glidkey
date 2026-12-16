package com.example.keyboard.data

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

data class ClipboardSnippet(
  val id: String,
  val text: String,
  val createdAtMs: Long,
  val isPinned: Boolean = false,
  val isSensitive: Boolean = false,
) {
  fun displayText(): String {
    if (!isSensitive) return text.trim()
    val len = text.length.coerceIn(6, 12)
    return "•".repeat(len)
  }
}

internal object ClipboardHistoryLogic {
  private const val MAX_UNPINNED = 30
  private const val MAX_PINNED = 40
  const val PASSWORD_TTL_MS = 5 * 60 * 1000L
  const val UNPINNED_TTL_MS = PASSWORD_TTL_MS

  fun parseJson(raw: String?, pruneAtNowMs: Long? = null): List<ClipboardSnippet> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      val out = ArrayList<ClipboardSnippet>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val text = obj.optString("text", "")
        if (text.isEmpty()) continue
        out.add(
          ClipboardSnippet(
            id = obj.optString("id", UUID.randomUUID().toString()),
            text = text,
            createdAtMs = obj.optLong("createdAtMs", 0L),
            isPinned = obj.optBoolean("isPinned", false),
            isSensitive = obj.optBoolean("isSensitive", false),
          )
        )
      }
      if (pruneAtNowMs != null) pruneExpired(out, pruneAtNowMs) else sortAndTrim(out)
    }.getOrDefault(emptyList())
  }

  fun toJson(items: List<ClipboardSnippet>): String {
    val arr = JSONArray()
    for (item in sortAndTrim(items)) {
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("text", item.text)
          put("createdAtMs", item.createdAtMs)
          put("isPinned", item.isPinned)
          put("isSensitive", item.isSensitive)
        }
      )
    }
    return arr.toString()
  }

  fun pruneExpired(
    items: List<ClipboardSnippet>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<ClipboardSnippet> {
    val live =
      items.filter { item ->
        // Only sensitive password snippets expire after 5 minutes; keep the rest of unpinned items!
        if (item.isSensitive) {
          item.createdAtMs <= 0L || (nowMs - item.createdAtMs) < PASSWORD_TTL_MS
        } else {
          true
        }
      }
    return sortAndTrim(live)
  }

  fun recordText(
    current: List<ClipboardSnippet>,
    text: String,
    nowMs: Long,
    pinByDefault: Boolean = false,
    isSensitive: Boolean = false,
  ): List<ClipboardSnippet> {
    if (text.isBlank()) return pruneExpired(current, nowMs)
    val base = pruneExpired(current, nowMs)
    val existing = base.firstOrNull { it.text == text }
    val remaining = base.filterNot { it.text == text }
    val entry =
      if (existing != null) {
        existing.copy(
          createdAtMs = nowMs,
          isPinned = (existing.isPinned || pinByDefault) && !isSensitive,
          isSensitive = isSensitive || existing.isSensitive,
        )
      } else {
        ClipboardSnippet(
          id = UUID.randomUUID().toString(),
          text = text,
          createdAtMs = nowMs,
          isPinned = pinByDefault && !isSensitive,
          isSensitive = isSensitive,
        )
      }
    return sortAndTrim(listOf(entry) + remaining)
  }

  fun togglePin(
    current: List<ClipboardSnippet>,
    id: String,
    nowMs: Long = System.currentTimeMillis(),
  ): List<ClipboardSnippet> {
    return sortAndTrim(
      current.map { item ->
        if (item.id == id && !item.isSensitive) {
          item.copy(isPinned = !item.isPinned, createdAtMs = nowMs)
        } else {
          item
        }
      }
    )
  }

  fun deleteById(current: List<ClipboardSnippet>, id: String): List<ClipboardSnippet> {
    return current.filterNot { it.id == id }
  }

  fun clearUnpinned(current: List<ClipboardSnippet>): List<ClipboardSnippet> {
    return current.filter { it.isPinned }
  }

  fun sortAndTrim(items: List<ClipboardSnippet>): List<ClipboardSnippet> {
    val pinned = items.filter { it.isPinned }
      .sortedByDescending { it.createdAtMs }
      .take(MAX_PINNED)
    val recent = items.filterNot { it.isPinned }
      .sortedByDescending { it.createdAtMs }
      .take(MAX_UNPINNED)
    return pinned + recent
  }
}

class ClipboardHistoryRepository(private val context: Context) {

  private object Keys {
    val CLIPBOARD_HISTORY_JSON = stringPreferencesKey("clipboard_history_json")
    val LAST_CONSUMED_CLIP_SIG = stringPreferencesKey("last_consumed_clip_sig")
  }

  val snippetsFlow: Flow<List<ClipboardSnippet>> =
    context.glideKeyDataStore.data.map { prefs ->
      ClipboardHistoryLogic.parseJson(
        raw = prefs[Keys.CLIPBOARD_HISTORY_JSON],
        pruneAtNowMs = System.currentTimeMillis(),
      )
    }

  suspend fun getLastConsumedSignature(): String? {
    return context.glideKeyDataStore.data
      .map { it[Keys.LAST_CONSUMED_CLIP_SIG] }
      .firstOrNull()
  }

  suspend fun markSignatureConsumed(signature: String) {
    if (signature.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      prefs[Keys.LAST_CONSUMED_CLIP_SIG] = signature
    }
  }

  suspend fun pruneExpired(nowMs: Long = System.currentTimeMillis()) {
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val pruned = ClipboardHistoryLogic.pruneExpired(current, nowMs)
      if (pruned.size != current.size) {
        prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(pruned)
      }
    }
  }

  suspend fun recordCopy(
    text: String,
    nowMs: Long = System.currentTimeMillis(),
    isSensitive: Boolean = false,
  ) {
    if (text.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON], nowMs)
      val updated =
        ClipboardHistoryLogic.recordText(
          current = current,
          text = text,
          nowMs = nowMs,
          pinByDefault = false,
          isSensitive = isSensitive,
        )
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun addPinnedSnippet(text: String, nowMs: Long = System.currentTimeMillis()) {
    if (text.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON], nowMs)
      val updated =
        ClipboardHistoryLogic.recordText(
          current = current,
          text = text.trim(),
          nowMs = nowMs,
          pinByDefault = true,
          isSensitive = false,
        )
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun togglePin(id: String, nowMs: Long = System.currentTimeMillis()) {
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON], nowMs)
      val updated = ClipboardHistoryLogic.togglePin(current, id, nowMs)
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun deleteSnippet(id: String) {
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val updated = ClipboardHistoryLogic.deleteById(current, id)
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun clearUnpinned() {
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val updated = ClipboardHistoryLogic.clearUnpinned(current)
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }
}

internal object ClipboardSignatureHelper {
  fun computeSignature(text: String, timestampMs: Long): String {
    val digest =
      MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    val shortHex =
      buildString(16) {
        for (i in 0 until minOf(8, digest.size)) {
          append(String.format("%02x", digest[i]))
        }
      }
    return "$timestampMs:$shortHex"
  }
}

/**
 * Listens to Android's system ClipboardManager and syncs newly copied items
 * into [ClipboardHistoryRepository] with 5-minute TTL, password-field masking,
 * and one-shot suggestion consumption so dismissed/ignored/disabled copies never
 * resurface when switching keyboards.
 */
class SystemClipboardMonitor(
  private val context: Context,
  private val repository: ClipboardHistoryRepository,
  private val scope: CoroutineScope,
  private val isEnabledProvider: () -> Boolean = { true },
) {
  private val clipboardManager =
    context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

  private val _latestQuickPaste = MutableStateFlow<String?>(null)
  val latestQuickPaste: StateFlow<String?> = _latestQuickPaste.asStateFlow()

  @Volatile
  private var lastConsumedSignature: String? = null
  @Volatile
  private var activePresentedSignature: String? = null
  @Volatile
  private var consumedStoreLoaded: Boolean = false

  @Volatile
  private var currentEditorIsSensitive: Boolean = false
  @Volatile
  private var lastSensitiveEditorExitedAtMs: Long = 0L

  private var registered = false

  private val listener = ClipboardManager.OnPrimaryClipChangedListener {
    syncFromSystemClipboard()
  }

  fun start() {
    val cm = clipboardManager
    if (!registered && cm != null) {
      runCatching { cm.addPrimaryClipChangedListener(listener) }
      registered = true
    }
    scope.launch {
      val persistedSig = repository.getLastConsumedSignature()
      if (lastConsumedSignature == null && persistedSig != null) {
        lastConsumedSignature = persistedSig
      }
      consumedStoreLoaded = true
      repository.pruneExpired()
      withContext(Dispatchers.Main.immediate) {
        syncFromSystemClipboard()
      }
    }
  }

  fun stop() {
    val cm = clipboardManager
    if (registered && cm != null) {
      runCatching { cm.removePrimaryClipChangedListener(listener) }
      registered = false
    }
  }

  fun setCurrentEditorSensitive(isSensitive: Boolean) {
    if (currentEditorIsSensitive && !isSensitive) {
      lastSensitiveEditorExitedAtMs = System.currentTimeMillis()
    }
    currentEditorIsSensitive = isSensitive
    if (isSensitive) {
      _latestQuickPaste.value = null
    }
  }

  fun syncFromSystemClipboard() {
    scope.launch {
      if (!consumedStoreLoaded) {
        val persistedSig = repository.getLastConsumedSignature()
        if (lastConsumedSignature == null && persistedSig != null) {
          lastConsumedSignature = persistedSig
        }
        consumedStoreLoaded = true
      }
      repository.pruneExpired()

      if (!isEnabledProvider()) {
        _latestQuickPaste.value = null
        currentSystemClipSignature()?.let { sig ->
          markSignatureConsumedInternal(sig)
        }
        return@launch
      }

      val clipData = readCurrentClipData() ?: return@launch
      val (text, sig, isSensitive) = clipData
      if (sig == activePresentedSignature || sig == lastConsumedSignature) {
        return@launch
      }

      // Immediately acknowledge this clip so keyboard switches cannot replay it
      if (isSensitive) {
        _latestQuickPaste.value = null
        activePresentedSignature = null
        markSignatureConsumedInternal(sig)
      } else {
        activePresentedSignature = sig
        _latestQuickPaste.value = text
      }

      repository.recordCopy(
        text = text,
        nowMs = System.currentTimeMillis(),
        isSensitive = isSensitive,
      )
    }
  }

  /**
   * Called when user pastes from the suggestion strip, taps the X dismiss button,
   * clears history, or disables clipboard.
   */
  fun markPastedOrDismissed() {
    _latestQuickPaste.value = null
    val sig = activePresentedSignature ?: currentSystemClipSignature()
    activePresentedSignature = null
    if (sig != null) {
      scope.launch { markSignatureConsumedInternal(sig) }
    }
  }

  /**
   * Gboard-style one-shot lifecycle: if a newly copied suggestion was shown during the
   * current keyboard session and the user ignored it (switched keyboards or closed IME),
   * mark it consumed so it will not reappear when switching back.
   */
  fun consumePresentedQuickPaste() {
    val presented = activePresentedSignature ?: return
    activePresentedSignature = null
    _latestQuickPaste.value = null
    scope.launch { markSignatureConsumedInternal(presented) }
  }

  fun onClipboardCleared(clearSystemClipboard: Boolean = true) {
    _latestQuickPaste.value = null
    val sig = activePresentedSignature ?: currentSystemClipSignature()
    activePresentedSignature = null
    if (sig != null) {
      scope.launch { markSignatureConsumedInternal(sig) }
    }
    if (clearSystemClipboard && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching { clipboardManager?.clearPrimaryClip() }
    }
  }

  private suspend fun markSignatureConsumedInternal(sig: String) {
    lastConsumedSignature = sig
    repository.markSignatureConsumed(sig)
  }

  private fun currentSystemClipSignature(): String? {
    return readCurrentClipData()?.second
  }

  private fun readCurrentClipData(): Triple<String, String, Boolean>? {
    val cm = clipboardManager ?: return null
    return runCatching {
      if (!cm.hasPrimaryClip()) return@runCatching null
      val clip = cm.primaryClip ?: return@runCatching null
      if (clip.itemCount <= 0) return@runCatching null

      val systemSensitive =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
        } else {
          false
        }
      val now = System.currentTimeMillis()
      val fieldSensitive =
        currentEditorIsSensitive ||
          (lastSensitiveEditorExitedAtMs > 0L && (now - lastSensitiveEditorExitedAtMs) in 0L..3000L)

      val text = clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
      if (text.isBlank() || text.length > 8000) return@runCatching null

      val ts =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          clip.description?.timestamp ?: 0L
        } else {
          0L
        }
      val sig = ClipboardSignatureHelper.computeSignature(text, ts)
      Triple(text, sig, systemSensitive || fieldSensitive)
    }.getOrNull()
  }
}
