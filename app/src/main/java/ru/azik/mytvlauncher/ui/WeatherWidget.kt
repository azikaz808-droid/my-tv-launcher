package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.WeatherInfo
import ru.azik.mytvlauncher.data.WeatherProvider
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class WeatherKind { CLEAR, CLOUDS, RAIN, SNOW, THUNDER, FOG }

fun kindOf(code: Int?): WeatherKind = when (code ?: -1) {
    0, 1 -> WeatherKind.CLEAR
    2, 3 -> WeatherKind.CLOUDS
    45, 48 -> WeatherKind.FOG
    in 51..67 -> WeatherKind.RAIN
    in 71..77 -> WeatherKind.SNOW
    80, 81, 82 -> WeatherKind.RAIN
    85, 86 -> WeatherKind.SNOW
    in 95..99 -> WeatherKind.THUNDER
    else -> WeatherKind.CLOUDS
}

private val PALETTES = mapOf(
    WeatherKind.CLEAR to listOf(0xFF1E4F96, 0xFF3F7EC9, 0xFF8FB9E2, 0xFFF0B268),
    WeatherKind.CLOUDS to listOf(0xFF23384F, 0xFF33506B, 0xFF4A6A85, 0xFF6E889B),
    WeatherKind.RAIN to listOf(0xFF1B2430, 0xFF27323D, 0xFF34434F, 0xFF46555F),
    WeatherKind.SNOW to listOf(0xFF101D33, 0xFF22395C, 0xFF3C5A80, 0xFF5B7492),
    WeatherKind.THUNDER to listOf(0xFF141A22, 0xFF1E2733, 0xFF2A3644, 0xFF3A4652),
    WeatherKind.FOG to listOf(0xFF5B656E, 0xFF79828A, 0xFF9AA3A9, 0xFFC3C8CC),
)

@Composable
fun WeatherWidget(info: WeatherInfo?, modifier: Modifier = Modifier, opacity: Float = 1f) {
    val kind = remember(info?.code) { kindOf(info?.code) }
    Box(modifier = modifier.clip(RoundedCornerShape(26.dp))) {
        WeatherScene(kind, Modifier.fillMaxSize().alpha(opacity))
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Header(info, kind)
            Spacer(Modifier.height(2.dp))
            Hero(info)
            Spacer(Modifier.height(14.dp))
            Days(info)
            Spacer(Modifier.weight(1f))
            Metrics(info)
        }
    }
}

@Composable
private fun Header(info: WeatherInfo?, kind: WeatherKind) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("📍", fontSize = 13.sp)
        Text(
            text = "Смоленск",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 5.dp),
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x33FFFFFF))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = (info?.symbol ?: "") + "  " + labelFor(kind),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Hero(info: WeatherInfo?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(info?.symbol ?: "🌡", fontSize = 40.sp)
        Text(
            text = if (info != null) "${info.temp}°" else "--°",
            color = Color.White,
            fontSize = 62.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 10.dp),
        )
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text("ОЩУЩАЕТСЯ", color = Color(0xBBFFFFFF), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (info != null) "${info.feelsLike}°" else "—",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun Days(info: WeatherInfo?) {
    val days = info?.days?.take(7).orEmpty()
    if (days.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        days.forEachIndexed { index, day ->
            val today = index == 0
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (today) Color(0x33FFFFFF) else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (today) Color(0x33FFFFFF) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = day.label,
                    color = if (today) Color(0xFFFFD069) else Color(0xCCFFFFFF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(day.symbol, fontSize = 20.sp, modifier = Modifier.padding(vertical = 1.dp))
                Text(
                    text = "${day.tMax}°",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("${day.tMin}°", color = Color(0xAAFFFFFF), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Metrics(info: WeatherInfo?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Metric("💧", "ВЛАЖНОСТЬ", "${info?.humidity ?: 0}%")
        Metric("💨", "ВЕТЕР", "${info?.windSpeed ?: 0} м/с")
        Metric("🧭", "ДАВЛЕНИЕ", "${info?.pressureMmHg ?: 0} мм", tint = Color(0xFFFFD069))
        Metric("☂", "ОСАДКИ", "${info?.days?.firstOrNull()?.precipProb ?: 0}%", tint = Color(0xFFFF9ED2))
    }
}

@Composable
private fun Metric(icon: String, caption: String, value: String, tint: Color = Color(0xFFBFE3FF)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 13.sp)
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(caption, color = Color(0xAAFFFFFF), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun labelFor(kind: WeatherKind): String = when (kind) {
    WeatherKind.CLEAR -> "Ясно"
    WeatherKind.CLOUDS -> "Облачно"
    WeatherKind.RAIN -> "Дождь"
    WeatherKind.SNOW -> "Снег"
    WeatherKind.THUNDER -> "Гроза"
    WeatherKind.FOG -> "Туман"
}

@Composable
private fun WeatherScene(kind: WeatherKind, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "weather")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
        label = "drift",
    )
    val fall by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing)),
        label = "fall",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7_000), RepeatMode.Reverse),
        label = "pulse",
    )
    val flash by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing)),
        label = "flash",
    )
    Canvas(modifier = modifier) { drawScene(kind, drift, fall, pulse, flash) }
}

