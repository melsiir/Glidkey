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

  fun tryDetectAndCacheSystemWallpaper(context: Context): String? {
    return runCatching {
      val wm = WallpaperManager.getInstance(context) ?: return null
      val drawable: Drawable = runCatching {
        wm.drawable ?: wm.peekDrawable()
      }.getOrNull() ?: return null

      val bitmap = drawableToBitmap(drawable) ?: return null
      val outFile = File(context.filesDir, "system_wallpaper.jpg")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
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
      while (maxDim / sampleSize > 1600) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val bitmap = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
      } ?: return null

      val outFile = File(context.filesDir, "custom_wallpaper.jpg")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
      }
      outFile.absolutePath
    }.getOrNull()
  }

  fun loadBitmap(path: String?): Bitmap? {
    if (path.isNullOrEmpty()) return null
    return runCatching {
      val file = File(path)
      if (!file.exists() || !file.canRead()) return null
      BitmapFactory.decodeFile(file.absolutePath)
    }.getOrNull()
  }

  private fun drawableToBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
      return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1080
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 2400
    val bitmap = Bitmap.createBitmap(width.coerceAtMost(1440), height.coerceAtMost(2560), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
  }
}
