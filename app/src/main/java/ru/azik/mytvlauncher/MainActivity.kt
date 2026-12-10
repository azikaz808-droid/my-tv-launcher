package ru.azik.mytvlauncher

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.data.ShellActions
import ru.azik.mytvlauncher.data.VoiceButtonScript
import ru.azik.mytvlauncher.remote.RemoteInputService
import ru.azik.mytvlauncher.ui.HomeScreen
import ru.azik.mytvlauncher.ui.theme.MyTvLauncherTheme
import ru.azik.mytvlauncher.voice.SearchDispatcher
import ru.azik.mytvlauncher.voice.SearchTarget
import ru.azik.mytvlauncher.web.RemoteServer

class MainActivity : ComponentActivity() {

    private var server: RemoteServer? = null
    private var contentStarted = false
    private var pendingStart: (() -> Unit)? = null

    /**
     * Сигнал «нажата кнопка микрофона/поиска на пульте».
     * Меняется из dispatchKeyEvent, HomeScreen подхватывает его через LaunchedEffect
     * и открывает наш оверлей «Слушаю…» вместо системного Google-ассистента.
     */
    private var voiceTrigger by mutableIntStateOf(0)

    /**
     * true — голос запущен физической кнопкой пульта (через AssistantActivity).
     * На этот путь нужна более длинная пауза: аудио-тракт переключается на микрофон
     * пульта не мгновенно (баг 2.6.14 — первый раз «не слышит»).
     */
    private var voiceFromRemote by mutableStateOf(false)

