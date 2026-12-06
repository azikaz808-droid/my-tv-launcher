package ru.azik.mytvlauncher.data

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Скрипт-обёртка `voice_button.sh`: инжектирует системное нажатие
 * KEYCODE_VOICE_ASSIST через root (см. комментарий в assets/voice_button.sh).
 *
 * Скрипт лежит в assets и при первом обращении выкладывается в filesDir, чтобы
 * его можно было запустить через `su 0 sh <path>`.
 */
object VoiceButtonScript {

    private const val TAG = "VoiceButtonScript"
    private const val NAME = "voice_button.sh"

    fun ensure(context: Context): File? = runCatching {
        val target = File(context.filesDir, NAME)
        // Пишем всегда, чтобы обновление ассета доезжало вместе с APK.
        context.assets.open(NAME).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.setReadable(true, false)
        target.setExecutable(true, false)
        target
    }.onFailure { Log.w(TAG, "ensure failed: ${it.message}") }.getOrNull()

    /** Эмулирует нажатие кнопки «Голос» — эквивалент железного нажатия для системы. */
    fun injectVoiceKey(context: Context): Boolean {
        val script = ensure(context) ?: return false
        val ok = ShellActions.runRoot("sh", script.absolutePath)
        Log.i(TAG, "injected voice key via ${script.absolutePath} ok=$ok")
        return ok
    }
}
