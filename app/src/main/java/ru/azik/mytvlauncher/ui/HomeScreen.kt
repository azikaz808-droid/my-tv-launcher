package ru.azik.mytvlauncher.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.AppRepository
import ru.azik.mytvlauncher.data.CryptoProvider
import ru.azik.mytvlauncher.data.CryptoSnapshot
import ru.azik.mytvlauncher.data.NetworkKind
import ru.azik.mytvlauncher.data.NetworkStatus
import ru.azik.mytvlauncher.data.TilePrefs
import ru.azik.mytvlauncher.data.WallpaperProvider
import ru.azik.mytvlauncher.data.WeatherInfo
import ru.azik.mytvlauncher.data.WeatherProvider
import ru.azik.mytvlauncher.voice.SearchDispatcher
import ru.azik.mytvlauncher.voice.VoiceSearchController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherPrefs(
    val showClock: Boolean = true,
    val showWeather: Boolean = true,
    val showCrypto: Boolean = true,
)

private val WidgetHeight = 340.dp

@Composable
fun HomeScreen(
    remoteUrl: String?,
    onOpenApp: (AppEntry) -> Unit,
    onLaunchIntent: (Intent) -> Unit,
    onToast: (String) -> Unit,
    onOpenWifi: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { AppRepository(context) }

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var allEntries by remember { mutableStateOf(repository.resolveAll()) }
    var hiddenKeys by remember { mutableStateOf(TilePrefs.loadHidden(context)) }
    var orderKeys by remember { mutableStateOf(TilePrefs.loadOrder(context)) }
    var extraKeys by remember { mutableStateOf(TilePrefs.loadExtra(context)) }
    var menuEntry by remember { mutableStateOf<AppEntry?>(null) }
    var wallpaper by remember { mutableStateOf(WallpaperProvider.loadRandom(context)) }
    var weather by remember { mutableStateOf(WeatherProvider.cached(context)) }
    var crypto by remember { mutableStateOf(CryptoProvider.cached(context)) }
    var network by remember { mutableStateOf(NetworkStatus.read(context)) }
    var now by remember { mutableStateOf(Date()) }
    var showAllApps by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showVoiceMenu by remember { mutableStateOf(false) }
    var voiceQuery by remember { mutableStateOf("") }

    val voiceController = remember { VoiceSearchController(context) }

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
    // Погода и крипта
    LaunchedEffect(Unit) {
        if (WeatherProvider.isStale(weather)) {
            WeatherProvider.fetch(context)?.let { weather = it }
        }
        if (CryptoProvider.isStale(crypto)) {
            CryptoProvider.fetch(context)?.let { crypto = it }
        }
        while (true) {
            delay(10 * 60_000)
            WeatherProvider.fetch(context)?.let { weather = it }
            CryptoProvider.fetch(context)?.let { crypto = it }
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
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose { voiceController.stop() }
    }

    BackHandler(enabled = showAllApps) { showAllApps = false }

    if (showAllApps) {
        AllAppsScreen(
            apps = repository.allApps(),
            onOpen = { entry -> entry.launchIntent?.let { context.startActivity(it) } },
            onBack = { showAllApps = false },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperLayer(wallpaper)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    if (prefs.showClock) {
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                            color = TextPrimary,
                            fontSize = 90.sp,
                            fontWeight = FontWeight.Light,
                        )
                        Text(
                            text = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now),
                            color = TextSecondary,
                            fontSize = 18.sp,
                        )
                    }
                }

                // Три одинаковых квадрата: голос, сеть, настройки
                SquareChip(LauncherIcons.Mic) {
                    startVoice(context, voiceController, onToast) { query ->
                        voiceQuery = query
                        val available = SearchDispatcher.available(context)
                        if (available.size >= 2) {
                            showVoiceMenu = true
                        } else if (available.size == 1) {
                            SearchDispatcher.dispatch(context, available.first(), query)
                                ?.let { onToast(it) }
                        } else {
                            onToast("Нет приложений с поиском")
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                SquareChip(
                    icon = if (network.kind == NetworkKind.ETHERNET) LauncherIcons.Cable else LauncherIcons.Wifi,
                    tint = if (network.kind == NetworkKind.ETHERNET) Color(0xFFFFC46B) else Color(0xFFEAF1FF),
                ) { onOpenWifi() }
                Spacer(Modifier.width(12.dp))
                SquareChip(LauncherIcons.Gear, tint = Color(0xFFF4F8FF)) { showSettings = true }
            }

            Spacer(Modifier.height(14.dp))

            if (prefs.showWeather || prefs.showCrypto) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefs.showWeather) {
                        WeatherCard(weather, Modifier.weight(1f).height(WidgetHeight))
                    }
                    if (prefs.showCrypto) {
                        CryptoCard(crypto, Modifier.weight(1f).height(WidgetHeight))
                    }
                }
            }

            // Прижимаем карусель к нижнему краю
            Spacer(Modifier.weight(1f))

            val listState = rememberLazyListState()
            val firstFocus = remember { FocusRequester() }
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(visibleApps.size) { index ->
                    val entry = visibleApps[index]
                    AppTile(
                        title = entry.title,
                        icon = entry.icon,
                        installed = entry.installed,
                        onClick = { onOpenApp(entry) },
                        onLongClick = { menuEntry = entry },
                        modifier = Modifier
                            .size(width = 310.dp, height = 160.dp)
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    )
                }
                item {
                    AppTile(
                        title = "Трансляция",
                        icon = null,
                        vector = LauncherIcons.Cast,
                        installed = true,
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
                        modifier = Modifier.size(width = 310.dp, height = 160.dp),
                    )
                }
                item {
                    AppTile(
                        title = "Все приложения",
                        icon = null,
                        vector = LauncherIcons.Grid,
                        installed = true,
                        onClick = { showAllApps = true },
                        modifier = Modifier.size(width = 310.dp, height = 160.dp),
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
                onLeft = {
                    moveTile(entry, -1)
                    menuEntry = null
                },
                onRight = {
                    moveTile(entry, 1)
                    menuEntry = null
                },
                onDismiss = { menuEntry = null },
            )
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
                },
                onClose = { showSettings = false },
                onToast = onToast,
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
    context: android.content.Context,
    controller: VoiceSearchController,
    onToast: (String) -> Unit,
    onResult: (String) -> Unit,
) {
    if (!controller.isAvailable()) {
        onToast("Служба распознавания речи недоступна")
        return
    }
    controller.start(
        onPartial = {},
        onResult = onResult,
        onFailed = { onToast(it) },
    )
}

