package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.net.URLEncoder

/**
 * Находит YouTube-идентификатор ролика по его точному названию.
 *
 * Служба доступности отдаёт из NoDpiTube только текст карточки (заголовок, канал,
 * просмотры, длительность), а для прямого запуска ролика нужен videoId. Запрашиваем
 * страницу поиска YouTube (или тот же поиск через innertube) и берём первый
 * videoRenderer: для точного названия первым идёт именно искомый ролик.
 */
object YouTubeResolver {

    private const val TAG = "YouTubeResolver"
    private const val PREFS = "yt_resolve"
    private const val TTL_MS = 7L * 24 * 3600 * 1000
    /** Локальный прокси NoDpiTube: приложение ходит в YouTube со своими токенами. */
    private const val PROXY_HOST = "127.0.0.1"
    private const val PROXY_PORT = 8881

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; ross) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Safari/537.36"

    /** `"videoId": "XXXXXXXXXXX"` — с любыми пробелами после двоеточия. */
    private val videoIdRegex = Regex("videoId\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"")

    fun thumbUrl(id: String): String = "https://i.ytimg.com/vi/$id/mqdefault.jpg"

    /**
     * Синхронно подставляет обложки из кэша (без сети) — чтобы при возврате на
     * рабочий стол карточки сразу рисовались с картинками, без «букв-заглушек».
     */
    fun applyCached(context: Context, videos: List<YtVideo>): List<YtVideo> =
        videos.map { video ->
            if (video.thumbnail.isNotBlank()) video
            else cachedId(context, video.title)
                ?.let { video.copy(id = it, thumbnail = thumbUrl(it)) }
                ?: video
        }

    /** Уже найденный ранее идентификатор (без сети). */
    fun cachedId(context: Context, title: String): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = key(title)
        if (System.currentTimeMillis() - prefs.getLong("at_$key", 0L) > TTL_MS) return null
        return prefs.getString("id_$key", null)?.takeIf { it.length == 11 }
    }

    /** Обложка из кэша — можно рисовать сразу, до сетевого поиска. */
    fun cachedThumb(context: Context, title: String): String =
        cachedId(context, title)?.let { thumbUrl(it) }.orEmpty()

    /** Блокирующий сетевой вызов: только из Dispatchers.IO. */
    fun resolve(context: Context, title: String): String? {
        cachedId(context, title)?.let { return it }
        val id = searchId(title)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (id != null) {
            prefs.edit()
                .putString("id_${key(title)}", id)
                .putLong("at_${key(title)}", System.currentTimeMillis())
                .apply()
            Log.i(TAG, "resolved '${title.take(40)}' -> $id")
        } else {
            Log.w(TAG, "not resolved: '${title.take(40)}'")
        }
        return id
    }

    private fun key(title: String): String =
        Integer.toHexString(title.trim().lowercase().hashCode())

    private fun searchId(title: String): String? {
        // Сначала точное название, затем укороченное (a11y иногда обрезает заголовок «…»).
        shortQuery(title)?.let { short ->
            searchIdOnce(short)?.let { return it }
        }
        return searchIdOnce(title)
    }

    private fun shortQuery(title: String): String? {
        val clean = title.replace("…", " ").trim()
        if (clean.length <= 70) return null
        return clean.take(60).trim()
    }

    private fun searchIdOnce(title: String): String? {
        innertube(title)?.let { return it }
        return proxied(title)
    }

    /** POST к innertube без HTML-страницы (быстро и без прокси). */
    private fun innertube(title: String): String? =
        runCatching { postInnerTube(title, false) }
            .onFailure { Log.w(TAG, "innertube failed: ${it.message}") }
            .getOrNull()
            ?.let { body ->
                val hit = videoIdRegex.find(body)
                Log.i(TAG, "json len=${body.length} hit=${hit?.value}")
                hit?.groupValues?.get(1)
            }

    /** Пробуем ходить напрямую, а если YouTube отдаёт пусто — через прокси NoDpiTube. */
    private fun direct(title: String): String? {
        val query = URLEncoder.encode(title, "UTF-8")
        runCatching { get("https://www.youtube.com/results?search_query=$query&hl=ru&gl=RU") }
            .onFailure { Log.w(TAG, "http failed: ${it.message}") }
            .getOrNull()
            ?.let { body ->
                val hit = videoIdRegex.find(body)
                Log.d(TAG, "html len=${body.length} hit=${hit?.value} head=${body.replace("\n", " ").take(200)} ctx=" + body.substringAfter("videoId", "").take(90) + "}")
                hit?.groupValues?.get(1)
            }
            ?.let { return it }
        runCatching { postInnerTube(title, false) }
            .onFailure { Log.w(TAG, "innertube failed: ${it.message}") }
            .getOrNull()
            ?.let { body ->
                val hit = videoIdRegex.find(body)
                Log.d(TAG, "json len=${body.length} hit=${hit?.value} head=${body.replace("\n", " ").take(300)} ctx=" + body.substringAfter("videoId", "").take(90) + "}")
                hit?.groupValues?.get(1)
            }
            ?.let { return it }
        return null
    }

    private fun proxied(title: String): String? {
        val query = URLEncoder.encode(title, "UTF-8")
        runCatching { postInnerTube(title, true) }
            .onFailure { Log.w(TAG, "proxy innertube failed: ${it.message}") }
            .getOrNull()
            ?.let { body ->
                val hit = videoIdRegex.find(body)
                Log.d(TAG, "proxy json len=${body.length} hit=${hit?.value}")
                hit?.groupValues?.get(1)
            }
            ?.let { return it }
        return null
    }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 3_000
            readTimeout = 5_000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Cookie", "SOCS=CAI; CONSENT=YES+cb")
        }
        try {
            Log.i(TAG, "GET ${url.take(80)} code=${conn.responseCode}")
            if (conn.responseCode !in 200..299) return ""
            return readUrl(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun postInnerTube(query: String, useProxy: Boolean): String {
        val safeQuery = query.replace("\\", "\\\\").replace("\"", "\\\"")
        val body = "{\"context\":{\"client\":{\"clientName\":\"WEB\"," +
            "\"clientVersion\":\"2.20240101.00.00\",\"hl\":\"ru\",\"gl\":\"RU\"}}," +
            "\"query\":\"$safeQuery\"}"
        val target = URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
        val conn = (if (useProxy) {
            target.openConnection(Proxy(Proxy.Type.HTTP, InetSocketAddress(PROXY_HOST, PROXY_PORT)))
        } else {
            target.openConnection()
        } as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 2_500
            readTimeout = 3_500
            doOutput = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9")
            setRequestProperty("Cookie", "SOCS=CAI; CONSENT=YES+cb")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            Log.d(TAG, "POST innertube code=${conn.responseCode}")
            if (conn.responseCode !in 200..299) return ""
            return readUrl(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun readUrl(conn: HttpURLConnection): String {
        val out = ByteArrayOutputStream()
        conn.inputStream.use { input ->
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (total < 2_000_000) {
                val read = input.read(buf)
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
        }
        return out.toString("UTF-8")
    }
}
