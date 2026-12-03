package ru.azik.mytvlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherPrefs(
    val showClock: Boolean = true,
    val showWeather: Boolean = true,
    val showCrypto: Boolean = true,
)

@Composable
fun HomeScreen(
    remoteUrl: String?,
    onOpenApp: (ru.azik.mytvlauncher.data.AppEntry) -> Unit,
    onLaunchIntent: (Intent) -> Unit,
    onToast: (String) -> Unit,
    onOpenWifi: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { ru.azik.mytvlauncher.data.AppRepository(context) }

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var apps by remember { mutableStateOf(repository.resolveAll()) }
    var wallpaper by remember { mutableStateOf(ru.azik.mytvlauncher.data.WallpaperProvider.loadRandom(context)) }
    var weather by remember { mutableStateOf(ru.azik.mytvlauncher.data.WeatherProvider.cached(context)) }
    var crypto by remember { mutableStateOf(ru.azik.mytvlauncher.data.CryptoProvider.cached(context)) }
    var network by remember { mutableStateOf(ru.azik.mytvlauncher.data.NetworkStatus.read(context)) }
    var now by remember { mutableStateOf(Date()) }
    var showAllApps by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showVoiceMenu by remember { mutableStateOf(false) }
    var voiceQuery by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val voiceController = remember { ru.azik.mytvlauncher.voice.VoiceSearchController(context) }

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
            network = ru.azik.mytvlauncher.data.NetworkStatus.read(context)
            delay(20_000)
        }
    }
    // Погода и крипта
    LaunchedEffect(Unit) {
        if (ru.azik.mytvlauncher.data.WeatherProvider.isStale(weather)) {
            ru.azik.mytvlauncher.data.WeatherProvider.fetch(context)?.let { weather = it }
        }
        if (ru.azik.mytvlauncher.data.CryptoProvider.isStale(crypto)) {
            ru.azik.mytvlauncher.data.CryptoProvider.fetch(context)?.let { crypto = it }
        }
        while (true) {
            delay(10 * 60_000)
            ru.azik.mytvlauncher.data.WeatherProvider.fetch(context)?.let { weather = it }
            ru.azik.mytvlauncher.data.CryptoProvider.fetch(context)?.let { crypto = it }
        }
    }
    // Обновление приложений и обоев при возврате
    LaunchedEffect(showAllApps, showSettings, showVoiceMenu) {
        if (!showAllApps && !showSettings && !showVoiceMenu) {
            apps = repository.resolveAll()
        }
    }

    DisposableEffect(Unit) {
        onDispose { voiceController.stop() }
    }

    BackHandler(enabled = showAllApps) { showAllApps = false }

    if (showAllApps) {
        AllAppsScreen(
            apps = repository.allApps(),
            onOpen = { entry ->
                entry.launchIntent?.let {
                    context.startActivity(it)
                }
            },
            onBack = { showAllApps = false },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperLayer(wallpaper)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 56.dp, vertical = 40.dp),
        ) {
            // Верхний ряд: часы + виджеты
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
                    VoiceChip(
                        onClick = { startVoice(context, voiceController, onToast) { query ->
                            voiceQuery = query
                            val available = ru.azik.mytvlauncher.voice.SearchDispatcher.available(context)
                            if (available.size >= 2) {
                                showVoiceMenu = true
                            } else if (available.size == 1) {
                                ru.azik.mytvlauncher.voice.SearchDispatcher
                                    .dispatch(context, available.first(), query)?.let { voiceError = it }
                            } else {
                                onToast("Нет приложений с поиском")
                            }
                        } },
                    )
                }

                if (prefs.showWeather) {
                    WeatherWidget(weather)
                    Spacer(Modifier.width(16.dp))
                }
                if (prefs.showCrypto) {
                    CryptoWidget(crypto)
                    Spacer(Modifier.width(16.dp))
                }
                NetworkChip(network, onOpenWifi)
                Spacer(Modifier.width(12.dp))
                SettingsChip { showSettings = true }
            }

            Spacer(Modifier.height(44.dp))

            // Горизонтальная карусель приложений
            val listState = rememberLazyListState()
            val firstFocus = remember { FocusRequester() }
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(apps.size) { index ->
                    val entry = apps[index]
                    AppTile(
                        title = entry.title,
                        icon = entry.icon,
                        installed = entry.installed,
                        onClick = { onOpenApp(entry) },
                        modifier = Modifier
                            .size(width = 300.dp, height = 176.dp)
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    )
                }
                item {
                    AppTile(
                        title = "Трансляция",
                        icon = null,
                        installed = true,
                        onClick = {
                            val intent = context.packageManager
                                .getLaunchIntentForPackage(ru.azik.mytvlauncher.data.AppRepository.MIRACAST)
                            if (intent != null) {
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } else {
                                onToast("Ресивер трансляции не найден")
                            }
                        },
                        modifier = Modifier.size(width = 300.dp, height = 176.dp),
                    )
                }
                item {
                    AppTile(
                        title = "Все приложения",
                        icon = null,
                        installed = true,
                        onClick = { showAllApps = true },
                        modifier = Modifier.size(width = 300.dp, height = 176.dp),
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

            Spacer(Modifier.height(28.dp))
            Text(
                text = "OK — открыть   ·   ← → — выбор",
                color = Color(0x66D7E1F5),
                fontSize = 14.sp,
            )
        }

        if (showSettings) {
            SettingsDialog(
                prefs = prefs,
                remoteUrl = remoteUrl,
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
                targets = ru.azik.mytvlauncher.voice.SearchDispatcher.available(context),
                onPick = { target ->
                    showVoiceMenu = false
                    val error = ru.azik.mytvlauncher.voice.SearchDispatcher.dispatch(context, target, voiceQuery)
                    if (error != null) onToast(error)
                },
                onDismiss = { showVoiceMenu = false },
            )
        }
    }
}

