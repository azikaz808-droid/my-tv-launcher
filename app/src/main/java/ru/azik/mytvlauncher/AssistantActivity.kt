package ru.azik.mytvlauncher

import android.app.Activity
import android.content.Intent
import android.os.Bundle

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
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(MainActivity.EXTRA_VOICE_ASSIST, true)
            }
        )
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
