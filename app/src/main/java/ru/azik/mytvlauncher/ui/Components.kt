package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(listOf(GlassTop, GlassBottom))
            )
            .background(GlassTint)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) GlassBorderFocused else GlassBorder,
                shape = RoundedCornerShape(26.dp),
            ),
    ) {
        content()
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
    onLongClick: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else if (pressed) 0.97f else 1f,
        animationSpec = tween(160),
        label = "tile-scale",
    )

    GlassSurface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(26.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = null as Indication?,
                enabled = installed,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(if (compact) 14.dp else 18.dp),
        focused = focused,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                androidx.compose.foundation.Image(
                    bitmap = icon,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    colorFilter = if (installed) null else ColorFilter.tint(Color(0xFF8A93A6)),
                    modifier = Modifier.size(if (compact) 56.dp else 78.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(if (compact) 56.dp else 78.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(title.take(1), fontSize = if (compact) 24.sp else 32.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = title,
                color = if (installed) TextPrimary else TextSecondary,
                fontSize = if (compact) 13.sp else 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp),
            )
            if (!installed) {
                Text("не установлено", color = Color(0x66D7E1F5), fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(modifier = modifier.fillMaxWidth(), content = content)
}
