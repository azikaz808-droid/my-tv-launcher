package ru.azik.mytvlauncher

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Встроенная читалка новости: на Google Streamer нет браузера (ACTION_VIEW
 * уходит в системную заглушку BrowserStub), поэтому статьи открываем в WebView
 * внутри лаунчера. Закрыть — кнопкой «Назад».
 */
class ArticleActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val source = intent.getStringExtra(EXTRA_SOURCE).orEmpty()
        setContent {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1017)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = source.ifBlank { "Новость" },
                        color = Color(0xFF4D9EFF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = title,
                        color = Color(0xFFE6EDF7),
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Назад — закрыть",
                        color = Color(0xFF8FA3BD),
                        fontSize = 14.sp,
                    )
                }
                if (url.isBlank()) {
                    Text(
                        "Не удалось открыть статью",
                        color = Color(0xFFE6EDF7),
                        modifier = Modifier.padding(28.dp),
                    )
                } else {
                    ArticleWeb(url, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun ArticleWeb(url: String, modifier: Modifier) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    // Тёмная тема там, где WebView её умеет (Android 29+).
                    runCatching {
                        @Suppress("DEPRECATION")
                        settings.forceDark = android.webkit.WebSettings.FORCE_DARK_ON
                    }
                    webViewClient = WebViewClient()
                    isFocusable = true
                    loadUrl(url)
                }
            },
            modifier = modifier,
        )
    }

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_SOURCE = "source"
    }
}
