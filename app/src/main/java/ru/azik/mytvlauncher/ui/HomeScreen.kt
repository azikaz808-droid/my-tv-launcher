package ru.azik.mytvlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.AppRepository
import ru.azik.mytvlauncher.data.ChannelsProvider
import ru.azik.mytvlauncher.data.CryptoProvider
import ru.azik.mytvlauncher.data.CryptoSnapshot
import ru.azik.mytvlauncher.data.HomeRole
import ru.azik.mytvlauncher.data.NetworkKind
import ru.azik.mytvlauncher.data.MoviesProvider
import ru.azik.mytvlauncher.data.NewsItem
import ru.azik.mytvlauncher.data.NewsProvider
import ru.azik.mytvlauncher.data.NetworkStatus
import ru.azik.mytvlauncher.data.ShellActions
import ru.azik.mytvlauncher.data.SmartTubeFeedProvider
import ru.azik.mytvlauncher.data.SportsProvider
import ru.azik.mytvlauncher.data.SportsSnapshot
import ru.azik.mytvlauncher.data.TilePrefs
import ru.azik.mytvlauncher.data.YouTubeFeedScanner
import ru.azik.mytvlauncher.data.TvListingsProvider
import ru.azik.mytvlauncher.data.WallpaperProvider
import ru.azik.mytvlauncher.data.WeatherInfo
import ru.azik.mytvlauncher.data.WeatherProvider
import ru.azik.mytvlauncher.data.YtVideo
import ru.azik.mytvlauncher.data.YouTubeProvider
import ru.azik.mytvlauncher.data.YouTubeResolver
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette
import ru.azik.mytvlauncher.ui.theme.MyTvLauncherTheme
import ru.azik.mytvlauncher.ui.theme.TvPalette
import ru.azik.mytvlauncher.ui.theme.paletteById
import ru.azik.mytvlauncher.voice.SearchDispatcher
import ru.azik.mytvlauncher.voice.VoiceSearchController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherPrefs(
    val showClock: Boolean = true,
    /** Какие виджеты показывать (максимум 3), в порядке отображения. */
    val widgets: List<String> = listOf("news", "weather", "sport"),
    val widgetOpacity: Float = 1f,
    /** Прозрачность подложек плиток приложений (иконки и текст остаются чёткими). */
    val iconOpacity: Float = 1f,
    val theme: String = "dark-blue",
    val ytChannel: String = "UC_x5XG1OV2P6uZZ5FSM9Ttw",
    val tmdbToken: String = "",
    /** Включённые RSS-источники новостей (NewsProvider.SOURCES). */
    val newsSources: List<String> = NewsProvider.DEFAULT_SOURCES,
    /** Интервал авто-переключения карусели виджетов, секунды; 0 — выключено. */
    val carouselSeconds: Int = 10,
    /** Агрессивный перехват Home для Google TV: window-state launcherx → сразу наш экран. */
    val aggressiveHome: Boolean = true,
) {
    fun has(id: String) = id in widgets
}

/** Пул виджетов: id → подпись в настройках. */
val WidgetCatalog: List<Pair<String, String>> = listOf(
    "news" to "Новости (Meduza, Novaya, BBC, Guardian)",
    "weather" to "Погода (Смоленск, 7 дней)",
    "crypto" to "Крипта (CoinGecko)",
    "sport" to "Спорт (футбол, лыжи, биатлон)",
    "youtube" to "YouTube — рекомендации",
    "movies_seena" to "Seena — новинки кино",
    "movies_alpac" to "Alpac — топ фильмов",
    "channels" to "Витрина ТВ — мои каналы",
)

const val MAX_WIDGETS = 12

/** Высота виджетного ряда: три симметричных виджета. */
private val WidgetHeight = 336.dp

/** Плитка приложений: 136dp вместо 170dp (−20%). */
private val TileSize = 136.dp

@Composable
fun HomeScreen(
    remoteUrl: String?,
    onOpenApp: (AppEntry) -> Unit,
    onLaunchIntent: (Intent) -> Unit,
    onToast: (String) -> Unit,
    onOpenWifi: () -> Unit,
    voiceTrigger: Int = 0,
    voiceFromRemote: Boolean = false,
    voiceSettleMs: Int = 400,
) {
    val context = LocalContext.current
    var themeId by remember { mutableStateOf(readPrefs(context).theme) }
    MyTvLauncherTheme(paletteById(themeId)) {
        // Пропорциональный макет на 1080p/320 dpi (Google Streamer), 4K и 720p.
        TvAdaptive {
            HomeContent(
                remoteUrl = remoteUrl,
                onOpenApp = onOpenApp,
                onLaunchIntent = onLaunchIntent,
                onToast = onToast,
                onOpenWifi = onOpenWifi,
                onThemeChange = { themeId = it },
                voiceTrigger = voiceTrigger,
                voiceFromRemote = voiceFromRemote,
                voiceSettleMs = voiceSettleMs,
            )
        }
    }
}

/**
 * Подставляет настоящие обложки: берёт уже найденные id из кэша, а для первых трёх
 * карточек без обложки ищет ролик на YouTube. Вызывать из Dispatchers.IO-контекста
 * эффекта (сеть), возвращает обновлённый список.
 */
private suspend fun enrichThumbs(
    context: android.content.Context,
    source: List<YtVideo>,
): List<YtVideo> {
    val cached = source.map { video ->
        if (video.thumbnail.isNotBlank()) video
        else YouTubeResolver.cachedId(context, video.title)
            ?.let { video.copy(id = it, thumbnail = YouTubeResolver.thumbUrl(it)) }
            ?: video
    }
    val filled = java.util.concurrent.ConcurrentHashMap<String, YtVideo>()
    withContext(Dispatchers.IO) {
        cached.take(12)
            .filter { it.thumbnail.isBlank() }
            .chunked(3)
            .forEach { chunk ->
                coroutineScope {
                    chunk.map { video ->
                        async {
                            YouTubeResolver.resolve(context, video.title)?.let { id ->
                                filled[video.title] = video.copy(id = id, thumbnail = YouTubeResolver.thumbUrl(id))
                            }
                        }
                    }.awaitAll()
                }
            }
    }
    return if (filled.isEmpty()) cached else cached.map { filled[it.title] ?: it }
}

