package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log

/**
 * Личные рекомендации YouTube для виджета.
 *
 * Источник — главный экран NoDpiTube (`com.youtube.commensal`): его WebView отдаёт
 * карточки в дерево доступности, а [YouTubeFeedScanner] снимает их и складывает сюда.
 * Root не нужен: приватные файлы приложения закрыты, но тексты UI доступны службе
 * доступности, которая у лаунчера уже включена.
 */
object SmartTubeFeedProvider {

    private const val TAG = "SmartTubeFeed"
    private const val PREFS = "smarttube_feed"
    private const val KEY_CACHE = "videos"
    private const val KEY_AT = "at"
    private const val MAX_VIDEOS = 12

    data class Feed(val videos: List<YtVideo>, val updatedAt: Long)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Мгновенный показ сохранённой ленты — виджет не мигает при перезапуске лаунчера. */
    fun cached(context: Context): Feed {
        val raw = prefs(context).getString(KEY_CACHE, null) ?: return Feed(emptyList(), 0L)
        val at = prefs(context).getLong(KEY_AT, 0L)
        return Feed(YouTubeProvider.parseCachedLines(raw), at)
    }

    /** Свежая лента: на текущий момент её обновляет только служба доступности. */
    fun load(context: Context): Feed = cached(context)

    /** Сохраняет ленту, снятую с главного экрана NoDpiTube. */
    fun saveCaptured(context: Context, videos: List<YtVideo>) {
        if (videos.isEmpty()) return
        val now = System.currentTimeMillis()
        // Сканер видит только текст и не знает id роликов. Не затираем уже известные
        // id/обложки: подхватываем их по названию из прежнего кэша этого же файла
        // и из кэша резолвера, иначе при следующем чтении карточки станут буквами.
        val previous = cached(context).videos.associateBy { it.title }
        val merged = YouTubeResolver.applyCached(
            context,
            videos.map { video ->
                val old = previous[video.title]
                when {
                    video.thumbnail.isNotBlank() -> video
                    old != null && old.thumbnail.isNotBlank() ->
                        video.copy(id = old.id, thumbnail = old.thumbnail)
                    else -> video
                }
            },
        )
        prefs(context).edit()
            .putString(KEY_CACHE, YouTubeProvider.serializeCachedLines(merged.take(MAX_VIDEOS)))
            .putLong(KEY_AT, now)
            .apply()
        Log.i(TAG, "feed saved: ${videos.size} videos")
    }
}