@Composable
private fun SquareChip(
    icon: ImageVector,
    tint: Color = TextPrimary,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    GlassSurface(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        focused = focused,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun WeatherCard(
    info: WeatherInfo?,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Смоленск", color = TextSecondary, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Text(info?.description ?: "", color = TextSecondary, fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = info?.symbol ?: "🌡",
                    fontSize = 46.sp,
                )
                Text(
                    text = if (info != null) "${info.temp}°" else "--°",
                    color = TextPrimary,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val days = info?.days?.take(7) ?: emptyList()
                if (days.isEmpty()) {
                    Text("нет прогноза", color = TextSecondary, fontSize = 14.sp)
                }
                for (day in days) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.label, color = TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(day.symbol, fontSize = 22.sp)
                        Text(
                            text = "${day.tMax}°",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text("${day.tMin}°", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                WeatherStat("💧", "${info?.humidity ?: 0}%")
                WeatherStat("💨", "${info?.windSpeed ?: 0} м/с")
                WeatherStat("🧭", "${info?.pressureMmHg ?: 0} мм")
                WeatherStat("☔", "${info?.days?.firstOrNull()?.precipProb ?: 0}%")
            }
        }
    }
}

@Composable
private fun WeatherStat(icon: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 15.sp)
        Text(
            text = value,
            color = TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun CryptoCard(
    snapshot: CryptoSnapshot?,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Крипта", color = TextSecondary, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Text("CoinGecko", color = Color(0x66D7E1F5), fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            val quotes = snapshot?.quotes ?: emptyList()
            if (quotes.isEmpty()) {
                Text("нет данных", color = TextSecondary, fontSize = 14.sp)
            }
            val preferred = listOf("BTC", "ETH", "VET", "ETHFI", "ENA", "VTHO", "DOGE", "XMR")
            for (symbol in preferred) {
                val quote = quotes.firstOrNull { it.symbol == symbol } ?: continue
                val label = if (symbol in listOf("VTHO", "DOGE", "XMR")) "$symbol/USDT" else symbol
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = TextSecondary, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = CryptoProvider.formatPrice(quote.usd),
                        color = TextPrimary,
                        fontSize = 16.sp,
                        textAlign = TextAlign.End,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (snapshot != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("VTHO/VET", color = TextSecondary, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = "%.5f".format(snapshot.vthoPerVet),
                        color = TextPrimary,
                        fontSize = 16.sp,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperLayer(wallpaper: ImageBitmap?) {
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
                        Brush.verticalGradient(
                            listOf(
                                Color(0xB8040A14),
                                Color(0xC208101E),
                                Color(0xD9040A14),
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
                            colors = listOf(Color(0xFF16233A), Color(0xFF05080D)),
                            radius = 1_400f,
                        )
                    ),
            )
        }
    }
}

private fun readPrefs(context: android.content.Context): LauncherPrefs {
    val prefs = context.getSharedPreferences("launcher_ui", android.content.Context.MODE_PRIVATE)
    return LauncherPrefs(
        showClock = prefs.getBoolean("show_clock", true),
        showWeather = prefs.getBoolean("show_weather", true),
        showCrypto = prefs.getBoolean("show_crypto", true),
    )
}

private fun savePrefs(context: android.content.Context, value: LauncherPrefs) {
    context.getSharedPreferences("launcher_ui", android.content.Context.MODE_PRIVATE).edit()
        .putBoolean("show_clock", value.showClock)
        .putBoolean("show_weather", value.showWeather)
        .putBoolean("show_crypto", value.showCrypto)
        .apply()
}