/**
 * Переносит уже известные id/обложки на свежий список из сканера.
 * Сканер видит только тексты, поэтому без этого при каждом возврате на рабочий
 * стол карточки теряли обложки и показывали заглушки.
 */
private fun mergeThumbs(old: List<YtVideo>, fresh: List<YtVideo>): List<YtVideo> {
    if (old.isEmpty()) return fresh
    val known = old.filter { it.thumbnail.isNotBlank() || it.id.length == 11 }
        .associateBy { it.title }
    return fresh.map { video ->
        if (video.thumbnail.isNotBlank()) video
        else known[video.title]?.let { video.copy(id = it.id, thumbnail = it.thumbnail) } ?: video
    }
}

@Composable
private fun HomeContent(
    remoteUrl: String?,
    onOpenApp: (AppEntry) -> Unit,
    onLaunchIntent: (Intent) -> Unit,
    onToast: (String) -> Unit,
    onOpenWifi: () -> Unit,
    onThemeChange: (String) -> Unit,
    voiceTrigger: Int = 0,
    voiceFromRemote: Boolean = false,
    voiceSettleMs: Int = 400,
) {
    val context = LocalContext.current
    val palette = LocalTvPalette.current
    val repository = remember { AppRepository(context) }

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var allEntries by remember { mutableStateOf(repository.resolveAll()) }
    var hiddenKeys by remember { mutableStateOf(TilePrefs.loadHidden(context)) }
    var orderKeys by remember { mutableStateOf(TilePrefs.loadOrder(context)) }
    var extraKeys by remember { mutableStateOf(TilePrefs.loadExtra(context)) }
    var menuEntry by remember { mutableStateOf<AppEntry?>(null) }
    var movingEntry by remember { mutableStateOf<AppEntry?>(null) }
    val moveFocus = remember { FocusRequester() }
    var wallpaper by remember { mutableStateOf(WallpaperProvider.loadRandom(context)) }
    var weather by remember { mutableStateOf(WeatherProvider.cached(context)) }
    var crypto by remember { mutableStateOf(CryptoProvider.cached(context)) }
    var network by remember { mutableStateOf(NetworkStatus.read(context)) }
    var sports by remember { mutableStateOf(SportsProvider.cached(context)) }
    // Личные рекомендации YouTube: кэш главного экрана NoDpiTube (см. SmartTubeFeedProvider).
    // Обложки подставляем из кэша yt_resolve сразу, синхронно — иначе до первого
    // сетевого резолва карточки успевают показаться «буквами».
    var videos by remember {
        mutableStateOf(YouTubeResolver.applyCached(context, SmartTubeFeedProvider.cached(context).videos))
    }
    var ytUpdated by remember { mutableStateOf(SmartTubeFeedProvider.cached(context).updatedAt) }
    var movies by remember { mutableStateOf(MoviesProvider.cached(context, "new")) }
    var topMovies by remember { mutableStateOf(MoviesProvider.cached(context, "top")) }
    // Нативные подборки Android TV (Watch Next): Seena и Alpac сами публикуют
    // постеры и готовые intent-ссылки в TvProvider.
    var seenaTv by remember { mutableStateOf(TvListingsProvider.cached(context, "com.seena.app") ?: emptyList()) }
    // Новости: кэш показываем сразу, сеть — в фоне (RSS, обновление раз в 30 минут).
    val newsCache = remember { NewsProvider.cached(context) }
    var news by remember { mutableStateOf(newsCache.items) }
    var newsAt by remember { mutableStateOf(newsCache.fetchedAt) }
    var alpacTv by remember { mutableStateOf(TvListingsProvider.cached(context, "cc.alcopa.tv") ?: emptyList()) }
    var now by remember { mutableStateOf(Date()) }
    var showAllApps by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showVoiceMenu by remember { mutableStateOf(false) }
    var voiceQuery by remember { mutableStateOf("") }
    // Наш собственный оверлей распознавания: никаких переходов в системный поиск Google.
    var voiceVisible by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf<String?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val voiceController = remember { VoiceSearchController(context) }
    val scope = rememberCoroutineScope()

    // На Streamer нет root: кнопки питания/перезагрузки через su там бесполезны —
    // показываем их только при реальном root (пользователь сможет выключить пультом).
    val hasRoot = remember { ShellActions.hasRoot() }
    // Android 14 не отдаёт роль HOME автоматически: просим подтвердить выбор один раз и
    // запоминаем в prefs. Иначе после каждого холодного старта (в т.ч. после HOME-перехвата
    // службой доступности) диалог всплывал заново и закрывал рабочий стол.
    val homePrefs = remember { context.getSharedPreferences("launcher_ui", Context.MODE_PRIVATE) }
    var showHomePrompt by remember { mutableStateOf(false) }
    var homePromptShown by remember { mutableStateOf(homePrefs.getBoolean("home_prompt_shown", false)) }

    // Режим текущей голосовой сессии (пульт или экран). Раньше он брался из
    // voiceFromRemote, которая остаётся true навсегда после первого нажатия пульта,
    // из-за чего экранное нажатие ошибочно шло по «пультовому» пути (и метка trigger
    // в логах врала). Теперь источник известен точно.
    var voiceSessionRemote by remember { mutableStateOf(false) }

    val beginVoice: (Boolean) -> Unit = { fromRemote ->
        voiceSessionRemote = fromRemote
        voiceVisible = true
        voicePartial = null
        voiceError = null
        android.util.Log.i("VoiceSearch", "beginVoice remote=$fromRemote")
        startVoice(
            controller = voiceController,
            onPartial = { voicePartial = it },
            onResult = { query ->
                voiceQuery = query
                voicePartial = null
                voiceVisible = false
                val available = SearchDispatcher.available(context)
                when {
                    available.size >= 2 -> showVoiceMenu = true
                    available.size == 1 -> SearchDispatcher.dispatch(context, available.first(), query)
                        ?.let { onToast(it) }
                    else -> onToast("Нет приложений с поиском")
                }
            },
            onFailed = { message ->
                voiceError = message
            },
            remoteStart = fromRemote,
        )
    }

    // Кнопка микрофона/поиска на пульте перехватывается в MainActivity/AssistantActivity
    // и дергает тот же оверлей «Слушаю…», что и микрофон в верхней панели. После ASSIST-
    // интента окно ещё не активно: ждём RESUMED и даём системе 400 мс, чтобы наша
    // Activity стала владельцем аудио-фокуса, иначе SpeechRecognizer стартует вхолостую
    // и микрофон «не слышит» (баг 2.6.12).
    val voiceLifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(voiceTrigger, voiceFromRemote) {
        if (voiceTrigger > 0) {
            // Повторное нажатие должно перезапускать распознавание даже если на экране
            // висит предыдущая ошибка «Не расслышал» — иначе кнопка «мертвая».
            if (voiceVisible) {
                voiceController.stop()
                voiceVisible = false
                voicePartial = null
                voiceError = null
            }
            var waited = 0
            while (voiceLifecycleOwner.lifecycle.currentState != Lifecycle.State.RESUMED && waited < 2_000) {
                delay(100)
                waited += 100
            }
            // С пульта тракт переключается на микрофон пульта дольше: пока AudioRecord
            // не отдал реальные данные, SpeechRecognizer стартует вхолостую (баг 2.6.14).
            val settle = if (voiceFromRemote) 900L else voiceSettleMs.toLong()
            android.util.Log.i("VoiceSearch", "trigger remote=$voiceFromRemote resumed after ${waited}ms, settle=${settle}ms")
            delay(settle)
            if (!voiceVisible) beginVoice(true)
        }
    }

    val allTiles = remember(allEntries, extraKeys) {
        allEntries + extraKeys.mapNotNull { repository.resolvePackage(it) }
    }

    val visibleApps = remember(allTiles, hiddenKeys, orderKeys) {
        TilePrefs.sortByOrder(allTiles, orderKeys)
            .filter { TilePrefs.keyOf(it) !in hiddenKeys }
    }

    fun persistOrder(list: List<String>) {
        orderKeys = list
        TilePrefs.saveOrder(context, list)
    }

    fun persistHidden(value: Set<String>) {
        hiddenKeys = value
        TilePrefs.saveHidden(context, value)
    }

    fun persistExtra(list: List<String>) {
        extraKeys = list
        TilePrefs.saveExtra(context, list)
    }

    fun addExtraApp(entry: AppEntry) {
        val key = TilePrefs.keyOf(entry)
        if (key !in extraKeys) persistExtra(extraKeys + key)
        if (key !in orderKeys) persistOrder(orderKeys + key)
    }

    fun removeExtraApp(key: String) {
        persistExtra(extraKeys - key)
        if (key in orderKeys) persistOrder(orderKeys - key)
        if (key in hiddenKeys) persistHidden(hiddenKeys - key)
    }

    fun moveTile(entry: AppEntry, delta: Int) {
        val visibleKeys = visibleApps.map { TilePrefs.keyOf(it) }
        val from = visibleKeys.indexOf(TilePrefs.keyOf(entry))
        val to = from + delta
        if (from < 0 || to !in visibleKeys.indices) return
        val a = visibleKeys[from]
        val b = visibleKeys[to]
        val mutable = orderKeys.toMutableList()
        if (a !in mutable) mutable.add(a)
        if (b !in mutable) mutable.add(b)
        val ia = mutable.indexOf(a)
        val ib = mutable.indexOf(b)
        if (ia < 0 || ib < 0) return
        mutable[ia] = b
        mutable[ib] = a
        persistOrder(mutable)
    }

    // Часы раз в секунду
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000)
        }
    }
    // Сеть раз в 20 секунд
    LaunchedEffect(Unit) {
        while (true) {
            network = NetworkStatus.read(context)
            delay(20_000)
        }
    }
    // Погода, крипта и спорт: первая загрузка + каждые 10 минут (сеть — только в IO)
    LaunchedEffect(Unit) {
        suspend fun refresh() {
            if (WeatherProvider.isStale(weather)) {
                withContext(Dispatchers.IO) { WeatherProvider.fetch(context) }?.let { weather = it }
            }
            withContext(Dispatchers.IO) { CryptoProvider.fetch(context) }?.let { crypto = it }
            withContext(Dispatchers.IO) { SportsProvider.fetch(context) }?.let { sports = it }
        }
        refresh()
        while (true) {
            delay(10 * 60_000)
            refresh()
        }
    }

    // Медиа-виджеты: YouTube RSS и постеры фильмов (кэш 10–60 минут)
    LaunchedEffect(prefs.widgets, prefs.ytChannel, prefs.tmdbToken) {
        if (prefs.has("youtube")) {
            // 1) мгновенно — наш кэш (показан из remember), 2) свежая личная лента из
            // кэша главного экрана NoDpiTube, 3) RSS как запасной вариант, если кэша нет.
            withContext(Dispatchers.IO) { SmartTubeFeedProvider.load(context) }
                .takeIf { it.videos.isNotEmpty() }
                ?.let { feed ->
                    // Не теряем уже загруженные обложки: сканер приносит только тексты.
                    videos = mergeThumbs(videos, feed.videos)
                    ytUpdated = feed.updatedAt
                }
            if (videos.isEmpty()) {
                withContext(Dispatchers.IO) { YouTubeProvider.fetch(context, prefs.ytChannel) }
                    ?.let { videos = it }
            }
            // Обложки: a11y отдаёт только текст, поэтому id ролика ищем на YouTube по
            // точному названию и подставляем настоящую миниатюру.
            videos = enrichThumbs(context, videos)
        }
        if (prefs.has("movies_seena") || prefs.has("movies_alpac")) {
            suspend fun refreshMovies() {
                withContext(Dispatchers.IO) { MoviesProvider.fetch(context, prefs.tmdbToken, "new") }
                    ?.let { movies = it }
                withContext(Dispatchers.IO) { MoviesProvider.fetch(context, prefs.tmdbToken, "top") }
                    ?.let { topMovies = it }
                // Основной источник — нативные подборки Watch Next (если выдано READ_TV_LISTINGS).
                withContext(Dispatchers.IO) { TvListingsProvider.load(context, "com.seena.app") }
                    .takeIf { it.isNotEmpty() }?.let { seenaTv = it }
                withContext(Dispatchers.IO) { TvListingsProvider.load(context, "cc.alcopa.tv") }
                    .takeIf { it.isNotEmpty() }?.let { alpacTv = it }
                android.util.Log.i(
                    "MoviesWidget",
                    "watchnext seena=${seenaTv.size} alpac=${alpacTv.size} tmdb=${movies.size}/${topMovies.size}",
                )
            }
            refreshMovies()
            // На Android 14 TvProvider часто закрыт даже при выданном READ_TV_LISTINGS.
            // Если каталог пуст (или сеть поднялась позже), повторяем TMDB/TVMaze через 6 с.
            if (movies.isEmpty() && topMovies.isEmpty()) {
                delay(6_000)
                refreshMovies()
            }
            // VPN/сеть на Google TV поднимаются не сразу: обновляем каталог раз в 10 минут,
            // чтобы виджеты Seena/Alpac сами заполнились без перезапуска лаунчера.
            while (true) {
                delay(10 * 60_000)
                refreshMovies()
            }
        }
    }

    // Новости: мгновенно кэш, затем свежие RSS раз в 30 минут (и при смене источников).
    LaunchedEffect(prefs.widgets, prefs.newsSources) {
        if (!prefs.has("news")) return@LaunchedEffect
        NewsProvider.cached(context).let {
            news = it.items
            newsAt = it.fetchedAt
        }
        while (true) {
            withContext(Dispatchers.IO) { NewsProvider.load(context, prefs.newsSources) }.let { snap ->
                if (snap.items.isNotEmpty()) {
                    news = snap.items
                    newsAt = snap.fetchedAt
                }
            }
            delay(30 * 60_000L)
        }
    }

    // Обновляем приложения, порядок и обои при каждом возврате на рабочий стол
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                wallpaper = WallpaperProvider.loadRandom(context)
                allEntries = repository.resolveAll()
                hiddenKeys = TilePrefs.loadHidden(context)
                orderKeys = TilePrefs.loadOrder(context)
                extraKeys = TilePrefs.loadExtra(context)
                if (!homePromptShown && !HomeRole.isHome(context)) {
                    homePromptShown = true
                    homePrefs.edit().putBoolean("home_prompt_shown", true).apply()
                    showHomePrompt = true
                }
                if (prefs.has("youtube")) {
                    // Вернулись с экрана NoDpiTube — подхватываем обновлённую главную ленту.
                    scope.launch(Dispatchers.IO) {
                        val feed = SmartTubeFeedProvider.load(context)
                        if (feed.videos.isEmpty()) return@launch
                        // Раньше здесь videos = feed.videos: сканер отдаёт строки без
                        // id и обложек, и карточки «слетали» в буквы до нового резолва.
                        val merged = mergeThumbs(videos, feed.videos)
                        val enriched = enrichThumbs(context, merged)
                        android.util.Log.i(
                            "YouTubeFeed",
                            "resume merge: ${enriched.count { it.thumbnail.isNotBlank() }}/${enriched.size} thumbs",
                        )
                        withContext(Dispatchers.Main) {
                            // Меняем список только если он реально отличается, иначе
                            // Compose перерисовывает карточки на ровном месте.
                            if (videos != enriched) {
                                videos = enriched
                                ytUpdated = feed.updatedAt
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose { voiceController.stop() }
    }

    BackHandler(enabled = showAllApps) { showAllApps = false }

    // Режим перемещения плитки: стрелки двигают её по карусели,
    // выход — только по «Назад», порядок к этому моменту уже сохранён.
    BackHandler(enabled = movingEntry != null) {
        persistOrder(orderKeys)
        movingEntry = null
    }

    LaunchedEffect(movingEntry) {
        if (movingEntry != null) {
            delay(80)
            runCatching { moveFocus.requestFocus() }
        }
    }

    if (showAllApps) {
        AllAppsScreen(
            apps = repository.allApps(),
            onOpen = { entry -> entry.launchIntent?.let { context.startActivity(it) } },
            onBack = { showAllApps = false },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        WallpaperLayer(wallpaper, palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 28.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (prefs.showClock) {
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                            color = palette.textPrimary,
                            fontSize = 90.sp,
                            fontWeight = FontWeight.Light,
                        )
                        Text(
                            text = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now),
                            color = palette.textSecondary,
                            fontSize = 18.sp,
                        )
                    }
                }

                // Три одинаковых квадрата: голос, сеть, настройки (прозрачность — как у иконок плиток)
                val chipAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f)
                SquareChip(LauncherIcons.Mic, alpha = chipAlpha) { beginVoice(false) }
                Spacer(Modifier.width(12.dp))
                SquareChip(
                    icon = if (network.kind == NetworkKind.ETHERNET) LauncherIcons.Cable else LauncherIcons.Wifi,
                    tint = if (network.kind == NetworkKind.ETHERNET) palette.accentAlt else palette.textPrimary,
                    alpha = chipAlpha,
                ) { onOpenWifi() }
                Spacer(Modifier.width(12.dp))
                SquareChip(LauncherIcons.Gear, tint = palette.textPrimary, alpha = chipAlpha) { showSettings = true }
                // На сертифицированных устройствах (Google Streamer) root нет —
                // su-команды не работают, поэтому кнопки не показываем вовсе.
                if (hasRoot) {
                    Spacer(Modifier.width(12.dp))
                    SquareChip(LauncherIcons.Power, tint = palette.down, alpha = chipAlpha) {
                        if (ShellActions.powerOff()) {
                            onToast("Выключаю приставку…")
                        } else {
                            onToast("Не удалось выключить — используйте пульт")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    SquareChip(LauncherIcons.Reboot, tint = palette.accent, alpha = chipAlpha) {
                        if (ShellActions.reboot()) {
                            onToast("Перезагружаю…")
                        } else {
                            onToast("Не удалось перезагрузить — используйте пульт")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (prefs.widgets.isNotEmpty()) {
                val alpha = prefs.widgetOpacity.coerceIn(0.10f, 1f)
                val ids = prefs.widgets.take(MAX_WIDGETS)
                var widgetIndex by remember(ids) { mutableIntStateOf(0) }
                var manual by remember { mutableStateOf(false) }
                var insideWidget by remember { mutableStateOf(false) }
                var boxFocused by remember { mutableStateOf(false) }
                val lastSwitchMs = remember { longArrayOf(0L) }
                val carouselFocus = remember { FocusRequester() }
                val contentFocus = remember { FocusRequester() }
                // Фокус на первую карточку активного виджета: DOWN должен сразу
                // подсвечивать карточку, а не «съедать» первое нажатие.
                val firstFocus = remember { mutableMapOf<String, FocusRequester>() }
                val focusManager = LocalFocusManager.current
                val currentId = ids[widgetIndex.coerceIn(0, ids.lastIndex)]

                // Фокус после старта ставим на карусель, чтобы D-pad сразу листал виджеты.
                // Плитки приложений тоже просят фокус при появлении — поэтому несколько попыток.
                LaunchedEffect(Unit) {
                    repeat(12) {
                        delay(250)
                        if (!boxFocused) runCatching { carouselFocus.requestFocus() }
                    }
                }

                // Пока фокус не внутри виджета и пользователь не листал вручную — карусель
                // сама плавно меняет виджеты (интервал задаётся в настройках).
                LaunchedEffect(prefs.carouselSeconds, manual, insideWidget, ids.size) {
                    if (prefs.carouselSeconds <= 0 || manual || insideWidget || ids.size < 2) return@LaunchedEffect
                    while (true) {
                        delay(prefs.carouselSeconds * 1000L)
                        widgetIndex = (widgetIndex + 1) % ids.size
                    }
                }

                LaunchedEffect(insideWidget, currentId) {
                    if (!insideWidget) return@LaunchedEffect
                    val request = firstFocus.getOrPut(currentId) { FocusRequester() }
                    // Ретрай нужен только пока Compose не отдал фокус карточке.
                    // После успеха цикл обязан остановиться: иначе повторные
                    // requestFocus каждые 180 мс «дёргают» фокус обратно на первую
                    // карточку и съедают первые нажатия Влево/Вправо внутри LazyRow.
                    repeat(12) {
                        if (runCatching { request.requestFocus() }.isSuccess) return@LaunchedEffect
                        delay(180)
                    }
                }

                // BACK из содержимого виджета возвращает фокус на уровень карусели, а не выходит из лаунчера.
                BackHandler(enabled = insideWidget) {
                    insideWidget = false
                    runCatching { carouselFocus.requestFocus() }
                }

                Column(Modifier.fillMaxWidth()) {
                    // Точки-индикаторы видны при ручном листании/внутри виджета. Место под них
                    // зарезервировано всегда — иначе их появление дёргает layout и сбрасывает
                    // фокус с карточки в момент, когда пользователь только что нажал DOWN.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .padding(bottom = 8.dp)
                            .alpha(if (manual || insideWidget) 1f else 0f),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ids.indices.forEach { i ->
                            Box(
                                Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (i == widgetIndex) 9.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i == widgetIndex) palette.accent
                                        else palette.textSecondary.copy(alpha = 0.35f),
                                    ),
                            )
                        }
                    }
                    // Невидимый «якорь» фокуса на уровне карусели: держит D-pad на виджетах,
                    // а DOWN отправляет фокус внутрь содержимого (на карточки).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .focusRequester(carouselFocus)
                            .onFocusChanged { boxFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                // Фокус внутри виджета: все стрелки уходят в LazyRow напрямую,
                                // карусель ничего не перехватывает и не дёргает фокус.
                                if (insideWidget) return@onPreviewKeyEvent false
                                // Автоповтор пульта игнорируем: одно нажатие — один виджет.
                                if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                                // KeyUp стрелок тоже съедаем, иначе система доскроллит второй раз.
                                if (event.type == KeyEventType.KeyUp) {
                                    return@onPreviewKeyEvent when (event.key) {
                                        Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp,
                                        Key.DirectionDown, Key.Back -> true
                                        else -> false
                                    }
                                }
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                android.util.Log.d(
                                    "Carousel",
                                    "key=${event.key} idx=$widgetIndex size=${ids.size} manual=$manual inside=$insideWidget",
                                )
                                when (event.key) {
                                    Key.DirectionLeft -> {
                                        if (ids.size < 2) return@onPreviewKeyEvent false
                                        if (!debounce(lastSwitchMs)) return@onPreviewKeyEvent true
                                        manual = true
                                        insideWidget = false
                                        widgetIndex = (widgetIndex - 1 + ids.size) % ids.size
                                        // Фокус не должен «проваливаться» в карточки при листании
                                        // виджетов — возвращаем его на уровень карусели.
                                        runCatching { carouselFocus.requestFocus() }
                                        true
                                    }

                                    Key.DirectionRight -> {
                                        if (ids.size < 2) return@onPreviewKeyEvent false
                                        if (!debounce(lastSwitchMs)) return@onPreviewKeyEvent true
                                        manual = true
                                        insideWidget = false
                                        widgetIndex = (widgetIndex + 1) % ids.size
                                        runCatching { carouselFocus.requestFocus() }
                                        true
                                    }

                                    Key.DirectionUp -> {
                                        manual = true
                                        false
                                    }

                                    Key.DirectionDown -> {
                                        // Сразу ставим фокус на ПЕРВУЮ карточку виджета:
                                        // DOWN не должен «съедать» первое нажатие. У каждого
                                        // виджета свой FocusRequester на первую карточку.
                                        val request = firstFocus.getOrPut(currentId) { FocusRequester() }
                                        val focusedCard = runCatching { request.requestFocus() }.isSuccess
                                        android.util.Log.d(
                                            "Carousel",
                                            "down focusedCard=$focusedCard id=$currentId",
                                        )
                                        if (focusedCard) {
                                            // Фокус уже на карточке — BACK должен вернуть
                                            // на карусель. manual не трогаем: точки уже
                                            // зарезервированы, layout не дёргается.
                                            insideWidget = true
                                        } else {
                                            runCatching { contentFocus.requestFocus() }
                                            focusManager.moveFocus(FocusDirection.Down)
                                        }
                                        true
                                    }

                                    else -> false
                                }
                            }
                            .focusable(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp)
                            .height(WidgetHeight)
                            .alpha(alpha)
                            .focusRequester(contentFocus)
                            .focusable()
                            // Фокус ушёл внутрь виджета — запоминаем это, чтобы BACK
                            // вернул на карусель, а не закрыл лаунчер.
                            .onFocusChanged { state ->
                                if (state.hasFocus) insideWidget = true
                            },
                    ) {
                        AnimatedContent(
                            targetState = currentId,
                            transitionSpec = {
                                val from = ids.indexOf(initialState)
                                val to = ids.indexOf(targetState)
                                val forward = to >= from
                                val spec = tween<IntOffset>(durationMillis = 420)
                                if (forward) {
                                    (slideInHorizontally(spec) { it / 4 } + fadeIn(tween(400))) togetherWith
                                        (slideOutHorizontally(spec) { -it / 4 } + fadeOut(tween(280)))
                                } else {
                                    (slideInHorizontally(spec) { -it / 4 } + fadeIn(tween(400))) togetherWith
                                        (slideOutHorizontally(spec) { it / 4 } + fadeOut(tween(280)))
                                }
                            },
                            label = "widgetCarousel",
                        ) { id ->
                            Box(Modifier.fillMaxSize()) {
                            when (id) {
                                "news" -> NewsWidget(
                                    entries = news,
                                    updatedAt = newsAt,
                                    modifier = Modifier.fillMaxSize(),
                                    firstFocus = firstFocus.getOrPut("news") { FocusRequester() },
                                    onOpen = { item -> openNewsArticle(context, item) },
                                )
                                "weather" -> WeatherWidget(weather, Modifier.fillMaxSize())
                                // Крипта и Спорт — компактные карточки по центру, а не
                                // на весь экран: так они не выглядят пустыми.
                                "crypto" -> CryptoWidget(crypto, Modifier.fillMaxSize())
                                "sport" -> Box(
                                    Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SportsWidget(sports, Modifier.fillMaxWidth().height(218.dp))
                                }
                                "youtube" -> YouTubeWidget(
                                    videos = videos,
                                    updatedAt = ytUpdated,
                                    modifier = Modifier.fillMaxSize(),
                                    firstFocus = firstFocus.getOrPut("youtube") { FocusRequester() },
                                    onOpenHome = {
                                        // Баннер ведёт на главную ленту NoDpiTube.
                                        scope.launch(Dispatchers.IO) { ChannelsProvider.openSmartTubeHome(context) }
                                    },
                                    onPlay = { video ->
                                        // Карточка включает именно этот ролик: id ищем прямо
                                        // здесь (поиск YouTube по точному названию), а если
                                        // сеть подвела — открываем поиск NoDpiTube и кликаем.
                                        scope.launch(Dispatchers.IO) {
                                            val id = video.id.takeIf { it.length == 11 }
                                                ?: YouTubeResolver.resolve(context, video.title)
                                            if (id != null) {
                                                ChannelsProvider.openYouTubeVideo(context, id)
                                            } else {
                                                YouTubeFeedScanner.rememberPendingTitle(video.title)
                                                ChannelsProvider.openSmartTubeSearch(context, video.title)
                                            }
                                        }
                                    },
                                )
                                "movies_seena", "movies_alpac" -> {
                                    val isAlpac = id == "movies_alpac"
                                    val packageName = MoviesProvider.packageFor(id)
                                    val nativeListings = if (isAlpac) alpacTv else seenaTv
                                    val accent = if (isAlpac) Color(0xFFFFB020) else Color(0xFFFF4D8D)
                                    val cards = if (nativeListings.isNotEmpty()) {
                                        nativeListings.map { listing ->
                                            MovieCard(
                                                title = listing.title,
                                                poster = listing.poster,
                                                intentUri = listing.intentUri,
                                            )
                                        }
                                    } else {
                                        (if (isAlpac) topMovies else movies).map { movie ->
                                            MovieCard(
                                                title = movie.title,
                                                poster = movie.poster,
                                                rating = movie.rating,
                                                id = movie.id,
                                            )
                                        }
                                    }
                                    MoviesWidget(
                                        title = if (isAlpac) "ALPAC" else "Seena",
                                        pill = if (nativeListings.isNotEmpty()) "Watch Next" else "TMDB/TVMaze",
                                        accent = accent,
                                        cards = cards,
                                        modifier = Modifier.fillMaxSize(),
                                        firstFocus = firstFocus.getOrPut(currentId) { FocusRequester() },
                                        emptyTitle = if (isAlpac) "Открыть ALPAC" else "Открыть Seena",
                                        emptyHint = "Нет данных Watch Next",
                                        onEmptyClick = {
                                            scope.launch(Dispatchers.IO) {
                                                ChannelsProvider.openApp(context, packageName)
                                            }
                                        },
                                    ) { card ->
                                        if (card.intentUri.isNotBlank()) {
                                            ChannelsProvider.openListing(
                                                context = context,
                                                packageName = packageName,
                                                intentUri = card.intentUri,
                                                title = card.title,
                                            )
                                        } else {
                                            ChannelsProvider.openMovie(
                                                context = context,
                                                movieId = card.id,
                                                packageName = packageName,
                                                source = prefs.tmdbToken.isNotBlank(),
                                                title = card.title,
                                            )
                                        }
                                    }
                                }
                                "channels" -> ChannelsWidget(
                                    channels = ChannelsProvider.tiles,
                                    modifier = Modifier.fillMaxSize(),
                                    firstFocus = firstFocus.getOrPut("channels") { FocusRequester() },
                                ) { channel -> ChannelsProvider.openChannel(context, channel) }
                            }
                            }
                        }
                    }
                }
            }

            // Прижимаем карусель к нижнему краю
            Spacer(Modifier.weight(1f))

            val listState = rememberLazyListState()
            val firstFocus = remember { FocusRequester() }
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                // Отступы внутри ленты, а не у колонки: иначе LazyRow обрезает
                // фокусное увеличение крайних плиток ровно по границе паддинга.
                contentPadding = PaddingValues(horizontal = 28.dp),
            ) {
                items(
                    count = visibleApps.size,
                    key = { index -> TilePrefs.keyOf(visibleApps[index]) },
                ) { index ->
                    val entry = visibleApps[index]
                    val moving = movingEntry != null &&
                        TilePrefs.keyOf(movingEntry!!) == TilePrefs.keyOf(entry)
                    AppTile(
                        title = entry.title,
                        icon = entry.icon,
                        packageName = entry.packageName,
                        installed = entry.installed,
                        showLabel = false,
                        highlight = moving,
                        backgroundAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        iconAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        onClick = { onOpenApp(entry) },
                        onLongClick = { menuEntry = entry },
                        modifier = Modifier
                            .size(width = TileSize, height = TileSize)
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    )
                }
                item {
                    AppTile(
                        title = "Трансляция",
                        icon = null,
                        vector = LauncherIcons.Cast,
                        installed = true,
                        showLabel = false,
                        backgroundAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        iconAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        onClick = {
                            val intent = context.packageManager
                                .getLaunchIntentForPackage(AppRepository.MIRACAST)
                            if (intent != null) {
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } else {
                                onToast("Ресивер трансляции не найден")
                            }
                        },
                        modifier = Modifier.size(width = TileSize, height = TileSize),
                    )
                }
                item {
                    AppTile(
                        title = "Все приложения",
                        icon = null,
                        vector = LauncherIcons.Grid,
                        installed = true,
                        showLabel = false,
                        backgroundAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        iconAlpha = prefs.iconOpacity.coerceIn(0.10f, 1f),
                        onClick = { showAllApps = true },
                        modifier = Modifier.size(width = TileSize, height = TileSize),
                    )
                }
            }

            // Без явного запроса фокуса Compose не отдаёт D-pad первой плитке.
            LaunchedEffect(Unit) {
                if (!showAllApps && !showSettings && !showVoiceMenu) {
                    delay(350)
                    runCatching { firstFocus.requestFocus() }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        menuEntry?.let { entry ->
            TileMenuDialog(
                title = entry.title,
                onHide = {
                    persistHidden(hiddenKeys + TilePrefs.keyOf(entry))
                    menuEntry = null
                },
                onMove = {
                    menuEntry = null
                    movingEntry = entry
                },
                onDismiss = { menuEntry = null },
            )
        }

        if (movingEntry != null) {
            // В режиме перемещения фокус живёт на оверлее: перестановка плиток перестраивает
            // LazyRow и плитка теряет фокус, из-за чего стрелки переставали работать.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(moveFocus)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        val moving = movingEntry ?: return@onPreviewKeyEvent false
                        if (event.type != KeyEventType.KeyDown) {
                            return@onPreviewKeyEvent false
                        }
                        when (event.key) {
                            Key.DirectionLeft -> {
                                moveTile(moving, -1)
                                true
                            }

                            Key.DirectionRight -> {
                                moveTile(moving, 1)
                                true
                            }

                            // OK в режиме перемещения не должен запускать приложение.
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> true
                            else -> false
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                GlassSurface(modifier = Modifier.padding(bottom = 172.dp)) {
                    Text(
                        text = "Перемещение: ◀ ▶ — двигать плитку, «Назад» — сохранить",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    )
                }
            }
        }

        if (showSettings) {
            SettingsDialog(
                prefs = prefs,
                remoteUrl = remoteUrl,
                entries = allTiles,
                order = orderKeys,
                hidden = hiddenKeys,
                addable = repository.allApps(),
                extraKeys = extraKeys,
                onOrderChange = { persistOrder(it) },
                onHiddenChange = { persistHidden(it) },
                onAddApp = { addExtraApp(it) },
                onRemoveExtra = { removeExtraApp(it) },
                onPrefsChange = { newPrefs ->
                    prefs = newPrefs
                    savePrefs(context, newPrefs)
                    onThemeChange(newPrefs.theme)
                },
                onClose = { showSettings = false },
                onToast = onToast,
            )
        }

        if (showHomePrompt && !HomeRole.isHome(context)) {
            // Android 14 (Google Streamer) сам не назначает лаунчер: просим подтвердить.
            Dialog(
                onDismissRequest = { showHomePrompt = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                GlassSurface(
                    focused = true,
                    tint = palette.cardTop.copy(alpha = 0.97f),
                    modifier = Modifier.fillMaxWidth(0.64f),
                ) {
                    Column(Modifier.padding(horizontal = 26.dp, vertical = 22.dp)) {
                        Text(
                            "Сделать «Мой ТВ» домашним экраном?",
                            color = palette.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Android 14 не меняет лаунчер без подтверждения. Выберите «Мой ТВ» — " +
                                "приставка будет включаться сразу на нашем экране.",
                            color = palette.textSecondary,
                            fontSize = 15.sp,
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FocusPill(onClick = {
                                showHomePrompt = false
                                if (!HomeRole.request(context)) {
                                    onToast("Не удалось открыть выбор лаунчера")
                                }
                            }) {
                                Text("Выбрать домашним", color = palette.textPrimary, fontSize = 16.sp)
                            }
                            FocusPill(onClick = { showHomePrompt = false }) {
                                Text("Позже", color = palette.textSecondary, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }

        if (voiceVisible) {
            VoiceOverlay(
                listening = voiceError == null && voicePartial == null,
                partial = voicePartial,
                error = voiceError,
                onCancel = {
                    voiceVisible = false
                    voiceController.stop()
                },
                onRetry = { beginVoice(voiceSessionRemote) },
            )
        }

        if (showVoiceMenu) {
            VoiceMenuDialog(
                query = voiceQuery,
                targets = SearchDispatcher.available(context),
                onPick = { target ->
                    showVoiceMenu = false
                    SearchDispatcher.dispatch(context, target, voiceQuery)?.let { onToast(it) }
                },
                onDismiss = { showVoiceMenu = false },
            )
        }
    }
}

private fun startVoice(
    controller: VoiceSearchController,
    onPartial: (String) -> Unit,
    onResult: (String) -> Unit,
    onFailed: (String) -> Unit,
    remoteStart: Boolean = false,
) {
    // Остаёмся в своём оверлее: системный ACTION_VOICE_COMMAND больше не вызываем.
    if (!controller.hasMicPermission()) {
        onFailed("Нет разрешения на микрофон")
        return
    }
    if (!controller.isAvailable()) {
        onFailed("Распознавание речи недоступно")
        return
    }
    controller.start(
        onPartial = onPartial,
        onResult = onResult,
        onFailed = onFailed,
        remoteStart = remoteStart,
    )
}

@Composable
private fun SquareChip(
    icon: ImageVector,
    tint: Color? = null,
    circle: Boolean = false,
    alpha: Float = 1f,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val palette = LocalTvPalette.current
    val color = tint ?: palette.textPrimary
    val shape = if (circle) CircleShape else RoundedCornerShape(20.dp)
    val modifier = Modifier
        .size(64.dp)
        .clip(shape)
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    if (circle) {
        GlassCircle(modifier = modifier, focused = focused) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(30.dp).alpha(alpha),
                )
            }
        }
    } else {
        GlassSurface(modifier = modifier, focused = focused) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(30.dp).alpha(alpha),
                )
            }
        }
    }
}

@Composable
private fun WeatherCard(
    info: WeatherInfo?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    WeatherWidget(info, modifier, opacity)
}

@Composable
private fun CryptoCard(
    snapshot: CryptoSnapshot?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    CryptoWidget(snapshot, modifier, opacity)
}

@Composable
private fun WallpaperLayer(wallpaper: ImageBitmap?, palette: TvPalette) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        // Нейтральный scrim: только лёгкое затемнение под текст.
                        // Обои остаются в своих настоящих цветах на любой теме.
                        Brush.verticalGradient(
                            listOf(
                                Color(0x40000000),
                                Color(0x26000000),
                                Color(0x4D000000),
                            )
                        )
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(palette.cardTop, palette.scrimBottom),
                            radius = 1_400f,
                        )
                    ),
            )
        }
    }
}

