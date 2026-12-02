package ru.azik.mytvlauncher.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.AppRepository
import ru.azik.mytvlauncher.data.NetworkKind
import ru.azik.mytvlauncher.data.NetworkState
import ru.azik.mytvlauncher.data.NetworkStatus
import ru.azik.mytvlauncher.data.SystemActions
import ru.azik.mytvlauncher.data.WallpaperProvider
import ru.azik.mytvlauncher.data.WeatherInfo
import ru.azik.mytvlauncher.data.WeatherProvider
import ru.azik.mytvlauncher.touch.TouchBridgeSettings
import ru.azik.mytvlauncher.voice.SearchDispatcher
import ru.azik.mytvlauncher.voice.VoiceSearchController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TileShape = RoundedCornerShape(30.dp)
private val ChipShape = RoundedCornerShape(50)

/** Плитка главного экрана: приложение или системный список всех программ. */
sealed interface HomeTile {
    data class App(val entry: AppEntry) : HomeTile
    object AllApps : HomeTile
}

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val repository = remember { AppRepository(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var apps by remember { mutableStateOf(repository.resolveAll()) }
    var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }
    var weather by remember { mutableStateOf(WeatherProvider.cached(context)) }
    var network by remember { mutableStateOf(NetworkStatus.read(context)) }
    var now by remember { mutableStateOf(Date()) }
    var varDialog by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var voiceListening by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf<String?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var cursorSpeed by remember { mutableStateOf(TouchBridgeSettings.cursorSpeed(context)) }

    // Каждый возврат на рабочий стол: новая случайная картинка, свежий список приложений и сети.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                wallpaper = WallpaperProvider.loadRandom(context)
                apps = repository.resolveAll()
                network = NetworkStatus.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        wallpaper = WallpaperProvider.loadRandom(context)
    }

    LaunchedEffect(Unit) {
        if (WeatherProvider.isStale(weather)) {
            weather = WeatherProvider.fetch(context) ?: weather
        }
        while (true) {
            delay(15 * 60 * 1_000L)
            weather = WeatherProvider.fetch(context) ?: weather
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000L)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            network = NetworkStatus.read(context)
        }
    }

    val tiles = remember(apps) { apps.map { HomeTile.App(it) } + HomeTile.AllApps }

    val voiceController = remember { VoiceSearchController(context) }
    DisposableEffect(Unit) { onDispose { voiceController.stop() } }

    val refreshWeather: () -> Unit = {
        scope.launch { weather = WeatherProvider.fetch(context) ?: weather }
    }

    val openAllApps: () -> Unit = {
        if (!SystemActions.openAllApps(context)) {
            Toast.makeText(context, "Не удалось открыть список приложений", Toast.LENGTH_SHORT).show()
        }
    }

    val startVoiceListening: () -> Unit = {
        if (!voiceController.isAvailable()) {
            Toast.makeText(
                context,
                "На устройстве нет локального распознавания речи",
                Toast.LENGTH_LONG
            ).show()
        } else {
            showVoice = true
            voiceListening = true
            voicePartial = null
            voiceError = null
            voiceController.start(
                onPartial = { voicePartial = it },
                onResult = { text ->
                    voiceListening = false
                    val problem = SearchDispatcher.dispatch(context, text)
                    if (problem == null) {
                        showVoice = false
                    } else {
                        voiceError = problem
                    }
                },
                onFailed = { message ->
                    voiceListening = false
                    voiceError = message
                }
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceListening()
        } else {
            Toast.makeText(context, "Нет разрешения на микрофон", Toast.LENGTH_LONG).show()
        }
    }

    val openVoice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onEntryClick: (AppEntry) -> Unit = { entry ->
        if (!entry.installed) {
            Toast.makeText(context, "${entry.title} не установлен", Toast.LENGTH_SHORT).show()
        } else if (entry.packageName == AppRepository.VAR_TV) {
            // VAR.TV — тач-приложение; перед запуском предлагаем виртуальный курсор.
            varDialog = true
        } else {
            entry.launchIntent?.let { intent ->
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        Toast.makeText(
                            context,
                            "Не удалось запустить ${entry.title}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        WallpaperLayer(wallpaper)

        TopBar(
            weather = weather,
            network = network,
            onRefreshWeather = refreshWeather,
            onVoiceSearch = openVoice,
            onSettings = { showSettings = true },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 88.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.55f))
            ClockAndDate(now)
            Spacer(Modifier.height(56.dp))
            AppGrid(tiles = tiles, onAppClick = onEntryClick, onAllApps = openAllApps)
            Spacer(Modifier.weight(0.45f))
        }

        if (varDialog) {
            VarTvDialog(
                onDismiss = { varDialog = false },
                onWithCursor = {
                    varDialog = false
                    launchVar(context, cursor = true)
                },
                onWithoutCursor = {
                    varDialog = false
                    launchVar(context, cursor = false)
                }
            )
        }

        if (showSettings) {
            SettingsDialog(
                speed = cursorSpeed,
                onSpeedSelected = { value ->
                    cursorSpeed = value
                    TouchBridgeSettings.setCursorSpeed(context, value)
                },
                onSystemSettings = {
                    showSettings = false
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                onDismiss = { showSettings = false }
            )
        }

        if (showVoice) {
            VoiceOverlay(
                listening = voiceListening,
                partial = voicePartial,
                error = voiceError,
                onCancel = {
                    voiceController.stop()
                    showVoice = false
                }
            )
        }
    }
}

/* ------------------------------------------------------------------ фон */

@Composable
private fun WallpaperLayer(wallpaper: ImageBitmap?) {
    if (wallpaper != null) {
        Image(
            bitmap = wallpaper,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        // Scrim: тёмный градиент поверх фото — иконки и часы читаются на любой картинке.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x8C040C16), Color(0x99070F1E), Color(0xB3040A14))
                    )
                )
        )
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF07101F), Color(0xFF0D1C3D), Color(0xFF040A14))
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x3347A0FF), Color(0x00040A14)),
                        radius = 1_400f
                    )
                )
        )
        GridPattern()
    }
}

