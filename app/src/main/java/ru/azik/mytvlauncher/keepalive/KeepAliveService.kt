package ru.azik.mytvlauncher.keepalive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import ru.azik.mytvlauncher.BootReceiver
import ru.azik.mytvlauncher.MainActivity
import ru.azik.mytvlauncher.R
import ru.azik.mytvlauncher.data.DeviceProfile
import ru.azik.mytvlauncher.remote.RemoteInputService

/**
 * Лёгкий foreground-сервис «Мой ТВ работает».
 *
 * Зачем: на Google Streamer (Android 14) система экономит энергию и выгружает процесс
 * лаунчера, когда ADB не подключён. Вместе с процессом умирает и служба доступности
 * RemoteInputService, которая перехватывает HOME (роль HOME система нашему приложению
 * не отдаёт). FGS с низким приоритетом поднимает oom_adj процесса и не даёт системе
 * усыпить приложение между нажатиями пульта.
 *
 * Сервис ничего не делает в фоне: только держит уведомление и процесс.
 */
class KeepAliveService : Service() {

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        running = true
        Log.i(TAG, "started")
        // 3.36: на Google TV роль HOME не назначается — раз в 45 с проверяем, не впереди ли launcherx.
        if (DeviceProfile.isGoogleTv(this)) scheduleHomeWatchdog()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Если система всё же убила процесс и перезапустила сервис с null intent —
        // просто продолжаем держать уведомление.
        if (!running) {
            createChannel()
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            running = true
        }
        if (intent?.action == ACTION_BOOT_RECOVERY) {
            scheduleBootRecovery()
        }
        return START_STICKY
    }

    /**
     * После ребута Google TV стирает службу доступности. Держим процесс FGS и несколько
     * минут повторяем: включить a11y и вывести лаунчер на экран (пока это разрешено).
     */
    private fun scheduleBootRecovery() {
        if (recoveryScheduled) return
        recoveryScheduled = true
        var attempt = 0
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                attempt++
                val gtv = DeviceProfile.isGoogleTv(this@KeepAliveService)
                val bootHold = gtv && attempt <= 30
                runCatching {
                    ensureAccessibilityEnabled()
                    if (bootHold) RemoteInputService.instance?.reclaimHomeIfNeeded(includeSettings = true)
                    // 3.35: лаунчер поднимаем только один раз — иначе watchdog
                    // каждые 5 с перекрывает браузер/приложения, открытые из новостей.
                    if (attempt == 1) {
                        startActivity(
                            Intent(this@KeepAliveService, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }.onFailure { Log.w(TAG, "boot recovery $attempt failed: ${it.message}") }
                if (attempt < (if (gtv) 30 else 12)) handler.postDelayed(this, 5_000)
            }
        }
        handler.post(tick)
    }

    private var watchdogScheduled = false

    /**
     * 3.36: Google TV watchdog. Android 14 возвращает стоковый launcherx после Home/перезагрузки;
     * раз в 45 с проверяем последнее окно через a11y-службу и мягко возвращаем наш экран
     * (не чаще раза в 30 с — без спама поверх запущенных приложений).
     */
    private fun scheduleHomeWatchdog() {
        if (watchdogScheduled) return
        watchdogScheduled = true
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                runCatching {
                    ensureAccessibilityEnabled()
                    val restored = RemoteInputService.instance?.reclaimHomeIfNeeded(includeSettings = false) == true
                    if (restored) Log.i(TAG, "home watchdog: launcher restored")
                }.onFailure { Log.w(TAG, "home watchdog failed: ${it.message}") }
                handler.postDelayed(this, 45_000)
            }
        }
        handler.postDelayed(tick, 30_000)
        Log.i(TAG, "Google TV home watchdog armed (45s)")
    }

    /** Идемпотентно включает службу доступности — нужен WRITE_SECURE_SETTINGS (выдаёт deploy). */
    private fun ensureAccessibilityEnabled() {
        runCatching {
            val cr = contentResolver
            val current = android.provider.Settings.Secure.getString(
                cr, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val component = BootReceiver.A11Y_COMPONENT
            if (!current.contains(component)) {
                android.provider.Settings.Secure.putString(
                    cr,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    listOf(current, component).filter { it.isNotBlank() }.joinToString(":"),
                )
                android.provider.Settings.Secure.putInt(
                    cr, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1,
                )
                Log.i(TAG, "a11y re-enabled")
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Лаунчер вычистили из недавних — перезапускаемся, чтобы HOME-перехват не умер.
        if (enabled) {
            runCatching { start(this) }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.keep_alive_channel),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.keep_alive_channel_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(getString(R.string.keep_alive_title))
            .setContentText(getString(R.string.keep_alive_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()
    }

    companion object {
        private const val TAG = "KeepAlive"
        private const val CHANNEL_ID = "keep_alive"
        private const val NOTIFICATION_ID = 771
        private const val ACTION_BOOT_RECOVERY = "ru.azik.mytvlauncher.action.BOOT_RECOVERY"

        @Volatile
        private var running = false

        @Volatile
        private var recoveryScheduled = false

        /** Включает ли keep-alive (ставится в MainActivity, чтобы сервис не будил систему зря). */
        @Volatile
        var enabled = true

        fun isRunning(): Boolean = running

        /** Запускает FGS с восстановлением после ребута (вызывается из BootReceiver). */
        fun startBootRecovery(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, KeepAliveService::class.java).setAction(ACTION_BOOT_RECOVERY),
                )
            }.onFailure { Log.w(TAG, "boot recovery start failed: ${it.message}") }
        }

        /** Запускает FGS. Безопасно вызывать из UI: ошибки только логируются. */
        fun start(context: Context) {
            if (!enabled) return
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, KeepAliveService::class.java),
                )
            }.onFailure { Log.w(TAG, "start failed: ${it.javaClass.simpleName}: ${it.message}") }
        }
    }
}
