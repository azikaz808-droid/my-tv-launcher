package ru.azik.mytvlauncher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Плитка канала в виджете Витрины ТВ. */
data class ChannelTile(
    val name: String,
    val emoji: String,
    val color: Long,
    val id: String = "",
)

/**
 * Виджет «Витрина ТВ — мои каналы».
 *
 * Список собран по каналам, для которых у Витрины реально есть EPG
 * (в базе приложения встречаются идентификаторы 1, 2, 3, ntv, mirtv, MUZTV):
 * это федеральные каналы, доступные в бесплатном пакете.
 * Deep-link-схемы Витрина не публикует, поэтому клик сначала пробует передать
 * идентификатор канала в launch-intent, затем известные схемы, а в конце
 * просто открывает приложение и подсказывает тостом, какой канал выбран.
 */
object ChannelsProvider {

    private const val VITRINA = "tv.vitrina.tvclient"

    val tiles: List<ChannelTile> = listOf(
        ChannelTile("Первый", "📺", 0xFFC62828, id = "1"),
        ChannelTile("Россия 1", "🇷🇺", 0xFF1565C0, id = "2"),
        ChannelTile("НТВ", "📰", 0xFF2E7D32, id = "ntv"),
        ChannelTile("Матч ТВ", "⚽", 0xFF00695C, id = "3"),
        ChannelTile("МИР", "🌍", 0xFFEF6C00, id = "mirtv"),
        ChannelTile("Муз-ТВ", "🎵", 0xFF6A1B9A, id = "MUZTV"),
    )

    fun open(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(VITRINA)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        } else {
            Toast.makeText(context, "Витрина ТВ не установлена", Toast.LENGTH_SHORT).show()
        }
    }

    /** Открыть конкретный канал: сначала пробуем передать id канала приложению. */
    fun openChannel(context: Context, channel: ChannelTile) {
        val launch = context.packageManager.getLaunchIntentForPackage(VITRINA)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launch.putExtra("channel_id", channel.id)
            launch.putExtra("channelId", channel.id)
            launch.putExtra("channel_name", channel.name)
            launch.putExtra("channel", channel.name)
            if (runCatching { context.startActivity(launch) }.isSuccess) {
                // Приложение может проигнорировать extra — но канал уже выбран пользователем,
                // поэтому показываем, что именно нужно включить.
                Toast.makeText(context, "Витрина ТВ: «${channel.name}»", Toast.LENGTH_SHORT).show()
                return
            }
        }
        val encodedId = Uri.encode(channel.id)
        val encodedName = Uri.encode(channel.name)
        val candidates = listOf(
            "vitrina://channel/$encodedId",
            "vitrina://play?channel_id=$encodedId",
            "tv.vitrina.tvclient://channel?name=$encodedName",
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
     * Открыть конкретное видео в NoDpiTube/SmartTube.
     * Проверено на приставке: youtube://play?v=ID открывает PlaybackActivity,
     * а vnd.youtube:ID ведёт только на главный экран приложения.
     */
    fun openSmartTubeVideo(context: Context, videoId: String) {
        val play = Intent(Intent.ACTION_VIEW, Uri.parse("youtube://play?v=$videoId")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.youtube.commensal")
        }
        if (runCatching { context.startActivity(play) }.isSuccess) return

        val watch = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.youtube.commensal")
        }
        if (runCatching { context.startActivity(watch) }.isSuccess) return

        openSmartTube(context)
    }

    /** Главный экран SmartTube/NoDpiTube. */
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
     * Открыть фильм в Seena или Alpac.
     *
     * Проверено по манифестам на приставке:
     *  • Seena: `seena://movie/…`, `https://seena.tv/m/…`, а также ACTION_SEARCH;
     *  • Alpac: `alpac://title/<название>` → DetailsActivity.
     * Если приложение не приняло deep-link — пробуем поиск по названию (ACTION_SEARCH),
     * в крайнем случае открываем главный экран.
     */
    fun openMovie(context: Context, movieId: String, packageName: String, source: Boolean, title: String) {
        val encodedTitle = Uri.encode(title)
        val deepLinks = when (packageName) {
            "com.seena.app" -> listOf("seena://movie/$movieId", "https://seena.tv/m/$movieId")
            "cc.alcopa.tv" -> listOf("alpac://title/$encodedTitle")
            else -> emptyList()
        }
        for (raw in deepLinks) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(packageName)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }

        val search = Intent(Intent.ACTION_SEARCH).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("query", title)
            setPackage(packageName)
        }
        if (runCatching { context.startActivity(search) }.isSuccess) return

        openApp(context, packageName)
    }

    /** Пакет приложения, в котором открывать фильм. */
    fun packageFor(widgetId: String): String = when (widgetId) {
        "movies_seena" -> "com.seena.app"
        "movies_alpac" -> "cc.alcopa.tv"
        else -> "com.seena.app"
    }
}