/* getFloat may crash when a key was stored as a string (e.g. edited via su) - read defensively. */
private fun safeFloat(prefs: android.content.SharedPreferences, key: String, fallback: Float): Float =
    runCatching { prefs.getFloat(key, fallback) }
        .getOrElse { prefs.getString(key, null)?.toFloatOrNull() ?: fallback }

/**
 * Открывает новость. На Google Streamer нет браузера — ACTION_VIEW резолвится
 * в системную заглушку com.android.tv.frameworkpackagestubs, поэтому там статью
 * показываем во встроенной читалке ArticleActivity.
 */
private fun openNewsArticle(context: android.content.Context, item: NewsItem) {
    // Статья всегда открывается ВНУТРИ лаунчера (ArticleActivity/WebView) явным интентом.
    // Внешний браузер на Google TV часто открывает стартовую страницу вместо ссылки,
    // а резолвер может отдать плеер, перехвативший http.
    val intent = Intent(context, ru.azik.mytvlauncher.ArticleActivity::class.java)
        .putExtra(ru.azik.mytvlauncher.ArticleActivity.EXTRA_URL, item.url)
        .putExtra(ru.azik.mytvlauncher.ArticleActivity.EXTRA_TITLE, item.title)
        .putExtra(ru.azik.mytvlauncher.ArticleActivity.EXTRA_SOURCE, item.source)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { android.util.Log.w("NewsWidget", "open failed: ${it.message}") }
    android.util.Log.i("NewsWidget", "open ${item.source}: article=explicit ${item.url}")
}

