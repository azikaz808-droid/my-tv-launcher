package ru.azik.mytvlauncher.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log

/**
 * Системные экраны, которые открывает лаунчер.
 *
 * На приставке (Android 11) нет обработчика ACTION_ALL_APPS, поэтому список приложений
 * открывается через стандартные настройки Android — экран «Приложения»
 * (com.android.settings/.Settings$ManageApplicationsActivity).
 * Голосовой поиск обслуживает Google TV (`com.google.android.katniss`), он ловит ACTION_ASSIST.
 */
object SystemActions {

    private const val TAG = "SystemActions"

    /** Открывает системный список всех установленных приложений. */
    fun openAllApps(context: Context): Boolean = startFirst(
        context,
        listOf(
            Intent(Intent.ACTION_ALL_APPS),
            Intent(Settings.ACTION_APPLICATION_SETTINGS),
            Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
        )
    )

    /** Запускает системный голосовой поиск Android TV. */
    fun openVoiceSearch(context: Context): Boolean = startFirst(
        context,
        listOf(
            Intent(Intent.ACTION_ASSIST),
            Intent(Intent.ACTION_VOICE_COMMAND),
            Intent("android.speech.action.VOICE_SEARCH_HANDS_FREE"),
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
        )
    )

    private fun startFirst(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (error: ActivityNotFoundException) {
                Log.d(TAG, "нет обработчика для ${intent.action}")
            } catch (error: SecurityException) {
                Log.w(TAG, "запрещён запуск ${intent.action}", error)
            }
        }
        return false
    }
}
