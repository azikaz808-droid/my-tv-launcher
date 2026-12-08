package ru.azik.mytvlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.abs

/**
 * Опорная ширина макета. На ней лаунчер проверен на Tanix W2 (1080p, 240 dpi → 1280 dp):
 * все плитки, виджеты и шрифты в dp/sp рассчитаны на этот логический экран.
 */
const val BASE_WIDTH_DP = 1280f

/**
 * Приводит логическую ширину экрана к [BASE_WIDTH_DP] на любой панели.
 *
 * Проблема: на Google Streamer 1080p выставлен с плотностью 320 dpi — это 960×540 dp вместо
 * привычных 1280×720 dp. Фиксированные dp-размеры плиток и виджетов при этом не влезают,
 * ряды сжимаются и интерфейс выглядит «сплющенным» (баг 3.1).
 *
 * Решение: подменяем [Density] так, чтобы ширина стала ровно 1280 dp. Тогда один и тот же
 * макет рендерится пропорционально на 1080p/320 dpi (density 1.5), 1080p/240 dpi (1.5),
 * 4K/320 dpi (3.0) и 720p (1.0). sp-шрифты масштабируются вместе с dp, поэтому часы,
 * подписи и иконки сохраняют те же пропорции.
 */
@Composable
fun TvAdaptive(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = LocalDensity.current
    val widthPx = context.resources.displayMetrics.widthPixels
    if (widthPx <= 0) {
        content()
        return
    }
    val target = (widthPx / BASE_WIDTH_DP).coerceIn(1.0f, 4.0f)
    if (abs(target - base.density) < 0.02f) {
        content()
        return
    }
    CompositionLocalProvider(
        LocalDensity provides Density(target, base.fontScale),
    ) {
        content()
    }
}
