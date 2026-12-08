package ru.azik.mytvlauncher.data

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * Назначение лаунчера домашним экраном.
 *
 * Android 9+ не даёт приложению «просто так» стать HOME: нужна роль
 * [RoleManager.ROLE_HOME] (или пользователь выбирает лаунчер вручную в настройках).
 * Android 14 на Google TV Streamer дополнительно прячет эту настройку, поэтому
 * пробуем три пути: роль, системный экран «Домашний экран», инструкция вручную.
 */
object HomeRole {

    private const val TAG = "HomeRole"

    /** true — наш лаунчер уже обрабатывает кнопку HOME. */
    fun isHome(context: Context): Boolean = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        resolved?.activityInfo?.packageName == context.packageName
    } catch (error: Throwable) {
        Log.w(TAG, "isHome failed", error)
        false
    }

    /**
     * Открывает системный запрос роли HOME, а если роль недоступна — настройки
     * «Домашний экран». Возвращает true, если удалось показать хоть какой-то выбор.
     */
    fun request(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null &&
                roles.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roles.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                val shown = runCatching {
                    context.startActivity(
                        roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    true
                }.onFailure { Log.w(TAG, "role request failed", it) }.getOrDefault(false)
                if (shown) return true
            }
        }
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.onFailure { Log.w(TAG, "home settings failed", it) }.getOrDefault(false)
        if (opened) return true
        return runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }
}
