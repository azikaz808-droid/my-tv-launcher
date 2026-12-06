package ru.azik.mytvlauncher

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.util.Log
import ru.azik.mytvlauncher.data.VoiceButtonScript

/**
 * Прозрачная активность-ассистент.
 *
 * Система присылает сюда ACTION_ASSIST (или VOICE_COMMAND), когда лаунчер назначен
 * Ассистентом по умолчанию (`cmd role add-role-holder android.app.role.ASSISTANT
 * ru.azik.mytvlauncher`).
 *
 * Важно: здесь мы НЕ запускаем распознавание напрямую. Сначала поднимаем главный
 * экран (чтобы лаунчер владел фокусом), затем эмулируем системное нажатие «Голос»
 * через `su 0 sh voice_button.sh` (`input keyevent KEYCODE_VOICE_ASSIST`).
 * Для системы это тот же путь, что и у экранной кнопки микрофона, поэтому аудио-тракт
 * инициализируется корректно и микрофон пульта слышит с первого раза (баг 2.6.16).
 */
class AssistantActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Системный ассистент/голосовой поиск мог оставить аудио-фокус у себя.
        runCatching {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
            Log.i("AssistantActivity", "audio focus released before launcher start, mode=${am.mode}")
        }

        val appContext = this
        val launched = runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    // Только поднять главный экран: голос запустит инжектированное нажатие.
                    putExtra(MainActivity.EXTRA_HOME_ONLY, true)
                }
            )
        }
        if (launched.isFailure) {
            Log.e("AssistantActivity", "startActivity failed: ${launched.exceptionOrNull()?.message}")
        }

        // Даём окну стать RESUMED и получить фокус, затем эмулируем нажатие.
        Thread({
            runCatching { Thread.sleep(900) }
            val ok = VoiceButtonScript.injectVoiceKey(appContext)
            Log.i("AssistantActivity", "voice key injected=$ok")
        }, "voice-key-inject").start()

        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
