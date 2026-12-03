package ru.azik.mytvlauncher.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Служба доступности для Web Remote: рисует «курсор» поверх экрана и делает
 * тапы/свайпы через dispatchGesture (это разрешено без root).
 *
 * Нужна потому, что `input keyevent` из приложения работает только в своём окне:
 * чтобы нажимать кнопки в чужих приложениях, мы эмулируем касание по координатам.
 */
class RemoteInputService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var pointer: PointerView? = null
    private var params: WindowManager.LayoutParams? = null
    private var cursorX = 0f
    private var cursorY = 0f
    private var screenW = 1920f
    private var screenH = 1080f

    override fun onServiceConnected() {
        super.onServiceConnected()
        val metrics = DisplayMetrics()
        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
        screenW = metrics.widthPixels.toFloat()
        screenH = metrics.heightPixels.toFloat()
        cursorX = screenW / 2f
        cursorY = screenH / 2f
        windowManager = manager
        instance = this
        attachPointer()
        move(0, 0)
    }

    private fun attachPointer() {
        if (pointer != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val size = (44 * resources.displayMetrics.density).toInt()
        val view = PointerView(this)
        val layout = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching {
            windowManager?.addView(view, layout)
            pointer = view
            params = layout
        }
    }

    /** Движение курсора на dx/dy «шагов» (обычно по одному нажатию). */
    fun move(dx: Int, dy: Int) {
        attachPointer()
        val step = 46f
        cursorX = (cursorX + dx * step).coerceIn(0f, screenW)
        cursorY = (cursorY + dy * step).coerceIn(0f, screenH)
        pointer?.visibility = View.VISIBLE
        updatePosition()
    }

    private fun updatePosition() {
        val layout = params ?: return
        val half = layout.width / 2f
        layout.x = (cursorX - half).toInt()
        layout.y = (cursorY - half).toInt()
        runCatching { windowManager?.updateViewLayout(pointer, layout) }
        pointer?.invalidate()
    }

    /** Нажатие в точку, где стоит курсор. */
    fun tapCenter(): Boolean = tapAt(cursorX, cursorY)

    fun tapAt(x: Float, y: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return runCatching { dispatchGesture(gesture, null, null) }.isSuccess
    }

    /** Свайп от курсора — листание в списках. */
    fun swipe(dx: Int, dy: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val step = 240f
        val toX = (cursorX + dx * step).coerceIn(0f, screenW)
        val toY = (cursorY + dy * step).coerceIn(0f, screenH)
        val path = Path().apply {
            moveTo(cursorX, cursorY)
            lineTo(toX, toY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
            .build()
        return runCatching { dispatchGesture(gesture, null, null) }.isSuccess
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        runCatching { windowManager?.removeView(pointer) }
        pointer = null
        super.onDestroy()
    }

    private inner class PointerView(context: Context) : View(context) {
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 2.2f
            color = Color.WHITE
        }
        private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 5.5f
            color = Color.argb(160, 0, 0, 0)
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 2f
            color = Color.argb(200, 255, 255, 255)
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(cx, cy) - shadow.strokeWidth / 2f - 2f
            canvas.drawCircle(cx, cy, radius, shadow)
            canvas.drawCircle(cx, cy, radius, ring)
            canvas.drawCircle(cx, cy, resources.displayMetrics.density * 2.2f, dot)
            val tick = resources.displayMetrics.density * 5f
            canvas.drawLine(cx - radius - tick, cy, cx - radius + tick, cy, cross)
            canvas.drawLine(cx + radius - tick, cy, cx + radius + tick, cy, cross)
            canvas.drawLine(cx, cy - radius - tick, cx, cy - radius + tick, cross)
            canvas.drawLine(cx, cy + radius - tick, cx, cy + radius + tick, cross)
        }
    }

    companion object {
        @Volatile
        var instance: RemoteInputService? = null
            private set
    }
}
