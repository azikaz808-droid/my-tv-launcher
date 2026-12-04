package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.CoinQuote
import ru.azik.mytvlauncher.data.CryptoProvider
import ru.azik.mytvlauncher.data.CryptoSnapshot
import kotlin.math.abs

private val CardTop = Color(0xF2131821)
private val CardBottom = Color(0xF20A0E14)
private val Up = Color(0xFF2FD08C)
private val Down = Color(0xFFFF5C72)
private val Muted = Color(0xFF8C96A6)

@Composable
fun CryptoWidget(snapshot: CryptoSnapshot?, modifier: Modifier = Modifier, opacity: Float = 1f) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    listOf(CardTop.copy(alpha = opacity), CardBottom.copy(alpha = opacity)),
                ),
            )
            .border(1.dp, Color(0x14FFFFFF).copy(alpha = 0.14f * opacity), RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2FD08C)),
                )
                Text(
                    text = "Крипта",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x1FFFFFFF))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text("CoinGecko", color = Color(0xCCD7E1F5), fontSize = 9.sp)
                }
            }
            Spacer(Modifier.height(4.dp))

            val quotes = snapshot?.quotes.orEmpty()
            if (quotes.isEmpty()) {
                Text("нет данных", color = Muted, fontSize = 12.sp)
                return@Column
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    if (snapshot != null && snapshot.vthoPerVet > 0.0) {
                        val ratioChange = changeFromSpark(snapshot.vthoPerVetSpark, 24)
                        CoinRow(
                            symbol = "VTHO",
                            name = "VeThor / VeChain",
                            display = "VTHO/VET",
                            price = CryptoProvider.formatRatio(snapshot.vthoPerVet),
                            change = ratioChange,
                            spark = snapshot.vthoPerVetSpark,
                            badge = "VET",
                            iconUrl = null,
                        )
                    }
                    for (quote in quotes.take(8)) {
                        QuoteRow(quote)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    for (quote in quotes.drop(8)) {
                        QuoteRow(quote)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Данные: CoinGecko", color = Color(0x668C96A6), fontSize = 7.sp)
                Spacer(Modifier.weight(1f))
                Text("Спарклайны: 7 дней · % за 24ч", color = Color(0x668C96A6), fontSize = 7.sp)
            }
        }
    }
}

@Composable
private fun QuoteRow(quote: CoinQuote) {
    CoinRow(
        symbol = quote.symbol,
        name = quote.name,
        display = CryptoProvider.displayName(quote.symbol),
        price = CryptoProvider.formatPrice(quote.usd),
        change = quote.change24,
        spark = quote.spark,
        badge = quote.badge,
        iconUrl = quote.iconUrl,
    )
}

@Composable
private fun CoinRow(
    symbol: String,
    name: String,
    display: String,
    price: String,
    change: Double,
    spark: List<Float>,
    badge: String?,
    iconUrl: String?,
) {
    val positive = change >= 0.0
    val color = if (positive) Up else Down
    Row(
        modifier = Modifier.fillMaxWidth().height(31.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinAvatar(symbol, iconUrl, badge)
        Column(modifier = Modifier.padding(start = 8.dp).width(80.dp)) {
            Text(
                text = display,
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = name,
                color = Muted,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Sparkline(
            values = spark,
            color = color,
            modifier = Modifier.width(68.dp).height(20.dp).padding(horizontal = 2.dp),
        )
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(80.dp)) {
            Text(
                text = "$ $price",
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                textAlign = TextAlign.End,
            )
            Text(
                text = (if (positive) "▲ " else "▼ ") + CryptoProvider.formatChange(change) + "%",
                color = color,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun CoinAvatar(symbol: String, iconUrl: String?, badge: String?) {
    val context = LocalContext.current
    val vector = remember(symbol) { CoinIcons.vector(symbol) ?: CoinIcons.vector(symbol.substringBefore("/")) }
    var bitmap by remember(symbol, iconUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(symbol, iconUrl) {
        if (vector == null && iconUrl != null) {
            bitmap = RemoteCoinIcons.load(context, symbol, iconUrl)
        }
    }

    Box(modifier = Modifier.size(24.dp)) {
        when {
            vector != null -> Image(
                imageVector = vector,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )

            bitmap != null -> Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )

            else -> Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF2A3240)),
                contentAlignment = Alignment.Center,
            ) {
                Text(symbol.take(1), color = Color.White, fontSize = 10.sp)
            }
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0B0F15))
                    .padding(horizontal = 2.dp, vertical = 0.5.dp),
            ) {
                Text(badge, color = Color(0xFFB9C4D4), fontSize = 5.5.sp, lineHeight = 6.sp)
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        drawSparkline(values, color)
    }
}

private fun DrawScope.drawSparkline(raw: List<Float>, color: Color) {
    val points = downsample(raw, 40)
    if (points.size < 2) return
    val min = points.min()
    val max = points.max()
    val range = if (max - min <= 0.000001f) 1f else max - min
    val w = size.width
    val h = size.height
    val step = w / (points.size - 1)

    val line = Path()
    points.forEachIndexed { index, value ->
        val x = index * step
        val y = h - ((value - min) / range) * (h - 2f) - 1f
        if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
    }
    drawPath(
        path = line,
        color = color,
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
    )
    val fill = Path().apply {
        addPath(line)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = fill,
        brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = 0.15f), Color.Transparent),
            startY = 0f,
            endY = h,
        ),
    )
}

private fun downsample(raw: List<Float>, target: Int): List<Float> {
    if (raw.size <= target) return raw
    val result = ArrayList<Float>(target)
    for (i in 0 until target) {
        val index = (i.toFloat() / (target - 1) * (raw.size - 1)).toInt()
        result += raw[index]
    }
    return result
}

/** Изменение за последние 24 часа по часовому ряду (168 точек = 7 дней). */
fun changeFromSpark(spark: List<Float>, hours: Int): Double {
    if (spark.size < hours + 1) return 0.0
    val last = spark.last()
    val prev = spark[spark.size - 1 - hours]
    if (prev <= 0f) return 0.0
    return ((last - prev) / prev * 100.0).toDouble()
}
