package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/** Одна новость из RSS: заголовок, издание, картинка, ссылка и время публикации. */
data class NewsItem(
    val title: String,
    val source: String,
    val url: String,
    val imageUrl: String = "",
    val publishedAt: Long = 0L,
)

data class NewsSnapshot(
    val items: List<NewsItem> = emptyList(),
    val fetchedAt: Long = 0L,
)

/** Описание RSS-ленты: id для настроек, подпись издания и URL фида. */
data class NewsSource(val id: String, val title: String, val url: String)

/**
 * Виджет «Новости»: независимые RSS-ленты, разбор через XmlPullParser.
 *
 * Обновление — не чаще раза в 30 минут; последний удачный дамп кладём в
 * SharedPreferences, поэтому без сети виджет показывает последние новости.
 * Картинки берём из enclosure / media:content / media:thumbnail, а если их нет —
 * пытаемся вытащить <img> из description.
 */
object NewsProvider {

    private const val TAG = "NewsProvider"
    private const val PREFS = "news_prefs"
    private const val KEY_DATA = "data"
    private const val KEY_AT = "at"
    private const val MAX_ITEMS = 60

    /** Кэш живёт 30 минут: ровно период фонового обновления виджета. */
    const val TTL_MS = 30 * 60_000L

    val SOURCES: List<NewsSource> = listOf(
        NewsSource("meduza", "Meduza", "https://meduza.io/rss/all"),
        NewsSource("novaya", "Novaya Gazeta Europe", "https://novayagazeta.eu/feed/rss"),
        NewsSource("bbc", "BBC Russian", "https://feeds.bbci.co.uk/russian/rss.xml"),
        NewsSource("guardian", "The Guardian", "https://www.theguardian.com/world/rss"),
    )

    val DEFAULT_SOURCES: List<String> = SOURCES.map { it.id }

