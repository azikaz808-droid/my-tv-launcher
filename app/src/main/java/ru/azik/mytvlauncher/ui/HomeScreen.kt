package ru.azik.mytvlauncher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.AppRepository
import ru.azik.mytvlauncher.data.WallpaperProvider
import ru.azik.mytvlauncher.touch.TouchBridgeSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TileShape = RoundedCornerShape(30.dp)

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val apps = remember { AppRepository(context).resolveAll() }
    val wallpaper = remember { WallpaperProvider.load(context) }
    var now by remember { mutableStateOf(Date()) }
    var varDialog by remember { mutableStateOf(false) }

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

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000L)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        WallpaperLayer(wallpaper)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 88.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.55f))
            ClockAndDate(now)
            Spacer(Modifier.height(56.dp))
            AppGrid(apps, onClick = onEntryClick)
            Spacer(Modifier.weight(0.45f))
        }

        SettingsCorner(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(28.dp)
        )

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
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC07101F), Color(0x990B172C), Color(0xE6040A14))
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

/* ---------------------------------------------------------------- сетка */

@Composable
private fun AppGrid(apps: List<AppEntry>, onClick: (AppEntry) -> Unit) {
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(400L)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(30.dp)
    ) {
        apps.chunked(4).forEachIndexed { rowIndex, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEachIndexed { columnIndex, entry ->
                    val isFirst = rowIndex == 0 && columnIndex == 0
                    AppTile(
                        entry = entry,
                        onClick = { onClick(entry) },
                        modifier = if (isFirst) Modifier.focusRequester(firstFocus) else Modifier
                    )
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
    val glow by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "tileGlow"
    )

    val active = entry.installed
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

        Spacer(Modifier.height(12.dp))
        Text(
            text = entry.title,
            fontSize = 18.sp,
            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) Color.White else Color(0xFF6B7690),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!active) {
            Text(
                text = "не установлено",
                fontSize = 11.sp,
                color = Color(0xFF4C5566),
                maxLines = 1
            )
        }
    }
}

/* ------------------------------------------------------------- настройки */

@Composable
private fun SettingsCorner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
            .border(
                width = 1.dp,
                color = if (focused) Color(0xFF7FB2FF) else Color(0x22FFFFFF),
                shape = RoundedCornerShape(50)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "⚙", fontSize = 20.sp, color = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(text = "Настройки", fontSize = 15.sp, color = Color(0xFFB9C8E6))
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
