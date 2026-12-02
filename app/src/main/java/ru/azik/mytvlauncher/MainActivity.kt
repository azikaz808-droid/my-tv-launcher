package ru.azik.mytvlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ru.azik.mytvlauncher.touch.TouchBridgeSettings
import ru.azik.mytvlauncher.ui.HomeScreen
import ru.azik.mytvlauncher.ui.theme.MyTvLauncherTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            MyTvLauncherTheme {
                HomeScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Курсор нужен только внутри VAR.TV. Вернувшись на рабочий стол, выключаем его,
        // иначе он перехватывал бы D-pad в лаунчере.
        TouchBridgeSettings.setCursorEnabled(this, false)
    }
}
