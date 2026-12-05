package ru.azik.mytvlauncher.voice

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import ru.azik.mytvlauncher.data.AppRepository

enum class SearchTarget(val packageName: String, val title: String) {
    SMARTTUBE(AppRepository.SMARTTUBE, "SmartTube"),
    NO_DPI_TUBE(AppRepository.NO_DPI_TUBE, "YouTube"),
    SEENA(AppRepository.SEENA, "Seena"),
    ALPAC(AppRepository.ALPAC, "Alpac"),
}

/**
 * Раскладывает распознанный текст по выбранному приложению.
 * SmartTube — ссылка с результатами YouTube, Seena — ACTION_SEARCH в MainActivity,
 * Alpac — ACTION_SEARCH в SearchActivity (проверено на устройстве: поле заполняется).
 */
object SearchDispatcher {

    fun available(context: Context): List<SearchTarget> = SearchTarget.values().filter { target ->
        try {
            context.packageManager.getApplicationInfo(target.packageName, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun dispatch(context: Context, target: SearchTarget, query: String): String? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return "Пустой запрос"
        return try {
            val intent = when (target) {
                SearchTarget.SMARTTUBE, SearchTarget.NO_DPI_TUBE -> Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(trimmed)}")
                    setPackage(if (target == SearchTarget.NO_DPI_TUBE) AppRepository.NO_DPI_TUBE else AppRepository.SMARTTUBE)
                }

                SearchTarget.SEENA -> Intent(Intent.ACTION_SEARCH).apply {
                    component = ComponentName(AppRepository.SEENA, "com.seena.app.MainActivity")
                    putExtra(SearchManager.QUERY, trimmed)
                    putExtra("query", trimmed)
                    putExtra(Intent.EXTRA_TEXT, trimmed)
                }

                SearchTarget.ALPAC -> Intent(Intent.ACTION_SEARCH).apply {
                    component = ComponentName(AppRepository.ALPAC, "cc.alcopa.tv.SearchActivity")
                    putExtra(SearchManager.QUERY, trimmed)
                    putExtra("query", trimmed)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            Toast.makeText(context, "Не удалось открыть ${target.title}", Toast.LENGTH_SHORT).show()
            e.message ?: "ошибка"
        }
    }
}
