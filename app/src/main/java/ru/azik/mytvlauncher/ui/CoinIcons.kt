package ru.azik.mytvlauncher.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Официальные логотипы из npm-пакета cryptocurrency-icons (SVG-пути вшиты в код).
 * Ничего не грузится из сети: рендер одинаков в оффлайне и при смене CDN.
 */
object CoinIcons {
    private const val CIRCLE = "M16,16m-16,0a16,16 0,1 1,32 0a16,16 0,1 1,-32 0"

    private val cache = HashMap<String, ImageVector>()

    fun vector(symbol: String): ImageVector? = cache.getOrPut(symbol) { build(symbol) ?: return null }

    private fun build(symbol: String): ImageVector? {
        val spec = when (symbol) {
            "BTC" -> Spec(
                0xFFF7931A, listOf(
                    Path("M23.189 14.02c.314-2.096-1.283-3.223-3.465-3.975l.708-2.84-1.728-.43-.69 2.765c-.454-.114-.92-.22-1.385-.326l.695-2.783L15.596 6l-.708 2.839c-.376-.086-.746-.17-1.104-.26l.002-.009-2.384-.595-.46 1.846s1.283.294 1.256.312c.7.175.826.638.805 1.006l-.806 3.235c.048.012.11.03.18.057l-.183-.045-1.13 4.532c-.086.212-.303.531-.793.41.018.025-1.256-.313-1.256-.313l-.858 1.978 2.25.561c.418.105.828.215 1.231.318l-.715 2.872 1.727.43.708-2.84c.472.127.93.245 1.378.357l-.706 2.828 1.728.43.715-2.866c2.948.558 5.164.333 6.097-2.333.752-2.146-.037-3.385-1.588-4.192 1.13-.26 1.98-1.003 2.207-2.538zm-3.95 5.538c-.533 2.147-4.148.986-5.32.695l.95-3.805c1.172.293 4.929.872 4.37 3.11zm.535-5.569c-.487 1.953-3.495.96-4.47.717l.86-3.45c.975.243 4.118.696 3.61 2.733z")
                )
            )
            "ETH" -> Spec(
                0xFF627EEA, listOf(
                    Path("M16.498 4v8.87l7.497 3.35z", 0.602f),
                    Path("M16.498 4L9 16.22l7.498-3.35z"),
                    Path("M16.498 21.968v6.027L24 17.616z", 0.602f),
                    Path("M16.498 27.995v-6.028L9 17.616z"),
                    Path("M16.498 20.573l7.497-4.353-7.497-3.348z", 0.2f),
                    Path("M9 16.22l7.498 4.353v-7.701z", 0.602f),
                )
            )
            "VET" -> Spec(
                0xFF15BDFF, listOf(
                    Path("M14.738 24.734L7.04 9.046a.38.38 0 01.34-.546h2.668c.143 0 .277.08.34.206l5.622 11.381c.5 1.02 1.951 1.02 2.452 0l5.604-11.372a.382.382 0 01.34-.206h.332c.197 0 .322.206.233.376l-7.78 15.85c-.501 1.02-1.951 1.02-2.453 0z")
                )
            )
            "DOGE" -> Spec(
                0xFFC3A634, listOf(
                    Path("M13.248 14.61h4.314v2.286h-4.314v4.818h2.721c1.077 0 1.958-.145 2.644-.437.686-.291 1.224-.694 1.615-1.21a4.4 4.4 0 00.796-1.815 11.4 11.4 0 00.21-2.252 11.4 11.4 0 00-.21-2.252 4.396 4.396 0 00-.796-1.815c-.391-.516-.93-.919-1.615-1.21-.686-.292-1.567-.437-2.644-.437h-2.721v4.325zm-2.766 2.286H9v-2.285h1.482V8h6.549c1.21 0 2.257.21 3.142.627.885.419 1.607.99 2.168 1.715.56.724.977 1.572 1.25 2.543.273.971.409 2.01.409 3.115a11.47 11.47 0 01-.41 3.115c-.272.97-.689 1.819-1.25 2.543-.56.725-1.282 1.296-2.167 1.715-.885.418-1.933.627-3.142.627h-6.549v-7.104z")
                )
            )
            "XMR" -> Spec(
                0xFFFF6600, listOf(
                    Path("M15.97 5.235c5.985 0 10.825 4.84 10.825 10.824a11.07 11.07 0 01-.558 3.432h-3.226v-9.094l-7.04 7.04-7.04-7.04v9.094H5.704a11.07 11.07 0 01-.557-3.432c0-5.984 4.84-10.824 10.824-10.824zM14.358 19.02L16 20.635l1.613-1.614 3.051-3.08v5.72h4.547a10.806 10.806 0 01-9.24 5.192c-3.902 0-7.334-2.082-9.24-5.192h4.546v-5.72l3.08 3.08z")
                )
            )
            "VTHO" -> Spec(
                0xFF5C4EE5, listOf(
                    Path("M18.6 4L7.4 18.2h5.5L12.7 28 24 13.8h-5.6z")
                )
            )
            "USDT" -> Spec(
                0xFF26A17B, listOf(
                    Path("M17.922 17.383v-.002c-.11.008-.677.042-1.942.042-1.01 0-1.721-.03-1.971-.042v.003c-3.888-.171-6.79-.848-6.79-1.658 0-.809 2.902-1.486 6.79-1.66v2.644c.254.018.982.061 1.988.061 1.207 0 1.812-.05 1.925-.06v-2.643c3.88.173 6.775.85 6.775 1.658 0 .81-2.895 1.485-6.775 1.657m0-3.59v-2.366h5.414V7.819H8.595v3.608h5.414v2.365c-4.4.202-7.709 1.074-7.709 2.118 0 1.044 3.309 1.915 7.709 2.118v7.582h3.913v-7.584c4.393-.202 7.694-1.073 7.694-2.116 0-1.043-3.301-1.914-7.694-2.117")
                )
            )
            else -> null
        } ?: return null
        val builder = ImageVector.Builder(
            name = "coin-$symbol",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 32f,
            viewportHeight = 32f,
        )
        builder.addPath(
            pathData = PathParser().parsePathString(CIRCLE).toNodes(),
            fill = SolidColor(Color(spec.background)),
        )
        spec.paths.forEach { p ->
            builder.addPath(
                pathData = PathParser().parsePathString(p.data).toNodes(),
                fill = SolidColor(Color.White),
                fillAlpha = p.alpha,
            )
        }
        return builder.build()
    }

