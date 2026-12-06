package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.SportEvent
import ru.azik.mytvlauncher.data.SportKind
import ru.azik.mytvlauncher.data.SportsProvider
import ru.azik.mytvlauncher.data.SportsSnapshot
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette
import kotlin.math.ceil

private val RowHeight = 44.dp
private val DividerHeight = 1.dp

/** Вертикальная бегущая строка со спортивными событиями (МСК), зацикленная без пустот. */
@Composable
fun SportsWidget(
    snapshot: SportsSnapshot?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    val palette = LocalTvPalette.current
    val events = remember(snapshot) { snapshot?.events.orEmpty() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
            .drawBehind {
                drawRoundRect(
                    color = palette.cardBorder,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(26.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(palette.accentAlt)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "Спорт",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "МСК",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Футбол · лыжи · биатлон",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.glassTop.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(14.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
            ) {
                if (events.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (snapshot == null) "Нет данных — проверьте сеть" else "Событий нет",
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                        )
                    }
                } else {
                    Ticker(events, Modifier.fillMaxSize())
                }
                // Мягкие шторки сверху/снизу: строки тают у краёв, а не обрезаются жёстко.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(Brush.verticalGradient(listOf(palette.cardTop, Color.Transparent)))
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, palette.cardBottom)))
                )
            }
        }
    }
}

/**
 * Лента крутится по кругу: рисуем столько копий списка, сколько нужно,
 * чтобы заполнить видимую область, и гоняем сдвиг ровно на высоту одной копии.
 * В конце цикла картинка совпадает с началом — стыка не видно.
 */
@Composable
private fun Ticker(events: List<SportEvent>, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val pitch = with(density) { (RowHeight + DividerHeight).toPx() }
    val copyHeight = events.size * pitch

    BoxWithConstraints(modifier.clipToBounds()) {
        val viewport = constraints.maxHeight.toFloat()
        val copies = ceil(viewport / copyHeight).toInt().coerceIn(1, 8) + 1
        val loop = copyHeight

        val transition = rememberInfiniteTransition(label = "sport-ticker")
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = loop,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (events.size * 3800).coerceIn(12_000, 180_000),
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sport-shift",
        )

        Column(Modifier.graphicsLayer { translationY = -shift }) {
            repeat(copies) {
                for (event in events) {
                    EventRow(event)
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: SportEvent) {
    val palette = LocalTvPalette.current
    val accent = when (event.kind) {
        SportKind.FOOTBALL -> palette.accent
        SportKind.SKI -> palette.accentAlt
        SportKind.BIATHLON -> palette.up
    }
    val kindLabel = when (event.kind) {
        SportKind.FOOTBALL -> "⚽"
        SportKind.SKI -> "🎿"
        SportKind.BIATHLON -> "🎯"
    }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(RowHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = SportsProvider.timeText(event.startAt),
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(62.dp),
            )
            Text(text = kindLabel, fontSize = 13.sp, modifier = Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = listOf(event.league, event.venue)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · "),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            if (event.live) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.down)
                )
                Spacer(Modifier.width(8.dp))
            }
            if (event.score != null) {
                Text(
                    text = event.score,
                    color = accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(DividerHeight)
                .background(palette.cardBorder.copy(alpha = 0.4f))
        )
    }
}
