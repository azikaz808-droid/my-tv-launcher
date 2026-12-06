package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Плитка «Моего канала» в виджете Витрины ТВ. */
data class ChannelTile(
    val name: String,
    val emoji: String,
    val color: Long,
)

/**
 * Виджет «Витрина ТВ — мои каналы».
 * Набор каналов взят из «Избранного» Televizo этой приставки.
 */
object ChannelsProvider {

    private const val VITRINA = "tv.vitrina.tvclient"

    val tiles: List<ChannelTile> = listOf(
        ChannelTile("РБК", "📈", 0xFF1F5FA8),
        ChannelTile("МИР 24", "🌍", 0xFF2AA0C4),
        ChannelTile("Звезда", "⭐", 0xFFB02A3C),
        ChannelTile("Матч ТВ", "⚽", 0xFF1C7A3C),
        ChannelTile("Belarus 5", "🇧🇾", 0xFF6A3DB8),
        ChannelTile("Победа", "🎖", 0xFF8A5A2B),
    )

    /** Витрина не публикует deep-link с номером канала, поэтому открываем приложение. */
    fun open(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(VITRINA)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        } else {
            Toast.makeText(context, "Витрина ТВ не установлена", Toast.LENGTH_SHORT).show()
        }
    }

    fun openVideo(context: Context, videoId: String) {
        val watch = "https://www.youtube.com/watch?v=$videoId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(watch)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.youtube.commensal")
        }
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(watch)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.google.android.youtube.tv")
        }
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    /** Главный экран SmartTube/NoDpiTube — так просил пользователь для виджета YouTube. */
    fun openSmartTube(context: Context) {
        val main = context.packageManager.getLaunchIntentForPackage("com.youtube.commensal")
        if (main != null) {
            main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(main) }.isSuccess) return
        }
        openApp(context, "com.google.android.youtube.tv")
    }

    /** Открыть главный экран произвольного приложения. */
    fun openApp(context: Context, packageName: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        } else {
            Toast.makeText(context, "Приложение не установлено", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Пытается открыть конкретный канал Витрины через deep link.
     * Витрина не документирует схему, поэтому пробуем известные варианты и
     * в любом случае оставляем пользователю само приложение.
     */
    fun openChannel(context: Context, name: String) {
        val encoded = Uri.encode(name)
        val candidates = listOf(
            "vitrina://channel?name=$encoded",
            "tv.vitrina.tvclient://channel/$encoded",
            "vitrinatv://channel?title=$encoded",
        )
        for (raw in candidates) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(VITRINA)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        open(context)
    }

    /**
     * Пробует deep-link на страницу фильма и, если приложение его не принимает,
     * просто открывает приложение.
     */
    fun openMovie(context: Context, movieId: String, packageName: String, source: Boolean) {
        val url = if (source) "https://www.themoviedb.org/movie/$movieId"
        else "https://www.tvmaze.com/shows/$movieId"
        val deep = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage(packageName)
        }
        val ok = runCatching { context.startActivity(deep) }.isSuccess
        if (ok) return
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        }
    }
}
