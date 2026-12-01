package com.lightning.browser.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HomeWallpaper {
    const val SOURCE_AUTO = ""
    const val CUSTOM_PREFIX = "custom:"
    private const val ROOT_FOLDER = "home_wallpapers"
    private const val CUSTOM_DIR_NAME = "home_wallpapers_custom"

    fun folderFor(isTablet: Boolean, isDark: Boolean): String = when {
        isTablet && isDark -> "$ROOT_FOLDER/tab_dark"
        isTablet && !isDark -> "$ROOT_FOLDER/tab_light"
        !isTablet && isDark -> "$ROOT_FOLDER/mobile_dark"
        else -> "$ROOT_FOLDER/mobile_light"
    }

    fun listAssets(context: Context, isTablet: Boolean, isDark: Boolean): List<String> {
        val folder = folderFor(isTablet, isDark)
        val names = runCatching { context.assets.list(folder)?.toList().orEmpty() }.getOrDefault(emptyList())
        return names.filter { it.endsWith(".webp", ignoreCase = true) }
            .sorted()
            .map { "$folder/$it" }
    }

    private fun customDir(context: Context): File =
        File(context.filesDir, CUSTOM_DIR_NAME).apply { mkdirs() }

    fun customFileFor(context: Context, source: String): File? {
        if (!source.startsWith(CUSTOM_PREFIX)) return null
        val name = source.removePrefix(CUSTOM_PREFIX).substringAfterLast('/')
        if (name.isBlank()) return null
        return File(customDir(context), name)
    }

    fun listCustom(context: Context): List<String> {
        val dir = customDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { "$CUSTOM_PREFIX${it.name}" }
            .orEmpty()
    }

    fun deleteCustom(context: Context, source: String) {
        customFileFor(context, source)?.let { runCatching { it.delete() } }
    }

    fun resolveSource(
        context: Context,
        source: String,
        isTablet: Boolean,
        isDark: Boolean,
    ): String? {
        if (source.startsWith(CUSTOM_PREFIX)) {
            if (customFileFor(context, source)?.exists() == true) return source
        } else if (source.isNotBlank()) {
            val exists = runCatching {
                context.assets.open(source).use { true }
            }.getOrDefault(false)
            if (exists) return source
        }
        val list = listAssets(context, isTablet, isDark)
        if (list.isEmpty()) return null
        val dayIndex = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % list.size
        return list[dayIndex]
    }

    suspend fun loadBitmap(
        context: Context,
        resolvedSource: String,
        reqWidth: Int,
        reqHeight: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val customFile = customFileFor(context, resolvedSource)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (customFile != null) {
                if (!customFile.exists()) return@runCatching null
                BitmapFactory.decodeFile(customFile.absolutePath, bounds)
            } else {
                context.assets.open(resolvedSource).use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            if (customFile != null) {
                BitmapFactory.decodeFile(customFile.absolutePath, opts)
            } else {
                context.assets.open(resolvedSource).use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        }.getOrNull()
    }

    suspend fun saveCustomWallpaper(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1920)
            }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@runCatching null

            val maxDim = 1920
            val w = decoded.width
            val h = decoded.height
            val finalBmp = if (w > maxDim || h > maxDim) {
                val scale = maxDim.toFloat() / maxOf(w, h)
                Bitmap.createScaledBitmap(
                    decoded,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }
            val fileName = "custom_${System.currentTimeMillis()}.webp"
            val target = File(customDir(context), fileName)
            val tmp = File(customDir(context), "$fileName.tmp")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(tmp).use { out ->
                finalBmp.compress(format, 86, out)
            }
            finalBmp.recycle()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            "$CUSTOM_PREFIX$fileName"
        }.getOrNull()
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
