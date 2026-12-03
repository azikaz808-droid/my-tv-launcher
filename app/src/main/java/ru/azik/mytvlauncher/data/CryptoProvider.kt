package ru.azik.mytvlauncher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

/** Одна монета в виджете: цена, изменение за 24 ч, спарклайн 7 дней и логотип. */
data class CoinQuote(
    val symbol: String,
    val name: String,
    val usd: Double,
    val change24: Double,
    val spark: List<Float>,
    val iconUrl: String?,
    val badge: String? = null,
)

data class CryptoSnapshot(
    val quotes: List<CoinQuote>,
    val vthoPerVet: Double,
    val vthoPerVetSpark: List<Float>,
    val fetchedAt: Long,
)

/**
 * Один запрос `/coins/markets` отдаёт сразу цену, % за 24 ч, спарклайн 168 точек и URL иконки.
 * Кэш — сырой JSON в prefs, TTL 10 минут, поэтому оффлайн виджет продолжает жить.
 */
object CryptoProvider {
    private const val PREFS = "crypto_prefs"
    private const val KEY_JSON = "markets_json"
    private const val KEY_AT = "markets_at"
    private const val TTL_MS = 10 * 60 * 1000L

    private const val IDS =
        "bitcoin,ethereum,vechain,ether-fi,ethena,vethor-token,dogecoin,monero,cardano,ripple,the-open-network,hyperliquid,solana,pax-gold,pepe,litecoin,binancecoin"
    private const val ENDPOINT =
        "https://api.coingecko.com/api/v3/coins/markets" +
            "?vs_currency=usd&ids=$IDS&order=market_cap_desc" +
            "&sparkline=true&price_change_percentage=24h"

    private val ORDER = listOf(
        "BTC", "ETH", "VET", "ETHFI", "ENA", "VTHO", "DOGE", "XMR",
        "ADA", "XRP", "TON", "HYPE", "SOL", "PAXG", "PEPE", "LTC", "BNB",
    )
    private val NAMES = mapOf(
        "BTC" to "Bitcoin",
        "ETH" to "Ethereum",
        "VET" to "VeChain",
        "ETHFI" to "Ether.fi",
        "ENA" to "Ethena",
        "VTHO" to "VeThor Token",
        "DOGE" to "Dogecoin",
        "XMR" to "Monero",
        "ADA" to "Cardano",
        "XRP" to "XRP",
        "TON" to "Toncoin (GRAM)",
        "HYPE" to "Hyperliquid",
        "SOL" to "Solana",
        "PAXG" to "PAX Gold",
        "PEPE" to "Pepe",
        "LTC" to "Litecoin",
        "BNB" to "BNB",
    )
    private val BADGES = mapOf("VTHO" to "USDT", "DOGE" to "USDT", "XMR" to "USDT")

    fun displayName(symbol: String): String = when {
        symbol == "TON" -> "GRAM"
        symbol in BADGES -> "$symbol/USDT"
        else -> symbol
    }

    fun subtitle(symbol: String): String = NAMES[symbol] ?: symbol

    fun cached(context: Context): CryptoSnapshot? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_JSON, null) ?: return null
        val at = prefs.getLong(KEY_AT, 0L)
        if (at == 0L) return null
        return runCatching { parse(json, at) }.getOrNull()
    }

    fun isStale(snapshot: CryptoSnapshot?): Boolean =
        snapshot == null || System.currentTimeMillis() - snapshot.fetchedAt > TTL_MS

    suspend fun fetch(context: Context): CryptoSnapshot? = withContext(Dispatchers.IO) {
        val raw = runCatching { httpGet(ENDPOINT) }.getOrNull() ?: return@withContext null
        val at = System.currentTimeMillis()
        val parsed = runCatching { parse(raw, at) }.getOrNull() ?: return@withContext null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_JSON, raw)
            .putLong(KEY_AT, at)
            .apply()
        parsed
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MyTvLauncher/2.4")
        }
        try {
            if (connection.responseCode != 200) error("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(raw: String, at: Long): CryptoSnapshot {
        val array = JSONArray(raw)
        val bySymbol = HashMap<String, JSONObject>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            var symbol = obj.optString("symbol").uppercase(Locale.US)
            if (symbol == "GRAM") symbol = "TON"
            if (symbol.isNotEmpty()) bySymbol[symbol] = obj
        }
        val quotes = ArrayList<CoinQuote>()
        for (symbol in ORDER) {
            val obj = bySymbol[symbol] ?: continue
            val spark = obj.optJSONObject("sparkline_in_7d")
                ?.optJSONArray("price")
                ?.toFloatList()
                ?: emptyList()
            quotes += CoinQuote(
                symbol = symbol,
                name = NAMES[symbol] ?: symbol,
                usd = obj.optDouble("current_price", 0.0),
                change24 = obj.optDouble("price_change_percentage_24h", 0.0),
                spark = spark,
                iconUrl = obj.optString("image").takeIf { it.startsWith("http") },
                badge = BADGES[symbol],
            )
        }
        val vtho = quotes.firstOrNull { it.symbol == "VTHO" }
        val vet = quotes.firstOrNull { it.symbol == "VET" }
        val ratio = if (vtho != null && vet != null && vet.usd > 0.0) vtho.usd / vet.usd else 0.0
        val ratioSpark = if (vtho != null && vet != null && vet.usd > 0.0) {
            vtho.spark.zip(vet.spark).mapNotNull { (a, b) ->
                if (b > 0f) a / b else null
            }
        } else {
            emptyList()
        }
        return CryptoSnapshot(quotes, ratio, ratioSpark, at)
    }

    private fun JSONArray.toFloatList(): List<Float> {
        val result = ArrayList<Float>(length())
        for (i in 0 until length()) {
            val v = optDouble(i, Double.NaN)
            if (!v.isNaN()) result.add(v.toFloat())
        }
        return result
    }

    fun formatPrice(value: Double): String {
        if (value.isNaN() || value <= 0.0) return "—"
        val decimals = when {
            value >= 1000 -> 0
            value >= 100 -> 2
            value >= 0.1 -> 4
            value >= 0.01 -> 4
            else -> 6
        }
        val format = NumberFormat.getNumberInstance(Locale("ru", "RU")).apply {
            maximumFractionDigits = decimals
            minimumFractionDigits = decimals
        }
        return format.format(value).replace('\u00A0', ' ')
    }

    fun formatRatio(value: Double): String =
        String.format(Locale("ru", "RU"), "%.5f", value)

    fun formatChange(value: Double): String =
        String.format(Locale("ru", "RU"), "%.1f", kotlin.math.abs(value))
}
