package com.example.keyboard.data

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ClipboardSnippet(
  val id: String,
  val text: String,
  val createdAtMs: Long,
  val isPinned: Boolean = false,
)

internal object ClipboardHistoryLogic {
  private const val MAX_UNPINNED = 30
  private const val MAX_PINNED = 40

  fun parseJson(raw: String?): List<ClipboardSnippet> {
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
          )
        )
      }
      sortAndTrim(out)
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
        }
      )
    }
    return arr.toString()
  }

  fun recordText(
    current: List<ClipboardSnippet>,
    text: String,
    nowMs: Long,
    pinByDefault: Boolean = false,
  ): List<ClipboardSnippet> {
    if (text.isBlank()) return current
    val existing = current.firstOrNull { it.text == text }
    val remaining = current.filterNot { it.text == text }
    val entry =
      if (existing != null) {
        existing.copy(
          createdAtMs = nowMs,
          isPinned = existing.isPinned || pinByDefault,
        )
      } else {
        ClipboardSnippet(
          id = UUID.randomUUID().toString(),
          text = text,
          createdAtMs = nowMs,
          isPinned = pinByDefault,
        )
      }
    return sortAndTrim(listOf(entry) + remaining)
  }

  fun togglePin(current: List<ClipboardSnippet>, id: String): List<ClipboardSnippet> {
    return sortAndTrim(
      current.map { item ->
        if (item.id == id) item.copy(isPinned = !item.isPinned) else item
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
  }

  val snippetsFlow: Flow<List<ClipboardSnippet>> =
    context.glideKeyDataStore.data.map { prefs ->
      ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
    }

  suspend fun recordCopy(text: String, nowMs: Long = System.currentTimeMillis()) {
    if (text.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val updated = ClipboardHistoryLogic.recordText(current, text, nowMs, pinByDefault = false)
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun addPinnedSnippet(text: String, nowMs: Long = System.currentTimeMillis()) {
    if (text.isBlank()) return
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val updated = ClipboardHistoryLogic.recordText(current, text.trim(), nowMs, pinByDefault = true)
      prefs[Keys.CLIPBOARD_HISTORY_JSON] = ClipboardHistoryLogic.toJson(updated)
    }
  }

  suspend fun togglePin(id: String) {
    context.glideKeyDataStore.edit { prefs ->
      val current = ClipboardHistoryLogic.parseJson(prefs[Keys.CLIPBOARD_HISTORY_JSON])
      val updated = ClipboardHistoryLogic.togglePin(current, id)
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

/**
 * Listens to Android's system ClipboardManager and syncs newly copied non-sensitive text
 * into [ClipboardHistoryRepository], while exposing the newest clip for 1-tap quick paste
 * in the keyboard suggestion bar.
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

  private var lastCapturedText: String? = null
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
    syncFromSystemClipboard()
  }

  fun stop() {
    val cm = clipboardManager
    if (registered && cm != null) {
      runCatching { cm.removePrimaryClipChangedListener(listener) }
      registered = false
    }
  }

  fun syncFromSystemClipboard() {
    if (!isEnabledProvider()) return
    val cm = clipboardManager ?: return
    runCatching {
      if (!cm.hasPrimaryClip()) return
      val clip = cm.primaryClip ?: return
      if (clip.itemCount <= 0) return

      // Respect Android 13+ sensitive content (passwords / OTPs) so we never store secrets.
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val sensitive =
          clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
        if (sensitive) return
      }

      val text = clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
      if (text.isBlank() || text.length > 8000) return
      if (text == lastCapturedText) return

      lastCapturedText = text
      _latestQuickPaste.value = text
      scope.launch {
        repository.recordCopy(text)
      }
    }
  }

  fun markPastedOrDismissed() {
    _latestQuickPaste.value = null
  }
}