@Composable
private fun GridPattern() {
    Canvas(Modifier.fillMaxSize()) {
        val step = 96.dp.toPx()
        val lineColor = Color(0x144E6EAE)

        var x = 0f
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }
}

/* --------------------------------------------------------------- часы */

@Composable
private fun ClockAndDate(now: Date) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, d MMMM", Locale("ru", "RU")) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = timeFormat.format(now),
            fontSize = 148.sp,
            lineHeight = 152.sp,
            fontWeight = FontWeight.Thin,
            color = Color.White,
            letterSpacing = 6.sp
        )
        Text(
            text = dateFormat.format(now).replaceFirstChar { it.uppercase() },
            fontSize = 26.sp,
            fontWeight = FontWeight.Normal,
            color = Color(0xFF8FA3C8),
            letterSpacing = 2.sp
        )
    }
}

/* ------------------------------------------------------------ верхний ряд */

@Composable
private fun TopBar(
    weather: WeatherInfo?,
    network: NetworkState,
    onRefreshWeather: () -> Unit,
    onVoiceSearch: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 48.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Левый угол: голос и погода.
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FocusableChip(onClick = onVoiceSearch) {
                MicGlyph()
                Spacer(Modifier.width(10.dp))
                Text(text = "Голос", fontSize = 15.sp, color = Color(0xFFB9C8E6))
            }
            FocusableChip(onClick = onRefreshWeather) {
                Text(text = weather?.symbol ?: "🌡", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (weather != null) "${weather.temperature}°" else "--°",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Text(text = WeatherProvider.CITY, fontSize = 12.sp, color = Color(0xFF8FA3C8))
            }
        }

        // Правый угол: сеть и настройки.
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NetworkChip(network)
            FocusableChip(onClick = onSettings) {
                Text(text = "⚙", fontSize = 18.sp, color = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(text = "Настройки", fontSize = 15.sp, color = Color(0xFFB9C8E6))
            }
        }
    }
}

