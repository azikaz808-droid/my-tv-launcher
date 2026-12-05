package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SportKind { FOOTBALL, SKI, BIATHLON }

data class SportEvent(
    val id: String,
    val kind: SportKind,
    val league: String,
    val title: String,
    val venue: String,
    val startAt: Long,
    val live: Boolean = false,
    val score: String? = null,
)

data class SportsSnapshot(
    val events: List<SportEvent>,
    val fetchedAt: Long,
)

/**
 * Спортивный виджет — вертикальная бегущая строка.
 *
 * Источник — открытые фиды Flashscore (без ключа):
 *   футбол   f_1_0_3  — матчи дня и ближайших дней;
 *   лыжи      f_40_0_3 — FIS Cross-Country World Cup;
 *   биатлон   f_41_0_3 — IBU World Cup.
 * Формат фида: блоки через `¬~`, внутри — пары `ключ÷значение` через `¬`.
 * Время в фиде — UTC-эпоха, показываем строго по Москве.
 */
object SportsProvider {

    private const val TAG = "SportsProvider"
    private const val PREFS = "sports_prefs"
    private const val KEY_DATA = "data"
    private const val KEY_AT = "at"
    private const val TTL_MS = 10 * 60_000L
    private const val FSIGN = "SW9D1eZo"
    private const val BASE = "https://local-global.flashscore.ninja/2/x/feed/"

    private const val SEP = '\u00ac'      // ¬ — разделитель полей
    private const val BLOCK = "\u00ac~"   // ¬~ — разделитель блоков
    private const val KV = '\u00f7'       // ÷ — разделитель ключ/значение

    private val LEAGUES = linkedMapOf(
        "RUSSIA: Premier League" to "РПЛ",
        "SPAIN: LaLiga" to "Ла Лига",
        "ENGLAND: Premier League" to "АПЛ",
        "NETHERLANDS: Eredivisie" to "Эредивизи",
        "ITALY: Serie A" to "Серия А",
        "GERMANY: Bundesliga" to "Бундеслига",
        "FRANCE: Ligue 1" to "Лига 1",
    )

    private val msk: TimeZone get() = TimeZone.getTimeZone("Europe/Moscow")

    fun timeText(epochMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = msk }.format(Date(epochMs))

    fun dayText(epochMs: Long): String =
        SimpleDateFormat("d MMM", Locale("ru")).apply { timeZone = msk }.format(Date(epochMs))

    fun dayKey(epochMs: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = msk }.format(Date(epochMs))

    fun isStale(snapshot: SportsSnapshot?): Boolean {
        if (snapshot == null) return true
        return System.currentTimeMillis() - snapshot.fetchedAt > TTL_MS
    }

