package ru.azik.mytvlauncher.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.SearchManager

/**
 * Куда отправить распознанный текст:
 *  1) системный поиск (Intent.ACTION_SEARCH);
 *  2) поиск в SmartTube по ссылке youtube.com/results?search_query=…;
 *  3) любой браузер, умеющий открыть эту ссылку;
 *  4) если ничего нет — возвращаем текст ошибки, чтобы лаунчер показал тост.
 */
object SearchDispatcher {

    const val SMARTTUBE_PACKAGE = "org.smarttube.stable"

    fun dispatch(context: Context, query: String): String? {
        val text = query.trim()
        if (text.isEmpty()) return "Пустой запрос"

        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            putExtra(SearchManager.QUERY, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (searchIntent.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(searchIntent) }
                .onSuccess { return null }
        }

        val encoded = Uri.encode(text)
        val youtube = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val smartTube = Intent(youtube).setPackage(SMARTTUBE_PACKAGE)
        if (smartTube.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(smartTube) }
                .onSuccess { return null }
        }

        if (youtube.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(youtube) }
                .onSuccess { return null }
        }

        return "Не нашёл, куда отправить «$text»"
    }
}
