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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.azik.mytvlauncher.data.DayForecast
import ru.azik.mytvlauncher.data.WeatherInfo
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

enum class WeatherKind { CLEAR, CLOUDS, RAIN, SNOW, THUNDER, FOG }

fun kindOf(code: Int?): WeatherKind = when (code ?: -1) {
    0, 1 -> WeatherKind.CLEAR
    2, 3, 45, 48 -> WeatherKind.CLOUDS
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
    95, 96, 99 -> WeatherKind.THUNDER
    else -> WeatherKind.FOG
}

private data class Scene(
    val skyTop: Long,
    val skyMid: Long,
    val skyBottom: Long,
    val sun: Long,
    val cloudLight: Long,
    val cloudShadow: Long,
    val mountainFar: Long,
    val mountainNear: Long,
)

private val PALETTES = mapOf(
    WeatherKind.CLEAR to Scene(
        0xFF2E7DD1, 0xFF6FB4E8, 0xFFBDE3F7, 0xFFFFE9A8,
        0xFFFFFFFF, 0xCCB9C9DA, 0xFF4A6E9E, 0xFF2B4A73,
    ),
    WeatherKind.CLOUDS to Scene(
        0xFF4B6C8C, 0xFF7E9DB6, 0xFFC2D3DE, 0xFFF2F6FA,
        0xFFF7FAFC, 0xD294A6B6, 0xFF4E6178, 0xFF31404F,
    ),
    WeatherKind.RAIN to Scene(
        0xFF22384C, 0xFF3E5A72, 0xFF6F8898, 0xFFD8E4EC,
        0xFFB9C9D4, 0xE06F8493, 0xFF3A4E60, 0xFF233240,
    ),
    WeatherKind.SNOW to Scene(
        0xFF42607F, 0xFF7392B0, 0xFFC6DAEA, 0xFFF6FAFF,
        0xFFFFFFFF, 0xD9B7CBDD, 0xFF5C7896, 0xFF3B5470,
    ),
    WeatherKind.THUNDER to Scene(
        0xFF141B2B, 0xFF2B3648, 0xFF4C5A6E, 0xFFDCE4EE,
        0xFF9FB0C2, 0xE0657588, 0xFF2B3546, 0xFF1A222F,
    ),
    WeatherKind.FOG to Scene(
        0xFF5B6B7A, 0xFF8C9AA6, 0xFFCFD8DF, 0xFFE9EFF4,
        0xFFCBD5DD, 0xD99AA8B4, 0xFF5E6C79, 0xFF424E59,
    ),
)

@Composable
fun WeatherWidget(
    info: WeatherInfo?,
    modifier: Modifier = Modifier,
    opacity: Float = 1f,
) {
    val kind = kindOf(info?.code)
    val scene = PALETTES[kind] ?: PALETTES.getValue(WeatherKind.CLOUDS)
    val days = info?.days.orEmpty().take(7)
    val palette = LocalTvPalette.current
    val onScene = if (palette.isLight) palette.textPrimary else Color(0xFFF4F8FD)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(palette.cardBottom)
            .drawBehind {
                drawRoundRect(
                    color = palette.cardBorder,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
    ) {
        WeatherScene(kind, scene, opacity)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Верх (город/описание) — минимальная высота.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📍", fontSize = 15.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Смоленск",
                    color = onScene,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${info?.symbol ?: "☁"} ${info?.description ?: "нет данных"}",
                    color = palette.textPrimary.copy(alpha = 0.86f),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.glassTint.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }

            Spacer(Modifier.height(4.dp))

            // Текущая температура.
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (info == null) "—" else "${info.temp}°",
                    color = onScene,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "ОЩУЩАЕТСЯ",
                        color = onScene.copy(alpha = 0.62f),
                        fontSize = 10.sp,
                    )
                    Text(
                        text = if (info == null) "—" else "${info.feelsLike}°",
                        color = onScene,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Метрики — компактная строка фиксированной высоты 56dp.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetricPill("💧", "влажность", info?.let { "${it.humidity}%" } ?: "—", Modifier.weight(1f))
                MetricPill("💨", "ветер", info?.let { "${it.windSpeed} м/с" } ?: "—", Modifier.weight(1f))
                MetricPill("🧭", "давление", info?.let { "${it.pressureMmHg} мм" } ?: "—", Modifier.weight(1f))
                MetricPill("☂", "осадки", info?.days?.firstOrNull()?.let { "${it.precipProb}%" } ?: "—", Modifier.weight(1f))
            }

            Spacer(Modifier.height(6.dp))

            // Прогноз занимает всё оставшееся пространство карточки.
            if (days.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    days.forEach { day ->
                        DayColumn(day, highlight = day === days.first(), modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayColumn(day: DayForecast, highlight: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalTvPalette.current
    val legend = if (highlight) palette.accentAlt else Color(0xFF0F1319).copy(alpha = 0.78f)
    // Цифры всегда тёмные с мягкой тенью: читаются и на голубом небе, и на светлых темах.
    val digits = TextStyle(
        color = Color(0xFF0E1218),
        shadow = Shadow(color = Color(0x73000000), offset = Offset(0f, 1f), blurRadius = 3f),
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(if (highlight) palette.glassTop.copy(alpha = 0.22f) else Color.Transparent)
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = if (highlight) "сегодня" else day.label,
            color = legend,
            fontSize = 14.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(text = day.symbol, fontSize = 38.sp)
        Text(
            text = "${day.tMax}°",
            style = digits.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = "${day.tMin}°",
            style = digits.copy(fontSize = 22.sp, color = Color(0xFF2B3442)),
        )
    }
}

@Composable
private fun MetricPill(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalTvPalette.current
    val onScene = if (palette.isLight) palette.textPrimary else Color(0xFFF4F8FD)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.glassTint.copy(alpha = 0.5f)),
    ) {
        Text(text = icon, fontSize = 13.sp)
        Text(text = value, color = onScene, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = onScene.copy(alpha = 0.6f), fontSize = 9.sp)
    }
}

@Composable
private fun WeatherScene(kind: WeatherKind, scene: Scene, opacity: Float) {
    val transition = rememberInfiniteTransition(label = "weather")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    val fall by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Restart),
        label = "fall",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val flash by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(13_000, easing = LinearEasing), RepeatMode.Restart),
        label = "flash",
    )
    val kindRef = remember(kind) { kind }
    val sceneRef = remember(scene) { scene }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawScene(kindRef, sceneRef, drift, fall, pulse, flash, opacity) }
    )
}

