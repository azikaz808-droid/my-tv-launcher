package ru.azik.mytvlauncher

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.util.Log

/**
 * Прозрачная активность-ассистент.
 *
 * Сюда приходит нажатие физической кнопки пульта: RemoteInputService ловит
 * KEYCODE_VOICE_ASSIST (231, scan 582 — именно это посылает кнопка на X96)
 * и запускает эту активность. Сюда же придёт ACTION_ASSIST, если лаунчер
 * станет Ассистентом по умолчанию.
 *
 * Раньше здесь после старта главного экрана эмулировалось нажатие
 * (`input keyevent 84`). На холодном старте окно ещё не получает фокус, и
 * инъекция терялась — кнопка «не работала» (лог 19:08: injected=true, но
 * MainActivity это нажатие не получила). Инъекция не нужна вовсе: передаём
 * главному экрану тот же интент-экстра, что обрабатывает реальное нажатие
 * (MainActivity.EXTRA_VOICE_ASSIST), — он срабатывает и в onCreate (холодный
 * старт), и в onNewIntent (тёплый).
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

        val launched = runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    // Тот же путь, что у настоящего нажатия кнопки: главный экран
                    // сам поднимет оверлей и запустит распознавание с «пультовой»
                    // задержкой (voiceSettleMs=900).
                    putExtra(MainActivity.EXTRA_VOICE_ASSIST, true)
                    putExtra(MainActivity.EXTRA_VOICE_SOURCE, MainActivity.SOURCE_REMOTE_BUTTON)
                }
            )
        }
        Log.i(
            "AssistantActivity",
            "voice assist intent launched=${launched.isSuccess} " +
                "err=${launched.exceptionOrNull()?.message}",
        )

        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
