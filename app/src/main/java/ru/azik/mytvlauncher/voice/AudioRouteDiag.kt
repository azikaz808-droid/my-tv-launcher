package ru.azik.mytvlauncher.voice

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Шаг 1 из `Voice_Button_Instructions.md`: диагностика маршрута аудио.
 *
 * Перед каждым стартом распознавания пишем в logcat (тег `AudioDiag`):
 *  • все входные устройства (`AudioManager.getDevices(GET_DEVICES_INPUTS)`);
 *  • матрицу «источник × уровень сигнала»: для MIC / VOICE_RECOGNITION / DEFAULT /
 *    CAMCORDER открываем `AudioRecord` с жёсткой привязкой к встроенному микрофону
 *    (`setPreferredDevice`) и читаем ~300 мс, считая RMS и peak.
 *
 * Это позволяет отличить «HAL отдаёт нули» от «источник не тот»: если хотя бы в одной
 * ячейке RMS > 0 — звук физически есть и вопрос в маршруте/источнике.
 */
object AudioRouteDiag {

    private const val TAG = "AudioDiag"
    private const val SAMPLE_RATE = 16_000
    private const val PROBE_MS = 300L

    fun run(context: Context, trigger: String) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val inputs = runCatching { am?.getDevices(AudioManager.GET_DEVICES_INPUTS) }
            .getOrNull()
            .orEmpty()

        Log.i(
            TAG,
            "trigger=$trigger mode=${am?.mode} micMute=${am?.isMicrophoneMute} inputs=${inputs.size}",
        )
        for (device in inputs) {
            Log.i(
                TAG,
                "in id=${device.id} type=${typeName(device.type)} addr=${device.address} " +
                    "name=${device.productName} rates=${device.sampleRates.joinToString(",")}",
            )
        }

        val builtinMic = inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
        Log.i(
            TAG,
            "builtin id=${builtinMic?.id} addr=${builtinMic?.address} name=${builtinMic?.productName}",
        )

        // Порядок важен: первым MIC, последним CAMCORDER — по журналу видно, какой
        // источник HAL «открывает» для встроенного входа.
        val sources = listOf(
            "MIC" to MediaRecorder.AudioSource.MIC,
            "VOICE_RECOGNITION" to MediaRecorder.AudioSource.VOICE_RECOGNITION,
            "DEFAULT" to MediaRecorder.AudioSource.DEFAULT,
            "CAMCORDER" to MediaRecorder.AudioSource.CAMCORDER,
        )
        for ((name, source) in sources) {
            probe(name, source, builtinMic)
        }
    }

    private fun probe(name: String, source: Int, target: AudioDeviceInfo?) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(SAMPLE_RATE)

        var record: AudioRecord? = null
        try {
            record = AudioRecord(
                source,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                Log.w(TAG, "probe src=$name state=${record.state} — not initialized")
                return
            }

            val preferred = if (target != null) {
                runCatching { record.setPreferredDevice(target) }.getOrDefault(false)
            } else {
                false
            }

            record.startRecording()
            val buffer = ShortArray(800) // ~50 мс
            var sumSq = 0.0
            var peak = 0
            var samples = 0
            var nonzero = 0
            var reads = 0
            val startedAt = android.os.SystemClock.elapsedRealtime()
            while (android.os.SystemClock.elapsedRealtime() - startedAt < PROBE_MS) {
                val read = record.read(buffer, 0, buffer.size)
                if (read <= 0) break
                reads++
                for (i in 0 until read) {
                    val v = buffer[i].toInt()
                    if (v != 0) nonzero++
                    val a = abs(v)
                    if (a > peak) peak = a
                    sumSq += v.toDouble() * v
                }
                samples += read
            }
            val rms = if (samples > 0) sqrt(sumSq / samples).toInt() else -1
            val routed = record.routedDevice
            Log.i(
                TAG,
                "probe src=$name preferredSet=$preferred " +
                    "routed=${routed?.type}/${routed?.id}/${routed?.address} " +
                    "reads=$reads samples=$samples nonzero=$nonzero rms=$rms peak=$peak",
            )
        } catch (t: Throwable) {
            Log.w(TAG, "probe src=$name failed: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            runCatching { record?.stop() }
            runCatching { record?.release() }
        }
    }

    private fun typeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "BUILTIN_MIC"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT_SCO"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED_HEADSET"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB_DEVICE"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB_HEADSET"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "REMOTE_SUBMIX"
        AudioDeviceInfo.TYPE_TV_TUNER -> "TV_TUNER"
        28 -> "ECHO_REFERENCE" // TYPE_ECHO_REFERENCE(28) скрыт от SDK; 25 = REMOTE_SUBMIX
        AudioDeviceInfo.TYPE_FM_TUNER -> "FM_TUNER"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_UNKNOWN -> "UNKNOWN"
        else -> "TYPE$type"
    }
}
