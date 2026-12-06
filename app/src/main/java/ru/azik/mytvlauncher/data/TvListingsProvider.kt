package ru.azik.mytvlauncher.data

import android.content.Context
import android.media.tv.TvContract
import android.util.Log

/**
 * Native Android TV "Watch Next" integration: Seena и Alpac сами публикуют
 * свои фильмы в TvProvider (content://android.media.tv/preview_program),
 * с постерами и готовой ссылкой запуска (intent_uri).
 *
 * Чтение требует разрешения READ_TV_LISTINGS (dangerous). Если его нет —
 * возвращаем пустой список, и лаунчер падает на запасной источник (TMDB/TVMaze).
 */
data class TvListing(
    val title: String,
    val poster: String?,
    val intentUri: String,
)

object TvListingsProvider {

    private const val TTL_MS = 10 * 60 * 1000L
    private const val TAG = "TvListings"

    private val cache = HashMap<String, Pair<Long, List<TvListing>>>()

    fun cached(context: Context, packageName: String): List<TvListing>? {
        val entry = cache[packageName] ?: return null
        return if (System.currentTimeMillis() - entry.first < TTL_MS) entry.second else null
    }

    fun load(context: Context, packageName: String, limit: Int = 12): List<TvListing> {
        if (context.checkSelfPermission("android.permission.READ_TV_LISTINGS") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val items = ArrayList<TvListing>(limit)
        val projection = arrayOf(
            TvContract.PreviewPrograms.COLUMN_PACKAGE_NAME,
            TvContract.PreviewPrograms.COLUMN_TITLE,
            TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI,
            TvContract.PreviewPrograms.COLUMN_INTENT_URI,
        )
        runCatching {
            // TvProvider не разрешает selection для обычных приложений
            // ("Selection not allowed for content://android.media.tv/preview_program"),
            // поэтому читаем без selection и фильтруем по package_name на клиенте.
            context.contentResolver.query(
                TvContract.PreviewPrograms.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val iPkg = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_PACKAGE_NAME)
                val iTitle = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_TITLE)
                val iPoster = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI)
                val iIntent = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_INTENT_URI)
                while (cursor.moveToNext() && items.size < limit) {
                    if (cursor.getString(iPkg) != packageName) continue
                    val title = cursor.getString(iTitle) ?: continue
                    val uri = cursor.getString(iIntent) ?: continue
                    if (title.isBlank() || uri.isBlank()) continue
                    items += TvListing(title, cursor.getString(iPoster), uri)
                }
            }
        }.onFailure { Log.w(TAG, "query $packageName failed: ${it.javaClass.simpleName}: ${it.message}") }
        if (items.isNotEmpty()) cache[packageName] = System.currentTimeMillis() to items
        return items
    }
}
