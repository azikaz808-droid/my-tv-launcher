package ru.azik.mytvlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.azik.mytvlauncher.data.AppEntry

@Composable
fun SettingsDialog(
    prefs: LauncherPrefs,
    remoteUrl: String?,
    entries: List<AppEntry>,
    order: List<String>,
    hidden: Set<String>,
    onOrderChange: (List<String>) -> Unit,
    onHiddenChange: (Set<String>) -> Unit,
    onPrefsChange: (LauncherPrefs) -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var showTileEditor by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Column(modifier = Modifier.padding(28.dp)) {
                Text(
                    text = "Настройки лаунчера",
                    color = Color(0xFFF2F5FA),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(18.dp))
                Text("Виджеты", color = Color(0x99D7E1F5), fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))

                SettingToggle(
                    title = "Часы",
                    checked = prefs.showClock,
                    onChange = { onPrefsChange(prefs.copy(showClock = it)) },
                )
                SettingToggle(
                    title = "Погода (Смоленск, 7 дней)",
                    checked = prefs.showWeather,
                    onChange = { onPrefsChange(prefs.copy(showWeather = it)) },
                )
                SettingToggle(
                    title = "Крипта (CoinGecko)",
                    checked = prefs.showCrypto,
                    onChange = { onPrefsChange(prefs.copy(showCrypto = it)) },
                )

                Spacer(Modifier.height(18.dp))
                Text("Плитки", color = Color(0x99D7E1F5), fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                GlassButton("Редактировать плитки") { showTileEditor = true }

                Spacer(Modifier.height(18.dp))
                Text("Пульт с телефона", color = Color(0x99D7E1F5), fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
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

                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassButton("Закрыть") { onClose() }
                    GlassButton("Настройки Android") {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }.onFailure { onToast("Настройки недоступны") }
                    }
                    GlassButton("Подключения") {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        }.onFailure { onToast("Настройки недоступны") }
                    }
                }
            }
        }
    }

    if (showTileEditor) {
        TileEditorDialog(
            entries = entries,
            order = order,
            hidden = hidden,
            onOrderChange = onOrderChange,
            onHiddenChange = onHiddenChange,
            onClose = { showTileEditor = false },
        )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color(0xFFE9EEF7),
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun GlassButton(title: String, onClick: () -> Unit) {
    GlassSurface(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(title, color = Color(0xFFE9EEF7), fontSize = 15.sp)
    }
}
