package ru.azik.mytvlauncher.voice

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast

/**
 * Обёртка над SpeechRecognizer: слушает микрофон, отдаёт промежуточный и финальный текст.
 *
 * Важные детали для Android TV (проверено на X96, сервис распознавания — katniss):
 *  • SpeechRecognizer переиспользуется, а не создаётся заново на каждое нажатие;
 *  • в интент добавлены толерантные таймауты тишины — иначе на пульте
 *    пользователь не успевает сказать фразу и получает ERROR_SPEECH_TIMEOUT;
 *  • при ERROR_NO_MATCH / ERROR_SPEECH_TIMEOUT слушаем ещё раз автоматически,
 *    и только потом уходим в системный голосовой поиск Google.
 *
 * Все методы вызываются с главного потока (SpeechRecognizer этого требует).
 */
class VoiceSearchController(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private val KATNISS_PACKAGE = "com.google.android.katniss"
    private val KATNISS_SERVICE = "com.google.android.apps.tvsearch.voice.recognition.KatnissRecognitionService"
    private val main = Handler(Looper.getMainLooper())

    private var onPartialCb: ((String) -> Unit)? = null
    private var onResultCb: ((String) -> Unit)? = null
    private var onFailedCb: ((String) -> Unit)? = null
    private var retryLeft = 1

    var isListening: Boolean = false
        private set

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasMicPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start(
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (!hasMicPermission()) {
            onFailed("Нет разрешения на микрофон")
            return
        }
        onPartialCb = onPartial
        onResultCb = onResult
        onFailedCb = onFailed
        retryLeft = 1
        listen()
    }

    private fun listen() {
        val speech = recognizer ?: run {
            val created = createRecognizer()
            if (created == null) {
                onFailedCb?.invoke("Распознавание речи недоступно")
                return
            }
            recognizer = created
            created.setRecognitionListener(listener)
            created
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Не заставляем офлайн-движок: онлайн-модель katniss слышит заметно лучше.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Пульт нажимают неторопливо: 8 c до конца фразы, 2,5 c после паузы.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
        }

        val res = runCatching { speech.startListening(intent) }
        if (res.isFailure) {
            onFailedCb?.invoke("Микрофон недоступен")
        }
    }

    /**
     * Родной поиск Google ставит распознавание на сервис katniss, а системный
     * `SpeechRecognizer.createSpeechRecognizer(context)` на этой прошивке берёт
     * com.google.android.tts — он и слышит в разы хуже. Поэтому, если katniss
     * установлен, создаём распознаватель с явным компонентом, как у родного поиска,
     * и только при неудаче откатываемся на системный сервис по умолчанию.
     */
    private fun createRecognizer(): SpeechRecognizer? {
        val katnissComponent = ComponentName(KATNISS_PACKAGE, KATNISS_SERVICE)
        val katnissInstalled = runCatching {
            context.packageManager
                .resolveService(
                    Intent(RecognitionService.SERVICE_INTERFACE).setPackage(KATNISS_PACKAGE),
                    0,
                ) != null
        }.getOrDefault(false)

        if (katnissInstalled) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context, katnissComponent) }
                .getOrNull()
                ?.let { return it }
        }
        return runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }

    private val listener = object : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) {
            isListening = true
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            isListening = false
        }

        override fun onError(error: Int) {
            isListening = false
            val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
            if (recoverable && retryLeft > 0) {
                retryLeft--
                // Небольшая пауза: сервис должен освободить микрофон после ошибки.
                main.postDelayed({ runCatching { listen() } }, 350)
                return
            }
            onFailedCb?.invoke(describe(error))
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) onResultCb?.invoke(text) else onFailedCb?.invoke("Ничего не расслышал")
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (!text.isNullOrBlank()) onPartialCb?.invoke(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun stop() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
        isListening = false
        retryLeft = 0
        onPartialCb = null
        onResultCb = null
        onFailedCb = null
    }

    private fun describe(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Ошибка записи звука"
        SpeechRecognizer.ERROR_CLIENT -> "Ошибка клиента распознавания"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Нет разрешения на микрофон"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Нет связи с сервисом распознавания"
        SpeechRecognizer.ERROR_NO_MATCH -> "Не расслышал, повторите"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Распознавание занято"
        SpeechRecognizer.ERROR_SERVER -> "Сервер распознавания недоступен"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Тишина в микрофоне"
        else -> "Ошибка распознавания ($code)"
    }

    companion object {
        /**
         * Родной голосовой поиск Google (katniss) — тот же, что открывает кнопка
         * микрофона на пульте. Используется как fallback, когда SpeechRecognizer
         * так и не смог ничего распознать.
         */
        fun openSystemVoice(context: Context): Boolean {
            val candidates = listOf(
                Intent(Intent.ACTION_VOICE_COMMAND),
                Intent(Intent.ACTION_ASSIST),
                Intent(Intent.ACTION_WEB_SEARCH),
            )
            for (intent in candidates) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(intent) }.isSuccess) return true
            }
            Toast.makeText(context, "Системный голосовой поиск недоступен", Toast.LENGTH_SHORT).show()
            return false
        }
    }
}
