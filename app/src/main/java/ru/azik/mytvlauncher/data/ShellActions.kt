package ru.azik.mytvlauncher.data

import android.util.Log

/**
 * Прямые shell-команды через root.
 *
 * На прошивке X96 (Amlogic, Android 14) `su` собран из toolbox и НЕ понимает `-c`:
 *   su -c id        → su: invalid uid/gid '-c'
 *   su 0 id         → uid=0(root)          <-- рабочий синтаксис
 * Поэтому везде передаём uid первым аргументом.
 */
object ShellActions {

    private const val TAG = "ShellActions"
    const val SU = "su"
    const val ROOT_UID = "0"

    fun run(vararg command: String): Boolean = runWithTimeout(4_000L, *command)

    fun runWithTimeout(timeoutMs: Long, vararg command: String): Boolean = try {
        val process = ProcessBuilder(*command)
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            Log.w(TAG, "timeout: ${command.joinToString(" ")}")
            false
        } else {
            val code = process.exitValue()
            if (code != 0) Log.w(TAG, "exit $code: ${command.joinToString(" ")}")
            code == 0
        }
    } catch (error: Exception) {
        Log.w(TAG, "failed: ${command.joinToString(" ")}", error)
        false
    }

    fun runRoot(vararg command: String): Boolean = run(SU, ROOT_UID, *command)

    @Volatile
    private var rootChecked: Boolean? = null

    /**
     * Есть ли на устройстве рабочий root. На Google Streamer `su` отсутствует —
     * кнопки питания/перезагрузки там бесполезны, и лаунчер их не показывает.
     */
    fun hasRoot(): Boolean {
        rootChecked?.let { return it }
        val ok = runCatching {
            captureRoot("id", timeoutMs = 2_000)
                ?.toString(Charsets.UTF_8)
                ?.contains("uid=0") == true
        }.getOrDefault(false)
        rootChecked = ok
        Log.i(TAG, "root=$ok")
        return ok
    }

    /**
     * Забирает stdout root-команды как байты (для `cat` файлов другого приложения).
     * null — процесс не запустился или команда ничего не вернула.
     */
    fun captureRoot(vararg command: String, timeoutMs: Long = 4_000L): ByteArray? = try {
        val process = ProcessBuilder(SU, ROOT_UID, *command)
            .redirectErrorStream(false)
            .start()
        val bytes = process.inputStream.use { it.readBytes() }
        val finished = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        if (!finished) process.destroyForcibly()
        bytes.takeIf { it.isNotEmpty() }
    } catch (error: Exception) {
        // Без root `su` нет — это норма (Streamer), поэтому без стектрейса.
        Log.w(TAG, "capture failed: ${command.joinToString(" ")}: ${error.message}")
        null
    }

    /** KEYCODE_* через root — работает поверх любых приложений. */
    fun keyEvent(code: Int): Boolean = runRoot("input", "keyevent", code.toString())

    fun powerOff(): Boolean = hasRoot() && runWithTimeout(8_000L, SU, ROOT_UID, "reboot", "-p")

    fun reboot(): Boolean = hasRoot() && runWithTimeout(8_000L, SU, ROOT_UID, "reboot")
}