    fun cached(context: Context): NewsSnapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_AT, 0L)
        val raw = prefs.getString(KEY_DATA, null) ?: return NewsSnapshot(fetchedAt = at)
        val items = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        NewsItem(
                            title = o.optString("title"),
                            source = o.optString("source"),
                            url = o.optString("url"),
                            imageUrl = o.optString("image"),
                            publishedAt = o.optLong("published"),
                        ),
                    )
                }
            }
        }.getOrElse {
            Log.w(TAG, "cache parse failed: ${it.message}")
            emptyList()
        }
        return NewsSnapshot(items, at)
    }

    /** Свежий кэш (моложе TTL) — без сети; иначе качаем и на ошибке отдаём старый. */
    suspend fun load(context: Context, sourceIds: List<String>): NewsSnapshot {
        val cache = cached(context)
        if (cache.items.isNotEmpty() && System.currentTimeMillis() - cache.fetchedAt < TTL_MS) {
            return cache
        }
        return fetch(context, sourceIds).takeIf { it.items.isNotEmpty() } ?: cache
    }

    suspend fun fetch(context: Context, sourceIds: List<String>): NewsSnapshot = withContext(Dispatchers.IO) {
        val selected = SOURCES.filter { it.id in sourceIds }.ifEmpty { SOURCES }
        val collected = ArrayList<NewsItem>()
        for (source in selected) {
            val one = runCatching { fetchOne(source) }
                .onFailure { Log.w(TAG, "${source.id} failed: ${it.message}") }
                .getOrDefault(emptyList())
            Log.i(TAG, "${source.id}: ${one.size} items")
            collected += one
        }
        val merged = collected
            .filter { it.title.isNotBlank() && it.url.isNotBlank() }
            .distinctBy { it.url }
            .sortedByDescending { it.publishedAt }
            .take(MAX_ITEMS)
        val snapshot = NewsSnapshot(merged, System.currentTimeMillis())
        if (merged.isNotEmpty()) save(context, snapshot)
        Log.i(TAG, "merged: ${merged.size} items from ${selected.size} sources")
        snapshot
    }

    private fun save(context: Context, snapshot: NewsSnapshot) {
        val arr = JSONArray()
        snapshot.items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("title", item.title)
                    .put("source", item.source)
                    .put("url", item.url)
                    .put("image", item.imageUrl)
                    .put("published", item.publishedAt),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_DATA, arr.toString())
            .putLong(KEY_AT, snapshot.fetchedAt)
            .apply()
    }

    // ------------------------------------------------------------------ сеть

    private fun fetchOne(source: NewsSource): List<NewsItem> {
        val connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Google Streamer) MyTvLauncher/3.5",
            )
        }
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            val bytes = connection.inputStream.use { it.readBytes() }
            return parseFeed(bytes, source)
        } finally {
            connection.disconnect()
        }
    }

    // ------------------------------------------------------------------ XML

    internal fun parseFeed(bytes: ByteArray, source: NewsSource): List<NewsItem> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), null)

        val out = ArrayList<NewsItem>()
        var inItem = false
        var title = ""
        var link = ""
        // Обложку выбираем не «первую попавшуюся», а самую крупную:
        // media:content (полный размер) → media:thumbnail (превью 480px) → enclosure → <img>.
        var contentImage = ""
        var contentWidth = 0
        var thumbImage = ""
        var thumbWidth = 0
        var enclosureImage = ""
        var description = ""
        var publishedAt = 0L

        fun pick(url: String, width: Int, current: String, currentWidth: Int): Boolean {
            if (url.isBlank()) return false
            if (current.isBlank()) return true
            return width > currentWidth
        }

        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':').lowercase(Locale.ROOT)) {
                    "item", "entry" -> {
                        inItem = true
                        title = ""
                        link = ""
                        contentImage = ""
                        contentWidth = 0
                        thumbImage = ""
                        thumbWidth = 0
                        enclosureImage = ""
                        description = ""
                        publishedAt = 0L
                    }

                    "title" -> if (inItem) title = parser.nextText().trim()

                    "link" -> if (inItem) {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) {
                            val rel = parser.getAttributeValue(null, "rel")
                            if (link.isBlank() || rel == "alternate") link = href.trim()
                        } else {
                            val text = runCatching { parser.nextText() }.getOrDefault("").trim()
                            if (text.isNotBlank()) link = text
                        }
                    }

                    "pubdate", "published", "updated" -> if (inItem) {
                        val raw = runCatching { parser.nextText() }.getOrDefault("")
                        if (publishedAt == 0L) publishedAt = parseDate(raw)
                    }

                    "enclosure" -> if (inItem) {
                        val url = parser.getAttributeValue(null, "url")
                        val type = parser.getAttributeValue(null, "type") ?: ""
                        if (!url.isNullOrBlank() && (type.startsWith("image") || type.isBlank())) {
                            if (enclosureImage.isBlank()) enclosureImage = url
                        }
                    }

                    // media:content (полный размер) и media:thumbnail (превью 480px).
                    "content", "thumbnail" -> if (inItem) {
                        val url = parser.getAttributeValue(null, "url")
                        val width = parser.getAttributeValue(null, "width")?.toIntOrNull() ?: 0
                        if (!url.isNullOrBlank()) {
                            if (parser.name.substringAfter(':').equals("thumbnail", true)) {
                                if (pick(url, width, thumbImage, thumbWidth)) {
                                    thumbImage = url
                                    thumbWidth = width
                                }
                            } else if (pick(url, width, contentImage, contentWidth)) {
                                contentImage = url
                                contentWidth = width
                            }
                        }
                    }

                    "description", "summary" -> if (inItem) {
                        description = runCatching { parser.nextText() }.getOrDefault("")
                    }
                }

                XmlPullParser.END_TAG -> if (
                    parser.name.substringAfter(':').equals("item", true) ||
                    parser.name.substringAfter(':').equals("entry", true)
                ) {
                    inItem = false
                    if (title.isNotBlank() && link.isNotBlank()) {
                        val best = contentImage.ifBlank { thumbImage }.ifBlank { enclosureImage }
                            .ifBlank { imageFromHtml(description) }
                        out += NewsItem(
                            title = title,
                            source = source.title,
                            url = absolutize(link, source.url),
                            imageUrl = absolutize(best, source.url),
                            publishedAt = publishedAt,
                        )
                    }
                }
            }
            parser.next()
        }
        return out
    }

    /** Самый крупный <img> из description: у BBC, например, thumbnail мелкий, а в HTML есть 1024px. */
    /**
     * RSS иногда отдаёт относительные ссылки («/world/2026/...»). Склеиваем их с
     * доменом ленты, иначе ACTION_VIEW открывает главную страницу браузера.
     */
    private fun absolutize(url: String, base: String): String {
        if (url.isBlank()) return ""
        val u = url.trim()
        if (u.startsWith("http://", true) || u.startsWith("https://", true)) return u
        return runCatching { java.net.URI(base).resolve(u).toString() }.getOrDefault(u)
    }

    private fun imageFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val tags = Regex("""<img[^>]*>""", RegexOption.IGNORE_CASE).findAll(html)
        var best = ""
        var bestWidth = -1
        for (tag in tags) {
            val raw = tag.value
            val src = Regex("""src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (src.isBlank()) continue
            val width = Regex("""width=["']?(\d+)""", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            if (best.isBlank() || width > bestWidth) {
                best = src
                bestWidth = width
            }
        }
        return best
    }

    private fun parseDate(raw: String?): Long {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm zzz",
            "dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).parse(value)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return runCatching { java.time.Instant.parse(value).toEpochMilli() }.getOrDefault(0L)
    }

    /** «2 часа назад» для подписи под заголовком. */
    fun relativeTime(publishedAt: Long, now: Long = System.currentTimeMillis()): String {
        if (publishedAt <= 0L) return "недавно"
        val diff = now - publishedAt
        if (diff < 60_000L) return "только что"
        val minutes = diff / 60_000L
        if (minutes < 60) return "$minutes мин назад"
        val hours = minutes / 60
        if (hours < 24) return "$hours ч назад"
        val days = hours / 24
        return when (days) {
            1L -> "вчера"
            in 2L..6L -> "$days дн назад"
            else -> SimpleDateFormat("d MMM", Locale("ru")).format(java.util.Date(publishedAt))
        }
    }
}
