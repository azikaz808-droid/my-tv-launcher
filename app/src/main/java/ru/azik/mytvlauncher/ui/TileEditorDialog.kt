package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.TilePrefs

/**
 * Редактор плиток: чекбокс — показывать, стрелки — порядок.
 * Изменения сразу пишутся в SharedPreferences через колбэки.
 */
@Composable
fun TileEditorDialog(
    entries: List<AppEntry>,
    order: List<String>,
    hidden: Set<String>,
    onOrderChange: (List<String>) -> Unit,
    onHiddenChange: (Set<String>) -> Unit,
    onClose: () -> Unit,
) {
    var keys by remember {
        mutableStateOf(TilePrefs.sortByOrder(entries, order).map { TilePrefs.keyOf(it) })
    }
    val byKey = entries.associateBy { TilePrefs.keyOf(it) }
    val firstFocus = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            tint = Color(0xF20A1220),
            modifier = Modifier
                .width(660.dp)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Плитки главного экрана",
                    color = Color(0xFFF2F5FA),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Галочка — показывать, стрелки — порядок в карусели.",
                    color = Color(0x99D7E1F5),
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))

                LazyColumn(modifier = Modifier.heightIn(max = 430.dp)) {
                    items(keys.size) { index ->
                        val key = keys[index]
                        val entry = byKey[key]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FocusPill(
                                onClick = {
                                    val next = if (key in hidden) hidden - key else hidden + key
                                    onHiddenChange(next)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                            ) {
                                Checkbox(
                                    checked = key !in hidden,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFF7FB2FF),
                                        uncheckedColor = Color(0x99D7E1F5),
                                        checkmarkColor = Color(0xFF0B1220),
                                    ),
                                )
                                Text(
                                    text = entry?.title ?: key,
                                    color = Color(0xFFE9EEF7),
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            FocusPill(
                                onClick = {
                                    if (index > 0) {
                                        val mutable = keys.toMutableList()
                                        val tmp = mutable[index - 1]
                                        mutable[index - 1] = mutable[index]
                                        mutable[index] = tmp
                                        keys = mutable
                                        onOrderChange(mutable)
                                    }
                                },
                                modifier = Modifier.size(46.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("↑", fontSize = 20.sp, color = Color(0xFFE9EEF7)) }
                            FocusPill(
                                onClick = {
                                    if (index < keys.lastIndex) {
                                        val mutable = keys.toMutableList()
                                        val tmp = mutable[index + 1]
                                        mutable[index + 1] = mutable[index]
                                        mutable[index] = tmp
                                        keys = mutable
                                        onOrderChange(mutable)
                                    }
                                },
                                modifier = Modifier.size(46.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("↓", fontSize = 20.sp, color = Color(0xFFE9EEF7)) }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FocusPill(onClick = onClose) {
                        Text("Готово", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(200)
            runCatching { firstFocus.requestFocus() }
        }
    }
}
