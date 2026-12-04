package ru.azik.mytvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Меню плитки рисуется прямо в окне лаунчера, без отдельного Dialog-окна:
 * диалоговое окно получает фокус только после первого нажатия, из-за чего
 * первый клик D-pad «съедался».
 */
@Composable
fun TileMenuDialog(
    title: String,
    onHide: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    var armed by remember { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) {
                detectTapGestures { onDismiss() }
            },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            focused = true,
            tint = Color(0xF20A1220),
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = title,
                    color = Color(0xFFF2F5FA),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Настройка плитки",
                    color = Color(0x99D7E1F5),
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusPill(
                        onClick = { if (armed) onLeft() },
                        modifier = Modifier.weight(1f).focusRequester(firstFocus),
                    ) {
                        Text("⬅ Влево", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                    }
                    FocusPill(
                        onClick = { if (armed) onRight() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Вправо ➡", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FocusPill(
                    onClick = { if (armed) onHide() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("🙈 Скрыть", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FocusPill(onClick = { if (armed) onDismiss() }) {
                        Text("Отмена", color = Color(0xFFE9EEF7), fontSize = 16.sp)
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(120)
            repeat(4) {
                runCatching { firstFocus.requestFocus() }
                delay(100)
            }
            armed = true
        }
    }
}