    fun cached(context: Context): SportsSnapshot? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DATA, null) ?: return null
        val at = prefs.getLong(KEY_AT, 0L)
        return runCatching { SportsSnapshot(parseJson(raw), at) }.getOrNull()
    }

    fun fetch(context: Context): SportsSnapshot? = runCatching {
        val now = System.currentTimeMillis()
        val events = ArrayList<SportEvent>()

        eventList(text(feedUrl(1)), SportKind.FOOTBALL, now, LEAGUES)?.let { events += it }
        eventList(text(feedUrl(40)), SportKind.SKI, now, null)?.let { events += it.take(14) }
        eventList(text(feedUrl(41)), SportKind.BIATHLON, now, null)?.let { events += it.take(14) }

        val sorted = events.distinctBy { it.id }.sortedBy { it.startAt }
        if (sorted.isEmpty()) return@runCatching null

        val snapshot = SportsSnapshot(sorted, now)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_DATA, toJson(sorted))
            .putLong(KEY_AT, now)
            .apply()
        snapshot
    }.onFailure { Log.w(TAG, "не удалось обновить спорт", it) }.getOrNull()

    private fun feedUrl(sportId: Int): URL = URL(BASE + "f_${sportId}_0_3_en_1")

    private fun text(url: URL): String? = runCatching {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            setRequestProperty("x-fsign", FSIGN)
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            if (connection.responseCode != 200) return@runCatching null
            val builder = StringBuilder()
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                val buffer = CharArray(16 * 1024)
                while (true) {
                    val read = reader.read(buffer)
                    if (read <= 0) break
                    builder.append(buffer, 0, read)
                }
            }
            builder.toString()
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun fields(block: String): Map<String, String> {
        val map = HashMap<String, String>(16)
        for (part in block.split(SEP)) {
            if (part.isEmpty()) continue
            val index = part.indexOf(KV)
            if (index <= 0) continue
            val key = part.substring(0, index)
            if (!map.containsKey(key)) map[key] = part.substring(index + 1)
        }
        return map
    }

    private fun eventList(
        raw: String?,
        kind: SportKind,
        now: Long,
        leagueMap: Map<String, String>?,
    ): List<SportEvent>? {
        if (raw.isNullOrBlank()) return null
        val result = ArrayList<SportEvent>()
        var currentLeague: String? = null

        for (block in raw.split(BLOCK)) {
            if (block.isBlank()) continue
            val f = fields(block)
            val home = f["AE"]
            val away = f["AF"]

            if (leagueMap != null) {
                val za = f["ZA"]
                if (za != null && home == null) {
                    currentLeague = leagueMap[za]
                    continue
                }
                if (home == null || away == null) continue
                val league = currentLeague ?: continue
                val start = f["AD"]?.toLongOrNull()?.times(1000) ?: continue
                if (start < now - 3 * 60 * 60_000L) continue
                val score = scoreOf(f)
                result += SportEvent(
                    id = (f["AA"] ?: "$home$start"),
                    kind = kind,
                    league = league,
                    title = "$home — $away",
                    venue = league,
                    startAt = start,
                    live = score != null && f["AB"] != "3",
                    score = score,
                )
            } else {
                // зимние виды: событие целиком, а не строка участника
                val za = f["ZA"] ?: continue
                if (home != null) continue
                val start = seconds(f["ZN"]) ?: seconds(f["AD"]) ?: continue
                if (start < now - 3 * 60 * 60_000L) continue
                val place = f["QMN"] ?: f["MNM"] ?: za.substringBefore(":").trim()
                val discipline = f["ZAF"] ?: za.substringAfter(":").substringBefore("(").trim()
                val label = if (kind == SportKind.BIATHLON) "Биатлон" else "Лыжи"
                result += SportEvent(
                    id = "s${kind.name}-${start}-$discipline",
                    kind = kind,
                    league = label,
                    title = discipline,
                    venue = place,
                    startAt = start,
                )
            }
        }
        return if (result.isEmpty()) null else result
    }

    /** В зимних фидах время лежит как «1796464320||1.4 km» — берём часть до палки. */
    private fun seconds(raw: String?): Long? =
        raw?.substringBefore('|')?.trim()?.toLongOrNull()?.takeIf { it > 0 }?.times(1000)

    private fun scoreOf(f: Map<String, String>): String? {        val homeScore = f["AG"]?.toIntOrNull() ?: return null
        val awayScore = f["AH"]?.toIntOrNull() ?: return null
        return "$homeScore:$awayScore"
    }

    private fun toJson(events: List<SportEvent>): String {
        val array = JSONArray()
        for (event in events) {
            array.put(
                JSONObject()
                    .put("id", event.id)
                    .put("k", event.kind.name)
                    .put("l", event.league)
                    .put("t", event.title)
                    .put("v", event.venue)
                    .put("s", event.startAt)
                    .put("live", event.live)
                    .put("sc", event.score ?: "")
            )
        }
        return array.toString()
    }

    private fun parseJson(raw: String): List<SportEvent> {
        val array = JSONArray(raw)
        val result = ArrayList<SportEvent>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            result += SportEvent(
                id = item.optString("id"),
                kind = runCatching { SportKind.valueOf(item.optString("k")) }.getOrDefault(SportKind.FOOTBALL),
                league = item.optString("l"),
                title = item.optString("t"),
                venue = item.optString("v"),
                startAt = item.optLong("s"),
                live = item.optBoolean("live"),
                score = item.optString("sc").ifBlank { null },
            )
        }
        return result
    }
}
