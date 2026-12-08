package ru.azik.mytvlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.HomeRole
import ru.azik.mytvlauncher.data.NewsProvider
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette
import ru.azik.mytvlauncher.ui.theme.TvThemes

@Composable
fun SettingsDialog(
    prefs: LauncherPrefs,
    remoteUrl: String?,
    entries: List<AppEntry>,
    order: List<String>,
    hidden: Set<String>,
    addable: List<AppEntry>,
    extraKeys: List<String>,
    onOrderChange: (List<String>) -> Unit,
    onHiddenChange: (Set<String>) -> Unit,
    onAddApp: (AppEntry) -> Unit,
    onRemoveExtra: (String) -> Unit,
    onPrefsChange: (LauncherPrefs) -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalTvPalette.current
    var showTileEditor by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            tint = palette.cardTop.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 22.dp, vertical = 18.dp)
                    .heightIn(max = 900.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Настройки лаунчера",
                    color = palette.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(16.dp))

                SectionTitle("Тема оформления")
                TvThemes.chunked(3).forEach { rowThemes ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        for (theme in rowThemes) {
                            val selected = prefs.theme == theme.id
                            FocusPill(
                                onClick = { onPrefsChange(prefs.copy(theme = theme.id)) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = if (selected) "✓ ${theme.title}" else theme.title,
                                    color = if (selected) palette.focus else palette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                SectionTitle("Виджеты (максимум $MAX_WIDGETS)")
                ToggleRow(
                    title = "Часы",
                    checked = prefs.showClock,
                    onChange = { onPrefsChange(prefs.copy(showClock = it)) },
                    modifier = Modifier.focusRequester(firstFocus),
                )
                WidgetCatalog.forEach { (id, label) ->
                    val enabled = prefs.has(id)
                    val blocked = !enabled && prefs.widgets.size >= MAX_WIDGETS
                    ToggleRow(
                        title = if (blocked) "$label — лимит" else label,
                        checked = enabled,
                        onChange = { checked ->
                            if (checked && prefs.widgets.size >= MAX_WIDGETS) return@ToggleRow
                            val next = if (checked) prefs.widgets + id else prefs.widgets - id
                            onPrefsChange(prefs.copy(widgets = next.take(MAX_WIDGETS)))
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
                SectionTitle("Новости — RSS-источники")
                NewsProvider.SOURCES.forEach { source ->
                    ToggleRow(
                        title = source.title,
                        checked = source.id in prefs.newsSources,
                        onChange = { checked ->
                            val next = if (checked) prefs.newsSources + source.id
                            else prefs.newsSources - source.id
                            if (next.isNotEmpty()) onPrefsChange(prefs.copy(newsSources = next))
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
                SectionTitle("Карусель виджетов")
                Text(
                    text = "Авто-переключение виджетов",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    listOf(5, 10, 15, 30, 0).forEach { seconds ->
                        val selected = prefs.carouselSeconds == seconds
                        FocusPill(
                            onClick = { onPrefsChange(prefs.copy(carouselSeconds = seconds)) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (seconds == 0) "Выкл" else "$seconds с",
                                color = if (selected) palette.focus else palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Text(
                    text = "◀ ▶ — листать вручную (авто-смена останавливается), ▼ — войти в виджет, BACK — назад.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )

                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Агрессивный перехват Home (Google TV)",
                    checked = prefs.aggressiveHome,
                    onChange = { onPrefsChange(prefs.copy(aggressiveHome = it)) },
                )
                Text(
                    text = "Стоковый launcherx вышел вперёд — лаунчер сразу возвращает свой экран.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Прозрачность виджетов",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    FocusPill(onClick = { onPrefsChange(prefs.copy(widgetOpacity = (prefs.widgetOpacity - 0.05f).coerceIn(0.10f, 1f))) }) {
                        Text("−", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "${(prefs.widgetOpacity * 100).roundToInt()}%",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FocusPill(onClick = { onPrefsChange(prefs.copy(widgetOpacity = (prefs.widgetOpacity + 0.05f).coerceIn(0.10f, 1f))) }) {
                        Text("+", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Прозрачность подложек иконок",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    FocusPill(onClick = { onPrefsChange(prefs.copy(iconOpacity = (prefs.iconOpacity - 0.05f).coerceIn(0.10f, 1f))) }) {
                        Text("−", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "${(prefs.iconOpacity * 100).roundToInt()}%",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FocusPill(onClick = { onPrefsChange(prefs.copy(iconOpacity = (prefs.iconOpacity + 0.05f).coerceIn(0.10f, 1f))) }) {
                        Text("+", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Плитки")
                FocusPill(
                    onClick = { showTileEditor = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Редактировать плитки", color = palette.textPrimary, fontSize = 16.sp)
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Домашний экран")
                val homeAssigned = HomeRole.isHome(context)
                Text(
                    text = if (homeAssigned) "Назначен: «Мой ТВ» — кнопка HOME открывает лаунчер"
                    else "Не назначен — Android 14 не меняет лаунчер без подтверждения",
                    color = if (homeAssigned) palette.accent else palette.down,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(8.dp))
                FocusPill(
                    onClick = {
                        if (!HomeRole.request(context)) onToast("Не удалось открыть выбор лаунчера")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Сделать домашним экраном", color = palette.textPrimary, fontSize = 16.sp)
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Пульт с телефона")
                Text(
                    text = remoteUrl ?: "Сервер не запущен",
                    color = if (remoteUrl != null) palette.accent else palette.down,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Откройте этот адрес в браузере телефона (та же Wi-Fi сеть).",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                FocusPill(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure { onToast("Специальные возможности недоступны") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Включить курсор пульта (Спец. возможности)",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                    )
                }

                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactPill("Закрыть", onClose)
                    CompactPill("Настройки Android") {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }.onFailure { onToast("Настройки недоступны") }
                    }
                    CompactPill("Подключения") {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        }.onFailure { onToast("Настройки недоступны") }
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(250)
            runCatching { firstFocus.requestFocus() }
        }
    }

    if (showTileEditor) {
        TileEditorDialog(
            entries = entries,
            order = order,
            hidden = hidden,
            addable = addable,
            extraKeys = extraKeys,
            onOrderChange = onOrderChange,
            onHiddenChange = onHiddenChange,
            onAddApp = onAddApp,
            onRemoveExtra = onRemoveExtra,
            onClose = { showTileEditor = false },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    val palette = LocalTvPalette.current
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 14.sp,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTvPalette.current
    FocusPill(
        onClick = { onChange(!checked) },
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 17.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.cardBottom,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.glassTop.copy(alpha = 0.25f),
            ),
        )
    }
}

@Composable
private fun CompactPill(title: String, onClick: () -> Unit) {
    val palette = LocalTvPalette.current
    FocusPill(onClick = onClick) {
        Text(title, color = palette.textPrimary, fontSize = 15.sp)
    }
}
