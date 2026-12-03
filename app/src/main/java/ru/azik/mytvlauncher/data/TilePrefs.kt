package ru.azik.mytvlauncher.data

import android.content.Context

/**
 * Порядок и видимость плиток главного экрана.
 * Ключ плитки — packageName (для приложений) или title (для встроенных).
 */
object TilePrefs {
    private const val PREFS = "launcher_tiles"
    private const val KEY_ORDER = "order"
    private const val KEY_HIDDEN = "hidden"
    private const val KEY_EXTRA = "extra"
    private const val SEP = "|"

    fun keyOf(entry: AppEntry): String = entry.packageName ?: entry.title

    fun loadOrder(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ORDER, null) ?: return emptyList()
        return raw.split(SEP).filter { it.isNotBlank() }
    }

    fun saveOrder(context: Context, order: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ORDER, order.joinToString(SEP))
            .apply()
    }

    fun loadHidden(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HIDDEN, null) ?: return emptySet()
        return raw.split(SEP).filter { it.isNotBlank() }.toSet()
    }

    fun saveHidden(context: Context, hidden: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_HIDDEN, hidden.joinToString(SEP))
            .apply()
    }

    /** Пакеты, которые пользователь добавил в карусель вручную. */
    fun loadExtra(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_EXTRA, null) ?: return emptyList()
        return raw.split(SEP).filter { it.isNotBlank() }
    }

    fun saveExtra(context: Context, packages: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_EXTRA, packages.joinToString(SEP))
            .apply()
    }

    /** Сортирует по сохранённому порядку; неизвестные элементы уходят в конец. */
    fun sortByOrder(entries: List<AppEntry>, order: List<String>): List<AppEntry> {
        val index = order.withIndex().associate { it.value to it.index }
        return entries.sortedBy { index[keyOf(it)] ?: Int.MAX_VALUE }
    }
}
