package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(
    val title: String,
    val packageName: String?,
    val icon: ImageBitmap?,
    val launchIntent: Intent?,
    val installed: Boolean,
)

data class AppTarget(
    val title: String,
    val packages: List<String>,
)

class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val iconCache = HashMap<String, ImageBitmap?>()

    fun resolveAll(): List<AppEntry> = TARGETS.map { target -> resolve(target) }

    /** Плитка для произвольного установленного приложения (добавлено пользователем). */
    fun resolvePackage(pkg: String): AppEntry? {
        val intent = launchIntent(pkg) ?: return null
        val label = try {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            pkg
        }
        return AppEntry(label, pkg, loadIcon(pkg), intent, true)
    }

    private fun resolve(target: AppTarget): AppEntry {
        for (pkg in target.packages) {
            val intent = pm.getLeanbackLaunchIntentForPackage(pkg)
                ?: pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return AppEntry(target.title, pkg, loadIcon(pkg), intent, true)
            }
        }
        return AppEntry(target.title, null, null, null, false)
    }

    fun isInstalled(packageName: String): Boolean = try {
        pm.getApplicationInfo(packageName, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun launchIntent(packageName: String): Intent? {
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return null
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun loadIcon(pkg: String): ImageBitmap? = iconCache.getOrPut(pkg) {
        if (pkg == SMARTTUBE || pkg == NO_DPI_TUBE) return@getOrPut ru.azik.mytvlauncher.ui.YouTubeLogo.bitmap(256)
        try {
            val drawable = pm.getApplicationIcon(pkg)
            drawable.toBitmap(width = 192, height = 192).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    /** Все запускаемые приложения (для сетки «Все приложения»). */
    fun allApps(): List<AppEntry> {
        val result = LinkedHashMap<String, AppEntry>()
        val categories = listOf(
            Intent.CATEGORY_LEANBACK_LAUNCHER,
            Intent.CATEGORY_LAUNCHER,
        )
        for (category in categories) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (info in pm.queryIntentActivities(query, 0)) {
                val pkg = info.activityInfo.packageName
                if (pkg == context.packageName) continue
                if (result.containsKey(pkg)) continue
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(category)
                    .setClassName(pkg, info.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                result[pkg] = AppEntry(
                    title = info.loadLabel(pm).toString(),
                    packageName = pkg,
                    icon = loadIcon(pkg),
                    launchIntent = intent,
                    installed = true,
                )
            }
        }
        return result.values.sortedBy { it.title.lowercase() }
    }

    companion object {
        const val SMARTTUBE = "org.smarttube.stable"
        const val NO_DPI_TUBE = "com.youtube.commensal"
        const val TELEVIZO = "com.ottplay.ottplay"
        const val SEENA = "com.seena.app"
        const val ALPAC = "cc.alcopa.tv"
        const val FILE_MANAGER_MATERIAL = "me.zhanghai.android.files"
        const val FILE_MANAGER_PLUS = "com.alphainventor.filemanager"
        const val MIRACAST = "com.droidlogic.miracast"

        val TARGETS = listOf(
            AppTarget("YouTube", listOf(SMARTTUBE, NO_DPI_TUBE, "org.smarttube.beta")),
            AppTarget("Televizo", listOf(TELEVIZO, "$TELEVIZO.premium")),
            AppTarget("Seena", listOf(SEENA, "com.seena.tv")),
            AppTarget("Alpac", listOf(ALPAC, "com.alpac.tv")),
            AppTarget("Файлы", listOf(FILE_MANAGER_MATERIAL, FILE_MANAGER_PLUS)),
        )
    }
}
