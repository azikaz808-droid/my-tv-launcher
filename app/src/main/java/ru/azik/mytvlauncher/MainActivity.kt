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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.remote.RemoteInputService
import ru.azik.mytvlauncher.ui.HomeScreen
import ru.azik.mytvlauncher.ui.theme.MyTvLauncherTheme
import ru.azik.mytvlauncher.voice.SearchDispatcher
import ru.azik.mytvlauncher.voice.SearchTarget
import ru.azik.mytvlauncher.web.RemoteServer

class MainActivity : ComponentActivity() {

    private var server: RemoteServer? = null
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val watchdog = object : Runnable {
        override fun run() {
            server?.ensureRunning()
            watchdogHandler.postDelayed(this, 15_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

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
                )
            }
        }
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
}