private fun startVoice(
    context: android.content.Context,
    controller: ru.azik.mytvlauncher.voice.VoiceSearchController,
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
private fun WallpaperLayer(wallpaper: androidx.compose.ui.graphics.ImageBitmap?) {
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

@Composable
private fun VoiceChip(onClick: () -> Unit) {
    GlassSurface(
        modifier = Modifier
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text("🎙  Голос", color = TextPrimary, fontSize = 15.sp)
    }
}

@Composable
private fun SettingsChip(onClick: () -> Unit) {
    GlassSurface(
        modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("⚙  Настройки", color = TextPrimary, fontSize = 15.sp)
    }
}

@Composable
private fun NetworkChip(
    network: ru.azik.mytvlauncher.data.NetworkState,
    onClick: () -> Unit,
) {
    val icon = if (network.kind == ru.azik.mytvlauncher.data.NetworkKind.ETHERNET) "🔌" else "📶"
    val label = when (network.kind) {
        ru.azik.mytvlauncher.data.NetworkKind.ETHERNET -> "LAN"
        ru.azik.mytvlauncher.data.NetworkKind.WIFI -> "Wi-Fi"
        ru.azik.mytvlauncher.data.NetworkKind.MOBILE -> "LTE"
        ru.azik.mytvlauncher.data.NetworkKind.NONE -> "Нет сети"
        else -> "Сеть"
    }
    GlassSurface(
        modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("$icon  $label", color = TextPrimary, fontSize = 15.sp)
    }
}

@Composable
private fun WeatherWidget(info: ru.azik.mytvlauncher.data.WeatherInfo?) {
    GlassSurface(modifier = Modifier.width(300.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Смоленск",
                color = TextSecondary,
                fontSize = 12.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = info?.symbol ?: "🌡",
                    fontSize = 26.sp,
                )
                Text(
                    text = if (info != null) "${info.temp}°" else "--°",
                    color = TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val days = info?.days?.drop(1)?.take(4) ?: emptyList()
                if (days.isEmpty()) {
                    Text("нет прогноза", color = TextSecondary, fontSize = 12.sp)
                }
                for (day in days) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.label, color = TextSecondary, fontSize = 11.sp)
                        Text(day.symbol, fontSize = 14.sp)
                        Text(
                            text = "${day.tMax}°",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CryptoWidget(snapshot: ru.azik.mytvlauncher.data.CryptoSnapshot?) {
    GlassSurface(modifier = Modifier.width(250.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Крипта", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            val quotes = snapshot?.quotes ?: emptyList()
            if (quotes.isEmpty()) {
                Text("нет данных", color = TextSecondary, fontSize = 12.sp)
            }
            for (quote in quotes.filter { it.symbol in listOf("BTC", "ETH", "VET", "ETHFI", "ENA") }) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(quote.symbol, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = ru.azik.mytvlauncher.data.CryptoProvider.formatPrice(quote.usd),
                        color = TextPrimary,
                        fontSize = 12.sp,
                    )
                }
            }
            if (snapshot != null) {
                Text(
                    text = "VTHO/VET ${"%.5f".format(snapshot.vthoPerVet)}",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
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
