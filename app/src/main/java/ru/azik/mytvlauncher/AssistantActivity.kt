package ru.azik.mytvlauncher

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.util.Log

/**
 * Прозрачная активность-ассистент.
 *
 * Система присылает сюда ACTION_ASSIST (или VOICE_COMMAND), когда лаунчер назначен
 * Ассистентом по умолчанию (`cmd role add-role-holder android.app.role.ASSISTANT
 * ru.azik.mytvlauncher`). Мы просто открываем главный экран с флагом «голос»
 * и сразу закрываемся — пользователь видит наш оверлей «Слушаю…», а не Google.
 */
class AssistantActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Системный ассистент/голосовой поиск мог оставить аудио-фокус у себя.
        // Сбрасываем его ДО запуска лаунчера, иначе наш SpeechRecognizer стартует
        // без маршрута на микрофон пульта и первый кадр речи теряется (баг 2.6.12).
        runCatching {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
            Log.i("AssistantActivity", "audio focus released before launcher start, mode=${am.mode}")
        }

        val launched = runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(MainActivity.EXTRA_VOICE_ASSIST, true)
                    putExtra(MainActivity.EXTRA_VOICE_SOURCE, MainActivity.SOURCE_REMOTE_BUTTON)
                }
            )
        }
        if (launched.isFailure) {
            Log.e("AssistantActivity", "startActivity failed: ${launched.exceptionOrNull()?.message}")
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
