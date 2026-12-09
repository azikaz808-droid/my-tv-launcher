package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream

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
    /** false — источник знает только дату (календарь FIS), время не показываем. */
    val timeKnown: Boolean = true,
)

data class SportsSnapshot(
    val events: List<SportEvent>,
    val fetchedAt: Long,
)

/**
 * Спортивный виджет — вертикальная бегущая строка.
 *
 * Приоритетный источник футбола — неофициальное API FotMob
 * (`/api/data/matches?date=YYYYMMDD`, подпись `x-mas` из веб-клиента):
 * отдаёт премьер-лиги одним куском с именами команд. Если FotMob
 * недоступен (401/403/таймаут) — падаем на открытые фиды Flashscore.
 * Зимние виды (FIS / IBU) всегда берём из Flashscore: у FotMob их нет.
 * Время везде переводим в Москву.
 */
object SportsProvider {

    private const val TAG = "SportsProvider"
    private const val PREFS = "sports_prefs"
    private const val KEY_DATA = "data"
    private const val KEY_AT = "at"
    private const val TTL_MS = 10 * 60_000L
    private const val MAX_EVENTS = 60

    // ---------- FotMob ----------
    private const val FM_BASE = "https://www.fotmob.com/api/data/matches?date="
    private const val FM_SECRET = "b0373f4d0743707732472d658ccc12ff7577eca80b90710e21b9b814883c99ea"
    private const val FM_FOO = "production:edf0a35fc44505537e6c0141bc19582a03ffb240"
    private const val FM_BUILD = "1796391363542"
    private const val FM_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36"

    /**
     * FotMob регулярно меняет секрет подписи `x-mas` (после этого API отвечает 401).
     * Чтобы не тратить по 3 запроса на каждое обновление виджета, помним момент
     * последней неудачи и полчаса ходим сразу в Flashscore.
     */
    private const val FM_RETRY_MS = 30 * 60_000L
    @Volatile private var fmFailedAt = 0L

    // ---------- Flashscore ----------
    private const val FSIGN = "SW9D1eZo"
    private const val BASE = "https://local-global.flashscore.ninja/2/x/feed/"
    private const val SEP = '\u00ac'      // ¬ — разделитель полей
    private const val BLOCK = "\u00ac~"   // ¬~ — разделитель блоков
    private const val KV = '\u00f7'       // ÷ — разделитель ключ/значение

    private val FS_LEAGUES = linkedMapOf(
        "RUSSIA: Premier League" to "РПЛ",
        "SPAIN: LaLiga" to "Ла Лига",
        "ENGLAND: Premier League" to "АПЛ",
        "NETHERLANDS: Eredivisie" to "Эредивизи",
        "ITALY: Serie A" to "Серия А",
        "GERMANY: Bundesliga" to "Бундеслига",
        "FRANCE: Ligue 1" to "Лига 1",
        "WORLD: Champions League" to "Лига чемпионов",
        "WORLD: Europa League" to "Лига Европы",
        "WORLD: Conference League" to "Лига конференций",
        "EUROPE: Champions League" to "Лига чемпионов",
        "EUROPE: Europa League" to "Лига Европы",
        "EUROPE: Conference League" to "Лига конференций",
    )

    /** Топ-клубы: их матчи держим в начале очереди, если совпадает время. */
    private val TOP_TEAMS = listOf(
        "Zenit", "Spartak", "CSKA", "Lokomotiv", "Dynamo", "Krasnodar",
        "Real Madrid", "Barcelona", "Atletico", "Bayern", "Borussia Dortmund",
        "Paris Saint-Germain", "Arsenal", "Tottenham",
    )

    /** Английские названия → привычные русские (FotMob отдаёт en). */
    private val RU_NAMES = mapOf(
        "Zenit" to "Зенит", "Spartak Moscow" to "Спартак", "Spartak" to "Спартак",
        "CSKA Moscow" to "ЦСКА", "CSKA" to "ЦСКА",
        "Lokomotiv Moscow" to "Локомотив", "Lokomotiv" to "Локомотив",
        "Dynamo Moscow" to "Динамо", "Dynamo" to "Динамо",
        "Krasnodar" to "Краснодар",
        "Real Madrid" to "Реал Мадрид", "Barcelona" to "Барселона",
        "Atletico Madrid" to "Атлетико", "Atletico" to "Атлетико",
        "Bayern Munich" to "Бавария", "Bayern" to "Бавария",
        "Borussia Dortmund" to "Боруссия Дортмунд",
        "Paris Saint-Germain" to "ПСЖ", "Paris SG" to "ПСЖ",
        "Arsenal" to "Арсенал", "Tottenham" to "Тоттенхэм",
        "Borussia Dortmund" to "Боруссия Дортмунд", "Inter" to "Интер",
        "PSV" to "ПСВ", "PSV Eindhoven" to "ПСВ", "Ajax" to "Аякс",
        "Chelsea" to "Челси", "Hoffenheim" to "Хоффенхайм",
        "Manchester City" to "Манчестер Сити", "Man City" to "Манчестер Сити",
        "Sint-Truiden" to "Сент-Трюйден", "St. Truiden" to "Сент-Трюйден",
        "Tottenham Hotspur" to "Тоттенхэм",
    )

