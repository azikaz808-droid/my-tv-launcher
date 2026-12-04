package ru.azik.mytvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Меню плитки рисуется прямо в окне лаунчера (без отдельного Dialog).
 * Фокус ставится на корневой Box, а D-pad обрабатывается вручную:
 * индекс выбранной кнопки хранится в selected. Это убирает зависимость
 * от того, как Compose раздаёт фокус детям в оверлее.
 */
@Composable
fun TileMenuDialog(
    title: String,
    onHide: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onDismiss: () -> Unit,
) {
    val rootFocus = remember { FocusRequester() }
    var armed by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(0) }

    BackHandler(onBack = onDismiss)

    fun activate(index: Int) {
        when (index) {
            0 -> onLeft()
            1 -> onRight()
            2 -> onHide()
            else -> onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (!armed || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        selected = if (selected == 1) 0 else selected
                        true
                    }

                    Key.DirectionRight -> {
                        selected = if (selected == 0) 1 else selected
                        true
                    }

                    Key.DirectionUp -> {
                        selected = when (selected) {
                            3 -> 2
                            2 -> 0
                            else -> selected
                        }
                        true
                    }

                    Key.DirectionDown -> {
                        selected = when (selected) {
                            0, 1 -> 2
                            2 -> 3
                            else -> selected
                        }
                        true
                    }

                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        activate(selected)
                        true
                    }

                    else -> false
                }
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
                    MenuButton(
                        label = "⬅ Влево",
                        selected = selected == 0,
                        onClick = { if (armed) onLeft() },
                        modifier = Modifier.weight(1f),
                    )
                    MenuButton(
                        label = "Вправо ➡",
                        selected = selected == 1,
                        onClick = { if (armed) onRight() },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                MenuButton(
                    label = "🙈 Скрыть",
                    selected = selected == 2,
                    onClick = { if (armed) onHide() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MenuButton(
                        label = "Отмена",
                        selected = selected == 3,
                        onClick = { if (armed) onDismiss() },
                    )
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(120)
            repeat(6) {
                runCatching { rootFocus.requestFocus() }
                delay(90)
            }
            armed = true
        }
    }
}

@Composable
private fun MenuButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0x4D7FB2FF) else Color(0x14FFFFFF))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color(0xE6FFFFFF) else Color(0x26FFFFFF),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text = label, color = Color(0xFFE9EEF7), fontSize = 16.sp)
    }
}