    private data class Path(val data: String, val alpha: Float = 1f)
    private data class Spec(val background: Long, val paths: List<Path>)
}

/** PNG-иконки для ETHFI/ENA/VTHO: CoinGecko image.large, кэш на диск, оффлайн-повтор из кэша. */
object RemoteCoinIcons {
    private val memory = HashMap<String, ImageBitmap>()

    suspend fun load(context: Context, symbol: String, url: String): ImageBitmap? =
        withContext(Dispatchers.IO) {
            memory[symbol]?.let { return@withContext it }
            val dir = File(context.filesDir, "coin-icons").apply { mkdirs() }
            val file = File(dir, "$symbol.png")
            if (file.exists()) {
                decode(file)?.let { bitmap ->
                    memory[symbol] = bitmap
                    return@withContext bitmap
                }
            }
            val bytes = runCatching { download(url) }.getOrNull() ?: return@withContext null
            // Ключ кэша может содержать «/», поэтому запись не должна ронять приложение.
            runCatching { file.writeBytes(bytes) }.onFailure { return@withContext null }
            decode(file)?.also { memory[symbol] = it }
        }

    private fun decode(file: File): ImageBitmap? = runCatching {
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    }.getOrNull()

    private fun download(url: String): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "MyTvLauncher/2.4")
        }
        try {
            if (connection.responseCode != 200) error("HTTP ${connection.responseCode}")
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}
