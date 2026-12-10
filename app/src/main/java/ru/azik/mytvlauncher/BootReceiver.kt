package ru.azik.mytvlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import ru.azik.mytvlauncher.data.DeviceProfile
import android.util.Log
import ru.azik.mytvlauncher.keepalive.KeepAliveService

/**
 * Автозапуск после загрузки Google TV (3.14).
 *
 * Android 14 на Streamer при старте стирает `enabled_accessibility_services` —
 * вместе со службой доступности пропадает HOME-перехват. Получаем BOOT_COMPLETED,
 * снова включаем службу (если скрипт выдал WRITE_SECURE_SETTINGS), поднимаем
 * keep-alive и просим систему показать наш лаунчер.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val googleTv = DeviceProfile.isGoogleTv(context)
        Log.i(TAG, "boot event: $action googleTv=$googleTv")
        // 3.35: после обновления APK на Tanix лаунчер больше не выдёргивается поверх других приложений.
        // 3.36: на Google TV этот же случай нужен — роль HOME там не назначить, перехват делает a11y.
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED && !googleTv) return

        enableAccessibility(context)
        KeepAliveService.start(context)
        KeepAliveService.startBootRecovery(context)
        if (googleTv) {
            // Android 14 отдаёт HOME стоковому launcherx с задержкой после boot/update —
            // поднимаем наш лаунчер один раз через 8 секунд, дальше работает watchdog a11y.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ launch(context) }, 8_000)
            Log.i(TAG, "Google TV: launcher start in 8s")
        } else {
            launch(context)
        }
    }

    /** Включает нашу службу доступности через Settings.Secure (нужен WRITE_SECURE_SETTINGS). */
    private fun enableAccessibility(context: Context) {
        runCatching {
            val cr = context.contentResolver
            val current = Settings.Secure.getString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val merged = if (current.contains(A11Y_COMPONENT)) {
                current
            } else {
                listOf(current, A11Y_COMPONENT).filter { it.isNotBlank() }.joinToString(":")
            }
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, merged)
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            Log.i(TAG, "a11y re-enabled")
        }.onFailure { Log.w(TAG, "a11y enable failed: ${it.javaClass.simpleName}: ${it.message}") }
    }

    private fun launch(context: Context) {
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            )
            Log.i(TAG, "launcher start requested")
        }.onFailure { Log.w(TAG, "launcher start failed: ${it.javaClass.simpleName}: ${it.message}") }
    }

    companion object {
        private const val TAG = "BootReceiver"
        const val A11Y_COMPONENT =
            "ru.azik.mytvlauncher/ru.azik.mytvlauncher.remote.RemoteInputService"
    }
}
