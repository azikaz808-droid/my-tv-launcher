package ru.azik.mytvlauncher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ru.azik.mytvlauncher.data.AppEntry
import ru.azik.mytvlauncher.ui.HomeScreen
import ru.azik.mytvlauncher.ui.theme.MyTvLauncherTheme
import ru.azik.mytvlauncher.web.RemoteServer

class MainActivity : ComponentActivity() {

    private var server: RemoteServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        server = RemoteServer(this).also { it.start() }
        val remoteUrl = if (server?.isRunning == true) {
            "http://${RemoteServer.localIp()}:${RemoteServer.DEFAULT_PORT}"
        } else {
            null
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

    override fun onDestroy() {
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
