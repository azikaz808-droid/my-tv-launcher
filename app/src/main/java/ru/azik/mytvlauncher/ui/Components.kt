package ru.azik.mytvlauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val GlassTop = Color(0x33FFFFFF)
val GlassBottom = Color(0x0DFFFFFF)
val GlassBorder = Color(0x2EFFFFFF)
val GlassBorderFocused = Color(0xB3FFFFFF)
val GlassTint = Color(0x66070C14)
val AccentBlue = Color(0xFF7FB2FF)
val TextPrimary = Color(0xFFF2F6FF)
val TextSecondary = Color(0x99D7E1F5)

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    tint: Color = GlassTint,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(listOf(GlassTop, GlassBottom))
            )
            .background(tint)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) GlassBorderFocused else GlassBorder,
                shape = RoundedCornerShape(26.dp),
            ),
    ) {
        content()
    }
}

/** Кнопка с заметной рамкой и подложкой при фокусе — чтобы D-pad было видно на ТВ. */
@Composable
fun FocusPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) Color(0x4D7FB2FF) else Color(0x14FFFFFF))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color(0xE6FFFFFF) else Color(0x26FFFFFF),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = contentAlignment,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    title: String,
    icon: ImageBitmap?,
    installed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    vector: ImageVector? = null,
    packageName: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val art = remember(packageName) {
        packageName?.let { renderTileArt(context, it) }
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()
    var longPressFired by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }

    GlassSurface(
        modifier = modifier
            .scale(
                animateFloatAsState(
                    targetValue = if (focused) 1.03f else 1f,
                    animationSpec = tween(160),
                    label = "tileScale",
                ).value,
            )
            .clip(RoundedCornerShape(26.dp))
            .onPreviewKeyEvent { event ->
                if (!installed) return@onPreviewKeyEvent false
                when {
                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionCenter -> {
                        if (event.nativeKeyEvent.repeatCount == 0 && longPressJob == null) {
                            longPressFired = false
                            longPressJob = scope.launch {
                                delay(600)
                                longPressFired = true
                            }
                        }
                        // Не потребляем первый KeyDown: иначе combinedClickable
                        // не получит нажатие и обычный клик по OK сломается.
                        false
                    }

                    event.type == KeyEventType.KeyUp && event.key == Key.DirectionCenter -> {
                        longPressJob?.cancel()
                        longPressJob = null
                        if (longPressFired) {
                            longPressFired = false
                            // Меню открываем уже после отпускания OK, иначе KeyUp
                            // попадает в только что показанный диалог и «нажимает» его кнопку.
                            onLongClick?.invoke()
                            true
                        } else {
                            false
                        }
                    }

                    event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount > 0 -> longPressFired
                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null as Indication?,
                enabled = installed,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        focused = focused,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(art?.background ?: Color(0xFF141A24)),
        ) {
            when {
                art != null -> Image(
                    bitmap = art.image,
                    contentDescription = title,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )

                vector != null -> Icon(
                    imageVector = vector,
                    contentDescription = title,
                    tint = TextPrimary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxHeight(0.46f)
                        .fillMaxWidth(0.32f),
                )

                else -> Text(
                    text = title.take(1),
                    color = TextPrimary,
                    fontSize = if (compact) 28.sp else 40.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (!installed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3060A12)),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) Color(0xCCFFFFFF) else Color(0x1AFFFFFF),
                        shape = RoundedCornerShape(26.dp),
                    ),
            )
        }
    }
}

private class TileArt(val image: ImageBitmap, val background: Color)

/** Рисует иконку приложения «во всю плитку»: фон adaptive-иконки на весь прямоугольник, логотип по центру. */
private fun renderTileArt(
    context: Context,
    packageName: String,
    width: Int = 640,
    height: Int = 330,
): TileArt? {
    if (packageName == "org.smarttube.stable") {
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        YouTubeLogo.draw(Canvas(bitmap), width, height)
        return TileArt(background = Color(0xFF0F0F0F), image = bitmap.asImageBitmap())
    }
    val drawable = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
        ?: return null
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (drawable is AdaptiveIconDrawable) {
        drawable.background?.let { layer ->
            layer.setBounds(0, 0, width, height)
            layer.draw(canvas)
        }
        drawable.foreground?.let { layer ->
            val side = height
            val left = (width - side) / 2
            layer.setBounds(left, 0, left + side, height)
            layer.draw(canvas)
        }
    } else {
        val drawableWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: width
        val drawableHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: height
        val scale = maxOf(width.toFloat() / drawableWidth, height.toFloat() / drawableHeight)
        val scaledWidth = (drawableWidth * scale).toInt()
        val scaledHeight = (drawableHeight * scale).toInt()
        drawable.setBounds(
            (width - scaledWidth) / 2,
            (height - scaledHeight) / 2,
            (width + scaledWidth) / 2,
            (height + scaledHeight) / 2,
        )
        drawable.draw(canvas)
    }

    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    val step = maxOf(1, width / 32)
    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val color = bitmap.getPixel(x, y)
            if (color ushr 24 > 160) {
                red += (color shr 16) and 0xFF
                green += (color shr 8) and 0xFF
                blue += color and 0xFF
                count++
            }
            x += step
        }
        y += step
    }
    val background = if (count == 0) {
        Color(0xFF141A24)
    } else {
        Color((red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
    }
    return TileArt(bitmap.asImageBitmap(), background)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(modifier = modifier.fillMaxWidth(), content = content)
}
