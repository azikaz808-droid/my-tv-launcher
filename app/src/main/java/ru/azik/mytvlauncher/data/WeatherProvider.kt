package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class WeatherInfo(
    val temperature: Int,
    val code: Int,
    val fetchedAt: Long
) {
    val symbol: String get() = WeatherProvider.symbolFor(code)
    val description: String get() = WeatherProvider.descriptionFor(code)
}

/**
 * Погода для Смоленска через Open-Meteo (бесплатно, без ключей и регистрации).
 *
 * Значение кэшируется в SharedPreferences: если сети нет (или часы сбиты и TLS не проходит),
 * на экране остаётся последняя известная температура, а не пустое место.
 */
object WeatherProvider {

    private const val TAG = "WeatherProvider"
    private const val PREFS = "weather_prefs"
    private const val KEY_TEMP = "temp"
    private const val KEY_CODE = "code"
    private const val KEY_AT = "at"

    const val CITY = "Смоленск"

    private const val LATITUDE = "54.7818"
    private const val LONGITUDE = "32.0401"
    private const val ENDPOINT =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$LATITUDE&longitude=$LONGITUDE" +
            "&current=temperature_2m,weather_code&timezone=Europe%2FMoscow"

    private const val TTL_MS = 10 * 60 * 1000L

    fun cached(context: Context): WeatherInfo? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_TEMP)) return null
        return WeatherInfo(
            temperature = prefs.getInt(KEY_TEMP, 0),
            code = prefs.getInt(KEY_CODE, -1),
            fetchedAt = prefs.getLong(KEY_AT, 0L)
        )
    }

    fun isStale(info: WeatherInfo?): Boolean =
        info == null || System.currentTimeMillis() - info.fetchedAt > TTL_MS

    /** Возвращает свежую погоду или null, если сеть недоступна. */
    suspend fun fetch(context: Context): WeatherInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MyTVLauncher/1.2")
            }
            if (connection.responseCode !in 200..299) {
                Log.w(TAG, "Open-Meteo ответил ${connection.responseCode}")
                return@withContext null
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val info = WeatherInfo(
                temperature = current.getDouble("temperature_2m").roundToInt(),
                code = current.optInt("weather_code", -1),
                fetchedAt = System.currentTimeMillis()
            )

            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_TEMP, info.temperature)
                .putInt(KEY_CODE, info.code)
                .putLong(KEY_AT, info.fetchedAt)
                .apply()

            info
        } catch (error: Exception) {
            Log.w(TAG, "не удалось получить погоду", error)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Короткий символ для плитки: ☀, ⛅, ☁, 🌧, ❄ и т. п. */
    fun symbolFor(code: Int): String = when (code) {
        0 -> "☀"
        1 -> "🌤"
        2 -> "⛅"
        3 -> "☁"
        45, 48 -> "🌫"
        51, 53, 55, 56, 57 -> "🌦"
        61, 63, 65, 66, 67 -> "🌧"
        71, 73, 75, 77 -> "❄"
        80, 81, 82 -> "🌧"
        85, 86 -> "🌨"
        95, 96, 99 -> "⛈"
        else -> "🌡"
    }

    fun descriptionFor(code: Int): String = when (code) {
        0 -> "ясно"
        1 -> "в основном ясно"
        2 -> "переменная облачность"
        3 -> "пасмурно"
        45, 48 -> "туман"
        51, 53, 55, 56, 57 -> "морось"
        61, 63, 65, 66, 67 -> "дождь"
        71, 73, 75, 77 -> "снег"
        80, 81, 82 -> "ливень"
        85, 86 -> "снегопад"
        95, 96, 99 -> "гроза"
        else -> "—"
    }
}
