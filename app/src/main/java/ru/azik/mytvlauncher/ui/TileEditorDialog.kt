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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            modifier = Modifier
                .width(620.dp)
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

                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(keys.size) { index ->
                        val key = keys[index]
                        val entry = byKey[key]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = key !in hidden,
                                onCheckedChange = { checked ->
                                    val next = if (checked) hidden - key else hidden + key
                                    onHiddenChange(next)
                                },
                            )
                            Text(
                                text = entry?.title ?: key,
                                color = Color(0xFFE9EEF7),
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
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
                            ) { Text("↑", fontSize = 18.sp) }
                            TextButton(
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
                            ) { Text("↓", fontSize = 18.sp) }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) {
                        Text("Готово", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
