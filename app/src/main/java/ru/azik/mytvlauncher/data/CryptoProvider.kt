package ru.azik.mytvlauncher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CoinQuote(val symbol: String, val usd: Double)

data class CryptoSnapshot(
    val quotes: List<CoinQuote>,
    val vthoPerVet: Double,
    val fetchedAt: Long,
)

/**
 * Курсы с CoinGecko: BTC, ETH, VET, ETHFI, ENA к USDT (USDT≈USD, поэтому берём usd)
 * и кросскурс VTHO/VET.
 */
object CryptoProvider {
    private const val PREFS = "crypto_prefs"
    private const val KEY_SYMBOL = "symbol"
    private const val KEY_USD = "usd"
    private const val KEY_RATIO = "ratio"
    private const val KEY_AT = "at"

    private const val ENDPOINT =
        "https://api.coingecko.com/api/v3/simple/price" +
            "?ids=bitcoin,ethereum,vechain,vethor-token,ether-fi,ethena,dogecoin,monero" +
            "&vs_currencies=usd"

    private const val CACHE_TTL_MS = 5 * 60_000L

    private val ORDER = listOf(
        "bitcoin", "ethereum", "vechain", "ether-fi", "ethena",
        "vethor-token", "dogecoin", "monero",
    )
    private val TITLES = mapOf(
        "bitcoin" to "BTC",
        "ethereum" to "ETH",
        "vechain" to "VET",
        "ether-fi" to "ETHFI",
        "ethena" to "ENA",
        "vethor-token" to "VTHO",
        "dogecoin" to "DOGE",
        "monero" to "XMR",
    )

    fun cached(context: Context): CryptoSnapshot? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ratio = prefs.getFloat(KEY_RATIO, 0f).toDouble()
        if (ratio <= 0.0) return null
        val quotes = ArrayList<CoinQuote>()
        for (id in ORDER) {
            val symbol = TITLES[id] ?: id
            val usd = prefs.getFloat("$KEY_USD:$symbol", 0f).toDouble()
            if (usd > 0.0) quotes.add(CoinQuote(symbol, usd))
        }
        if (quotes.isEmpty()) return null
        return CryptoSnapshot(quotes, ratio, prefs.getLong(KEY_AT, 0L))
    }

    fun isStale(snapshot: CryptoSnapshot?): Boolean =
        snapshot == null || System.currentTimeMillis() - snapshot.fetchedAt > CACHE_TTL_MS

    suspend fun fetch(context: Context): CryptoSnapshot? = withContext(Dispatchers.IO) {
        val body = httpGet(ENDPOINT) ?: return@withContext null
        try {
            val root = JSONObject(body)
            val quotes = ArrayList<CoinQuote>()
            for (id in ORDER) {
                val symbol = TITLES[id] ?: id
                val usd = root.optJSONObject(id)?.optDouble("usd", 0.0) ?: 0.0
                if (usd > 0.0) quotes.add(CoinQuote(symbol, usd))
            }
            val vet = quotes.firstOrNull { it.symbol == "VET" }?.usd ?: 0.0
            val vtho = quotes.firstOrNull { it.symbol == "VTHO" }?.usd ?: 0.0
            if (vet <= 0.0 || vtho <= 0.0) return@withContext null
            val ratio = vtho / vet

            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            editor.putFloat(KEY_RATIO, ratio.toFloat())
            editor.putLong(KEY_AT, System.currentTimeMillis())
            for (quote in quotes) {
                editor.putFloat("$KEY_USD:${quote.symbol}", quote.usd.toFloat())
            }
            editor.apply()
            CryptoSnapshot(quotes, ratio, System.currentTimeMillis())
        } catch (e: Exception) {
            null
        }
    }

    private fun httpGet(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MyTVLauncher/2.0")
            }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun formatPrice(value: Double): String = when {
        value >= 1000 -> String.format("$%,.0f", value)
        value >= 1 -> String.format("$%.2f", value)
        value >= 0.01 -> String.format("$%.4f", value)
        else -> String.format("$%.6f", value)
    }
}