/** Настройки лаунчера: скорость курсора TouchBridge + переход в настройки Android. */
@Composable
private fun SettingsDialog(
    speed: Float,
    onSpeedSelected: (Float) -> Unit,
    onSystemSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройки лаунчера") },
        text = {
            Column {
                Text(
                    text = "Скорость курсора TouchBridge",
                    fontSize = 16.sp,
                    color = Color(0xFFDCE8FF)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchBridgeSettings.SPEED_OPTIONS.forEach { option ->
                        val selected = kotlin.math.abs(option - speed) < 0.01f
                        TextButton(
                            onClick = { onSpeedSelected(option) },
                            modifier = Modifier
                                .clip(ChipShape)
                                .background(if (selected) Color(0x407FB2FF) else Color(0x00000000))
                        ) {
                            Text(
                                text = (if (selected) "✓ " else "") + "×" + formatSpeed(option),
                                fontSize = 16.sp,
                                color = if (selected) Color(0xFF7FB2FF) else Color(0xFFB9C8E6),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Путь: лаунчер → VAR.TV → «С курсором». " +
                        "D-pad двигает курсор, OK — тап, Back закрывает рекламу и возвращает назад.",
                    fontSize = 12.sp,
                    color = Color(0xFF8FA3C8)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSystemSettings) { Text("Настройки Android") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

private fun formatSpeed(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else value.toString()

@Composable
private fun FocusableChip(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .clip(ChipShape)
            .background(if (focused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
            .border(
                width = 1.dp,
                color = if (focused) Color(0xFF7FB2FF) else Color(0x22FFFFFF),
                shape = ChipShape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Индикатор сети: не кликабелен, чтобы не перетягивать фокус. */
@Composable
private fun NetworkChip(network: NetworkState) {
    Row(
        modifier = Modifier
            .clip(ChipShape)
            .background(Color(0x14FFFFFF))
            .border(width = 1.dp, color = Color(0x22FFFFFF), shape = ChipShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NetworkGlyph(
            kind = network.kind,
            color = if (network.online) Color(0xFF8FE3B0) else Color(0xFFCD7A7A)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = network.label,
            fontSize = 14.sp,
            color = if (network.online) Color(0xFFB9C8E6) else Color(0xFFCD7A7A)
        )
    }
}

@Composable
private fun MicGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.36f, w * 0.02f),
            size = Size(w * 0.28f, w * 0.52f),
            cornerRadius = CornerRadius(w * 0.14f)
        )
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, w * 0.24f),
            size = Size(w * 0.56f, w * 0.42f),
            style = Stroke(width = w * 0.09f)
        )
        drawLine(Color.White, Offset(w * 0.5f, w * 0.66f), Offset(w * 0.5f, w * 0.84f), strokeWidth = w * 0.09f)
        drawLine(Color.White, Offset(w * 0.34f, w * 0.86f), Offset(w * 0.66f, w * 0.86f), strokeWidth = w * 0.09f)
    }
}

@Composable
private fun NetworkGlyph(kind: NetworkKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val stroke = Stroke(width = w * 0.10f)
        when (kind) {
            NetworkKind.WIFI -> {
                drawArc(color, 210f, 120f, false, Offset(w * 0.08f, w * 0.04f), Size(w * 0.84f, w * 0.84f), style = stroke)
                drawArc(color, 210f, 120f, false, Offset(w * 0.24f, w * 0.24f), Size(w * 0.52f, w * 0.52f), style = stroke)
                drawCircle(color, radius = w * 0.10f, center = Offset(w * 0.5f, w * 0.80f))
            }
            NetworkKind.ETHERNET -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.26f, w * 0.12f),
                    size = Size(w * 0.48f, w * 0.28f),
                    cornerRadius = CornerRadius(w * 0.05f)
                )
                repeat(3) { index ->
                    val x = w * (0.36f + index * 0.14f)
                    drawLine(color, Offset(x, w * 0.40f), Offset(x, w * 0.62f), strokeWidth = w * 0.08f)
                }
                drawLine(color, Offset(w * 0.28f, w * 0.86f), Offset(w * 0.72f, w * 0.86f), strokeWidth = w * 0.08f)
            }
            else -> {
                drawCircle(color, radius = w * 0.30f, center = Offset(w * 0.5f, w * 0.5f), style = stroke)
                drawCircle(color, radius = w * 0.10f, center = Offset(w * 0.5f, w * 0.5f))
            }
        }
    }
}

/* ---------------------------------------------------------------- сетка */

@Composable
private fun AppGrid(
    tiles: List<HomeTile>,
    onAppClick: (AppEntry) -> Unit,
    onAllApps: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(400L)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(30.dp)
    ) {
        tiles.chunked(4).forEachIndexed { rowIndex, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEachIndexed { columnIndex, tile ->
                    val isFirst = rowIndex == 0 && columnIndex == 0
                    val modifier = if (isFirst) Modifier.focusRequester(firstFocus) else Modifier
                    when (tile) {
                        is HomeTile.App -> AppTile(
                            entry = tile.entry,
                            onClick = { onAppClick(tile.entry) },
                            modifier = modifier
                        )
                        HomeTile.AllApps -> AllAppsTile(
                            onClick = onAllApps,
                            modifier = modifier
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTile(
    entry: AppEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.10f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "tileScale"
    )

    val active = entry.installed
    val icon = entry.icon

    Column(
        modifier = modifier
            .width(170.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TileBox(focused = focused, active = active) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = entry.title,
                    modifier = Modifier.size(84.dp),
                    colorFilter = if (active) null else ColorFilter.tint(Color(0xFF8A93A6))
                )
            } else {
                Text(
                    text = entry.title.take(1).uppercase(),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Light,
                    color = if (active) Color(0xFFDCE8FF) else Color(0xFF535C70)
                )
            }
        }

        TileCaption(
            title = entry.title,
            active = active,
            focused = focused,
            note = if (active) null else "не установлено"
        )
    }
}

@Composable
private fun AllAppsTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.10f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "allAppsScale"
    )

    Column(
        modifier = modifier
            .width(170.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TileBox(focused = focused, active = true) {
            AllAppsGlyph()
        }
        TileCaption(title = "Все приложения", active = true, focused = focused, note = null)
    }
}

/** Общая «плитка»: фон, рамка, свечение фокуса. */
@Composable
private fun TileBox(
    focused: Boolean,
    active: Boolean,
    content: @Composable () -> Unit
) {
    val glow by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "tileGlow"
    )
    val tileColor = when {
        focused && active -> Color(0xF2263C68)
        focused -> Color(0xE62A2E3A)
        active -> Color(0x1A16233B)
        else -> Color(0x12000000)
    }
    val borderColor = when {
        focused && active -> Color(0xFF7FB2FF)
        focused -> Color(0x66FFFFFF)
        else -> Color(0x22FFFFFF)
    }

    Box(
        modifier = Modifier
            .size(132.dp)
            .shadow(elevation = (glow * 26f).dp, shape = TileShape)
            .clip(TileShape)
            .background(tileColor)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor,
                shape = TileShape
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun TileCaption(
    title: String,
    active: Boolean,
    focused: Boolean,
    note: String?
) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = title,
        fontSize = 18.sp,
        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
        color = if (active) Color.White else Color(0xFF6B7690),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
    if (note != null) {
        Text(
            text = note,
            fontSize = 11.sp,
            color = Color(0xFF4C5566),
            maxLines = 1
        )
    }
}

/** Иконка «Все приложения»: сетка 3×3. */
@Composable
private fun AllAppsGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier.size(84.dp)) {
        val cell = size.minDimension / 3f
        val pad = cell * 0.13f
        val side = cell - pad * 2
        for (row in 0..2) {
            for (column in 0..2) {
                drawRoundRect(
                    color = Color(0xFFDCE8FF),
                    topLeft = Offset(column * cell + pad, row * cell + pad),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(cell * 0.18f)
                )
            }
        }
    }
}

/* ------------------------------------------------------- VAR.TV и курсор */

@Composable
private fun VarTvDialog(
    onDismiss: () -> Unit,
    onWithCursor: () -> Unit,
    onWithoutCursor: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("VAR.TV и виртуальный курсор") },
        text = {
            Text(
                "VAR.TV управляется касаниями, а пульт присылает только D-pad. " +
                    "Включить виртуальный курсор TouchBridge?\n\n" +
                    "D-pad двигает курсор, OK — нажатие в точку курсора, Back — назад."
            )
        },
        confirmButton = {
            TextButton(onClick = onWithCursor) { Text("С курсором") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onWithoutCursor) { Text("Без курсора") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        }
    )
}

/**
 * Включает/выключает курсор и запускает VAR.TV.
 * Если служба ещё не включена в настройках доступности — открываем их и подсказываем.
 */
private fun launchVar(context: Context, cursor: Boolean) {
    TouchBridgeSettings.setCursorEnabled(context, cursor)

    if (cursor && !TouchBridgeSettings.isServiceEnabled(context)) {
        Toast.makeText(
            context,
            "Включите службу «MyTV TouchBridge» в Настройки → Специальные возможности",
            Toast.LENGTH_LONG
        ).show()
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return
    }

    val intent = context.packageManager.getLaunchIntentForPackage(AppRepository.VAR_TV)
    if (intent == null) {
        Toast.makeText(context, "VAR.TV не установлен", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Не удалось запустить VAR.TV", Toast.LENGTH_SHORT).show()
    }
}
