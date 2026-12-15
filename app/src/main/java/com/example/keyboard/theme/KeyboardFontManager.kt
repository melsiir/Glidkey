package com.example.keyboard.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.CairoFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NunitoFamily
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import java.io.FileOutputStream

enum class KeyboardFontOption(
  val id: String,
  val label: String,
  val subtitle: String,
) {
  IOS_CLEAN("ios_clean", "iOS Classic", "Apple-style clean sans"),
  SOFT_ROUNDED("rounded", "Rounded", "Soft rounded keycaps"),
  CAIRO_MODERN("cairo", "Modern AR+EN", "Crisp geometric Arabic & Latin"),
  JETBRAINS_MONO("mono", "Tech Mono", "Sharp monospace keys"),
  PLAYFAIR_SERIF("serif", "Serif", "Classic editorial style");

  companion object {
    const val CUSTOM_FILE_ID = "custom_file"

    fun fromId(id: String): KeyboardFontOption? = entries.firstOrNull { it.id == id }
  }
}

object KeyboardFontManager {

  private const val MAX_FONT_BYTES = 20L * 1024L * 1024L

  fun resolveFontFamily(fontId: String, customFontPath: String?): FontFamily {
    if (fontId == KeyboardFontOption.CUSTOM_FILE_ID && !customFontPath.isNullOrBlank()) {
      val file = File(customFontPath)
      if (file.exists() && file.isFile && file.length() > 16L) {
        val custom = runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull()
        if (custom != null) return custom
      }
    }
    return when (KeyboardFontOption.fromId(fontId)) {
      KeyboardFontOption.IOS_CLEAN, null -> InterFamily
      KeyboardFontOption.SOFT_ROUNDED -> NunitoFamily
      KeyboardFontOption.CAIRO_MODERN -> CairoFamily
      KeyboardFontOption.JETBRAINS_MONO -> JetBrainsMonoFamily
      KeyboardFontOption.PLAYFAIR_SERIF -> PlayfairDisplayFamily
    }
  }

  fun importCustomFontFromUri(context: Context, uri: Uri): Result<Pair<String, String>> {
    return runCatching {
      val resolver = context.contentResolver
      val rawName = resolveDisplayName(context, uri)?.trim().orEmpty()
      val ext =
        rawName.substringAfterLast('.', "").lowercase().takeIf { it == "ttf" || it == "otf" } ?: "ttf"
      val displayName =
        rawName.ifBlank { "CustomFont.$ext" }

      val fontsDir = File(context.filesDir, "custom_fonts").apply { mkdirs() }
      val tempFile = File(fontsDir, "pending_import.$ext")
      var copiedBytes = 0L

      resolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          val buffer = ByteArray(8192)
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            copiedBytes += read
            if (copiedBytes > MAX_FONT_BYTES) {
              error("Font file is larger than 20 MB")
            }
            output.write(buffer, 0, read)
          }
        }
      } ?: error("Could not read the selected file")

      if (copiedBytes < 64L || !hasValidSfntHeader(tempFile)) {
        tempFile.delete()
        error("Please select a valid .ttf or .otf font file")
      }

      // Verify Android's native font parser accepts the file cleanly
      Typeface.createFromFile(tempFile)

      fontsDir
        .listFiles()
        ?.filter { it.name.startsWith("custom_font_") }
        ?.forEach { it.delete() }

      val finalFile = File(fontsDir, "custom_font_${System.currentTimeMillis()}.$ext")
      if (!tempFile.renameTo(finalFile)) {
        tempFile.copyTo(finalFile, overwrite = true)
        tempFile.delete()
      }

      finalFile.absolutePath to displayName
    }
  }

  private fun hasValidSfntHeader(file: File): Boolean {
    val header = ByteArray(4)
    file.inputStream().use { if (it.read(header) < 4) return false }
    val b0 = header[0].toInt() and 0xFF
    val b1 = header[1].toInt() and 0xFF
    val b2 = header[2].toInt() and 0xFF
    val b3 = header[3].toInt() and 0xFF
    val tag = String(header, Charsets.US_ASCII)
    val isTtfVersion1 = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
    return isTtfVersion1 || tag == "OTTO" || tag == "true" || tag == "ttcf"
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
          } else {
            null
          }
        }
    }.getOrNull()
  }
}

@Composable
fun rememberKeyboardFontFamily(settings: KeyboardSettings): FontFamily {
  return remember(settings.keyboardFontId, settings.customFontPath) {
    KeyboardFontManager.resolveFontFamily(
      fontId = settings.keyboardFontId,
      customFontPath = settings.customFontPath,
    )
  }
}
