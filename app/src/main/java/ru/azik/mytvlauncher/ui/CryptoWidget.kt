package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.CoinQuote
import ru.azik.mytvlauncher.data.CryptoProvider
import ru.azik.mytvlauncher.data.CryptoSnapshot
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette
import kotlin.math.abs

private val CardTop = Color(0xF2131821)
private val CardBottom = Color(0xF20A0E14)
private val Up = Color(0xFF2FD08C)
private val Down = Color(0xFFE2564B)

private val COLUMN = listOf("VTHO/VET", "BTC", "ETH", "VET", "ETHFI", "ENA", "VTHO", "DOGE", "XMR")

/** Крипта в одну колонку: 9 инструментов, крупный читаемый текст. */
@Composable
fun CryptoWidget(
    snapshot: CryptoSnapshot?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    val palette = LocalTvPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
            .drawBehind {
                drawRoundRect(
                    color = palette.cardBorder,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(palette.up)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "Крипта",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "CoinGecko",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.glassTop.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(6.dp))

            if (snapshot == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет данных — проверьте сеть", color = palette.textSecondary, fontSize = 14.sp)
                }
            } else {
                val bySymbol = snapshot.quotes.associateBy { it.symbol }
                COLUMN.forEachIndexed { index, key ->
                    if (key == "VTHO/VET") {
                        RatioRow(snapshot)
                    } else {
                        val quote: CoinQuote? = bySymbol[key]
                        if (quote != null) {
                            CoinRow(quote)
                        }
                    }
                    if (index != COLUMN.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(palette.cardBorder.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RatioRow(snapshot: CryptoSnapshot) {
    val palette = LocalTvPalette.current
    val spark = snapshot.vthoPerVetSpark
    val change = changeOf(spark)
    Row(
        modifier = Modifier.fillMaxWidth().height(29.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinAvatar(symbol = "VET", iconUrl = null, badge = null, size = 22.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "VTHO/VET",
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(84.dp),
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Sparkline(spark, Modifier.width(64.dp).height(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = CryptoProvider.formatRatio(snapshot.vthoPerVet),
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(84.dp),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = signed(change),
            color = if (change >= 0) palette.up else palette.down,
            fontSize = 11.sp,
            modifier = Modifier.width(46.dp),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun CoinRow(quote: CoinQuote) {
    val palette = LocalTvPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().height(29.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinAvatar(symbol = quote.symbol, iconUrl = quote.iconUrl, badge = quote.badge, size = 22.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = CryptoProvider.displayName(quote.symbol),
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(84.dp),
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Sparkline(quote.spark, Modifier.width(64.dp).height(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = CryptoProvider.formatPrice(quote.usd),
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(84.dp),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = signed(quote.change24),
            color = if (quote.change24 >= 0) palette.up else palette.down,
            fontSize = 11.sp,
            modifier = Modifier.width(46.dp),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
        )
    }
}

private fun signed(change: Double): String =
    (if (change >= 0) "+" else "−") + CryptoProvider.formatChange(change)

private fun changeOf(spark: List<Float>): Double {
    if (spark.size < 2) return 0.0
    val first = spark.first()
    val last = spark.last()
    if (first <= 0f) return 0.0
    return (last - first) / first * 100.0
}

@Composable
fun CoinAvatar(symbol: String, iconUrl: String?, badge: String?, size: Dp = 26.dp) {
    val context = LocalContext.current
    val vector = remember(symbol) { CoinIcons.vector(symbol) }
    var bitmap by remember(symbol) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(symbol, iconUrl) {
        if (vector == null && !iconUrl.isNullOrBlank()) {
            bitmap = RemoteCoinIcons.load(context, symbol, iconUrl)
        }
    }

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        when {
            vector != null -> Icon(
                imageVector = vector,
                contentDescription = symbol,
                tint = Color.Unspecified,
                modifier = Modifier.size(size),
            )
            bitmap != null -> Image(
                bitmap = bitmap!!,
                contentDescription = symbol,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size),
            )
            else -> Box(
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Text(symbol.take(1), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun Sparkline(values: List<Float>, modifier: Modifier = Modifier) {
    val points = downsample(values, 40)
    val up = (points.lastOrNull() ?: 0f) >= (points.firstOrNull() ?: 0f)
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val min = points.min()
        val max = points.max()
        val span = (max - min).takeIf { it > 0f } ?: 1f
        val stepX = size.width / (points.size - 1).toFloat()
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - ((value - min) / span) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = if (up) Up else Down,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

private fun downsample(values: List<Float>, limit: Int): List<Float> {
    if (values.size <= limit) return values
    val step = values.size.toFloat() / limit
    return List(limit) { index -> values[(index * step).toInt().coerceIn(values.indices)] }
}

@Suppress("unused")
private fun percentOf(change: Double): String = abs(change).toString()