private fun DrawScope.drawScene(
    kind: WeatherKind,
    scene: Scene,
    drift: Float,
    fall: Float,
    pulse: Float,
    flash: Float,
    opacity: Float,
) {
    val w = size.width
    val h = size.height

    drawRect(
        Brush.verticalGradient(
            listOf(Color(scene.skyTop), Color(scene.skyMid), Color(scene.skyBottom)),
        )
    )

    if (kind == WeatherKind.CLEAR || kind == WeatherKind.CLOUDS) {
        val sunX = w * 0.86f
        val sunY = h * 0.15f
        val radius = h * 0.068f * (0.96f + 0.04f * pulse)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x66FFE9A8), Color(0x22FFD36E), Color.Transparent),
                center = Offset(sunX, sunY),
                radius = radius * 2.8f,
            ),
            radius = radius * 2.8f,
            center = Offset(sunX, sunY),
        )
        if (kind == WeatherKind.CLEAR) {
            for (ray in 0 until 12) {
                val angle = (ray / 12f) * 2f * PI.toFloat() + drift * 0.12f
                val inner = radius * 1.35f
                val outer = radius * (1.85f + 0.18f * sin(ray * 1.7f))
                drawLine(
                    color = Color(scene.sun).copy(alpha = 0.35f * opacity),
                    start = Offset(sunX + cos(angle) * inner, sunY + sin(angle) * inner),
                    end = Offset(sunX + cos(angle) * outer, sunY + sin(angle) * outer),
                    strokeWidth = 9f,
                )
            }
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFFFFF), Color(scene.sun), Color(0xFFFFC94D)),
                center = Offset(sunX - radius * 0.3f, sunY - radius * 0.35f),
                radius = radius * 1.6f,
            ),
            radius = radius,
            center = Offset(sunX, sunY),
        )
    }

    val cloudAlpha = 0.32f * opacity
    val light = Color(scene.cloudLight)
    val shadow = Color(scene.cloudShadow)

    fun puff(cx: Float, cy: Float, scale: Float, alpha: Float) {
        val base = h * 0.085f * scale
        val lightColor = light.copy(alpha = alpha)
        val shadowColor = shadow.copy(alpha = alpha * 0.75f)
        drawOval(
            brush = Brush.verticalGradient(listOf(lightColor, shadowColor)),
            topLeft = Offset(cx - base * 2.1f, cy - base * 0.5f),
            size = Size(base * 4.2f, base * 1.5f),
        )
        drawOval(
            brush = Brush.verticalGradient(listOf(lightColor, shadowColor), startY = cy - base * 1.1f, endY = cy + base * 0.6f),
            topLeft = Offset(cx - base * 1.1f, cy - base * 1.4f),
            size = Size(base * 2.2f, base * 2.1f),
        )
        drawOval(
            color = lightColor,
            topLeft = Offset(cx + base * 0.25f, cy - base * 1.0f),
            size = Size(base * 1.5f, base * 1.5f),
        )
        drawOval(
            color = lightColor,
            topLeft = Offset(cx - base * 1.9f, cy - base * 0.85f),
            size = Size(base * 1.4f, base * 1.35f),
        )
    }

    if (kind != WeatherKind.CLEAR) {
        val shift = drift * w
        puff((w * 0.18f + shift) % (w * 1.3f) - w * 0.15f, h * 0.28f, 1.05f, cloudAlpha)
        puff((w * 0.55f + shift * 0.7f) % (w * 1.3f) - w * 0.15f, h * 0.43f, 1.5f, cloudAlpha * 0.92f)
        puff((w * 0.85f + shift * 0.5f) % (w * 1.3f) - w * 0.15f, h * 0.2f, 0.85f, cloudAlpha * 0.8f)
    } else {
        puff(w * 0.16f + drift * 40f, h * 0.62f, 0.8f, cloudAlpha * 0.55f)
    }

    if (kind == WeatherKind.THUNDER && flash > 0.93f) {
        drawRect(Color(0x66EAF2FF).copy(alpha = ((flash - 0.93f) / 0.07f) * 0.55f * opacity))
    }

    fun mountains(baseY: Float, peakH: Float, color: Color, snow: Color, peaks: Int, seed: Float) {
        val path = Path()
        val snowPath = Path()
        path.moveTo(0f, h)
        val step = w / peaks
        for (index in 0..peaks) {
            val x = index * step
            val edgeTop = baseY - peakH * (0.35f + 0.65f * hash(index, seed))
            if (index == 0) {
                path.lineTo(x, baseY - peakH * 0.15f)
            } else {
                path.lineTo(x, edgeTop)
                if (index < peaks) {
                    val capH = peakH * 0.22f
                    snowPath.moveTo(x - step * 0.18f, edgeTop + capH)
                    snowPath.lineTo(x, edgeTop)
                    snowPath.lineTo(x + step * 0.18f, edgeTop + capH)
                    snowPath.lineTo(x + step * 0.07f, edgeTop + capH * 0.7f)
                    snowPath.lineTo(x - step * 0.05f, edgeTop + capH * 0.85f)
                    snowPath.close()
                }
            }
        }
        path.lineTo(w, baseY - peakH * 0.1f)
        path.lineTo(w, h)
        path.close()
        // тёмный «альпийский» силуэт: светлые палитры гор делаем глубокими, иначе текст не читается
        val deep = androidx.compose.ui.graphics.lerp(color, Color(0xFF070C14), 0.62f)
        drawPath(path, Brush.verticalGradient(listOf(deep, Color(0xFF060A11)), startY = baseY - peakH, endY = h))
        drawPath(snowPath, snow.copy(alpha = 0.55f * opacity))
    }

    mountains(h * 1.03f, h * 0.17f, Color(scene.mountainFar), Color(0xFFDDEAF6), 6, 1.7f)
    mountains(h * 1.13f, h * 0.11f, Color(scene.mountainNear), Color(0xFFCFE0EE), 5, 4.3f)

    if (kind == WeatherKind.SNOW) {
        for (index in 0 until 60) {
            val x = ((hash(index, 2.1f) * w) + drift * 30f) % w
            val y = ((hash(index, 5.7f) + fall) % 1f) * h
            val radius = 1.2f + hash(index, 9.3f) * 2.4f
            drawCircle(Color(0xE6FFFFFF), radius, Offset(x, y))
        }
    }
    if (kind == WeatherKind.RAIN) {
        for (index in 0 until 46) {
            val x = (hash(index, 3.3f) * w + drift * 18f) % w
            val y = ((hash(index, 6.9f) + fall) % 1f) * h
            drawLine(
                color = Color(0x66CFE6F5),
                start = Offset(x, y),
                end = Offset(x - 4f, y + 22f),
                strokeWidth = 2.4f,
            )
        }
    }
    if (kind == WeatherKind.FOG) {
        for (band in 0 until 4) {
            val y = h * (0.55f + band * 0.11f) + sin((drift + band * 0.2f) * 2f * PI.toFloat()) * 8f
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0x59E7EFF6), Color.Transparent)
                ),
                topLeft = Offset(-w * 0.1f, y),
                size = Size(w * 1.2f, h * 0.075f),
            )
        }
    }

    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x30060B14), Color(0xC4060B14)),
            startY = h * 0.52f,
            endY = h,
        )
    )
}

private fun hash(index: Int, salt: Float): Float {
    val value = sin(index * 12.9898f + salt * 78.233f) * 43758.5453f
    return value - floor(value)
}
