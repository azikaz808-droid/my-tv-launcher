package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.ChannelTile
import ru.azik.mytvlauncher.data.MovieItem
import ru.azik.mytvlauncher.data.YtVideo
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette

/** Общая «коробка» виджета: скругление, фон карточки, тонкая рамка. */
@Composable
private fun MediaCard(
    modifier: Modifier,
    opacity: Float,
    content: @Composable () -> Unit,
) {
    val palette = LocalTvPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(palette.cardBottom)
            .drawBehind {
                drawRoundRect(
                    color = palette.cardBorder,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
            .padding(16.dp)
    ) {
        if (opacity < 1f) {
            Box(Modifier.fillMaxSize().background(Color.Transparent))
        }
        content()
    }
}

@Composable
private fun CardHeader(title: String, pill: String? = null, accent: Boolean = true) {
    val palette = LocalTvPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (accent) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE5484D)))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (pill != null) {
            Text(
                pill,
                color = palette.textSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.glassTint.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun rememberThumb(context: android.content.Context, key: String, url: String?): ImageBitmap? {
    var bitmap by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(key, url) {
        if (!url.isNullOrBlank()) {
            bitmap = RemoteCoinIcons.load(context, key, url)
        }
    }
    return bitmap
}

// ------------------------------------------------------------------ YouTube

@Composable
fun YouTubeWidget(videos: List<YtVideo>, modifier: Modifier = Modifier, onClick: (YtVideo) -> Unit) {
    val palette = LocalTvPalette.current
    val context = LocalContext.current
    MediaCard(modifier, 1f) {
        Column(Modifier.fillMaxSize()) {
            CardHeader("YouTube", if (videos.isEmpty()) null else "${videos.size} новых")
            Spacer(Modifier.height(10.dp))
            if (videos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Укажите ID канала в настройках", color = palette.textSecondary, fontSize = 13.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    videos.take(4).forEach { video ->
                        val thumb = rememberThumb(context, "yt_${video.id}", video.thumbnail)
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (focused) palette.glassTop.copy(alpha = 0.28f) else Color.Transparent)
                                .border(
                                    width = if (focused) 2.dp else 0.dp,
                                    color = if (focused) palette.focus else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable(interactionSource = interaction, indication = null) { onClick(video) }
                                .focusable(interactionSource = interaction)
                                .padding(horizontal = 6.dp),
                        ) {
                            Box(
                                Modifier
                                    .height(46.dp)
                                    .width(82.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.cardTop),
                            ) {
                                if (thumb != null) {
                                    Image(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text("▶", color = palette.textSecondary, fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    video.title,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOf(video.author, YouTubeAgo(video.published)).filter { it.isNotBlank() }.joinToString(" · "),
                                    color = palette.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun YouTubeAgo(millis: Long): String = ru.azik.mytvlauncher.data.YouTubeProvider.agoText(millis)

// ------------------------------------------------------------------- Movies

@Composable
fun MoviesWidget(
    title: String,
    sourcePill: String,
    movies: List<MovieItem>,
    modifier: Modifier = Modifier,
    onClick: (MovieItem) -> Unit,
) {
    val palette = LocalTvPalette.current
    val context = LocalContext.current
    MediaCard(modifier, 1f) {
        Column(Modifier.fillMaxSize()) {
            CardHeader(title, sourcePill, accent = false)
            Spacer(Modifier.height(12.dp))
            if (movies.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет данных — проверьте сеть", color = palette.textSecondary, fontSize = 13.sp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    movies.take(4).forEach { movie ->
                        val poster = rememberThumb(context, "mv_${movie.id}", movie.poster)
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (focused) palette.glassTop.copy(alpha = 0.22f) else Color.Transparent)
                                .border(
                                    width = if (focused) 3.dp else 1.dp,
                                    color = if (focused) palette.focus else palette.cardBorder.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable(interactionSource = interaction, indication = null) { onClick(movie) }
                                .focusable(interactionSource = interaction)
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(palette.cardTop, palette.cardBottom)
                                        )
                                    ),
                            ) {
                                if (poster != null) {
                                    Image(poster, contentDescription = movie.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text(
                                        movie.title,
                                        color = palette.textPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.align(Alignment.Center).padding(6.dp),
                                    )
                                }
                                if (movie.rating.isNotBlank()) {
                                    Text(
                                        "★ ${movie.rating}",
                                        color = Color(0xFFFFD166),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0x99000000))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                movie.title,
                                color = palette.textPrimary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(movie.subtitle, color = palette.textSecondary, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- Channels

@Composable
fun ChannelsWidget(
    channels: List<ChannelTile>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalTvPalette.current
    MediaCard(modifier, 1f) {
        Column(Modifier.fillMaxSize()) {
            CardHeader("Витрина ТВ", "${channels.size} каналов", accent = false)
            Spacer(Modifier.height(12.dp))
            for (row in channels.chunked(3)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    row.forEach { channel ->
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(channel.color).copy(alpha = if (focused) 0.95f else 0.75f))
                                .border(
                                    width = if (focused) 3.dp else 0.dp,
                                    color = if (focused) palette.focus else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable(interactionSource = interaction, indication = null) { onClick() }
                                .focusable(interactionSource = interaction)
                                .padding(4.dp),
                        ) {
                            Text(channel.emoji, fontSize = 22.sp)
                            Text(
                                channel.name,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // добиваем ряд пустышками, чтобы плитки не растягивались
                    repeat(3 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
