package ru.azik.mytvlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import ru.azik.mytvlauncher.R

/**
 * Плитка канала «Витрины ТВ».
 *
 * @param name  подпись на плитке
 * @param title значение для extra `channel_title` — с патченной Витриной работает
 *              частичное совпадение в любом регистре, поэтому шлём точное имя канала.
 * @param logoRes локальный PNG с логотипом (скачан с Wikimedia Commons и лежит в
 *                res/drawable-nodpi), чтобы плитка выглядела как настоящий канал.
 */
data class ChannelTile(
    val name: String,
    val title: String,
    val emoji: String,
    val color: Long,
    val logoRes: Int?,
)

object ChannelsProvider {

    private const val VITRINA_PACKAGE = "tv.vitrina.tvclient"
    private const val VITRINA_ACTIVITY = "tv.vitrina.tvclient.MainActivity"

    private const val SMARTTUBE_PACKAGE = "com.youtube.commensal"
    private const val STOCK_YOUTUBE_PACKAGE = "com.google.android.youtube.tv"

    /** Топовые федеральные каналы с реальными логотипами. */
    val tiles: List<ChannelTile> = listOf(
        ChannelTile("Первый", "Первый", "1", 0xFF1B4F9C, R.drawable.tv_ch1),
        ChannelTile("Россия 1", "Россия 1", "\uD83C\uDDF7\uD83C\uDDFA", 0xFF0E6EB8, R.drawable.tv_russia1),
        ChannelTile("Матч ТВ", "Матч ТВ", "\u26BD", 0xFF12A150, R.drawable.tv_match),
        ChannelTile("НТВ", "НТВ", "\uD83D\uDCF0", 0xFF0E9F6E, R.drawable.tv_ntv),
        ChannelTile("ТНТ", "ТНТ", "\uD83C\uDFAD", 0xFFE8294A, R.drawable.tv_tnt),
        ChannelTile("СТС", "СТС", "\uD83C\uDFAC", 0xFF7B3FE4, R.drawable.tv_sts),
    )

    // ------------------------------------------------------------------ Витрина

