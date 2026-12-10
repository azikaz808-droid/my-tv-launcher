package ru.azik.mytvlauncher.voice

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Обёртка над SpeechRecognizer: слушает микрофон, отдаёт промежуточный и финальный текст.
 *
 * Важные детали для Android TV (проверено на X96, сервис распознавания — katniss):
 *  • SpeechRecognizer переиспользуется, а не создаётся заново на каждое нажатие;
 *  • перед стартом забираем аудио-фокус (AUDIOFOCUS_GAIN_TRANSIENT): без него
 *    система не переключает вход на микрофон пульта, и сервис получает тишину
 *    (ERROR_NO_MATCH / ERROR_SPEECH_TIMEOUT);
 *  • передаём EXTRA_AUDIO_SOURCE = VOICE_RECOGNITION — тот же источник, что у
 *    штатного голосового поиска, с шумоподавлением;
 *  • в интент добавлены толерантные таймауты тишины — иначе на пульте
 *    пользователь не успевает сказать фразу и получает ERROR_SPEECH_TIMEOUT;
 *  • при ERROR_NO_MATCH / ERROR_SPEECH_TIMEOUT слушаем ещё раз автоматически,
 *    и только потом сообщаем об ошибке (в системный поиск не уходим).
 *
 * Все методы вызываются с главного потока (SpeechRecognizer этого требует).
 */
