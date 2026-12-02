package ru.azik.mytvlauncher.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * Обои главного экрана.
 *
 * Если в `getExternalFilesDir(null)` (или `filesDir`) лежит файл `wallpaper.png`, `wallpaper.jpg`
 * либо `wallpaper.webp`, он используется как фон; иначе рисуется градиент в коде.
 *
 * Подмена без сборки APK:
 *   adb push wallpaper.png /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpaper.png
 */
object WallpaperProvider {

    private val FILE_NAMES = listOf(
        "wallpaper.png",
        "wallpaper.jpg",
        "wallpaper.jpeg",
        "wallpaper.webp"
    )

    fun load(context: Context): ImageBitmap? {
        val directories = listOfNotNull(context.getExternalFilesDir(null), context.filesDir)
        for (directory in directories) {
            for (name in FILE_NAMES) {
                val file = File(directory, name)
                if (!file.isFile) continue
                val bitmap = runCatching {
                    BitmapFactory.decodeFile(file.absolutePath)
                }.getOrNull() ?: continue
                return bitmap.asImageBitmap()
            }
        }
        return null
    }
}