    private val msk: TimeZone get() = TimeZone.getTimeZone("Europe/Moscow")

    fun timeText(epochMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = msk }.format(Date(epochMs))

    fun dateText(epochMs: Long): String =
        SimpleDateFormat("dd.MM", Locale.getDefault()).apply { timeZone = msk }.format(Date(epochMs))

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

        // 1) Футбол топ-5: football-data.org (если есть токен) → FotMob → Flashscore.
        var top5FromApi = false
        val top5 = footballData(context, now)
        if (top5 != null && top5.isNotEmpty()) {
            events += top5
            top5FromApi = true
        } else {
            fotMobFootball(now)?.let { events += it }
        }
        // РПЛ на бесплатном тарифе football-data.org нет — добираем из Flashscore.
        flashscoreFootball(now, rplOnly = top5FromApi)?.let { events += it }

        val sorted = events
            .distinctBy { it.id }
            .filter { it.kind == SportKind.FOOTBALL && it.startAt > now - 3 * 60 * 60_000L }
            .sortedWith(
                compareByDescending<SportEvent> { it.live }
                    .thenByDescending { it.league == "Лига чемпионов" }
                    .thenByDescending { it.league == "РПЛ" }
                    .thenBy { it.startAt },
            )
            .take(MAX_EVENTS)

        if (sorted.isEmpty()) return@runCatching null

