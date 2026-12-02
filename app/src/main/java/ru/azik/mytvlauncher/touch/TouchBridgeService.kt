package ru.azik.mytvlauncher.touch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Виртуальный курсор для тач-приложений (VAR.TV).
 *
 * Служба доступности рисует курсор поверх экрана (TYPE_ACCESSIBILITY_OVERLAY),
 * перехватывает D-pad/OK/Enter и отправляет тап в точку курсора через dispatchGesture().
 * Если курсор выключен, клавиши идут дальше без изменений; Back не перехватывается.
 */
class TouchBridgeService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var cursor: View? = null
    private var params: WindowManager.LayoutParams? = null

    private var cursorX = 0
    private var cursorY = 0

    private val baseStepPx: Int by lazy { (26 * resources.displayMetrics.density).toInt() }

    /** Шаг с учётом выбранной скорости (настройка лаунчера 1× … 3×). */
    private val stepPx: Int
        get() = (baseStepPx * TouchBridgeSettings.cursorSpeed(this))
            .toInt()
            .coerceIn(8, 240)

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        refreshVisibility()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()

        val info = serviceInfo ?: AccessibilityServiceInfo()
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        serviceInfo = info

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createCursor()

        applicationContext.getSharedPreferences(TouchBridgeSettings.PREFS, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!TouchBridgeSettings.isCursorEnabled(this)) return false
        if (event.keyCode !in HANDLED_KEYS) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> move(0, -stepPx)
                KeyEvent.KEYCODE_DPAD_DOWN -> move(0, stepPx)
                KeyEvent.KEYCODE_DPAD_LEFT -> move(-stepPx, 0)
                KeyEvent.KEYCODE_DPAD_RIGHT -> move(stepPx, 0)
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> tap()
            }
        }
        return true
    }

    override fun onDestroy() {
        applicationContext.getSharedPreferences(TouchBridgeSettings.PREFS, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefListener)
        cursor?.let { runCatching { windowManager?.removeView(it) } }
        cursor = null
        params = null
        super.onDestroy()
    }

    /* ------------------------------------------------------------- курсор */

    private fun createCursor() {
        val wm = windowManager ?: return
        if (cursor != null) return

        val density = resources.displayMetrics.density
        val size = (46 * density).toInt()
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        cursorX = screenWidth / 2
        cursorY = screenHeight / 2

        val layoutParams = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cursorX - size / 2
            y = cursorY - size / 2
        }

        val view = CursorView(this)
        try {
            wm.addView(view, layoutParams)
        } catch (e: Exception) {
            return
        }
        cursor = view
        params = layoutParams
        refreshVisibility()
    }

    private fun refreshVisibility() {
        val view = cursor ?: return
        view.visibility = if (TouchBridgeSettings.isCursorEnabled(this)) View.VISIBLE else View.GONE
    }

    private fun move(dx: Int, dy: Int) {
        val wm = windowManager ?: return
        val view = cursor ?: return
        val layoutParams = params ?: return

        val half = layoutParams.width / 2
        cursorX = (cursorX + dx).coerceIn(half, resources.displayMetrics.widthPixels - half)
        cursorY = (cursorY + dy).coerceIn(half, resources.displayMetrics.heightPixels - half)

        layoutParams.x = cursorX - half
        layoutParams.y = cursorY - half
        runCatching { wm.updateViewLayout(view, layoutParams) }
        view.visibility = View.VISIBLE
    }

    private fun tap() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return

        val x = cursorX.toFloat()
        val y = cursorY.toFloat()
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y) // нулевой путь Android иногда игнорирует
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        dispatchGesture(gesture, null, null)
    }

    /* ------------------------------------------------------- отрисовка */

    private class CursorView(context: Context) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(cx, cy) - 8f

            // тёмная обводка, чтобы курсор читался на светлом фоне
            paint.color = Color.argb(150, 0, 0, 0)
            paint.strokeWidth = 7f
            drawCursor(canvas, cx, cy, radius)

            paint.color = Color.WHITE
            paint.strokeWidth = 2.5f
            drawCursor(canvas, cx, cy, radius)

            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawCircle(cx, cy, 3.5f, paint)
            paint.style = Paint.Style.STROKE
        }

        private fun drawCursor(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
            canvas.drawCircle(cx, cy, radius, paint)
            val tick = radius * 0.45f
            canvas.drawLine(cx, cy - radius, cx, cy - radius + tick, paint)
            canvas.drawLine(cx, cy + radius, cx, cy + radius - tick, paint)
            canvas.drawLine(cx - radius, cy, cx - radius + tick, cy, paint)
            canvas.drawLine(cx + radius, cy, cx + radius - tick, cy, paint)
        }
    }

    companion object {
        private val HANDLED_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER
        )
    }
}
