package ru.azik.mytvlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FB2FF),
    onPrimary = Color(0xFF04101F),
    background = Color(0xFF040A14),
    onBackground = Color(0xFFE8F1FF),
    surface = Color(0xFF0B172C),
    onSurface = Color(0xFFE8F1FF)
)

@Composable
fun MyTvLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
