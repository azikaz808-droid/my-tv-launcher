package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.SportEvent
import ru.azik.mytvlauncher.data.SportKind
import ru.azik.mytvlauncher.data.SportsProvider
import ru.azik.mytvlauncher.data.SportsSnapshot
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette

private val RowHeight = 44.dp
private val DividerHeight = 1.dp

/** Компактная сетка матчей (2 колонки): время, команды, счёт — как в мобильном приложении. */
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
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
            .drawBehind {
                drawRoundRect(
                    color = palette.cardBorder,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(palette.accentAlt))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Спорт · МСК",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                if (events.isNotEmpty()) {
                    Text(
                        text = "${events.size} событий",
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (events.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (snapshot == null) "Нет данных — проверьте сеть" else "Событий нет",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(events.size) { index ->
                        SportsEventCard(events[index], Modifier.fillMaxWidth().height(46.dp))
                    }
                }
            }
        }
    }
}


@Composable
private fun SportsEventCard(event: SportEvent, modifier: Modifier = Modifier) {
    val palette = LocalTvPalette.current
    val accent = when (event.kind) {
        SportKind.FOOTBALL -> palette.accent
        SportKind.SKI -> palette.accentAlt
        SportKind.BIATHLON -> palette.up
    }
    val icon = when (event.kind) {
        SportKind.FOOTBALL -> "⚽"
        SportKind.SKI -> "🎿"
        SportKind.BIATHLON -> "🎯"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.glassTop.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (event.timeKnown) SportsProvider.timeText(event.startAt)
            else SportsProvider.dateText(event.startAt),
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(44.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${icon} ${event.league.ifBlank { "Спорт" }}",
                color = palette.textSecondary,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (event.score != null) {
            Text(
                text = event.score,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}


@Composable
private fun SportsMatchRow(event: SportEvent) {
    val palette = LocalTvPalette.current
    val accent = when (event.kind) {
        SportKind.FOOTBALL -> palette.accent
        SportKind.SKI -> palette.accentAlt
        SportKind.BIATHLON -> palette.up
    }
    val icon = when (event.kind) {
        SportKind.FOOTBALL -> "⚽"
        SportKind.SKI -> "🎿"
        SportKind.BIATHLON -> "🎯"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassTop.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (event.timeKnown) SportsProvider.timeText(event.startAt)
            else SportsProvider.dateText(event.startAt),
            color = accent,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(64.dp),
        )
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.glassTop.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = icon, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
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
            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.down))
            Spacer(Modifier.width(8.dp))
        }
        if (event.score != null) {
            Text(
                text = event.score,
                color = accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Бесшовный цикл: список дублируется (`events + events`), LazyColumn медленно
 * прокручивается на одну строку за шаг. Когда первая копия пройдена целиком,
 * позиция сбрасывается в начало — визуально это тот же кадр, стыка не видно.
 */
@Composable
private fun Ticker(events: List<SportEvent>, modifier: Modifier = Modifier) {
    val infinite = remember(events) { events + events }
    val state = rememberLazyListState()
    val density = LocalDensity.current
    val pitch = with(density) { (RowHeight + DividerHeight).toPx() }

    LaunchedEffect(infinite) {
        if (events.size < 2) return@LaunchedEffect
        var moved = 0
        while (true) {
            state.animateScrollBy(pitch, tween(durationMillis = 2_200, easing = LinearEasing))
            moved++
            if (moved >= events.size) {
                moved = 0
                state.scrollToItem(0, 0)
            }
            delay(40)
        }
    }

    LazyColumn(state = state, modifier = modifier) {
        items(infinite.size) { index ->
            EventRow(infinite[index])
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
                text = if (event.timeKnown) {
                    SportsProvider.timeText(event.startAt)
                } else {
                    SportsProvider.dateText(event.startAt)
                },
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
