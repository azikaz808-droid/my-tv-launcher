package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Рекомендации YouTube через публичный RSS-фид канала:
 * https://www.youtube.com/feeds/videos.xml?channel_id=...
 * Ключ API не нужен, отдаются последние ~15 роликов.
 */
data class YtVideo(
    val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val published: Long,
    /** «1,4 млн просмотров» — берётся из кэша NoDpiTube, у RSS пусто. */
    val views: String = "",
    /** «11:07» — длительность ролика, у RSS пусто. */
    val duration: String = "",
)

object YouTubeProvider {

    private const val PREFS = "youtube_prefs"
    private const val KEY_CACHE = "videos"
    private const val KEY_AT = "at"
    private const val TTL_MS = 10 * 60_000L

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun cached(context: Context): List<YtVideo> {
        val raw = prefs(context).getString(KEY_CACHE, null) ?: return emptyList()
        return parseCachedLines(raw)
    }

    fun isStale(context: Context): Boolean =
        System.currentTimeMillis() - prefs(context).getLong(KEY_AT, 0L) > TTL_MS

    /** Скачивает и разбирает RSS канала. Возвращает null при ошибке — тогда держим кэш. */
    fun fetch(context: Context, channelId: String): List<YtVideo>? {
        if (channelId.isBlank()) return null
        return try {
            val xml = download("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
            val videos = parse(xml)
            if (videos.isEmpty()) return null
            prefs(context).edit()
                .putString(KEY_CACHE, serializeCachedLines(videos))
                .putLong(KEY_AT, System.currentTimeMillis())
                .apply()
            videos
        } catch (t: Throwable) {
            Log.w("YouTubeProvider", "fetch failed", t)
            null
        }
    }

    private fun download(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "Mozilla/5.0 MyTVBox")
            setRequestProperty("Accept-Language", "ru,en;q=0.8")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            Log.i("YouTubeProvider", "rss bytes=${body.length}")
            return body
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(xml: String): List<YtVideo> {
        val out = mutableListOf<YtVideo>()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        var event = parser.eventType
        var id = ""
        var title = ""
        var author = ""
        var thumb = ""
        var published = 0L
        var inEntry = false
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                // KXml может отдавать имена с префиксом, а может — без: нормализуем оба варианта.
                val tag = parser.name.substringAfter(':')
                when (tag) {
                    "entry" -> {
                        inEntry = true
                        id = ""; title = ""; author = ""; thumb = ""; published = 0L
                    }

                    "videoId" -> id = parser.nextText().trim()
                    "title" -> if (inEntry) title = parser.nextText().trim()
                    "name" -> if (inEntry && author.isEmpty()) author = parser.nextText().trim()
                    "published" -> {
                        val raw = parser.nextText().trim()
                        published = parseIso(raw)
                    }

                    "thumbnail" -> {
                        thumb = parser.getAttributeValue(null, "url") ?: thumb
                    }
                }
            } else if (event == XmlPullParser.END_TAG && parser.name == "entry") {
                inEntry = false
                if (id.isNotEmpty()) {
                    out.add(
                        YtVideo(
                            id = id,
                            title = title.ifBlank { "Без названия" },
                            author = author,
                            thumbnail = thumb.ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" },
                            published = published,
                        )
                    )
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parseIso(raw: String): Long = try {
        // "2026-12-03T18:45:12+00:00" → миллисекунды (без java.time: minSdk 23)
        val base = raw.substringBefore('.').substringBefore('+').substringBefore('Z').trim()
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        fmt.parse(base)?.time ?: 0L
    } catch (t: Throwable) {
        0L
    }

    internal fun serializeCachedLines(videos: List<YtVideo>): String = videos.joinToString("\n") { v ->
        listOf(
            v.id,
            v.title.replace("\n", " ").replace("\t", " "),
            v.author.replace("\t", " "),
            v.thumbnail,
            v.published.toString(),
            v.views.replace("\t", " "),
            v.duration.replace("\t", " "),
        ).joinToString("\t")
    }

    internal fun parseCachedLines(raw: String): List<YtVideo> = raw.lineSequence()
        .mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 5) return@mapNotNull null
            YtVideo(
                id = parts[0],
                title = parts[1],
                author = parts[2],
                thumbnail = parts[3],
                published = parts[4].toLongOrNull() ?: 0L,
                views = parts.getOrNull(5).orEmpty(),
                duration = parts.getOrNull(6).orEmpty(),
            )
        }
        .toList()

    /** Свежесть ленты для виджета: «только что», «5 мин», «2 ч», «3 дн». */
    fun agoShort(millis: Long): String {
        if (millis <= 0L) return ""
        val delta = System.currentTimeMillis() - millis
        val minutes = TimeUnit.MILLISECONDS.toMinutes(delta)
        val hours = TimeUnit.MILLISECONDS.toHours(delta)
        val days = TimeUnit.MILLISECONDS.toDays(delta)
        return when {
            minutes < 1L -> "только что"
            hours < 1L -> "$minutes мин"
            days < 1L -> "$hours ч"
            else -> "$days дн"
        }
    }

    fun agoText(millis: Long): String {
        if (millis <= 0L) return ""
        val delta = System.currentTimeMillis() - millis
        val days = TimeUnit.MILLISECONDS.toDays(delta)
        return when {
            days >= 30 -> "${days / 30} мес"
            days >= 1 -> "$days дн"
            else -> "${TimeUnit.MILLISECONDS.toHours(delta).coerceAtLeast(1)} ч"
        }
    }
}
