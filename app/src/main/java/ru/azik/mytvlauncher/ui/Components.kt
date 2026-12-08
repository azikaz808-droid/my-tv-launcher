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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.azik.mytvlauncher.ui.theme.LocalTvPalette

val GlassTop = Color(0x33FFFFFF)
val GlassBottom = Color(0x0DFFFFFF)
val GlassBorder = Color(0x2EFFFFFF)
val GlassBorderFocused = Color(0xB3FFFFFF)
val GlassTint = Color(0x66070C14)
val AccentBlue = Color(0xFF7FB2FF)
val TextPrimary = Color(0xFFF2F6FF)
val TextSecondary = Color(0x99D7E1F5)

/** Круглые Liquid Glass кнопки (перезагрузка/питание): одинаковый радиус по X и Y. */
@Composable
fun GlassCircle(
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    tint: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalTvPalette.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom)))
            .background(tint ?: palette.glassTint)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor ?: if (focused) palette.focus.copy(alpha = 0.85f) else palette.glassBorder,
                shape = CircleShape,
            ),
    ) {
        content()
    }
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    tint: Color? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalTvPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom))
            )
            .background(tint ?: palette.glassTint)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.focus.copy(alpha = 0.85f) else palette.glassBorder,
                shape = RoundedCornerShape(26.dp),
            ),
    ) {
        content()
    }
}

/** РљРЅРѕРїРєР° СЃ Р·Р°РјРµС‚РЅРѕР№ СЂР°РјРєРѕР№ Рё РїРѕРґР»РѕР¶РєРѕР№ РїСЂРё С„РѕРєСѓСЃРµ вЂ” С‡С‚РѕР±С‹ D-pad Р±С‹Р»Рѕ РІРёРґРЅРѕ РЅР° РўР’. */
@Composable
fun FocusPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val palette = LocalTvPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) palette.accent.copy(alpha = 0.30f) else palette.glassTop.copy(alpha = 0.14f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.focus.copy(alpha = 0.9f) else palette.glassBorder,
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
    showLabel: Boolean = true,
    labelSize: TextUnit = 15.sp,
    labelBold: Boolean = false,
    vector: ImageVector? = null,
    packageName: String? = null,
    onLongClick: (() -> Unit)? = null,
    /** Режим перемещения: плитка подсвечивается акцентом, даже когда фокус ушёл на оверлей. */
    highlight: Boolean = false,
    /** Прозрачность подложки плитки; иконка и подпись остаются непрозрачными. */
    backgroundAlpha: Float = 1f,
    /** Прозрачность самого логотипа и подписи (фон регулируется отдельно). */
    iconAlpha: Float = 1f,
) {
    val context = LocalContext.current
    val palette = LocalTvPalette.current
    val roundIcon = remember(packageName) { packageName?.let { loadRoundIcon(context, it) } }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()
    var longPressFired by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    // Иконка должна помещаться в плитку 136dp (HomeScreen.TileSize), иначе при
    // фокусе она обрезается — на 4K/320 dpi это выглядело как «сплющенные» плитки.
    val iconSize = when {
        !showLabel -> 124.dp
        compact -> 104.dp
        else -> 132.dp
    }

    Column(
        modifier = modifier
            .scale(
                animateFloatAsState(
                    targetValue = if (focused || highlight) 1.05f else 1f,
                    animationSpec = tween(160),
                    label = "tileScale",
                ).value,
            )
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
                        false
                    }

                    event.type == KeyEventType.KeyUp && event.key == Key.DirectionCenter -> {
                        longPressJob?.cancel()
                        longPressJob = null
                        if (longPressFired) {
                            longPressFired = false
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
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(CircleShape)
                .background(
                    when {
                        roundIcon?.background != null ->
                            roundIcon.background.copy(alpha = roundIcon.background.alpha * backgroundAlpha)
                        else -> palette.cardBottom.copy(alpha = backgroundAlpha)
                    }
                )
                .border(
                    width = if (focused || highlight) 3.dp else 1.dp,
                    color = when {
                        highlight -> palette.accent
                        focused -> palette.focus
                        else -> palette.cardBorder
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                roundIcon != null -> Image(
                    bitmap = roundIcon.image,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(iconAlpha),
                )

                vector != null -> Icon(
                    imageVector = vector,
                    contentDescription = title,
                    tint = palette.textPrimary,
                    modifier = Modifier.fillMaxSize(0.46f).alpha(iconAlpha),
                )

                else -> Text(
                    text = title.take(1),
                    color = palette.textPrimary.copy(alpha = iconAlpha),
                    fontSize = if (compact) 30.sp else 40.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (!installed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3060A12)),
                )
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                color = (if (focused) palette.textPrimary else palette.textSecondary.copy(alpha = 0.85f))
                    .copy(alpha = iconAlpha),
                fontSize = labelSize,
                fontWeight = if (labelBold) FontWeight.Bold else if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private class RoundIcon(val image: ImageBitmap, val background: Color)

/** Круглая иконка приложения в стиле Google TV: adaptive-иконка, залитая в квадрат. */
private fun loadRoundIcon(
    context: Context,
    packageName: String,
    size: Int = 256,
): RoundIcon? {
    val drawable = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
        ?: return null
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)

    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    val step = maxOf(1, size / 32)
    var y = 0
    while (y < size) {
        var x = 0
        while (x < size) {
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
    return RoundIcon(bitmap.asImageBitmap(), background)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(modifier = modifier.fillMaxWidth(), content = content)
}