    /**
     * Патченная Витрина ТВ принимает явный intent на MainActivity с extra `channel_title`
     * (частичное совпадение, регистр не важен) — открывает сразу нужный канал.
     * Никаких неявных VIEW-интентов, их у приложения нет.
     */
    fun openChannel(context: Context, channel: ChannelTile) {
        val intent = Intent().apply {
            component = ComponentName(VITRINA_PACKAGE, VITRINA_ACTIVITY)
            putExtra("channel_title", channel.title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { context.startActivity(intent) }.isSuccess
        Toast.makeText(
            context,
            if (ok) "Витрина ТВ: «${channel.name}»" else "Витрина ТВ не установлена",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun openVitrina(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent().apply {
                component = ComponentName(VITRINA_PACKAGE, VITRINA_ACTIVITY)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }.isSuccess

    // ------------------------------------------------------------------- YouTube

    fun openSmartTube(context: Context): Boolean {
        if (openApp(context, SMARTTUBE_PACKAGE)) return true
        return openApp(context, STOCK_YOUTUBE_PACKAGE)
    }

    /**
     * Открывает NoDpiTube: он показывает главный экран с личной лентой рекомендаций.
     *
     * Root для force-stop на этой прошивке приложению недоступен (su пускает только
     * shell), поэтому запускаем обычным интентом. Если пользователь был в плеере,
     * приложение вернётся в него — один BACK выводит на главную; отдельное видео мы
     * больше не навязываем, что и было целью.
     */
    /**
     * Открывает КОНКРЕТНЫЙ ролик в NoDpiTube по его videoId.
     *
     * NoDpiTube ловит ACTION_VIEW с https://www.youtube.com/watch?v=... и сразу
     * поднимает PlaybackActivity (проверено adb-тестом) — это и есть «нажали
     * карточку, включилось это видео». Если приложение не приняло интент —
     * откатываемся на рубрику и обычный YouTube.
     */
    fun openYouTubeVideo(context: Context, videoId: String): Boolean {
        if (videoId.length != 11) return openSmartTubeHome(context)
        val uri = Uri.parse("https://www.youtube.com/watch?v=$videoId")
        val installed = runCatching {
            context.packageManager.getPackageInfo(SMARTTUBE_PACKAGE, 0)
        }.isSuccess
        if (installed) {
            val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(SMARTTUBE_PACKAGE)
            val started = runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrElse {
                Log.w("ChannelsProvider", "NoDpiTube rejected video intent: ${it.message}")
                false
            }
            if (started) return true
        }
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    fun openSmartTubeHome(context: Context): Boolean {
        val installed = runCatching {
            context.packageManager.getPackageInfo(SMARTTUBE_PACKAGE, 0)
        }.isSuccess
        if (!installed) return openApp(context, STOCK_YOUTUBE_PACKAGE)
        return openSmartTube(context)
    }

    /**
     * Открывает экран поиска NoDpiTube с заранее вписанным названием ролика.
     *
     * Второй (после прямого videoId) маршрут: NoDpiTube ловит
     * `https://www.youtube.com/results?search_query=...` и показывает реальные
     * результаты поиска — служба доступности затем кликает карточку с точным
     * названием, и ролик включается штатно.
     */
    fun openSmartTubeSearch(context: Context, query: String): Boolean {
        if (query.isBlank()) return openSmartTubeHome(context)
        val installed = runCatching {
            context.packageManager.getPackageInfo(SMARTTUBE_PACKAGE, 0)
        }.isSuccess
        if (!installed) return openSmartTubeHome(context)
        val encoded = Uri.encode(query)
        val uri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .setPackage(SMARTTUBE_PACKAGE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            Log.i("ChannelsProvider", "NoDpiTube search: $query")
            true
        }.getOrElse {
            Log.w("ChannelsProvider", "search intent rejected: ${it.message}")
            openSmartTubeHome(context)
        }
    }

    /**
     * Открывает конкретный ролик.
     *
     * Порядок подобран по факту на X96 + NoDpiTube:
     *  • `vnd.youtube:ID` — как просил пользователь, но SmartTube открывает на нём главный
     *    экран, поэтому схема используется только если реально резолвится в плеер;
     *  • `youtube://play?v=ID` — рабочий путь именно в PlaybackActivity;
     *  • `https://www.youtube.com/watch?v=ID` — запасной, его понимают обе сборки.
     */
    fun openSmartTubeVideo(context: Context, videoId: String) {
        if (videoId.isBlank()) {
            openSmartTube(context)
            return
        }

        val vnd = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
            .setPackage(SMARTTUBE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (resolvesToPlayback(context, vnd) && runCatching { context.startActivity(vnd) }.isSuccess) {
            return
        }

        val play = Intent(Intent.ACTION_VIEW, Uri.parse("youtube://play?v=$videoId"))
            .setPackage(SMARTTUBE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(play) }.isSuccess) return

        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(web) }.isSuccess) return

        openSmartTube(context)
    }

    /** Проверяем, во что реально резолвится интент: нам нужен плеер, а не главный экран. */
    private fun resolvesToPlayback(context: Context, intent: Intent): Boolean {
        val activities = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        return activities.any { it.activityInfo.name.contains("Playback", ignoreCase = true) }
    }

    // -------------------------------------------------------------------- Фильмы

    /**
     * Клик по постеру: deep link → поиск по названию внутри приложения → запуск приложения.
     */
    fun openMovie(
        context: Context,
        movieId: String,
        packageName: String,
        source: Boolean,
        title: String,
    ) {
        val candidates = mutableListOf<Intent>()

        when (packageName) {
            "com.seena.app" -> {
                candidates += Intent(Intent.ACTION_VIEW, Uri.parse("seena://movie/$movieId"))
                if (source) candidates += Intent(Intent.ACTION_VIEW, Uri.parse("seena://movie/$movieId?source=tmdb"))
                candidates += Intent(Intent.ACTION_VIEW, Uri.parse("https://seena.tv/m/$movieId"))
            }
            "cc.alcopa.tv" -> {
                candidates += Intent(Intent.ACTION_VIEW, Uri.parse("alpac://title/${Uri.encode(title)}"))
            }
        }

        for (intent in candidates) {
            if (!source && intent.data?.scheme == "https") continue
            intent.setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }

        // Поиск по названию внутри приложения — работает и у Seena (SearchSuggestionProvider),
        // и у Alpac (DetailsActivity).
        if (title.isNotBlank()) {
            val search = Intent(Intent.ACTION_SEARCH).apply {
                setPackage(packageName)
                putExtra("query", title)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(search) }.isSuccess) return
        }

        if (openApp(context, packageName)) {
            Toast.makeText(context, "Открываю «$title»", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Приложение не установлено", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Запуск фильма по нативной ссылке из Watch Next (TvProvider).
     *
     * Seena и Alpac публикуют в `content://android.media.tv/preview_program` готовый
     * intent_uri (`seena://movie/<id>/movie`, `alpac://title/movie/<id>`) — это и есть
     * штатная интеграция Android TV: клик приводит сразу в карточку фильма.
     * Если ссылка не открылась — ищем по названию, затем просто открываем приложение.
     */
    fun openListing(
        context: Context,
        packageName: String,
        intentUri: String,
        title: String,
    ) {
        val parsed = runCatching { Intent.parseUri(intentUri, 0) }.getOrNull()
        if (parsed != null) {
            parsed.setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(parsed) }.isSuccess) return
        }

        if (title.isNotBlank()) {
            val search = Intent(Intent.ACTION_SEARCH).apply {
                setPackage(packageName)
                putExtra("query", title)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(search) }.isSuccess) return
        }

        if (openApp(context, packageName)) {
            Toast.makeText(context, "Открываю «$title»", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Приложение не установлено", Toast.LENGTH_SHORT).show()
        }
    }

    fun packageFor(widgetId: String): String = when (widgetId) {
        "movies_seena" -> "com.seena.app"
        "movies_alpac" -> "cc.alcopa.tv"
        else -> "com.seena.app"
    }

    fun titleFor(widgetId: String): String = MovieTitles.titleFor(widgetId)

    // -------------------------------------------------------------------- прочее

    fun openApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}

/** Заголовки Карточек — вынесены из MoviesProvider, чтобы не тянуть данные ради строки. */
object MovieTitles {
    fun titleFor(widgetId: String): String = when (widgetId) {
        "movies_seena" -> "Seena · новинки"
        "movies_alpac" -> "Alpac · топ фильмов"
        else -> "Новинки кино"
    }
}
