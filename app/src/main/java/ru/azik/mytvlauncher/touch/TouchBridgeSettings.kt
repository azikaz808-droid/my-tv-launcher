package ru.azik.mytvlauncher.touch

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Состояние виртуального курсора TouchBridge.
 *
 * Курсор включается только на время запуска VAR.TV: приложение написано под тач,
 * а пульт приставки присылает только D-pad.
 */
object TouchBridgeSettings {

    const val PREFS = "touch_bridge"
    const val KEY_CURSOR_ENABLED = "cursor_enabled"
    const val KEY_CURSOR_SPEED = "cursor_speed"

    /** Множители скорости: одна «ступенька» D-pad = базовый шаг × множитель. */
    val SPEED_OPTIONS = listOf(1f, 1.5f, 2f, 3f)

    fun isCursorEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CURSOR_ENABLED, false)

    fun setCursorEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CURSOR_ENABLED, enabled)
            .apply()
    }

    /** Скорость курсора (множитель шага), по умолчанию 1×. */
    fun cursorSpeed(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_CURSOR_SPEED, 1f)
            .coerceIn(0.5f, 5f)

    fun setCursorSpeed(context: Context, speed: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_CURSOR_SPEED, speed.coerceIn(0.5f, 5f))
            .apply()
    }

    /** Включена ли служба в «Настройки → Специальные возможности». */
    fun isServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, TouchBridgeService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }
}
