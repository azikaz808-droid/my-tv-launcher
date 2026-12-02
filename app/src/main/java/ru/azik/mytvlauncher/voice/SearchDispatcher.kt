package ru.azik.mytvlauncher.voice

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Куда отправить распознанный текст.
 *
 * На этой приставке `Intent.ACTION_SEARCH` открывает системный выбор приложений
 * (Seena / Google Play / Play Маркет), а не поиск. SmartTube зато корректно
 * открывает экран поиска по ссылке `youtube.com/results?search_query=…`,
 * поэтому сначала пробуем её и явно указываем пакет SmartTube.
 */
object SearchDispatcher {

    const val SMARTTUBE_PACKAGE = "org.smarttube.stable"

    fun dispatch(context: Context, query: String): String? {
        val text = query.trim()
        if (text.isEmpty()) return "Пустой запрос"

        val url = "https://www.youtube.com/results?search_query=" + Uri.encode(text)

        // 1) SmartTube: открывает поиск сразу с результатами.
        val smartTube = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .setPackage(SMARTTUBE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (smartTube.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(smartTube) }
                .onSuccess { return null }
        }

        // 2) Любой другой обработчик ссылки YouTube (браузер, YouTube-клиент).
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (generic.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(generic) }
                .onSuccess { return null }
        }

        return "Не нашёл, куда отправить «$text»"
    }
}
