package ru.azik.mytvlauncher.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Полупрозрачный оверлей голосового поиска: пульсирующий микрофон,
 * распознанный текст (промежуточный или финальный) и подсказка.
 */
@Composable
fun VoiceOverlay(
    listening: Boolean,
    partial: String?,
    error: String?,
    onCancel: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "voicePulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "voiceScale"
    )
    val glow by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "voiceGlow"
    )

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC060C18)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✕",
                color = Color(0xFF9FB0CC),
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 26.dp, end = 34.dp)
                    .clickable { onCancel() }
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0xFF7FB2FF).copy(alpha = glow * 0.35f),
                            radius = size.minDimension / 2f
                        )
                        drawCircle(
                            color = Color(0xFF7FB2FF).copy(alpha = glow),
                            radius = size.minDimension / 2f * 0.72f,
                            style = Stroke(width = 3f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(176.dp)
                            .graphicsLayer {
                                scaleX = if (listening) pulse else 1f
                                scaleY = if (listening) pulse else 1f
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF2D4C86), Color(0xFF111B31))
                                )
                            )
                            .border(2.dp, Color(0xCC7FB2FF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        MicGlyphLarge()
                    }
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    text = error ?: (partial?.let { "«$it»" } ?: "Слушаю…"),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (error != null) Color(0xFFE5A0A0) else Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (error != null) {
                        "Не расслышал, попробуйте ещё раз"
                    } else {
                        "Скажите название канала, фильма или видео"
                    },
                    fontSize = 17.sp,
                    color = Color(0xFF8FA3C8),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(26.dp))

                androidx.compose.foundation.layout.Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (error != null && onRetry != null) {
                        TextButton(onClick = onRetry) { Text("Сказать ещё раз", fontSize = 16.sp) }
                    }
                    TextButton(onClick = onCancel) { Text("Отмена", fontSize = 16.sp) }
                }
            }
        }
    }
}

@Composable
private fun MicGlyphLarge(modifier: Modifier = Modifier) {
    Canvas(modifier.size(84.dp)) {
        val w = size.width
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.36f, w * 0.02f),
            size = Size(w * 0.28f, w * 0.52f),
            cornerRadius = CornerRadius(w * 0.14f)
        )
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, w * 0.24f),
            size = Size(w * 0.56f, w * 0.42f),
            style = Stroke(width = w * 0.07f)
        )
        drawLine(
            Color.White,
            Offset(w * 0.5f, w * 0.66f),
            Offset(w * 0.5f, w * 0.84f),
            strokeWidth = w * 0.07f
        )
        drawLine(
            Color.White,
            Offset(w * 0.34f, w * 0.86f),
            Offset(w * 0.66f, w * 0.86f),
            strokeWidth = w * 0.07f
        )
    }
}
