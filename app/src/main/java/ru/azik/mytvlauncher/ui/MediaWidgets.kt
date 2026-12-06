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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.ChannelTile
import ru.azik.mytvlauncher.data.YtVideo
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette

/**
 * Контентный виджет: постеры/обложки — это картинки, а не иконки приложений.
 * Текст поверх картинок всегда светлый и с тенью: читается на любой теме.
 */
private val mediaShadow = Shadow(color = Color(0xE6000000), offset = Offset(0f, 2f), blurRadius = 6f)
private val mediaTitle = TextStyle(
    color = Color.White,
    fontSize = 14.sp,
    fontWeight = FontWeight.SemiBold,
    shadow = mediaShadow,
)
private val mediaSubtitle = TextStyle(
    color = Color(0xFFDDE5F2),
    fontSize = 11.sp,
    shadow = mediaShadow,
)

@Composable
private fun MediaCard(
    modifier: Modifier,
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
        content()
    }
}

@Composable
private fun CardHeader(title: String, pill: String? = null, dotColor: Color = Color(0xFFE5484D)) {
    val palette = LocalTvPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(8.dp))
        Text(title, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (!pill.isNullOrBlank()) {
            Text(
                pill,
                color = palette.textSecondary,
                fontSize = 11.sp,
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

/** Затемняющая подложка под текстом внизу картинки — гарантирует контраст. */
@Composable
private fun BottomScrim(modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xE6000000)),
                )
            )
    )
}

// ------------------------------------------------------------------ YouTube

@Composable
fun YouTubeWidget(
    videos: List<YtVideo>,
    modifier: Modifier = Modifier,
    onVideo: (YtVideo) -> Unit,
) {
    val palette = LocalTvPalette.current
    val context = LocalContext.current
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader("YouTube", if (videos.isEmpty()) null else "свежее ${videos.size}", dotColor = Color(0xFFFF4D4D))
            Spacer(Modifier.height(10.dp))
            if (videos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Загружаю ленту канала…", style = mediaSubtitle)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    videos.take(3).forEach { video ->
                        val thumb = rememberThumb(context, "yt_${video.id}", video.thumbnail)
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (focused) palette.glassTop.copy(alpha = 0.30f) else Color.Transparent)
                                .border(
                                    width = if (focused) 2.dp else 0.dp,
                                    color = if (focused) palette.focus else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable(interactionSource = interaction, indication = null) { onVideo(video) }
                                .focusable(interactionSource = interaction)
                                .padding(horizontal = 6.dp),
                        ) {
                            Box(
                                Modifier
                                    .height(58.dp)
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.cardTop),
                            ) {
                                if (thumb != null) {
                                    Image(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text("▶", color = Color.White, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(video.title, style = mediaTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOf(video.author, YouTubeAgo(video.published)).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = mediaSubtitle.copy(fontSize = 10.sp),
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

/**
 * Карточка фильма для карусели.
 *
 * Пришла либо из нативной интеграции Watch Next (TvProvider — Seena/Alpac сами
 * публикуют постеры и intent_uri), либо из запасного API (TMDB/TVMaze), тогда
 * intentUri пустой и клик уходит в поиск по названию.
 */
data class MovieCard(
    val title: String,
    val poster: String?,
    val rating: String = "",
    val intentUri: String = "",
    val id: String = "",
)

@Composable
fun MoviesWidget(
    title: String,
    pill: String,
    accent: Color,
    cards: List<MovieCard>,
    modifier: Modifier = Modifier,
    onClick: (MovieCard) -> Unit,
) {
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader(title, pill, dotColor = accent)
            Spacer(Modifier.height(10.dp))
            if (cards.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет данных — проверьте сеть", style = mediaSubtitle)
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(cards.take(10), key = { it.intentUri.ifBlank { it.title } }) { card ->
                        MoviePoster(card, accent, onClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoviePoster(card: MovieCard, accent: Color, onClick: (MovieCard) -> Unit) {
    val context = LocalContext.current
    val poster = rememberThumb(context, "mv_${card.intentUri.hashCode()}", card.poster)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        modifier = Modifier
            .width(146.dp)
            .fillMaxHeight()
            .padding(3.dp)
            .graphicsLayer {
                scaleX = if (focused) 1.06f else 1f
                scaleY = if (focused) 1.06f else 1f
            }
            .shadow(
                elevation = if (focused) 18.dp else 0.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = accent,
                spotColor = accent,
            )
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2430), Color(0xFF0B1017))))
            .border(
                width = if (focused) 4.dp else 1.dp,
                color = if (focused) accent else Color(0x33FFFFFF),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(interactionSource = interaction, indication = null) { onClick(card) }
            .focusable(interactionSource = interaction),
    ) {
        if (poster != null) {
            Image(
                poster,
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    card.title.take(1).uppercase(),
                    color = Color(0x88FFFFFF),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        BottomScrim(Modifier.align(Alignment.BottomCenter))
        if (card.rating.isNotBlank()) {
            Text(
                "★ ${card.rating}",
                color = Color(0xFFFFD166),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = mediaShadow),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Text(
            card.title,
            style = mediaTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 7.dp, vertical = 6.dp),
        )
    }
}
// ----------------------------------------------------------------- Channels

@Composable
fun ChannelsWidget(
    channels: List<ChannelTile>,
    modifier: Modifier = Modifier,
    onChannel: (ChannelTile) -> Unit,
) {
    val palette = LocalTvPalette.current
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader("Витрина ТВ", "${channels.size} каналов", dotColor = Color(0xFF3DD68C))
            Spacer(Modifier.height(12.dp))
            for (row in channels.chunked(3)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    row.forEach { channel ->
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        // Фокус должен читаться на любой теме: яркая голубая рамка 4 dp,
                        // свечение, белая подложка и лёгкое увеличение, как у плиток приложений.
                        val ring = Color(0xFF4FB2FF)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(3.dp)
                                .graphicsLayer {
                                    scaleX = if (focused) 1.05f else 1f
                                    scaleY = if (focused) 1.05f else 1f
                                }
                                .shadow(
                                    elevation = if (focused) 16.dp else 0.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = ring,
                                    spotColor = ring,
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (focused) Color(0xFFFFFFFF) else Color(0xFFF4F7FB).copy(alpha = 0.93f)
                                )
                                .border(
                                    width = if (focused) 4.dp else 1.dp,
                                    color = if (focused) ring else Color(0x33000000),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable(interactionSource = interaction, indication = null) { onChannel(channel) }
                                .focusable(interactionSource = interaction),
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (channel.logoRes != null) {
                                    // Настоящий логотип канала (локальный PNG из drawable-nodpi).
                                    Image(
                                        painter = painterResource(channel.logoRes),
                                        contentDescription = channel.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(if (focused) 10.dp else 8.dp),
                                    )
                                } else {
                                    Text(channel.emoji, fontSize = 26.sp)
                                }
                            }
                            Text(
                                channel.name,
                                style = TextStyle(
                                    color = if (focused) Color(0xFF0B1D33) else Color(0xFF1B2230),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
