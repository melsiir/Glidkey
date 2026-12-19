package com.example.keyboard.theme

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object WallpaperManagerHelper {

  private const val DEFAULT_MAX_LOAD_WIDTH_PX = 1080
  private const val DEFAULT_MAX_LOAD_HEIGHT_PX = 640

  fun tryDetectAndCacheSystemWallpaper(context: Context): String? {
    return runCatching {
      val wm = WallpaperManager.getInstance(context) ?: return null
      val drawable: Drawable = runCatching {
        wm.drawable ?: wm.peekDrawable()
      }.getOrNull() ?: return null

      val isOwned = !(drawable is BitmapDrawable && drawable.bitmap != null)
      val bitmap = drawableToBitmap(drawable) ?: return null
      val outFile = File(context.filesDir, "system_wallpaper.jpg")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
      }
      if (isOwned && !bitmap.isRecycled) {
        bitmap.recycle()
      }
      outFile.absolutePath
    }.getOrNull()
  }

  fun importWallpaperFromUri(context: Context, uri: Uri): String? {
    return runCatching {
      val resolver = context.contentResolver
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }

      val maxDim = max(boundsOptions.outWidth, boundsOptions.outHeight)
      var sampleSize = 1
      while (maxDim / sampleSize > 1280) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
      val bitmap = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
      } ?: return null

      val outFile = File(context.filesDir, "custom_wallpaper.jpg")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
      }
      if (!bitmap.isRecycled) {
        bitmap.recycle()
      }
      outFile.absolutePath
    }.getOrNull()
  }

  /**
   * Decodes a wallpaper JPEG downsampled to fit keyboard dimensions using [Bitmap.Config.RGB_565]
   * so opaque backgrounds take a fraction of the RAM and GPU texture memory.
   */
  fun loadBitmap(
    path: String?,
    maxWidthPx: Int = DEFAULT_MAX_LOAD_WIDTH_PX,
    maxHeightPx: Int = DEFAULT_MAX_LOAD_HEIGHT_PX,
  ): Bitmap? {
    if (path.isNullOrEmpty()) return null
    return runCatching {
      val file = File(path)
      if (!file.exists() || !file.canRead()) return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

      var sampleSize = 1
      val targetW = maxWidthPx.coerceAtLeast(1)
      val targetH = maxHeightPx.coerceAtLeast(1)
      while ((bounds.outWidth / (sampleSize * 2)) >= targetW &&
        (bounds.outHeight / (sampleSize * 2)) >= targetH
      ) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
      BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    }.getOrNull()
  }

  private fun drawableToBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
      return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1080
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 1920
    val bitmap = Bitmap.createBitmap(
      width.coerceAtMost(1080),
      height.coerceAtMost(1920),
      Bitmap.Config.RGB_565,
    )
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
  }
}
