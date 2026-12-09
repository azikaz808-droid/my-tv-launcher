package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.ChannelTile
import ru.azik.mytvlauncher.data.NewsItem
import ru.azik.mytvlauncher.data.NewsProvider
import ru.azik.mytvlauncher.data.YtVideo
import ru.azik.mytvlauncher.data.YouTubeProvider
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
        if (url.isNullOrBlank()) {
            android.util.Log.d("MediaThumb", "no url for $key")
            return@LaunchedEffect
        }
        // На Streamer Wi-Fi просыпается позже первого кадра: три попытки вместо одной.
        repeat(3) { attempt ->
            RemoteCoinIcons.load(context, key, url)?.let {
                bitmap = it
                return@LaunchedEffect
            }
            android.util.Log.d("MediaThumb", "miss $key attempt=${attempt + 1}")
            kotlinx.coroutines.delay(3_000)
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

/**
 * Личные рекомендации YouTube.
 *
 * Данные берутся из кэша NoDpiTube (SmartTubeFeedProvider): ролики, которые Google
 * реально показал на главной. Сверху — баннер «Рекомендации для вас»: он и плитки
 * роликов открывают NoDpiTube на главном экране (а не конкретное видео), как просил
 * пользователь.
 */
@Composable
fun YouTubeWidget(
    videos: List<YtVideo>,
    updatedAt: Long,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
    onOpenHome: () -> Unit,
    onPlay: (YtVideo) -> Unit,
) {
    val context = LocalContext.current
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader(
                "YouTube",
                if (videos.isEmpty()) "рекомендации" else "персональные",
                dotColor = Color(0xFFFF4D4D),
            )
            Spacer(Modifier.height(10.dp))
            if (videos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Откройте NoDpiTube на главной — рекомендации подтянутся сами",
                        style = mediaSubtitle.copy(fontSize = 11.sp),
                    )
                }
            } else {
                // Три крупные карточки в ряд, как на Apple TV: большая обложка,
                // заголовок в две строки и канал/просмотры под ним.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val gap = 14.dp
                    val cardWidth = (maxWidth - gap * 2) / 3
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(videos.take(9)) { index, video ->
                            YouTubeCard(
                                context = context,
                                video = video,
                                width = cardWidth,
                                onPlay = onPlay,
                                modifier = if (index == 0 && firstFocus != null) {
                                    Modifier.focusRequester(firstFocus)
                                } else Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun YouTubeCard(
    context: android.content.Context,
    video: YtVideo,
    width: Dp,
    onPlay: (YtVideo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTvPalette.current
    val thumb = rememberThumb(
        context,
        "yt_" + video.id.ifBlank { Integer.toHexString(video.title.hashCode()) },
        video.thumbnail,
    )
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val meta = listOf(video.author, video.views)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = if (focused) 1.05f else 1f
                scaleY = if (focused) 1.05f else 1f
            }
            .shadow(
                elevation = if (focused) 22.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color.White,
                spotColor = Color.White,
            )
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (focused) palette.glassTop.copy(alpha = 0.30f)
                else Color.White.copy(alpha = 0.03f),
            )
            .border(
                width = if (focused) 4.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(interactionSource = interaction, indication = null) { onPlay(video) }
            .focusable(interactionSource = interaction)
            .padding(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.cardTop),
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF2B303A), Color(0xFF14181F))),
                        ),
                )
                Text(
                    "▶",
                    color = Color(0xCCFF4D4D),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (video.duration.isNotBlank()) {
                Text(
                    video.duration,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = mediaShadow),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // Длинный заголовок в две строки не влезает — пускаем его бегущей строкой
        // (как в Apple TV), короткий оставляем статичным в две строки.
        if (video.title.length > 52) {
            Text(
                text = video.title,
                style = mediaTitle.copy(fontSize = 16.sp, lineHeight = 19.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .basicMarquee(iterations = Int.MAX_VALUE),
            )
        } else {
            Text(
                text = video.title,
                style = mediaTitle.copy(fontSize = 16.sp, lineHeight = 19.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = meta.ifBlank { "YouTube" },
            style = mediaSubtitle.copy(fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun RecommendationBanner(updatedAt: Long, hasVideos: Boolean, onOpenHome: () -> Unit) {
    val palette = LocalTvPalette.current
    val logo = remember { YouTubeLogo.bitmap(160) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val freshness = when {
        updatedAt <= 0L -> "нет кэша — откройте приложение"
        else -> "лента NoDpiTube · обновлено " + YouTubeProvider.agoShort(updatedAt)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .graphicsLayer {
                scaleX = if (focused) 1.03f else 1f
                scaleY = if (focused) 1.03f else 1f
            }
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF8E1212).copy(alpha = 0.95f), Color(0xFF2A0808).copy(alpha = 0.95f)),
                )
            )
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focus else Color(0x55FF5A5A),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(interactionSource = interaction, indication = null) { onOpenHome() }
            .focusable(interactionSource = interaction)
            .padding(horizontal = 10.dp),
    ) {
        Image(
            logo,
            contentDescription = "YouTube",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Рекомендации для вас", style = mediaTitle.copy(fontSize = 15.sp), maxLines = 1)
            Text(
                if (hasVideos) freshness else "главная лента NoDpiTube",
                style = mediaSubtitle.copy(fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "▶",
            color = Color(0xFFFFD8D8),
            fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x33FFFFFF))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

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
    firstFocus: FocusRequester? = null,
    emptyTitle: String = "",
    emptyHint: String = "",
    onEmptyClick: (() -> Unit)? = null,
    onClick: (MovieCard) -> Unit,
) {
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader(title, pill, dotColor = accent)
            Spacer(Modifier.height(10.dp))
            if (cards.isEmpty()) {
                if (onEmptyClick != null && emptyTitle.isNotBlank()) {
                    EmptyAppBanner(emptyTitle, emptyHint, accent, onEmptyClick)
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Нет данных — проверьте сеть", style = mediaSubtitle)
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        cards.take(10),
                        key = { _, card -> card.intentUri.ifBlank { card.title } },
                    ) { index, card ->
                        MoviePoster(
                            card,
                            accent,
                            onClick,
                            modifier = if (index == 0 && firstFocus != null) {
                                Modifier.focusRequester(firstFocus)
                            } else Modifier,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Большой баннер-заглушка, когда Watch Next и каталог пусты: красивая плитка «Открыть <приложение>».
 * Клик открывает само приложение, а не карточку фильма.
 */
@Composable
private fun EmptyAppBanner(
    title: String,
    hint: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(3.dp)
            .graphicsLayer {
                scaleX = if (focused) 1.02f else 1f
                scaleY = if (focused) 1.02f else 1f
            }
            .shadow(
                elevation = if (focused) 18.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = accent,
                spotColor = accent,
            )
            .clip(RoundedCornerShape(18.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.55f), Color(0xFF0B1017)),
                ),
            )
            .border(
                width = if (focused) 4.dp else 1.dp,
                color = if (focused) accent else Color(0x44FFFFFF),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(interactionSource = interaction, indication = null) { onClick() }
            .focusable(interactionSource = interaction),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("▶", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (hint.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(hint, color = Color(0xCCFFFFFF), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MoviePoster(
    card: MovieCard,
    accent: Color,
    onClick: (MovieCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val poster = rememberThumb(context, "mv_${card.intentUri.hashCode()}", card.poster)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        modifier = modifier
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
                color = if (focused) Color.White else Color(0x33FFFFFF),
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
    firstFocus: FocusRequester? = null,
    onChannel: (ChannelTile) -> Unit,
) {
    val palette = LocalTvPalette.current
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader("Витрина ТВ", "${channels.size} каналов", dotColor = Color(0xFF3DD68C))
            Spacer(Modifier.height(12.dp))
            channels.chunked(3).forEachIndexed { rowIndex, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    row.forEachIndexed { col, channel ->
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        // Фокус должен читаться на любой теме: яркая голубая рамка 4 dp,
                        // свечение, белая подложка и лёгкое увеличение, как у плиток приложений.
                        val ring = Color(0xFF4FB2FF)
                        val cellModifier = if (rowIndex == 0 && col == 0 && firstFocus != null) {
                            Modifier.focusRequester(firstFocus)
                        } else {
                            Modifier
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = cellModifier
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


// ------------------------------------------------------------------ Новости

/**
 * Виджет «Новости»: горизонтальная карусель RSS-карточек в стиле Liquid Glass.
 * Картинка — фон под затемняющим градиентом; без картинки — градиент темы и иконка газеты.
 */
@Composable
fun NewsWidget(
    entries: List<NewsItem>,
    updatedAt: Long,
    modifier: Modifier = Modifier,
    firstFocus: androidx.compose.ui.focus.FocusRequester? = null,
    onOpen: (NewsItem) -> Unit,
) {
    MediaCard(modifier) {
        Column(Modifier.fillMaxSize()) {
            CardHeader(
                "Новости",
                if (entries.isEmpty()) "RSS" else "RSS · ${NewsProvider.relativeTime(updatedAt)}",
                dotColor = Color(0xFF4D9EFF),
            )
            Spacer(Modifier.height(10.dp))
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет новостей — проверьте сеть", style = mediaSubtitle)
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(entries.take(7)) { index, item ->
                        NewsCard(
                            item = item,
                            onOpen = onOpen,
                            modifier = if (index == 0 && firstFocus != null) {
                                Modifier.focusRequester(firstFocus)
                            } else Modifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(
    item: NewsItem,
    onOpen: (NewsItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalTvPalette.current
    val image = rememberThumb(context, "news-${item.url.hashCode()}", item.imageUrl)
    // Карточка рисуется сразу: градиент-плейсхолдер с газетой, а фото подставляется
    // асинхронно, когда RemoteCoinIcons докачает его в фоне. Мелкие превью больше не
    // прячем — иначе полкарточки выглядели пустыми.
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .width(190.dp)
            .fillMaxHeight()
            .padding(2.dp)
            .graphicsLayer {
                scaleX = if (focused) 1.05f else 1f
                scaleY = if (focused) 1.05f else 1f
            }
            .shadow(
                elevation = if (focused) 20.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = palette.accent,
                spotColor = palette.accent,
            )
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(palette.accent.copy(alpha = 0.55f), palette.cardBottom),
                ),
            )
            .border(
                width = if (focused) 4.dp else 1.dp,
                color = if (focused) Color.White else palette.cardBorder,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(interactionSource = interaction, indication = null) { onOpen(item) }
            .focusable(interactionSource = interaction),
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Затемнение снизу: заголовок читается на любой фотографии.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.35f to Color.Transparent,
                        0.62f to Color(0x66000000),
                        1f to Color(0xF2000000),
                    ),
                ),
        )
        if (image == null) {
            Icon(
                imageVector = LauncherIcons.Newspaper,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.50f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 11.dp, vertical = 10.dp),
        ) {
            Text(
                text = item.title,
                style = mediaTitle.copy(fontSize = 14.sp, lineHeight = 17.sp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${item.source} · ${NewsProvider.relativeTime(item.publishedAt)}",
                style = mediaSubtitle.copy(fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
