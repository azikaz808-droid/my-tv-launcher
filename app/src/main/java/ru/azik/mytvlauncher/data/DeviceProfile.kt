package ru.azik.mytvlauncher.data

import android.content.Context

/**
 * 3.36: профиль устройства для HOME-перехвата.
 *
 * На Google TV (Streamer, Android 14) роль HOME системе не отдаёт: стоковый launcherx
 * приходится перехватывать службой доступности. На китайских приставках (Tanix/X96) HOME
 * назначается штатно, поэтому агрессивный watchdog там не нужен и только мешает.
 */
object DeviceProfile {

    const val GOOGLE_TV_LAUNCHER = "com.google.android.apps.tv.launcherx"

    /** Пакеты стоковых лаунчеров Google TV: как только один из них впереди — возвращаем наш. */
    val STOCK_LAUNCHERS = setOf(
        GOOGLE_TV_LAUNCHER,
        "com.google.android.tvlauncher",
        "com.google.android.tungsten.setupwraith",
    )

    fun isGoogleTv(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(GOOGLE_TV_LAUNCHER, 0) }.isSuccess
}
