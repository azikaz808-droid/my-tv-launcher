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
import android.os.Handler
import ru.azik.mytvlauncher.data.DeviceProfile
import android.os.SystemClock
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.speech.RecognizerIntent
// AssistantActivity больше не поднимаем: кнопку пульта отдаём системному ассистенту.
import ru.azik.mytvlauncher.MainActivity
import ru.azik.mytvlauncher.data.YouTubeFeedScanner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Служба доступности для Web Remote: рисует «курсор» поверх экрана и делает
 * тапы/свайпы через dispatchGesture (это разрешено без root).
 *
 * Все операции с окном и жестами выполняются в главном потоке: сервер пульта
 * обрабатывает HTTP-запросы в отдельных потоках, а WindowManager и
 * AccessibilityService требуют UI-thread. Именно из-за этого раньше курсор
 * не двигался, а тапы молча «проглатывались».
 */
class RemoteInputService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var pointer: PointerView? = null
    private var params: WindowManager.LayoutParams? = null
    private var cursorX = 0f
    private var cursorY = 0f
    private var screenW = 1920f
    private var screenH = 1080f
    private var attached = false
    private var lastEventLogAt = 0L
    private var lastHomeStealAt = 0L
    private var lastWindowPackage: String? = null
    private var lastWindowAt = 0L
    private var lastReclaimAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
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
            lastError = ""
            ready = true
            // Фильтр клавиш: физическая кнопка пульта (Google/поиск) приходит сюда
            // раньше системного ассистента и приложений.
            serviceInfo = serviceInfo?.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
                        AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                // Ловим и перерисовку контента: лента NoDpiTube живёт в WebView.
                eventTypes = eventTypes or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            }
            attachPointer()
            runCatching { ru.azik.mytvlauncher.keepalive.KeepAliveService.start(this) }
            Log.i(TAG, "connected ${screenW.toInt()}x${screenH.toInt()}")
        } catch (t: Throwable) {
            lastError = "connect: ${t.javaClass.simpleName}: ${t.message}"
            Log.e(TAG, "onServiceConnected failed", t)
        }
    }

    override fun onDestroy() {
        instance = null
        ready = false
        runCatching { pointer?.let { windowManager?.removeView(it) } }
        pointer = null
        params = null
        attached = false
        super.onDestroy()
    }

    /** Выполнить блок в главном потоке и (опционально) дождаться результата. */
    private fun <T> onMain(wait: Boolean = false, block: () -> T): T? {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        var result: T? = null
        val latch = CountDownLatch(1)
        main.post {
            runCatching { result = block() }
                .onFailure { lastError = "main: ${it.javaClass.simpleName}: ${it.message}" }
            latch.countDown()
        }
        if (wait) latch.await(1500, TimeUnit.MILLISECONDS)
        return result
    }

    private fun attachPointer() {
        if (attached || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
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
        view.visibility = View.GONE
        runCatching {
            windowManager?.addView(view, layout)
            pointer = view
            params = layout
            attached = true
        }.onFailure {
            lastError = "addView: ${it.javaClass.simpleName}: ${it.message}"
            Log.e(TAG, "addView failed", it)
        }
    }

    /** Движение курсора на dx/dy «шагов» (обычно по одному нажатию). */
    fun move(dx: Int, dy: Int) {
        onMain(wait = true) {
            attachPointer()
            val step = 46f
            cursorX = (cursorX + dx * step).coerceIn(0f, screenW)
            cursorY = (cursorY + dy * step).coerceIn(0f, screenH)
            pointer?.visibility = View.VISIBLE
            updatePosition()
        }
    }

    private fun updatePosition() {
        val layout = params ?: return
        val half = layout.width / 2f
        layout.x = (cursorX - half).toInt()
        layout.y = (cursorY - half).toInt()
        runCatching { windowManager?.updateViewLayout(pointer, layout) }
            .onFailure {
                lastError = "update: ${it.javaClass.simpleName}: ${it.message}"
                attached = false
                pointer = null
                params = null
            }
        pointer?.invalidate()
    }

    /** Нажатие в точку, где стоит курсор. */
    fun tapCenter(): Boolean = tapAt(cursorX, cursorY)

    fun tapAt(x: Float, y: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            lastError = "API < 24"
            return false
        }
        return onMain(wait = true) {
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + 1f, y + 1f)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 70))
                .build()
            if (clickNodeAt(x, y)) {
                lastTapMethod = "node"
                gestures.set(gestures.get() + 1)
                true
            } else {
                val delivered = runCatching { dispatchGesture(gesture, null, null) }
                    .onFailure {
                        lastError = "dispatch: ${it.javaClass.simpleName}: ${it.message}"
                    }
                    .getOrDefault(false)
                lastTapMethod = "gesture"
                gestures.set(gestures.get() + 1)
                if (!delivered) lastError = lastError.ifEmpty { "dispatchGesture=false" }
                delivered
            }
        } ?: false
    }

    /** Свайп от курсора — листание в списках. */
    fun swipe(dx: Int, dy: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        return onMain(wait = true) {
            // Сначала пробуем «прокрутить» узел доступности: на этом ROM
            // синтетические жесты игнорируются, а ACTION_SCROLL работает.
            val forward = (dx + dy) < 0
            if (scrollNodeAt(cursorX, cursorY, forward)) {
                lastTapMethod = "scroll"
                // Инерция: ещё 4 прокрутки с задержкой ~130 мс (как сенсорный флинг).
                for (step in 1 until 5) {
                    main.postDelayed({ scrollNodeAt(cursorX, cursorY, forward) }, 130L * step)
                }
                return@onMain true
            }
            val step = 240f
            val toX = (cursorX + dx * step).coerceIn(0f, screenW)
            val toY = (cursorY + dy * step).coerceIn(0f, screenH)
            val path = Path().apply {
                moveTo(cursorX, cursorY)
                lineTo(toX, toY)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 280))
                .build()
            val delivered = runCatching { dispatchGesture(gesture, null, null) }
                .onFailure {
                    lastError = "swipe: ${it.javaClass.simpleName}: ${it.message}"
                }
                .getOrDefault(false)
            if (!delivered) lastError = lastError.ifEmpty { "swipe=false" }
            delivered
        } ?: false
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    /** Прокрутка scrollable-узла под точкой (fallback для dispatchGesture). */
    private fun scrollNodeAt(x: Float, y: Float, forward: Boolean): Boolean {
        val root0 = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val nodes = ArrayList<AccessibilityNodeInfo>(64)
        collect(root0, nodes, 0)
        var fallback: AccessibilityNodeInfo? = null
        for (node in nodes) {
            if (!node.isScrollable) continue
            val r = android.graphics.Rect()
            node.getBoundsInScreen(r)
            if (fallback == null) fallback = node
            if (!r.contains(x.toInt(), y.toInt())) continue
            val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                         else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (runCatching { node.performAction(action) }.getOrDefault(false)) return true
        }
        val node = fallback ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                     else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return runCatching { node.performAction(action) }.getOrDefault(false)
    }

    /** Клик по accessibility-узлу под точкой: работает там, где ROM игнорирует dispatchGesture. */
    private fun clickNodeAt(x: Float, y: Float): Boolean {
        val root0 = runCatching { rootInActiveWindow }.getOrNull()
        if (root0 == null) {
            lastError = "root=null at=(${x.toInt()},${y.toInt()})"
            return false
        }
        val nodes = ArrayList<AccessibilityNodeInfo>(64)
        collect(root0, nodes, 0)
        val px = x.toInt()
        val py = y.toInt()
        var clickable = 0
        var inBounds = 0
        var closest: AccessibilityNodeInfo? = null
        for (node in nodes) {
            if (!node.isClickable) continue
            clickable++
            val r = android.graphics.Rect()
            node.getBoundsInScreen(r)
            if (!r.contains(px, py)) continue
            inBounds++
            if (closest == null) closest = node
            val ok = runCatching { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
                .getOrDefault(false)
            if (ok) return true
        }
        lastError = "root=ok nodes=${nodes.size} clickable=$clickable inBounds=$inBounds"
        val target = closest ?: return false
        runCatching { target.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) }
        runCatching { target.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        return false
    }

    private fun collect(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 40 || out.size > 4000) return
        out.add(node)
        for (i in 0 until node.childCount) {
            collect(node.getChild(i), out, depth + 1)
        }
    }

    private fun diagText(): String = buildString {
        append("{")
        append("\"ready\":").append(ready)
        append(",\"attached\":").append(attached)
        append(",\"cursor\":[").append(cursorX.toInt()).append(",").append(cursorY.toInt()).append("]")
        append(",\"gestures\":").append(gestures.get())
        append(",\"method\":\"").append(lastTapMethod).append("\"")
        append(",\"error\":\"").append(lastError.replace("\"", "'")).append("\"")
        append("}")
    }

    /**
     * Фильтр физических клавиш. Все коды пишем в logcat с тегом KeyCapture: по логу
     * легко найти нестандартный код пульта.
     *
     * Голосовые клавиши НЕ перехватываем: на этой прошивке входной тракт в режиме
     * кнопки пульта отдаёт нули (проверено 2.6.23–2.6.30, включая собственный
     * AudioRecord и клиента MIC), поэтому кнопку микрофона отдаём системному
     * ассистенту (Google/katniss), а свой поиск работает с экранной кнопки.
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Инжектированные события (input keyevent от нашего же voice_button.sh)
        // имеют deviceId < 0. Их нельзя перехватывать: иначе получим вечный цикл
        // «кнопка → инъекция → снова кнопка».
        if (event.deviceId < 0) {
            Log.d(TAG_KEY, "injected key ${event.keyCode} — pass through")
            return super.onKeyEvent(event)
        }
        // HOME перехватываем: на Google TV система назначает своим лаунчером launcherx и не даёт
        // сменить его ни role, ни set-home-activity. Возвращаем на экран наш лаунчер сами.
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_HOME) {
            val ok = bringLauncherToFront()
            Log.i(TAG_KEY, "HOME intercepted, launcher=$ok")
            if (ok) return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            Log.d(
                TAG_KEY,
                "KeyCode: ${event.keyCode} scan=${event.scanCode} device=${event.deviceId} repeat=${event.repeatCount}",
            )
            if (event.keyCode in VOICE_KEYS) {
                // 3.31: на Android 11 наш SpeechRecognizer глухой, а системный Google по этой же
                // кнопке слышит отлично — отдаём кнопку katniss. На Android 12+ открываем свой оверлей.
                Log.i(TAG_KEY, "voice key ${event.keyCode} → intercept (sdk=${Build.VERSION.SDK_INT})")
                if (Build.VERSION.SDK_INT <= 30) {
                    // Tanix/Android 11: системный Google по этой кнопке слышит отлично (проверено
                    // пользователем), а наш SpeechRecognizer — нет. Не съедаем событие.
                    Log.i(TAG_KEY, "voice key ${event.keyCode}: Tanix → system assistant (pass through)")
                } else {
                    if (openVoiceOverlay()) return true
                    Log.w(TAG_KEY, "voice key ${event.keyCode}: overlay failed, pass to system")
                }
            }
        }
        return super.onKeyEvent(event)
    }


    /**
     * Android 11: отдаём голосовую кнопку системному ассистенту (katniss) — он слышит микрофон пульта.
     * Явный пакет, чтобы интент не поймал наш же AssistantActivity.
     */
    /** Android 12+: открываем наш оверлей — там распознавание получает микрофон нормально. */
    private fun openVoiceOverlay(): Boolean = try {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_VOICE_ASSIST, true)
                .putExtra(MainActivity.EXTRA_VOICE_SOURCE, MainActivity.SOURCE_REMOTE_BUTTON),
        )
        Log.i(TAG_KEY, "voice overlay opened")
        true
    } catch (e: Exception) {
        Log.w(TAG_KEY, "voice overlay failed: ${e.message}")
        false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString() ?: return
        // Стоковый лаунчер вылез на передний план (нажат Home/перезагрузка) — сразу возвращаем наш.
        // На китайских приставках перехват можно отключить тумблером в настройках.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastWindowPackage = packageName
            lastWindowAt = SystemClock.elapsedRealtime()
        }
        if (packageName in STEAL_PACKAGES && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (aggressiveHomeEnabled()) {
                if (DeviceProfile.isGoogleTv(this)) {
                    // 3.36: на Google TV launcherx всплывает с анимацией — возвращаем наш через 0.4 с,
                    // чтобы стоковый экран не успевал «прочитаться» пользователем.
                    main.postDelayed({ bringLauncherToFront() }, 400)
                } else {
                    bringLauncherToFront()
                }
            }
            return
        }
        if (packageName != YouTubeFeedScanner.PACKAGE) return
        // Диагностика ленты: раз в 5 с пишем, что событие вообще дошло до службы.
        val now = System.currentTimeMillis()
        if (now - lastEventLogAt > 5_000) {
            lastEventLogAt = now
            android.util.Log.d(
                "YouTubeFeed",
                "event type=${event.eventType} cls=${event.className} root=${rootInActiveWindow != null}",
            )
        }
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                YouTubeFeedScanner.noteWindow(event.className?.toString())
                // Если пользователь только что выбрал ролик в виджете — ищем его карточку
                // на открытом экране поиска и жмём; NoDpiTube включит видео сам.
                YouTubeFeedScanner.tryClickPending(this)
                YouTubeFeedScanner.capture(this)
            }
        }
    }

    /** Возвращает наш лаунчер на передний план; false — нечего/нельзя (cooldown, экран выключен, уже мы). */
    /**
     * 3.36: вызов из KeepAliveService (Google TV). Если впереди стоковый launcherx —
     * мягко возвращаем наш экран, но не чаще раза в 30 секунд.
     */
    fun reclaimHomeIfNeeded(includeSettings: Boolean = false): Boolean {
        if (!DeviceProfile.isGoogleTv(this)) return false
        val pkg = lastWindowPackage ?: return false
        val allowed = pkg in STEAL_PACKAGES || (includeSettings && pkg == "com.android.tv.settings")
        if (!allowed) return false
        if (SystemClock.elapsedRealtime() - lastWindowAt > 60_000) return false
        val now = SystemClock.elapsedRealtime()
        if (now - lastReclaimAt < 30_000) return false
        lastReclaimAt = now
        return bringLauncherToFront()
    }

    private fun bringLauncherToFront(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHomeStealAt < 1_200) return false
        val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        if (pm != null && !pm.isInteractive) return false
        if (rootInActiveWindow?.packageName?.toString() == packageName) return false
        lastHomeStealAt = now
        return runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                },
            )
            true
        }.getOrElse {
            Log.w(TAG_KEY, "start launcher failed: ${it.message} — пробую GLOBAL_ACTION_HOME")
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    /** Тумблер «Агрессивный перехват Home» в настройках лаунчера (launcher_ui/aggressive_home). */
    private fun aggressiveHomeEnabled(): Boolean = runCatching {
        getSharedPreferences("launcher_ui", Context.MODE_PRIVATE)
            .getBoolean("aggressive_home", true)
    }.getOrDefault(true)

    override fun onInterrupt() = Unit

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
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f - 4f
            canvas.drawCircle(cx, cy, r, shadow)
            canvas.drawCircle(cx, cy, r, ring)
            canvas.drawCircle(cx, cy, r * 0.22f, dot)
            canvas.drawLine(cx - r * 0.42f, cy, cx + r * 0.42f, cy, cross)
            canvas.drawLine(cx, cy - r * 0.42f, cx, cy + r * 0.42f, cross)
        }
    }

    companion object {
        private const val TAG = "RemoteInputService"

        /** Пакеты стоковых лаунчеров Google TV: как только один из них вышел вперёд — возвращаем наш. */
        private val STEAL_PACKAGES = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.tungsten.setupwraith",
        )
        private const val TAG_KEY = "KeyCapture"
        private const val ASSISTANT_PACKAGE = "com.google.android.katniss"

        /** Коды «голосовой» кнопки: SEARCH 84, ASSIST 219, VOICE_ASSIST 231, HEADSETHOOK 79. */
        private val VOICE_KEYS = setOf(
            KeyEvent.KEYCODE_SEARCH,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_VOICE_ASSIST,
            KeyEvent.KEYCODE_HEADSETHOOK,
        )

        @Volatile
        var instance: RemoteInputService? = null

        @Volatile
        var ready: Boolean = false

        @Volatile
        var lastError: String = ""

        @Volatile
        var lastTapMethod: String = ""

        private val gestures = AtomicInteger(0)

        fun diag(): String = instance?.diagText() ?: "{\"ready\":false}"
    }
}
