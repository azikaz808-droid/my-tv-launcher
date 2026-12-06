package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Новинки кино для виджетов Seena/Alpac.
 * Основной источник — TMDB (нужен бесплатный токен, вводится в настройках лаунчера).
 * Запасной — публичный TVMaze без ключа, чтобы виджет не оставался пустым.
 */
data class MovieItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val poster: String?,
    val rating: String,
)

object MoviesProvider {

    private const val PREFS = "movies_prefs"
    private const val KEY_CACHE = "items"
    private const val KEY_AT = "at"
    private const val TTL_MS = 60 * 60_000L

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun cached(context: Context): List<MovieItem> {
        val raw = prefs(context).getString(KEY_CACHE, null) ?: return emptyList()
        return parseCache(raw)
    }

    fun isStale(context: Context): Boolean =
        System.currentTimeMillis() - prefs(context).getLong(KEY_AT, 0L) > TTL_MS

    fun fetch(context: Context, tmdbToken: String): List<MovieItem>? {
        val items = if (tmdbToken.isNotBlank()) tmdbTrending(tmdbToken) ?: tvmazeFallback() else tvmazeFallback()
        if (items.isNullOrEmpty()) return null
        prefs(context).edit()
            .putString(KEY_CACHE, serialize(items))
            .putLong(KEY_AT, System.currentTimeMillis())
            .apply()
        return items
    }

    private fun tmdbTrending(token: String): List<MovieItem>? = try {
        val url = "https://api.themoviedb.org/3/trending/movie/week?language=ru-RU"
        val json = JSONObject(download(url, mapOf("Authorization" to "Bearer $token", "Accept" to "application/json")))
        val results = json.optJSONArray("results") ?: JSONArray()
        buildList {
            for (i in 0 until minOf(results.length(), 12)) {
                val o = results.optJSONObject(i) ?: continue
                val title = o.optString("title").ifBlank { o.optString("original_title") }
                if (title.isBlank()) continue
                val path = o.optString("poster_path")
                val rating = o.optDouble("vote_average", 0.0)
                add(
                    MovieItem(
                        id = o.optInt("id").toString(),
                        title = title,
                        subtitle = o.optString("release_date").take(4),
                        poster = if (path.isNotEmpty() && path != "null") "https://image.tmdb.org/t/p/w342$path" else null,
                        rating = if (rating > 0) String.format("%.1f", rating) else "",
                    )
                )
            }
        }
    } catch (t: Throwable) {
        null
    }

    private fun tvmazeFallback(): List<MovieItem>? = try {
        val url = "https://api.tvmaze.com/shows?page=0"
        val arr = JSONArray(download(url, emptyMap()))
        buildList {
            for (i in 0 until minOf(arr.length(), 12)) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name")
                if (name.isBlank()) continue
                val img = o.optJSONObject("image")?.optString("medium")
                val rating = o.optJSONObject("rating")?.optDouble("average", 0.0) ?: 0.0
                add(
                    MovieItem(
                        id = o.optInt("id").toString(),
                        title = name,
                        subtitle = o.optString("premiered").take(4),
                        poster = img?.takeIf { it.isNotBlank() && it != "null" },
                        rating = if (rating > 0) String.format("%.1f", rating) else "",
                    )
                )
            }
        }
    } catch (t: Throwable) {
        null
    }

    private fun download(url: String, headers: Map<String, String>): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "MyTVBox/2.6.5")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun serialize(items: List<MovieItem>): String = items.joinToString("\n") { m ->
        listOf(m.id, m.title.replace("\n", " "), m.subtitle, m.poster ?: "", m.rating)
            .joinToString("\t")
    }

    private fun parseCache(raw: String): List<MovieItem> = raw.lineSequence().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < 5) return@mapNotNull null
        MovieItem(p[0], p[1], p[2], p[3].takeIf { it.isNotBlank() }, p[4])
    }.toList()

    /** Пакет приложения, в котором открывать фильм. */
    fun packageFor(widgetId: String): String = when (widgetId) {
        "movies_seena" -> "com.seena.app"
        "movies_alpac" -> "cc.alcopa.tv"
        else -> "com.seena.app"
    }

    fun titleFor(widgetId: String): String = when (widgetId) {
        "movies_seena" -> "Seena · новинки"
        "movies_alpac" -> "Alpac · топ фильмов"
        else -> "Новинки кино"
    }

    @Suppress("unused")
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
