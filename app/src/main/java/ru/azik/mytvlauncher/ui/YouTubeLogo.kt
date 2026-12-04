package ru.azik.mytvlauncher.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Логотип YouTube для плитки SmartTube: красный скруглённый прямоугольник
 * с белым треугольником Play на тёмном фоне.
 */
object YouTubeLogo {

    fun draw(canvas: Canvas, width: Int, height: Int) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F0F0F.toInt() }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)

        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF0000.toInt() }
        val insetX = width * 0.09f
        val insetY = height * 0.12f
        val radius = height * 0.26f
        canvas.drawRoundRect(
            RectF(insetX, insetY, width - insetX, height - insetY),
            radius,
            radius,
            red,
        )

        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val play = Path().apply {
            moveTo(width * 0.41f, height * 0.34f)
            lineTo(width * 0.41f, height * 0.66f)
            lineTo(width * 0.64f, height * 0.50f)
            close()
        }
        canvas.drawPath(play, white)
    }

    fun bitmap(size: Int = 256): ImageBitmap {
        val bitmap = android.graphics.Bitmap.createBitmap(
            size,
            size,
            android.graphics.Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        draw(canvas, size, size)
        return bitmap.asImageBitmap()
    }
}
