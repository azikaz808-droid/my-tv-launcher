package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * Одна плитка на главном экране.
 *
 * @param installed false — приложение не найдено на устройстве: плитка серая и неактивная,
 *                  но остаётся в сетке, чтобы состав экрана был предсказуемым.
 */
data class AppEntry(
    val title: String,
    val packageName: String?,
    val icon: ImageBitmap?,
    val launchIntent: Intent?,
    val installed: Boolean
)

data class AppTarget(
    val title: String,
    val packageName: String,
    val fallbackPackages: List<String> = emptyList()
)

class AppRepository(private val context: Context) {

    private val packageManager: PackageManager get() = context.packageManager
    private val iconCache = mutableMapOf<String, ImageBitmap?>()

    fun resolveAll(): List<AppEntry> = TARGETS.map(::resolve)

    private fun resolve(target: AppTarget): AppEntry {
        for (pkg in listOf(target.packageName) + target.fallbackPackages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return AppEntry(
                title = target.title,
                packageName = pkg,
                icon = loadIcon(pkg),
                launchIntent = intent,
                installed = true
            )
        }
        return AppEntry(
            title = target.title,
            packageName = target.packageName,
            icon = null,
            launchIntent = null,
            installed = false
        )
    }

    private fun loadIcon(pkg: String): ImageBitmap? = iconCache.getOrPut(pkg) {
        runCatching {
            packageManager.getApplicationIcon(pkg)
                .toBitmap(width = 144, height = 144)
                .asImageBitmap()
        }.onFailure {
            Log.w(TAG, "не удалось получить иконку $pkg", it)
        }.getOrNull()
    }

    companion object {
        private const val TAG = "AppRepository"

        /** Пакет VAR.TV: для него в лаунчере предлагается виртуальный курсор TouchBridge. */
        const val VAR_TV = "com.varmatch.sports"

        val TARGETS: List<AppTarget> = listOf(
            AppTarget("SmartTube", "org.smarttube.stable", listOf("org.smarttube.beta")),
            AppTarget("Televizo", "com.ottplay.ottplay", listOf("com.ottplay.ottplay.premium")),
            AppTarget("Seena", "com.seena.app", listOf("com.seena.tv")),
            AppTarget("Alpac", "cc.alcopa.tv", listOf("com.alpac.tv")),
            AppTarget("File Manager+", "com.alphainventor.filemanager"),
            AppTarget("VAR.TV", VAR_TV)
        )
    }
}
