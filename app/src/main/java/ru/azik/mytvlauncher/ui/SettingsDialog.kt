package ru.azik.mytvlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import ru.azik.mytvlauncher.data.AppEntry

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
    var showTileEditor by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            tint = Color(0xF20A1220),
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Column(modifier = Modifier.padding(28.dp)) {
                Text(
                    text = "Настройки лаунчера",
                    color = Color(0xFFF2F5FA),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(16.dp))

                SectionTitle("Виджеты")
                ToggleRow(
                    title = "Часы",
                    checked = prefs.showClock,
                    onChange = { onPrefsChange(prefs.copy(showClock = it)) },
                    modifier = Modifier.focusRequester(firstFocus),
                )
                ToggleRow(
                    title = "Погода (Смоленск, 7 дней)",
                    checked = prefs.showWeather,
                    onChange = { onPrefsChange(prefs.copy(showWeather = it)) },
                )
                ToggleRow(
                    title = "Крипта (CoinGecko)",
                    checked = prefs.showCrypto,
                    onChange = { onPrefsChange(prefs.copy(showCrypto = it)) },
                )
                ToggleRow(
                    title = "Спорт (футбол, лыжи, биатлон)",
                    checked = prefs.showSport,
                    onChange = { onPrefsChange(prefs.copy(showSport = it)) },
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Прозрачность виджетов",
                    color = Color(0xFFE9EEF7),
                    fontSize = 16.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    FocusPill(onClick = { onPrefsChange(prefs.copy(widgetOpacity = (prefs.widgetOpacity - 0.05f).coerceIn(0.35f, 1f))) }) {
                        Text("−", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "${(prefs.widgetOpacity * 100).roundToInt()}%",
                        color = Color(0xFFF2F6FF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FocusPill(onClick = { onPrefsChange(prefs.copy(widgetOpacity = (prefs.widgetOpacity + 0.05f).coerceIn(0.35f, 1f))) }) {
                        Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Плитки")
                FocusPill(
                    onClick = { showTileEditor = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Редактировать плитки", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Пульт с телефона")
                Text(
                    text = remoteUrl ?: "Сервер не запущен",
                    color = if (remoteUrl != null) Color(0xFF7FB2FF) else Color(0xFFFF8A80),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Откройте этот адрес в браузере телефона (та же Wi-Fi сеть).",
                    color = Color(0x99D7E1F5),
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
                        color = Color(0xFFE9EEF7),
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
    Text(
        text = text,
        color = Color(0x99D7E1F5),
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
    FocusPill(
        onClick = { onChange(!checked) },
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            color = Color(0xFFE9EEF7),
            fontSize = 17.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0B1220),
                checkedTrackColor = Color(0xFF7FB2FF),
                uncheckedThumbColor = Color(0xFF8090A8),
                uncheckedTrackColor = Color(0x33FFFFFF),
            ),
        )
    }
}

@Composable
private fun CompactPill(title: String, onClick: () -> Unit) {
    FocusPill(onClick = onClick) {
        Text(title, color = Color(0xFFE9EEF7), fontSize = 15.sp)
    }
}
