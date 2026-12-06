package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import ru.azik.mytvlauncher.voice.SearchTarget

/**
 * Меню «Где искать?» после распознавания.
 *
 * Фокус здесь — главное: раньше D-pad не давал понять, какой пункт выбран.
 * Теперь сфокусированный пункт получает яркую голубую обводку, светлый градиент,
 * лёгкое свечение и scale 1.05; фокус по умолчанию — на первом пункте (YouTube),
 * стрелки вверх/вниз листают все пункты, включая «Отмена».
 */
@Composable
fun VoiceMenuDialog(
    query: String,
    targets: List<SearchTarget>,
    onPick: (SearchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    // Палитра темы доступна: диалог открывается внутри MyTvLauncherTheme.
    val theme = ru.azik.mytvlauncher.ui.theme.LocalTvPalette.current
    val ring = Color(0xFF4FB2FF)
    val labels = targets.map { it.title } + "Отмена"
    val focusRequesters = remember(targets.size) {
        List(targets.size + 1) { FocusRequester() }
    }
    var focusedIndex by remember { mutableIntStateOf(0) }

    fun requestFocus(index: Int) {
        val safe = index.coerceIn(0, labels.lastIndex)
        focusedIndex = safe
        runCatching { focusRequesters[safe].requestFocus() }
    }

    LaunchedEffect(targets.size) {
        delay(80)
        // По умолчанию фокус — на «YouTube» (NoDpiTube), а не на SmartTube.
        val initial = targets.indexOfFirst { it == SearchTarget.NO_DPI_TUBE }
            .takeIf { it >= 0 } ?: 0
        requestFocus(initial)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            tint = Color(0xF20A1220),
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .clip(RoundedCornerShape(28.dp))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown -> {
                            requestFocus(focusedIndex + 1)
                            true
                        }
                        Key.DirectionUp -> {
                            requestFocus(focusedIndex - 1)
                            true
                        }
                        Key.Tab -> {
                            requestFocus(focusedIndex + 1)
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Column(modifier = Modifier.padding(26.dp)) {
                Text(
                    text = "Где искать?",
                    color = theme.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "«$query»",
                    color = theme.accent,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(16.dp))

                labels.forEachIndexed { index, label ->
                    val focused = focusedIndex == index
                    val shape = RoundedCornerShape(18.dp)
                    val isCancel = index == labels.lastIndex
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .graphicsLayer {
                                scaleX = if (focused) 1.05f else 1f
                                scaleY = if (focused) 1.05f else 1f
                            }
                            .focusRequester(focusRequesters[index])
                            .onFocusChanged { if (it.isFocused) focusedIndex = index }
                            .clip(shape)
                            .background(
                                Brush.horizontalGradient(
                                    if (focused) {
                                        listOf(Color(0x8C14335C), Color(0x66234C86))
                                    } else if (isCancel) {
                                        listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))
                                    } else {
                                        listOf(Color(0x26FFFFFF), Color(0x0DFFFFFF))
                                    }
                                )
                            )
                            .border(
                                width = if (focused) 3.dp else 1.dp,
                                color = when {
                                    focused -> ring
                                    isCancel -> Color(0x33FFFFFF)
                                    else -> Color(0x26FFFFFF)
                                },
                                shape = shape,
                            )
                            .clickable {
                                if (isCancel) onDismiss() else onPick(targets[index])
                            }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                    ) {
                        Text(
                            text = label,
                            color = when {
                                focused -> Color(0xFFFFFFFF)
                                isCancel -> Color(0xB3D7E1F5)
                                else -> Color(0xFFE9EEF7)
                            },
                            fontSize = if (focused) 18.sp else 17.sp,
                            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