private fun readPrefs(context: android.content.Context): LauncherPrefs {
    val prefs = context.getSharedPreferences("launcher_ui", android.content.Context.MODE_PRIVATE)
    val widgetsRaw = prefs.getString("widgets", null)
    var widgets = when {
        widgetsRaw != null -> widgetsRaw.split('|').filter { it.isNotBlank() }.take(MAX_WIDGETS)
        // обратная совместимость с 2.6.4 и раньше
        else -> buildList {
            if (prefs.getBoolean("show_weather", true)) add("weather")
            if (prefs.getBoolean("show_crypto", true)) add("crypto")
            if (prefs.getBoolean("show_sport", true)) add("sport")
        }
    }
    // Один раз мигрируем существующий список: виджет «Новости» включён по умолчанию.
    if (widgetsRaw != null && widgets.none { it == "news" } && !prefs.getBoolean("widgets_news_migrated", false)) {
        val migrated = (listOf("news") + widgets).take(MAX_WIDGETS)
        prefs.edit()
            .putString("widgets", migrated.joinToString("|"))
            .putBoolean("widgets_news_migrated", true)
            .apply()
        widgets = migrated
    }
    // 3.6: карусель раньше хранила максимум три виджета. Один раз включаем весь
    // каталог, чтобы пользователь увидел все восемь и мог отключить лишние сам.
    if (widgetsRaw != null && !prefs.getBoolean("widgets_v36_migrated", false)) {
        val all = WidgetCatalog.map { it.first }
        prefs.edit()
            .putString("widgets", all.joinToString("|"))
            .putBoolean("widgets_v36_migrated", true)
            .apply()
        widgets = all
    }
    return LauncherPrefs(
        showClock = prefs.getBoolean("show_clock", true),
        widgets = widgets,
        widgetOpacity = safeFloat(prefs, "widget_opacity", 1f),
        iconOpacity = safeFloat(prefs, "icon_opacity", 1f),
        theme = prefs.getString("theme", "dark-blue") ?: "dark-blue",
        ytChannel = prefs.getString("yt_channel", "UC_x5XG1OV2P6uZZ5FSM9Ttw")
            ?: "UC_x5XG1OV2P6uZZ5FSM9Ttw",
        tmdbToken = prefs.getString("tmdb_token", "") ?: "",
        newsSources = prefs.getString("news_sources", null)
            ?.split('|')?.filter { it.isNotBlank() }
            ?.ifEmpty { null }
            ?: NewsProvider.DEFAULT_SOURCES,
        carouselSeconds = prefs.getInt("carousel_seconds", 10).coerceIn(0, 120),
        aggressiveHome = prefs.getBoolean("aggressive_home", true),
    )
}

private fun savePrefs(context: android.content.Context, value: LauncherPrefs) {
    context.getSharedPreferences("launcher_ui", android.content.Context.MODE_PRIVATE).edit()
        .putBoolean("show_clock", value.showClock)
        .putString("widgets", value.widgets.take(MAX_WIDGETS).joinToString("|"))
        .putFloat("widget_opacity", value.widgetOpacity)
        .putFloat("icon_opacity", value.iconOpacity)
        .putString("theme", value.theme)
        .putString("yt_channel", value.ytChannel)
        .putString("tmdb_token", value.tmdbToken)
        .putString("news_sources", value.newsSources.joinToString("|"))
        .putInt("carousel_seconds", value.carouselSeconds)
        .putBoolean("aggressive_home", value.aggressiveHome)
        .putBoolean("widgets_v36_migrated", true)
        .apply()
}

/** Не чаще одного переключения за 300 мс: защита от двойных событий и дребезга пульта. */
private fun debounce(last: LongArray): Boolean {
    val now = android.os.SystemClock.uptimeMillis()
    if (now - last[0] < 300L) return false
    last[0] = now
    return true
}