private fun DrawScope.drawScene(kind: WeatherKind, drift: Float, fall: Float, pulse: Float, flash: Float) {
    val palette = PALETTES[kind] ?: PALETTES[WeatherKind.CLOUDS]!!
    drawRect(
        brush = Brush.verticalGradient(
            colors = palette.map { Color(it) },
            startY = 0f,
            endY = size.height,
        ),
    )

    when (kind) {
        WeatherKind.CLEAR -> {
            val center = Offset(size.width * 0.84f, size.height * 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x66FFE7B0),
                        Color(0x33FFD08A),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.width * 0.55f,
                ),
                radius = size.width * 0.55f,
                center = center,
                alpha = pulse,
            )
            drawCircle(Color(0xFFFFE9B8), radius = size.width * 0.045f, center = center, alpha = 0.9f)
        }

        WeatherKind.SNOW -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x33DCEBFF), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.2f),
                    radius = size.width * 0.5f,
                ),
                radius = size.width * 0.5f,
                center = Offset(size.width * 0.22f, size.height * 0.2f),
                alpha = pulse * 0.6f,
            )
        }

        WeatherKind.THUNDER -> if (flash > 0.965f) {
            drawRect(Color(0x66E8F4FF))
        }

        else -> Unit
    }

    // Облака: мягкие радиальные пятна, медленно дрейфуют.
    val cloudAlpha = when (kind) {
        WeatherKind.CLEAR -> 0.10f
        WeatherKind.CLOUDS -> 0.20f
        WeatherKind.RAIN, WeatherKind.THUNDER -> 0.22f
        WeatherKind.FOG -> 0.10f
        WeatherKind.SNOW -> 0.14f
    }
    for (i in 0 until 3) {
        val cx = ((drift * 1.5f + i * 0.37f) % 1.5f - 0.25f) * size.width
        val cy = size.height * (0.10f + i * 0.06f)
        val rx = size.width * (0.32f + i * 0.06f)
        val ry = size.height * (0.13f + i * 0.02f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = cloudAlpha),
                    Color(0xFFFFFFFF).copy(alpha = cloudAlpha * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = rx,
            ),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
    }

    // Осадки.
    if (kind == WeatherKind.SNOW) {
        for (i in 0 until 46) {
            val speed = 0.55f + hash(i, 1) * 0.9f
            val phase = hash(i, 2)
            val y = ((fall * speed + phase) % 1f) * size.height
            val baseX = hash(i, 3) * size.width
            val sway = sin((fall * 2f + phase) * 2f * PI.toFloat()) * size.width * 0.02f
            val x = baseX + sway
            val r = 1.2f + hash(i, 4) * 1.9f
            val alpha = 0.35f + hash(i, 5) * 0.55f
            // Шестилучевая снежинка: три отрезка через центр.
            for (ray in 0 until 3) {
                val angle = ray * PI.toFloat() / 3f
                val dx = cos(angle) * r
                val dy = sin(angle) * r
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(x - dx, y - dy),
                    end = Offset(x + dx, y + dy),
                    strokeWidth = 1.0f,
                )
            }
        }
    }
    if (kind == WeatherKind.RAIN || kind == WeatherKind.THUNDER) {
        val drops = if (kind == WeatherKind.THUNDER) 60 else 70
        for (i in 0 until drops) {
            val speed = 1.2f + hash(i, 6) * 1.6f
            val phase = hash(i, 7)
            val y = ((fall * speed + phase) % 1f) * size.height
            val x = hash(i, 8) * size.width
            val len = 10f + hash(i, 9) * 14f
            drawLine(
                color = Color(0x88AFC6DD),
                start = Offset(x, y),
                end = Offset(x - 4f, y + len),
                strokeWidth = 1.2f,
                cap = StrokeCap.Round,
            )
        }
    }
    if (kind == WeatherKind.FOG) {
        for (i in 0 until 3) {
            val y = size.height * (0.35f + i * 0.18f)
            val shift = ((drift * 1.2f + i * 0.3f) % 1f) * size.width
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x44FFFFFF),
                        Color(0x22FFFFFF),
                        Color.Transparent,
                    ),
                ),
                topLeft = Offset(shift - size.width * 0.4f, y),
                size = Size(size.width * 0.9f, size.height * 0.09f),
            )
        }
    }

    // Холмы: два слоя.
    val h1 = Path().apply {
        moveTo(0f, size.height * 0.86f)
        lineTo(size.width * 0.18f, size.height * 0.74f)
        lineTo(size.width * 0.42f, size.height * 0.9f)
        lineTo(size.width * 0.62f, size.height * 0.76f)
        lineTo(size.width * 0.84f, size.height * 0.88f)
        lineTo(size.width, size.height * 0.8f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(h1, Color(0x8C08101C))
    val h2 = Path().apply {
        moveTo(0f, size.height * 0.93f)
        lineTo(size.width * 0.26f, size.height * 0.82f)
        lineTo(size.width * 0.52f, size.height * 0.95f)
        lineTo(size.width * 0.78f, size.height * 0.84f)
        lineTo(size.width, size.height * 0.92f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(h2, Color(0xBF08101C))

    // Нижняя дымка: держит подписи метрик читаемыми поверх холмов.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xC7060B14)),
            startY = size.height * 0.58f,
            endY = size.height,
        ),
    )
}

/** Дешёвый детерминированный «шум» для частиц. */
private fun hash(index: Int, salt: Int): Float {
    val v = sin(index * 12.9898 + salt * 78.233) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat().let { abs(it) }
}
