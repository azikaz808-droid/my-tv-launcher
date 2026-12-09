package ru.azik.mytvlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.random.Random

/**
 * Обои главного экрана — случайная картинка из папки.
 *
 * Папка: /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpapers/
 *   adb push photo.jpg /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpapers/
 *
 * Картинка выбирается заново при каждом старте и каждом возврате на рабочий стол;
 * предыдущая не повторяется (если файлов больше одного). Поверх всегда рисуется
 * затемняющий градиент, поэтому иконки читаются на любом фото.
 *
 * Если папки нет или она пуста — используется градиент с сеткой из кода.
 */
object WallpaperProvider {

    private const val TAG = "WallpaperProvider"
    private const val PREFS = "wallpaper_prefs"
    private const val KEY_LAST = "last_file"
    private const val MAX_SAMPLE_SIZE = 1920

    private val EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "bmp")

    /**
     * Папка обоев. Приоритет — внутренняя files/wallpapers (её можно наполнять без root
     * через `adb shell run-as`), иначе внешняя files/wallpapers (старый способ, root/adb push).
     */
    fun directory(context: Context): File {
        val internal = File(context.filesDir, "wallpapers")
        if (hasImages(internal)) return internal
        return File(context.getExternalFilesDir(null) ?: context.filesDir, "wallpapers")
    }

    private fun hasImages(dir: File): Boolean =
        dir.isDirectory && dir.listFiles()?.any { it.isFile && it.extension.lowercase() in EXTENSIONS } == true

    fun ensureDirectory(context: Context): File =
        directory(context).apply { if (!isDirectory) mkdirs() }

    fun list(context: Context): List<File> =
        directory(context)
            .listFiles { file -> file.isFile && file.extension.lowercase() in EXTENSIONS }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

    /** Случайная картинка, не повторяющая предыдущую. null — если папка пуста. */
    fun loadRandom(context: Context): ImageBitmap? {
        val files = list(context)
        if (files.isEmpty()) return null

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getString(KEY_LAST, null)
        val candidates = if (files.size > 1) files.filter { it.name != last } else files
        val chosen = candidates[Random.nextInt(candidates.size)]

        prefs.edit().putString(KEY_LAST, chosen.name).apply()
        return decode(chosen)
    }

    private fun decode(file: File): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)

        var sampleSize = 1
        if (bounds.outWidth > 0) {
            while (bounds.outWidth / (sampleSize * 2) >= MAX_SAMPLE_SIZE) {
                sampleSize *= 2
            }
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap: Bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw IllegalStateException("не удалось декодировать ${file.name}")

        bitmap.asImageBitmap()
    }.onFailure {
        Log.w(TAG, "битая картинка ${file.name}", it)
    }.getOrNull()
}