class VoiceSearchController(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private val KATNISS_PACKAGE = "com.google.android.katniss"
    private val KATNISS_SERVICE = "com.google.android.apps.tvsearch.voice.recognition.KatnissRecognitionService"
    private val main = Handler(Looper.getMainLooper())

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var previousAudioMode = AudioManager.MODE_NORMAL

    private var onPartialCb: ((String) -> Unit)? = null
    private var onResultCb: ((String) -> Unit)? = null
    private var onFailedCb: ((String) -> Unit)? = null
    private var retryLeft = 1

    /** Сторожевой таймер сессии: на Android 11 сервис может вообще не прислать ни результата, ни ошибки. */
    private var sessionToken = 0
    private var timeoutRunnable: Runnable? = null

    var isListening: Boolean = false
        private set

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasMicPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start(
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onFailed: (String) -> Unit,
        remoteStart: Boolean = false
    ) {
        if (!hasMicPermission()) {
            onFailed("Нет разрешения на микрофон")
            return
        }
        onPartialCb = onPartial
        onResultCb = onResult
        onFailedCb = onFailed
        retryLeft = if (remoteStart) 3 else 1
        this.remoteStart = remoteStart
        startedAt = SystemClock.elapsedRealtime()
        // Чистим прошлую сессию: зависший recognizer держит микрофон и следующий старт ждёт его таймаут.
        runCatching { recognizer?.cancel() }
        releaseHeldRecord("new-start")
        abandonAudioFocus()
        listen()
    }

    private var remoteStart = false

    /** Время старта сессии (elapsedRealtime) — для лога задержки до readyForSpeech. */
    private var startedAt = 0L

    private fun listen() {
        // ВАЖНО: микрофон на этой прошивке «засыпает» ПОСЛЕ КАЖДОЙ сессии.
        // Раньше warmUpMic выполнялся один раз за жизнь Activity (флаг warmedUp),
        // поэтому второй и все последующие запуски — включая авто-повтор и
        // повторное нажатие кнопки пульта — получали тишину и ERROR_NO_MATCH(7).
        // Логи 2.6.23 подтвердили: сессия С warmup слышит, БЕЗ warmup — тишина.
        // Фокус и режим связи забираем ДО прогрева: маршрут входа переключается один раз, а не дважды.
        requestAudioFocus()
        releaseAssistantMic()
        warmUpMic { listenNow() }
    }

    /**
     * Best-effort освобождение микрофона от системного ассистента.
     *
     * На Google TV hotword-служба katniss может держать вход эксклюзивно, и SpeechRecognizer
     * ждёт, пока её сессия закончится (на Streamer это давало 20–30 с до readyForSpeech).
     * Root не нужен: killBackgroundProcesses доступен обычному приложению и снимает фоновые
     * процессы ассистента; сам ассистент по кнопке поднимется заново.
     */
    private fun releaseAssistantMic() {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return
        var killed = 0
        for (pkg in ASSISTANT_PACKAGES) {
            val ok = runCatching { am.killBackgroundProcesses(pkg) }.isSuccess
            if (ok) killed++
        }
        Log.i(TAG, "releaseAssistantMic killed=$killed focus=$hasAudioFocus mode=${audioManager?.mode}")
    }

    private val ASSISTANT_PACKAGES = listOf(
        "com.google.android.katniss",
        "com.google.android.googlequicksearchbox",
    )

    /**
     * «Будит» микрофон и ждёт НАСТОЯЩИХ данных.
     *
     * TV-прошивки держат вход в спящем режиме, пока приложение не откроет AudioRecord.
     * Раньше мы просто писали 180 мс и отпускали вход — при старте с пульта аудио-тракт
     * ещё не был готов, и SpeechRecognizer получал тишину (баг 2.6.14: «с кнопки на
     * экране слышит, с пульта — только после Повторить»). Теперь читаем буфер в цикле,
     * пока не придёт хотя бы один ненулевой отсчёт, но не дольше 500 мс. Для запуска
     * с пульта дополнительно выставляем MODE_IN_COMMUNICATION и даём тракту 200 мс.
     */
    private fun warmUpMic(onReady: () -> Unit) {
        Thread({
            var gotAudio = false
            var reads = 0
            // Режим связи здесь НЕ ставим: первое открытие AudioRecord должно идти
            // с тем же mode, что и рабочий экранный запуск (mode=0). Режим связи
            // выставляется позже, в requestAudioFocus(), перед самим распознаванием.
            // Диагностика маршрута (Шаг 1) снята из продакшн-пути: 4 пробы занимали
            // ~1,4 с и отодвигали старт распознавания. Зовём только при отладке.
            if (DEBUG_ROUTE_DIAG) {
                runCatching { AudioRouteDiag.run(context, if (remoteStart) "button" else "screen") }
            }
            // «Пробуждение» входа клиентом MIC на этой прошивке не помогает:
            // с пульта тракт отдаёт нули даже собственному AudioRecord (2.6.30),
            // поэтому кнопку пульта отдали системному ассистенту.
            runCatching {
                val sampleRate = 16_000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(sampleRate)
                val record = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                try {
                    if (record.state == AudioRecord.STATE_INITIALIZED) {
                        val preferred = builtinMic()?.let { mic ->
                            runCatching { record.setPreferredDevice(mic) }.getOrDefault(false)
                        } ?: false
                        Log.i(
                            TAG,
                            "warmup preferredSet=$preferred routed=" +
                                "${record.routedDevice?.type}/${record.routedDevice?.id}",
                        )
                        record.startRecording()
                        val buffer = ShortArray(1_600) // ~100 мс при 16 кГц
                        val deadline = System.currentTimeMillis() + 1_200
                        while (System.currentTimeMillis() < deadline) {
                            val read = record.read(buffer, 0, buffer.size)
                            reads++
                            if (read > 0 && buffer.any { it.toInt() != 0 }) {
                                gotAudio = true
                                break
                            }
                        }
                        runCatching { record.stop() }
                    }
                } finally {
                    runCatching { record.release() }
                }
            }
            Log.i("VoiceSearch", "mic warmup reads=$reads gotAudio=$gotAudio remote=$remoteStart")

            if (remoteStart) {
                // Даём системе завершить переключение маршрута, прежде чем отдать
                // вход распознавателю.
                runCatching { Thread.sleep(200) }
            }
            main.post { onReady() }
        }, "mic-warmup").start()
    }

    /**
     * Жёсткий таймаут сессии: если за [TIMEOUT_MS] не пришло ни onResults, ни onError —
     * гасим оверлей ошибкой «Время вышло», иначе на Android 11 он висит бесконечно.
     */
    private fun armTimeout() {
        timeoutRunnable?.let { main.removeCallbacks(it) }
        val token = ++sessionToken
        val runnable = Runnable {
            if (token != sessionToken) return@Runnable
            Log.w(TAG, "hard timeout ${TIMEOUT_MS}ms: no results, no error")
            runCatching { recognizer?.cancel() }
            releaseHeldRecord("hard-timeout")
            abandonAudioFocus()
            isListening = false
            onFailedCb?.invoke("Время вышло — попробуйте ещё раз")
        }
        timeoutRunnable = runnable
        main.postDelayed(runnable, TIMEOUT_MS)
    }

    private fun cancelTimeout() {
        timeoutRunnable?.let { main.removeCallbacks(it) }
        timeoutRunnable = null
        sessionToken++
    }

    private fun listenNow() {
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

        requestAudioFocus()
        Log.i(TAG, "audioFocus granted=$hasAudioFocus mode=${audioManager?.mode}")
        armTimeout()

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Не заставляем офлайн-движок: онлайн-модель katniss слышит заметно лучше.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Тот же аудио-источник, что у штатного поиска: гарнитура/микрофон пульта
            // и шумоподавление VOICE_RECOGNITION вместо «сырого» MIC.
            putExtra(EXTRA_AUDIO_SOURCE, MediaRecorder.AudioSource.VOICE_RECOGNITION)
            // Пульт нажимают неторопливо: 8 c до конца фразы, 2,5 c после паузы.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
        }

        // Фокус только что захвачен. При старте с пульта прошивка всё ещё держит
        // микрофон закрытым, и первый startListening получает тишину («слышит только
        // со второго раза»). Держим свой AudioRecord ОТКРЫТЫМ параллельно с запуском
        // распознавания и отпускаем только на onReadyForSpeech, когда система
        // официально перехватит микрофон (баг 2.6.16).
        if (remoteStart) {
            holdMicWhileStarting(speech, intent)
        } else {
            main.postDelayed({ startListeningSafe(speech, intent) }, 150)
        }
    }

    /** Наш AudioRecord, который держит вход живым, пока стартует распознавание. */
    private var heldRecord: AudioRecord? = null

    /** Поколение удержания: таймер старой сессии не должен убивать новый микрофон. */
    private var heldToken = 0
    private var heldTimer: Runnable? = null

    private fun holdMicWhileStarting(speech: SpeechRecognizer, intent: Intent) {
        val record = openRecording()
        if (record != null) {
            val token = ++heldToken
            heldRecord = record
            heldTimer?.let { main.removeCallbacks(it) }
            // Таймер привязан к конкретному AudioRecord этой сессии: без этого
            // протухший таймер прошлого запуска освобождал уже НОВЫЙ микрофон
            // через ~1-2 с после старта, и распознаватель получал тишину.
            val timer = Runnable {
                if (token == heldToken) releaseHeldRecord("timeout", record)
            }
            heldTimer = timer
            main.postDelayed(timer, 15_000)
        }
        Log.i(TAG, "holding AudioRecord while starting recognizer: ${record != null}")
        main.postDelayed({ startListeningSafe(speech, intent) }, 250)
    }

    private fun startListeningSafe(speech: SpeechRecognizer, intent: Intent) {
        val res = runCatching { speech.startListening(intent) }
        if (res.isFailure) {
            abandonAudioFocus()
            releaseHeldRecord("start-failed")
            onFailedCb?.invoke("Микрофон недоступен")
        }
    }

    /**
     * Встроенный микрофон. На X96 в `Available input devices` единственный реальный
     * вход — `AUDIO_DEVICE_IN_BUILTIN_MIC` (остальные: remote submix, tuner, echo ref).
     */
    private fun builtinMic(): AudioDeviceInfo? = runCatching {
        audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS)
            ?.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
    }.getOrNull()

    private fun openRecording(): AudioRecord? = runCatching {
        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )
        if (record.state == AudioRecord.STATE_INITIALIZED) {
            // Шаг 1: жёстко привязываем вход к встроенному микрофону, чтобы HAL
            // не уводил поток на virtual-вход (remote submix / tuner).
            val preferred = builtinMic()?.let { mic ->
                runCatching { record.setPreferredDevice(mic) }.getOrDefault(false)
            } ?: false
            Log.i(
                TAG,
                "held preferredSet=$preferred routed=" +
                    "${record.routedDevice?.type}/${record.routedDevice?.id}",
            )
            record.startRecording()
            record
        } else {
            record.release()
            null
        }
    }.getOrNull()

    private fun releaseHeldRecord(reason: String, expect: AudioRecord? = null) {
        val record = heldRecord ?: return
        // Чужой таймер не имеет права освобождать чужой микрофон.
        if (expect != null && record !== expect) return
        heldRecord = null
        heldToken++
        heldTimer?.let { main.removeCallbacks(it) }
        heldTimer = null
        Thread({
            runCatching { record.stop() }
            runCatching { record.release() }
            Log.i(TAG, "AudioRecord released ($reason)")
        }, "mic-release").start()
    }

    /**
     * Забираем аудио-фокус на время распознавания: ТВ-прошивки переключают звук
     * на микрофон пульта только приложению, которое «владеет» аудио.
     */
    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (hasAudioFocus) {
            // Фокус уже наш: после прошлого сеанса прошивка могла вернуть MODE_NORMAL.
            runCatching { am.mode = AudioManager.MODE_IN_COMMUNICATION }
            return
        }
        // Переводим звук в режим связи: ТВ-прошивки только в нём отдают вход
        // микрофона пульта приложению, а не системному ассистенту.
        runCatching {
            previousAudioMode = am.mode
            am.mode = AudioManager.MODE_IN_COMMUNICATION
        }.onFailure { Log.w(TAG, "MODE_IN_COMMUNICATION failed: ${it.message}") }
        hasAudioFocus = if (Build.VERSION.SDK_INT >= 26) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = request
            am.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (!hasAudioFocus) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
        focusRequest = null
        hasAudioFocus = false
        runCatching { audioManager?.mode = previousAudioMode }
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
            // Специально НЕ отпускаем наш AudioRecord: на этой прошивке при
            // освобождении входа распознаватель теряет звук. Держим до
            // onEndOfSpeech / результата / ошибки.
            val ms = SystemClock.elapsedRealtime() - startedAt
            Log.i(TAG, "readyForSpeech in ${ms}ms, holding mic=${heldRecord != null}")
        }

        override fun onBeginningOfSpeech() = Unit

        private var rmsCount = 0

        override fun onRmsChanged(rmsdB: Float) {
            // Диагностика «слышит/не слышит»: пишем каждый 5-й отсчёт.
            rmsCount++
            if (rmsCount % 5 == 0) Log.i(TAG, "rms=$rmsdB count=$rmsCount")
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            isListening = false
            releaseHeldRecord("endOfSpeech")
        }

        override fun onError(error: Int) {
            isListening = false
            Log.w(TAG, "onError code=$error (${describe(error)})")
            releaseHeldRecord("error:$error")
            val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
            if (recoverable && retryLeft > 0) {
                retryLeft--
                Log.i(TAG, "retry after error=$error, left=$retryLeft")
                // Небольшая пауза: сервис должен освободить микрофон после ошибки.
                main.postDelayed({ runCatching { listen() } }, 350)
                return
            }
            cancelTimeout()
            abandonAudioFocus()
            onFailedCb?.invoke(describe(error))
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            cancelTimeout()
            releaseHeldRecord("results")
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            abandonAudioFocus()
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
        cancelTimeout()
        releaseHeldRecord("stop")
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        abandonAudioFocus()
        recognizer = null
        isListening = false
        retryLeft = 0
        onPartialCb = null
        onResultCb = null
        onFailedCb = null
    }

    private companion object {
        const val TAG = "VoiceSearch"

        /** Матрица маршрута входа (тег AudioDiag). В обычной сборке выключена. */
        const val DEBUG_ROUTE_DIAG = false

        /** Жёсткий таймаут сессии распознавания (мс). */
        const val TIMEOUT_MS = 9_000L

        /** Скрытый, но поддерживаемый Katniss параметр источника звука. */
        const val EXTRA_AUDIO_SOURCE = "android.speech.extra.AUDIO_SOURCE"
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

}
