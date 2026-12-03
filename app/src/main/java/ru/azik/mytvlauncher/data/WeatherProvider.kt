package ru.azik.mytvlauncher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DayForecast(
    val label: String,
    val tMax: Int,
    val tMin: Int,
    val code: Int,
    val precipProb: Int,
) {
    val symbol: String get() = WeatherProvider.symbolFor(code)
}

data class WeatherInfo(
    val temp: Int,
    val feelsLike: Int,
    val code: Int,
    val humidity: Int,
    val windSpeed: Int,
    val pressureMmHg: Int,
    val days: List<DayForecast>,
    val fetchedAt: Long,
) {
    val symbol: String get() = WeatherProvider.symbolFor(code)
    val description: String get() = WeatherProvider.descriptionFor(code)
}

object WeatherProvider {
    const val CITY = "Смоленск"
    private const val LAT = 54.7818
    private const val LON = 32.0401
    private const val PREFS = "weather_prefs"
    private const val KEY_TEMP = "temp"
    private const val KEY_FEELS = "feels"
    private const val KEY_CODE = "code"
    private const val KEY_HUMIDITY = "humidity"
    private const val KEY_WIND = "wind"
    private const val KEY_PRESSURE = "pressure"
    private const val KEY_AT = "at"
    private const val KEY_DAYS = "days"

    /** Open-Meteo отдаёт давление в hPa; в мм рт. ст. переводим коэффициентом 0.75006. */
    private const val HPA_TO_MMHG = 0.75006

    private const val ENDPOINT =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$LAT&longitude=$LON" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,surface_pressure,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
            "&forecast_days=7&timezone=Europe%2FMoscow"

    private const val TTL_MS = 10 * 60_000L
    private val dayFormat = SimpleDateFormat("dd.MM", Locale("ru"))
    private val weekFormat = SimpleDateFormat("EEE", Locale("ru"))

    fun cached(context: Context): WeatherInfo? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val temp = prefs.getInt(KEY_TEMP, Int.MIN_VALUE)
        if (temp == Int.MIN_VALUE) return null
        return WeatherInfo(
            temp = temp,
            feelsLike = prefs.getInt(KEY_FEELS, temp),
            code = prefs.getInt(KEY_CODE, 0),
            humidity = prefs.getInt(KEY_HUMIDITY, 0),
            windSpeed = prefs.getInt(KEY_WIND, 0),
            pressureMmHg = prefs.getInt(KEY_PRESSURE, 0),
            days = decodeDays(prefs.getString(KEY_DAYS, null)),
            fetchedAt = prefs.getLong(KEY_AT, 0L),
        )
    }

    fun isStale(info: WeatherInfo?): Boolean =
        info == null || System.currentTimeMillis() - info.fetchedAt > TTL_MS

    suspend fun fetch(context: Context): WeatherInfo? = withContext(Dispatchers.IO) {
        val body = httpGet(ENDPOINT) ?: return@withContext null
        try {
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val temp = Math.round(current.getDouble("temperature_2m")).toInt()
            val feels = Math.round(
                current.optDouble("apparent_temperature", current.getDouble("temperature_2m"))
            ).toInt()
            val code = current.optInt("weather_code", 0)
            val humidity = Math.round(current.optDouble("relative_humidity_2m", 0.0)).toInt()
            val windMs = Math.round(current.optDouble("wind_speed_10m", 0.0) / 3.6).toInt()
            val pressure = Math.round(
                current.optDouble("surface_pressure", 0.0) * HPA_TO_MMHG
            ).toInt()

            val daily = root.optJSONObject("daily")
            val days = ArrayList<DayForecast>()
            if (daily != null) {
                val times = daily.optJSONArray("time") ?: JSONArray()
                val maxes = daily.optJSONArray("temperature_2m_max") ?: JSONArray()
                val mins = daily.optJSONArray("temperature_2m_min") ?: JSONArray()
                val probs = daily.optJSONArray("precipitation_probability_max") ?: JSONArray()
                val codes = daily.optJSONArray("weather_code") ?: JSONArray()
                val count = minOf(
                    times.length(), maxes.length(), mins.length(), codes.length()
                )
                for (i in 0 until count) {
                    val date = parseDay(times.optString(i))
                    val label = if (i == 0) "сегодня" else weekFormat.format(date)
                    days.add(
                        DayForecast(
                            label = label,
                            tMax = Math.round(maxes.optDouble(i, 0.0)).toInt(),
                            tMin = Math.round(mins.optDouble(i, 0.0)).toInt(),
                            code = codes.optInt(i, 0),
                            precipProb = Math.round(probs.optDouble(i, 0.0)).toInt(),
                        )
                    )
                }
            }

            val info = WeatherInfo(
                temp = temp,
                feelsLike = feels,
                code = code,
                humidity = humidity,
                windSpeed = windMs,
                pressureMmHg = pressure,
                days = days,
                fetchedAt = System.currentTimeMillis(),
            )
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_TEMP, temp)
                .putInt(KEY_FEELS, feels)
                .putInt(KEY_CODE, code)
                .putInt(KEY_HUMIDITY, humidity)
                .putInt(KEY_WIND, windMs)
                .putInt(KEY_PRESSURE, pressure)
                .putString(KEY_DAYS, encodeDays(days))
                .putLong(KEY_AT, info.fetchedAt)
                .apply()
            info
        } catch (e: Exception) {
            null
        }
    }

    private fun parseDay(value: String): Date = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value) ?: Date()
    } catch (e: Exception) {
        Date()
    }

    private fun encodeDays(days: List<DayForecast>): String {
        val array = JSONArray()
        for (day in days) {
            val item = JSONObject()
            item.put("l", day.label)
            item.put("x", day.tMax)
            item.put("n", day.tMin)
            item.put("c", day.code)
            item.put("p", day.precipProb)
            array.put(item)
        }
        return array.toString()
    }

    private fun decodeDays(raw: String?): List<DayForecast> {
        if (raw.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                DayForecast(
                    label = item.optString("l"),
                    tMax = item.optInt("x"),
                    tMin = item.optInt("n"),
                    code = item.optInt("c"),
                    precipProb = item.optInt("p"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun httpGet(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
            }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun symbolFor(code: Int): String = when (code) {
        0 -> "☀"
        1, 2 -> "🌤"
        3 -> "☁"
        45, 48 -> "🌫"
        51, 53, 55, 56, 57 -> "🌦"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧"
        71, 73, 75, 77, 85, 86 -> "❄"
        95, 96, 99 -> "⛈"
        else -> "🌡"
    }

    fun descriptionFor(code: Int): String = when (code) {
        0 -> "Ясно"
        1 -> "Преимущественно ясно"
        2 -> "Переменная облачность"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        51, 53, 55 -> "Морось"
        56, 57 -> "Ледяная морось"
        61, 63, 65 -> "Дождь"
        66, 67 -> "Ледяной дождь"
        71, 73, 75, 77 -> "Снег"
        80, 81, 82 -> "Ливень"
        85, 86 -> "Снегопад"
        95 -> "Гроза"
        96, 99 -> "Гроза с градом"
        else -> "—"
    }

    fun formatDay(date: Long): String = dayFormat.format(Date(date))
}
