package ru.azik.mytvlauncher.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Голосовой поиск лаунчера — самый простой путь, как в 2.6.x:
 * только системный [SpeechRecognizer] + [RecognizerIntent.ACTION_RECOGNIZE_SPEECH].
 *
 * Никаких AudioRecord, никаких ручных MODE_IN_COMMUNICATION и никакого Vosk:
 * на Android 12+ (Google Streamer) штатный распознаватель работает, а на кит-боксах
 * с Android 11 системный сервис сам решает, отдавать ли нам микрофон.
 */
class VoiceSearchController(private val context: Context) {

    var isListening: Boolean = false
        private set

    private val main = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var onPartialCb: ((String) -> Unit)? = null
    private var onResultCb: ((String) -> Unit)? = null
    private var onFailedCb: ((String) -> Unit)? = null

    /** Номер сессии: колбэки отменённого запуска не должны влиять на текущий. */
    private var sessionToken = 0
    private var timeoutRunnable: Runnable? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasMicPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun start(
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onFailed: (String) -> Unit,
        remoteStart: Boolean = false
    ) {
        Log.i(TAG, "start remote=$remoteStart sdk=${android.os.Build.VERSION.SDK_INT}")
        if (!hasMicPermission()) {
            onFailed("Нет разрешения на микрофон")
            return
        }
        if (!isAvailable()) {
            onFailed("Распознавание речи недоступно")
            return
        }

        onPartialCb = onPartial
        onResultCb = onResult
        onFailedCb = onFailed

        // Чистим прошлую сессию: зависший recognizer держит микрофон.
        cancelInternal()
        sessionToken++
        val token = sessionToken
        isListening = true

        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                Log.i(TAG, "readyForSpeech")
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                Log.i(TAG, "endOfSpeech")
            }

            override fun onError(error: Int) {
                if (token != sessionToken) return
                Log.w(TAG, "recognition error=$error (${errorText(error)})")
                finish(token)
                onFailedCb?.invoke(errorText(error))
            }

            override fun onResults(results: Bundle?) {
                if (token != sessionToken) return
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                Log.i(TAG, "results '$text'")
                finish(token)
                if (text.isNotEmpty()) onResultCb?.invoke(text)
                else onFailedCb?.invoke("Ничего не расслышал")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (token != sessionToken) return
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!text.isNullOrEmpty()) onPartialCb?.invoke(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }

        val recognizer = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(listener)
            recognizer = it
        }
        recognizer.setRecognitionListener(listener)

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        try {
            recognizer.startListening(intent)
        } catch (t: Throwable) {
            Log.e(TAG, "startListening failed: ${t.message}", t)
            finish(token)
            onFailedCb?.invoke("Не удалось запустить микрофон")
            return
        }

        // Сторожевой таймер: сервис на кит-боксах может не прислать ни результата,
        // ни ошибки — не держим пользователя в вечном оверлее.
        timeoutRunnable?.let { main.removeCallbacks(it) }
        val watchdog = Runnable {
            if (token == sessionToken) {
                Log.w(TAG, "watchdog: no result in ${TIMEOUT_MS} ms")
                cancelInternal()
                isListening = false
                onFailedCb?.invoke("Распознавание не отвечает")
            }
        }
        timeoutRunnable = watchdog
        main.postDelayed(watchdog, TIMEOUT_MS)
    }

    fun stop() {
        cancelInternal()
        onPartialCb = null
        onResultCb = null
        onFailedCb = null
        isListening = false
    }

    private fun finish(token: Int) {
        if (token != sessionToken) return
        timeoutRunnable?.let { main.removeCallbacks(it) }
        timeoutRunnable = null
        isListening = false
    }

    private fun cancelInternal() {
        timeoutRunnable?.let { main.removeCallbacks(it) }
        timeoutRunnable = null
        runCatching { recognizer?.cancel() }
        isListening = false
    }

    private fun errorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Ошибка записи звука"
        SpeechRecognizer.ERROR_CLIENT -> "Ошибка клиента распознавания"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Нет разрешения на микрофон"
        SpeechRecognizer.ERROR_NETWORK -> "Нет сети для распознавания"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Сеть не отвечает"
        SpeechRecognizer.ERROR_NO_MATCH -> "Ничего не расслышал"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Распознаватель занят"
        SpeechRecognizer.ERROR_SERVER -> "Ошибка сервера распознавания"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Тишина в микрофоне"
        else -> "Ошибка распознавания ($error)"
    }

    private companion object {
        const val TAG = "VoiceSearch"
        const val TIMEOUT_MS = 12_000L
    }
}
