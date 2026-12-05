package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.SportEvent
import ru.azik.mytvlauncher.data.SportKind
import ru.azik.mytvlauncher.data.SportsProvider
import ru.azik.mytvlauncher.data.SportsSnapshot

private val CardTop = Color(0xF2131821)
private val CardBottom = Color(0xF20A0E14)
private val GreenAccent = Color(0xFF2FD08C)
private val BlueAccent = Color(0xFF7FB2FF)
private val OrangeAccent = Color(0xFFFFB35C)
private val RowHeight = 44.dp

/** Вертикальная бегущая строка со спортивными событиями (МСК). */
@Composable
fun SportsWidget(
    snapshot: SportsSnapshot?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    val events = remember(snapshot) {
        val list = snapshot?.events.orEmpty()
        if (list.isEmpty()) emptyList() else list
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
            .drawBehind {
                drawRoundRect(
                    color = Color(0x26FFFFFF),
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
                        .background(GreenAccent)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "Спорт",
                    color = Color(0xFFF2F6FF),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "МСК",
                    color = Color(0x66D7E1F5),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Flashscore",
                    color = Color(0x99D7E1F5),
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x14FFFFFF))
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
                            color = Color(0x99D7E1F5),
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
                        .background(Brush.verticalGradient(listOf(CardTop, Color.Transparent)))
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, CardBottom)))
                )
            }
        }
    }
}

@Composable
private fun Ticker(events: List<SportEvent>, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val rowPx = with(density) { RowHeight.toPx() }
    val loop = events.size * rowPx
    val transition = rememberInfiniteTransition(label = "sport-ticker")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = loop,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (events.size * 3800).coerceIn(14_000, 90_000),
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sport-shift",
    )

    Box(modifier.clipToBounds()) {
        Column(Modifier.graphicsLayer { translationY = -shift }) {
            for (pass in 0..1) {
                for (event in events) {
                    EventRow(event)
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: SportEvent) {
    val accent = when (event.kind) {
        SportKind.FOOTBALL -> BlueAccent
        SportKind.SKI -> OrangeAccent
        SportKind.BIATHLON -> GreenAccent
    }
    val kindLabel = when (event.kind) {
        SportKind.FOOTBALL -> "⚽"
        SportKind.SKI -> "🎿"
        SportKind.BIATHLON -> "🎯"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = SportsProvider.timeText(event.startAt),
            color = Color(0xFFF2F6FF),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(62.dp),
        )
        Text(text = kindLabel, fontSize = 13.sp, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
                color = Color(0xFFF2F6FF),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = listOf(event.league, event.venue).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                color = Color(0x8FD7E1F5),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        if (event.score != null) {
            Text(
                text = event.score,
                color = accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        } else if (event.live) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE2564B))
            )
        }
    }

    // тонкий разделитель между строками
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0x0DFFFFFF))
    )
}