    /** Задержка перед стартом распознавания для «нажатой кнопки» (мс). */
    private var voiceSettleMs by mutableIntStateOf(400)
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val watchdog = object : Runnable {
        override fun run() {
            server?.ensureRunning()
            watchdogHandler.postDelayed(this, 15_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(EXTRA_VOICE_ASSIST, false) == true) {
            if (intent.getStringExtra(EXTRA_VOICE_SOURCE) == SOURCE_REMOTE_BUTTON) {
                voiceFromRemote = true
                voiceSettleMs = 900
            }
            voiceTrigger = 1
        }
        ensureAccessibilityService()
        ru.azik.mytvlauncher.keepalive.KeepAliveService.start(this)
        android.util.Log.i(
            "HomeRole",
            "isHome=${ru.azik.mytvlauncher.data.HomeRole.isHome(this)} a11y=${RemoteInputService.instance != null}",
        )
        // Скрипт-обёртка для эмуляции «Голоса» должна лежать в filesDir до первого нажатия.
        VoiceButtonScript.ensure(this)

        // Чтение локальных подборок Android TV (Watch Next) от Seena/Alpac:
        // без READ_TV_LISTINGS TvProvider не отдаёт постеры и intent-ссылки.
        if (android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission("android.permission.READ_TV_LISTINGS") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"), 41)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // Картинка от края до края: без системных полос, без «рамки» окна и без
        // подложки, которая просвечивает по периметру на некоторых прошивках.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.setStatusBarColor(android.graphics.Color.TRANSPARENT)
            window.setNavigationBarColor(android.graphics.Color.TRANSPARENT)
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        // Ноль отступов по краям: никакой подложки окна, cutout и панель навигации
        // не должны оставлять полос — картинка рисуется от пикселя до пикселя.
        window.decorView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.decorView.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(0, 0, 0, 0)
            insets
        }
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        server = RemoteServer(
            context = this,
            onTap = { x, y -> RemoteInputService.instance?.tapAt(x, y) == true },
            onTapCenter = { RemoteInputService.instance?.tapCenter() == true },
            onCursor = { dx, dy -> RemoteInputService.instance?.move(dx, dy) },
            onSwipe = { dx, dy -> RemoteInputService.instance?.swipe(dx, dy) == true },
            onBack = { RemoteInputService.instance?.back() == true },
            onVoice = { query, target -> dispatchVoice(query, target) },
            onDiag = { RemoteInputService.diag() },
        ).also { it.start() }
        // Ссылку показываем сразу: сервер стартует и готов принимать запросы,
        // а localIp() доступен и без ожидания флага isRunning.
        val remoteUrl = RemoteServer.localIp()?.let { ip ->
            "http://$ip:${RemoteServer.DEFAULT_PORT}"
        }

        // Лёгкий чёрный экран-заглушка рисуется в первом кадре: окно получает фокус сразу,
        // и тяжёлая инициализация HomeScreen (пакеты, кэши) не вызывает ANR при холодном старте.
        setContentView(android.view.View(this).apply { setBackgroundColor(android.graphics.Color.BLACK) })
        // ANR при холодном старте после загрузки Google TV: первый кадр Compose (сотни painterResource,
        // ChannelsWidget/MediaCard) держал main >5 c, и окно не успевало обработать FocusEvent.
        // Теперь заглушка рисуется сразу, а тяжёлая композиция стартует по фокусу окна (или через 1,5 с).
        val startContent = {
            if (!contentStarted) {
                contentStarted = true
            setContent {
                MyTvLauncherTheme {
                    HomeScreen(
                        remoteUrl = remoteUrl,
                        onOpenApp = { entry -> openApp(entry) },
                        onLaunchIntent = { intent ->
                            runCatching { startActivity(intent) }
                                .onFailure { toast("Не удалось запустить") }
                        },
                        onToast = { message -> toast(message) },
                        onOpenWifi = { openWifiSettings() },
                        voiceTrigger = voiceTrigger,
                        voiceFromRemote = voiceFromRemote,
                    voiceSettleMs = voiceSettleMs,
                    )
                }
            }
            }
        }
        pendingStart = startContent
        window.decorView.postDelayed({ pendingStart?.invoke() }, 1500)
    }

    /**
     * ACTION_ASSIST приходит от AssistantActivity (роль ASSISTANT): открываем
     * тот же оверлей, что и кнопка микрофона.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_VOICE_ASSIST, false)) {
            if (intent.getStringExtra(EXTRA_VOICE_SOURCE) == SOURCE_REMOTE_BUTTON) {
                voiceFromRemote = true
                voiceSettleMs = 900
            }
            voiceTrigger++
        }
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // Диагностика: какой код присылает физическая кнопка на этом пульте.
        // Видно в `adb logcat -s KeyDiag`.
        android.util.Log.i(
            "KeyDiag",
            "key=${event.keyCode} scan=${event.scanCode} device=${event.deviceId} action=${event.action}",
        )
        val code = event.keyCode
        val voiceKey = code == android.view.KeyEvent.KEYCODE_SEARCH ||
            code == android.view.KeyEvent.KEYCODE_ASSIST ||
            code == android.view.KeyEvent.KEYCODE_VOICE_ASSIST ||
            code == android.view.KeyEvent.KEYCODE_HEADSETHOOK
        if (voiceKey) {
            when (event.action) {
                android.view.KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        // Инжектированное нажатие (deviceId < 0) — это наш
                        // voice_button.sh: идём путём экранной кнопки, без
                        // «пультовой» задержки и режима связи.
                        voiceFromRemote = true // и инъекция, и реальная кнопка: держим микрофон открытым
            // Инжекция (deviceId=-1) и настоящая кнопка пульта: аудио-тракт
            // переключается не мгновенно, даём системе 900 мс.
            voiceSettleMs = 900
                        android.util.Log.i("KeyDiag", "voice source remote=$voiceFromRemote")
                        voiceTrigger++
                    }
                }
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) pendingStart?.invoke()
        if (!hasFocus) return
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.decorView.setPadding(0, 0, 0, 0)
    }

    override fun onStart() {
        super.onStart()
        server?.ensureRunning()
        watchdogHandler.removeCallbacks(watchdog)
        watchdogHandler.postDelayed(watchdog, 15_000)
    }

    override fun onStop() {
        watchdogHandler.removeCallbacks(watchdog)
        super.onStop()
    }

    override fun onDestroy() {
        watchdogHandler.removeCallbacks(watchdog)
        server?.stop()
        server = null
        super.onDestroy()
    }

    private fun openApp(entry: AppEntry) {
        val intent = entry.launchIntent
        if (intent == null || !entry.installed) {
            toast("${entry.title} не установлено")
            return
        }
        runCatching { startActivity(intent) }
            .onFailure { toast("Не удалось открыть ${entry.title}") }
    }

    private fun dispatchVoice(query: String, targetKey: String?): String? {
        val targets = SearchDispatcher.available(this)
        if (targets.isEmpty()) return "Нет приложений для поиска"
        val wanted = when (targetKey?.lowercase()) {
            "seena" -> SearchTarget.SEENA
            "alpac" -> SearchTarget.ALPAC
            else -> SearchTarget.SMARTTUBE
        }
        val target = targets.firstOrNull { it == wanted } ?: targets.first()
        runOnUiThread { SearchDispatcher.dispatch(this, target, query) }
        return null
    }

    private fun openWifiSettings() {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
            .onFailure {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    /**
     * Само-починка службы доступности.
     *
     * Android снимает флажок службы при каждом обновлении APK — и кнопка микрофона
     * на пульте молча перестаёт работать (инцидент 2.6.13). Приставка рутованная,
     * поэтому включаем службу обратно сами, без участия пользователя.
     */
    private fun ensureAccessibilityService() {
        val service = "$packageName/${RemoteInputService::class.java.name}"
        val enabled = runCatching {
            Settings.Secure.getInt(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
        }.getOrDefault(false)
        val current = runCatching {
            Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
        }.getOrDefault("")
        if (enabled && current.contains(service)) return

        // Без root settings put secure недоступен: не плодим висящие su-процессы,
        // а просто фиксируем статус (кнопка в настройках ведёт в спец. возможности).
        if (!ShellActions.hasRoot()) {
            android.util.Log.i("AccessibilityFix", "no root: service=$service enabled=$enabled bound=${current.contains(service)}")
            return
        }

        Thread({
            val putService = ShellActions.runRoot(
                "settings", "put", "secure", "enabled_accessibility_services", service,
            )
            val putEnabled = ShellActions.runRoot(
                "settings", "put", "secure", "accessibility_enabled", "1",
            )
            android.util.Log.i(
                "AccessibilityFix",
                "service=$service wasEnabled=$enabled fixed=${putService && putEnabled}",
            )
        }, "a11y-self-heal").start()
    }

    companion object {
        /** Extra для AssistantActivity: «открой наш голосовой оверлей». */
        const val EXTRA_VOICE_ASSIST = "voice_assist"

        /** Extra-источник запуска: физическая кнопка пульта. */
        const val EXTRA_VOICE_SOURCE = "voice_source"
        const val SOURCE_REMOTE_BUTTON = "remote_button"

        /** Extra «только поднять главный экран»: голос придёт инжектированным нажатием. */
        const val EXTRA_HOME_ONLY = "home_only"
    }
}