        val snapshot = SportsSnapshot(sorted, now)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_DATA, toJson(sorted))
            .putLong(KEY_AT, now)
            .apply()
        snapshot
    }.onFailure { Log.w(TAG, "не удалось обновить спорт", it) }.getOrNull()

    // ---------------------------------------------------------------- FotMob

    /**
     * Подпись `x-mas`, как в веб-клиенте FotMob:
     * base64(JSON{body:{url,code,foo,buildTime}, signature: upper(sha256(JSON(body)+secret))}).
     */
    private fun fotMobToken(url: String): String {
        val body = JSONObject()
            .put("url", url)
            .put("code", System.currentTimeMillis())
            .put("foo", FM_FOO)
            .put("buildTime", FM_BUILD)
        val raw = body.toString()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((raw + FM_SECRET).toByteArray(Charsets.UTF_8))
        val signature = digest.joinToString("") { "%02X".format(it) }
        val payload = JSONObject()
            .put("body", body)
            .put("signature", signature)
            .toString()
        return Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun fotMobFootball(now: Long): List<SportEvent>? {
        val wall = System.currentTimeMillis()
        if (wall - fmFailedAt < FM_RETRY_MS) return null
        val result = ArrayList<SportEvent>()
        var failed = false
        for (offsetDays in 0..2) {
            val date = dayKey(now + offsetDays * 24L * 60 * 60_000L)
            val url = FM_BASE + date
            val body = httpText(
                url,
                mapOf(
                    "User-Agent" to FM_UA,
                    "Accept" to "application/json",
                    "Referer" to "https://www.fotmob.com/",
                    "x-mas" to fotMobToken(url),
                ),
            )
            if (body == null) {
                failed = true
                continue
            }
            parseFotMob(body)?.let { result += it }
            if (result.size >= MAX_EVENTS) break
        }
        if (failed && result.isEmpty()) fmFailedAt = wall
        return result.ifEmpty { null }
    }

    private fun parseFotMob(body: String): List<SportEvent>? = runCatching {
        val root = JSONObject(body)
        val leagues = root.optJSONArray("leagues") ?: return null
        val result = ArrayList<SportEvent>()
        for (i in 0 until leagues.length()) {
            val league = leagues.optJSONObject(i) ?: continue
            val label = leagueLabel(league.optString("ccode"), league.optString("name")) ?: continue
            val matches = league.optJSONArray("matches") ?: continue
            for (j in 0 until matches.length()) {
                val match = matches.optJSONObject(j) ?: continue
                val startAt = match.optLong("timeTS")
                if (startAt <= 0L) continue
                val home = match.optJSONObject("home")?.optString("name").orEmpty().trim()
                val away = match.optJSONObject("away")?.optString("name").orEmpty().trim()
                if (home.isEmpty() || away.isEmpty()) continue
                val status = match.optJSONObject("status")
                val started = status?.optBoolean("started") ?: false
                val finished = status?.optBoolean("finished") ?: false
                val reason = status?.optJSONObject("reason")?.optString("short").orEmpty()
                val homeScore = match.optJSONObject("home")?.optInt("score", -1) ?: -1
                val awayScore = match.optJSONObject("away")?.optInt("score", -1) ?: -1
                val score = if (started && homeScore >= 0 && awayScore >= 0) "$homeScore:$awayScore" else null
                val homeRu = localize(home)
                val awayRu = localize(away)
                result += SportEvent(
                    id = "fm-" + match.optLong("id", 0L),
                    kind = SportKind.FOOTBALL,
                    league = label,
                    title = "$homeRu — $awayRu",
                    venue = if (reason.isNotEmpty()) reason else dayText(startAt),
                    startAt = startAt,
                    live = started && !finished,
                    score = score,
                )
            }
        }
        result.sortedBy { it.startAt }
    }.getOrNull()

    private fun leagueLabel(ccode: String, name: String): String? {
        val key = name.trim()
        return when {
            ccode == "RUS" && key.contains("Premier", ignoreCase = true) -> "РПЛ"
            ccode == "ESP" && key.contains("LaLiga", ignoreCase = true) -> "Ла Лига"
            ccode == "ENG" && key.equals("Premier League", ignoreCase = true) -> "АПЛ"
            ccode == "GER" && key.equals("Bundesliga", ignoreCase = true) -> "Бундеслига"
            ccode == "ITA" && key.equals("Serie A", ignoreCase = true) -> "Серия А"
            ccode == "FRA" && key.contains("Ligue 1", ignoreCase = true) -> "Лига 1"
            ccode == "NED" && key.equals("Eredivisie", ignoreCase = true) -> "Эредивизи"
            // Еврокубки тоже нужны: Лига чемпионов идёт отдельными «лигами».
            key.contains("Champions League", ignoreCase = true) -> "Лига чемпионов"
            key.contains("Europa League", ignoreCase = true) -> "Лига Европы"
            key.contains("Conference League", ignoreCase = true) -> "Лига конференций"
            else -> null
        }
    }

    private fun localize(name: String): String = RU_NAMES[name] ?: name

    fun isTopTeam(name: String): Boolean = TOP_TEAMS.any { name.contains(it, ignoreCase = true) }

    // ------------------------------------------------------ football-data.org

    /**
     * Топ-5 лиг из football-data.org (v4). Бесплатный тариф требует токен
     * `X-Auth-Token`: его кладут в `sports_prefs` под ключом `fd_token`.
     * Если токена нет — сразу уходим на FotMob/Flashscore.
     */
    private const val FD_BASE = "https://api.football-data.org/v4/matches?date="
    private const val KEY_FD_TOKEN = "fd_token"

    private val FD_COMPETITIONS = mapOf(
        "Premier League" to "АПЛ",
        "LaLiga" to "Ла Лига",
        "Primera Division" to "Ла Лига",
        "Bundesliga" to "Бундеслига",
        "Serie A" to "Серия А",
        "Ligue 1" to "Лига 1",
        "Eredivisie" to "Эредивизи",
    )

    fun footballDataToken(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FD_TOKEN, null)?.trim().orEmpty()

    private fun footballData(context: Context, now: Long): List<SportEvent>? {
        val token = footballDataToken(context)
        if (token.isEmpty()) return null
        val result = ArrayList<SportEvent>()
        for (offset in 0..2) {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = msk }
                .format(Date(now + offset * 24L * 60 * 60_000L))
            val body = httpText(FD_BASE + date, mapOf("X-Auth-Token" to token)) ?: continue
            parseFootballData(body)?.let { result += it }
            if (result.size >= MAX_EVENTS) break
        }
        return result.ifEmpty { null }
    }

    private fun parseFootballData(body: String): List<SportEvent>? = runCatching {
        val matches = JSONObject(body).optJSONArray("matches") ?: return null
        val result = ArrayList<SportEvent>()
        for (i in 0 until matches.length()) {
            val match = matches.optJSONObject(i) ?: continue
            val competition = match.optJSONObject("competition")?.optString("name").orEmpty()
            val label = FD_COMPETITIONS[competition.trim()] ?: continue
            val start = isoMillis(match.optString("utcDate")) ?: continue
            val home = match.optJSONObject("homeTeam")?.let {
                it.optString("shortName").ifBlank { it.optString("name") }
            }.orEmpty().trim()
            val away = match.optJSONObject("awayTeam")?.let {
                it.optString("shortName").ifBlank { it.optString("name") }
            }.orEmpty().trim()
            if (home.isEmpty() || away.isEmpty()) continue
            val status = match.optString("status")
            val live = status == "IN_PLAY" || status == "PAUSED"
            val finished = status == "FINISHED"
            val full = match.optJSONObject("score")?.optJSONObject("fullTime")
            val homeScore = full?.optInt("home", -1) ?: -1
            val awayScore = full?.optInt("away", -1) ?: -1
            val score = if ((live || finished) && homeScore >= 0 && awayScore >= 0) {
                "$homeScore:$awayScore"
            } else {
                null
            }
            result += SportEvent(
                id = "fd-" + match.optLong("id"),
                kind = SportKind.FOOTBALL,
                league = label,
                title = "${localize(home)} — ${localize(away)}",
                venue = dayText(start),
                startAt = start,
                live = live,
                score = score,
            )
        }
        result.sortedBy { it.startAt }
    }.getOrNull()

    private fun isoMillis(raw: String): Long? = runCatching {
        if (raw.isBlank()) return null
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(raw)?.time
    }.getOrNull()

    // ------------------------------------------------------------- IBU (sportapi)

    private const val IBU_BASE = "https://biathlonresults.com/modules/sportapi/"
    private const val IBU_KEY = "88a3ac6f-84c0-4e2d-a500-535f77e73875"

    private fun ibuHeaders(): Map<String, String> = mapOf(
        "apikey" to IBU_KEY,
        "Accept" to "application/json",
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64)",
    )

    /** Сезон IBU кодируется двумя последними цифрами годов: 2026/27 -> «2627». */
    private fun ibuSeason(now: Long): String {
        val calendar = java.util.Calendar.getInstance(msk).apply { timeInMillis = now }
        val year = calendar.get(java.util.Calendar.YEAR)
        val month = calendar.get(java.util.Calendar.MONTH) + 1
        val startYear = if (month >= 7) year else year - 1
        return String.format(Locale.US, "%02d%02d", startYear % 100, (startYear + 1) % 100)
    }

    private fun ibuEvents(now: Long): List<SportEvent>? = runCatching {
        val eventsRaw = httpText(
            IBU_BASE + "api/Events?SeasonId=" + ibuSeason(now) + "&Level=1",
            ibuHeaders(),
        ) ?: return null
        val events = runCatching { JSONArray(eventsRaw) }.getOrNull() ?: return null
        val result = ArrayList<SportEvent>()
        for (i in 0 until events.length()) {
            val event = events.optJSONObject(i) ?: continue
            val from = isoMillis(event.optString("StartDate")) ?: continue
            val to = isoMillis(event.optString("EndDate")) ?: from
            if (to < now - 24L * 60 * 60_000L || from > now + 7L * 24 * 60 * 60_000L) continue
            val eventId = event.optString("EventId")
            if (eventId.isEmpty()) continue
            val place = event.optString("Description").substringBefore("(").trim()
            val racesRaw = httpText(IBU_BASE + "api/Competitions?EventId=" + eventId, ibuHeaders()) ?: continue
            val races = runCatching { JSONArray(racesRaw) }.getOrNull() ?: continue
            for (j in 0 until races.length()) {
                val race = races.optJSONObject(j) ?: continue
                val start = isoMillis(race.optString("StartTime")) ?: continue
                if (start < now - 3L * 60 * 60_000L) continue
                result += SportEvent(
                    id = "ibu-" + race.optString("RaceId"),
                    kind = SportKind.BIATHLON,
                    league = "Кубок мира",
                    title = race.optString("Description").ifBlank { "Гонка" },
                    venue = place,
                    startAt = start,
                    live = race.optBoolean("IsLive"),
                )
            }
        }
        result.sortedBy { it.startAt }
    }.onFailure { Log.w(TAG, "IBU недоступен", it) }.getOrNull()?.ifEmpty { null }

    // ------------------------------------------------------- FIS Public API

    private const val FIS_CALENDAR = "https://api.fis-ski.com/data-feeds/calendar?date="

    /**
     * Официальный Public API FIS отдаёт календарь ZIP-архивом CSV.
     * Берём только лыжные гонки (`A_racecc.csv`) уровня Кубка мира (`Catcode == WC`)
     * и только предстоящие старты — результаты не трогаем (ToS).
     */
    private fun fisCalendar(now: Long): List<SportEvent>? = runCatching {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = msk }.format(Date(now))
        val bytes = httpBytes(
            FIS_CALENDAR + date,
            mapOf("User-Agent" to "Mozilla/5.0", "Accept" to "*/*"),
        ) ?: return null
        val csv = readZipEntry(bytes, "A_racecc.csv") ?: return null
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
        val result = ArrayList<SportEvent>()
        for ((index, line) in csv.lineSequence().withIndex()) {
            if (index == 0 || line.isBlank()) continue
            val cells = line.split('	').map { it.replace("\u0000", "").trim() }
            if (cells.size < 14) continue
            if (!cells[5].equals("WC", ignoreCase = true)) continue
            val start = fmt.parse(cells[10])?.time ?: continue
            if (start < now - 24L * 60 * 60_000L) continue
            result += SportEvent(
                id = "fis-" + cells[0] + "-" + cells[2],
                kind = SportKind.SKI,
                league = "Кубок мира FIS",
                title = cells[12].ifBlank { "Гонка" },
                venue = cells[13],
                // В календаре только дата (00:00 UTC) — сдвигаем на 10:00 МСК.
                startAt = start + 7L * 60 * 60_000L,
                timeKnown = false,
            )
        }
        result.sortedBy { it.startAt }
    }.onFailure { Log.w(TAG, "FIS недоступен", it) }.getOrNull()?.ifEmpty { null }

    private fun readZipEntry(bytes: ByteArray, entryName: String): String? = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.equals(entryName, ignoreCase = true)) {
                    return@use zip.readBytes().toString(Charsets.UTF_8)
                }
                entry = zip.nextEntry
            }
            null
        }
    }.getOrNull()

    private fun httpBytes(url: String, headers: Map<String, String>): ByteArray? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept-Encoding", "identity")
            for ((k, v) in headers) setRequestProperty(k, v)
        }
        try {
            if (connection.responseCode != 200) return@runCatching null
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    // ------------------------------------------------------------ Flashscore

    private fun flashscoreFootball(now: Long, rplOnly: Boolean): List<SportEvent>? {
        val leagues = if (rplOnly) FS_LEAGUES.filterKeys { it.startsWith("RUSSIA") || it.startsWith("WORLD") || it.startsWith("EUROPE") } else FS_LEAGUES
        return eventList(text(feedUrl(1)), SportKind.FOOTBALL, now, leagues)?.sortedBy { it.startAt }
    }

    private fun feedUrl(sportId: Int): URL = URL(BASE + "f_${sportId}_0_3_en_1")

    private fun text(url: URL): String? = httpText(url.toString(), mapOf("x-fsign" to FSIGN))

    private fun httpText(url: String, headers: Map<String, String>): String? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            requestMethod = "GET"
            setRequestProperty("Accept-Encoding", "identity")
            for ((k, v) in headers) setRequestProperty(k, v)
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
                    // Flashscore РґРѕР±Р°РІР»СЏРµС‚ СЃС‚Р°РґРёСЋ Рє РЅР°Р·РІР°РЅРёСЋ: "EUROPE: Champions League - League phase".
                    // РЎРѕРїРѕСЃС‚Р°РІР»СЏРµРј Рё РїРѕ С‚РѕС‡РЅРѕРјСѓ СЃРѕРІРїР°РґРµРЅРёСЋ, Рё РїРѕ РїСЂРµС„РёРєСЃСѓ В«РєР»СЋС‡ - В».
                    currentLeague = leagueMap.entries.firstOrNull { (key, _) ->
                        za == key || za.startsWith("$key - ")
                    }?.value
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
                    title = "${localize(home)} — ${localize(away)}",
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

    private fun scoreOf(f: Map<String, String>): String? {
        val homeScore = f["AG"]?.toIntOrNull() ?: return null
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
                    .put("tk", event.timeKnown)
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
                kind = runCatching { SportKind.valueOf(item.optString("k")) }
                    .getOrDefault(SportKind.FOOTBALL),
                league = item.optString("l"),
                title = item.optString("t"),
                venue = item.optString("v"),
                startAt = item.optLong("s"),
                live = item.optBoolean("live"),
                score = item.optString("sc").ifBlank { null },
                timeKnown = item.optBoolean("tk", true),
            )
        }
        return result
    }
}
