package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

enum class AlarmStyle(val code: String, val labelVi: String) {
    CLASSIC_SIREN("CLASSIC_SIREN", "Còi hai tông"),
    URGENT_BEEP("URGENT_BEEP", "Bíp dồn dập"),
    SOFT_BELL("SOFT_BELL", "Chuông trường học");

    companion object {
        fun fromCode(code: String): AlarmStyle =
            entries.firstOrNull { it.code == code } ?: CLASSIC_SIREN
    }
}

/**
 * Offline PCM audio synthesizer using Android AudioTrack.
 * Supports 3 selectable alarm styles, gentle posture chime, celebratory goal chime,
 * and exact 5-second siren test mode with live countdown callback.
 */
class AlertAudioManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    private var sirenJob: Job? = null
    private var testJob: Job? = null
    private var chimeJob: Job? = null

    @Volatile private var sirenVolume: Float = 0.85f
    @Volatile private var activeAlarmStyle: AlarmStyle = AlarmStyle.CLASSIC_SIREN
    @Volatile private var isSirenPlaying: Boolean = false

    fun updateSirenVolume(volume: Float) {
        sirenVolume = volume.coerceIn(0f, 1f)
    }

    fun startSiren(volume: Float, vibrate: Boolean, style: AlarmStyle = AlarmStyle.CLASSIC_SIREN) {
        sirenVolume = volume.coerceIn(0f, 1f)
        activeAlarmStyle = style
        if (sirenJob?.isActive == true) return
        stopTest()
        isSirenPlaying = true
        if (vibrate) vibratePattern()

        sirenJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val samplesPerCycle = (sampleRate * 0.85).toInt()
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(samplesPerCycle * 2)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val pcm = ShortArray(samplesPerCycle)
                while (isActive && isSirenPlaying) {
                    val vol = sirenVolume
                    val currentStyle = activeAlarmStyle
                    for (i in 0 until samplesPerCycle) {
                        val t = i.toDouble() / sampleRate
                        val sample = when (currentStyle) {
                            AlarmStyle.CLASSIC_SIREN -> {
                                val freq = if (i < samplesPerCycle / 2) 920.0 else 1240.0
                                val env = when {
                                    i < 220 -> i / 220.0
                                    i > samplesPerCycle - 220 -> (samplesPerCycle - i) / 220.0
                                    else -> 1.0
                                }
                                sin(2.0 * PI * freq * t) * 0.72 * vol * env
                            }
                            AlarmStyle.URGENT_BEEP -> {
                                val seg = samplesPerCycle / 4
                                val pos = i % seg
                                if (pos < seg * 0.55) {
                                    val env = if (pos < 120) pos / 120.0 else if (pos > seg * 0.55 - 120) (seg * 0.55 - pos) / 120.0 else 1.0
                                    sin(2.0 * PI * 1480.0 * t) * 0.72 * vol * env
                                } else {
                                    0.0
                                }
                            }
                            AlarmStyle.SOFT_BELL -> {
                                val env = (1.0 - i.toDouble() / samplesPerCycle).let { it * it }
                                (sin(2.0 * PI * 659.25 * t) * 0.55 + sin(2.0 * PI * 1318.5 * t) * 0.25) * vol * env
                            }
                        }
                        pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {
            } finally {
                isSirenPlaying = false
                try {
                    track?.pause()
                    track?.flush()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopSiren() {
        isSirenPlaying = false
        sirenJob?.cancel()
        sirenJob = null
    }

    fun testSiren5s(
        volume: Float,
        vibrate: Boolean,
        style: AlarmStyle = AlarmStyle.CLASSIC_SIREN,
        onSecondsLeft: (Int) -> Unit,
        onFinished: () -> Unit,
    ) {
        stopSiren()
        stopTest()
        startSiren(volume, vibrate, style)
        testJob = scope.launch {
            try {
                for (sec in 5 downTo 1) {
                    onSecondsLeft(sec)
                    delay(1000L)
                }
            } finally {
                stopSiren()
                onSecondsLeft(0)
                onFinished()
            }
        }
    }

    fun stopTest() {
        testJob?.cancel()
        testJob = null
    }

    fun playPostureChime(volume: Float, vibrate: Boolean) {
        playToneSequence(
            freqs = listOf(523.25 to 0.20, 659.25 to 0.30),
            volume = volume * 0.65f,
            vibrate = vibrate,
            usage = AudioAttributes.USAGE_NOTIFICATION_EVENT
        )
    }

    fun playGoalCelebrationChime(volume: Float, vibrate: Boolean) {
        playToneSequence(
            freqs = listOf(523.25 to 0.16, 659.25 to 0.16, 783.99 to 0.18, 1046.5 to 0.36),
            volume = volume * 0.72f,
            vibrate = vibrate,
            usage = AudioAttributes.USAGE_NOTIFICATION_EVENT
        )
    }

    private fun playToneSequence(
        freqs: List<Pair<Double, Double>>,
        volume: Float,
        vibrate: Boolean,
        usage: Int,
    ) {
        if (chimeJob?.isActive == true) return
        if (vibrate) vibrateShort()
        val safeVol = volume.coerceIn(0f, 1f)
        if (safeVol <= 0.01f) return

        chimeJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val gapSamples = (sampleRate * 0.045).toInt()
                val noteLengths = freqs.map { (sampleRate * it.second).toInt().coerceAtLeast(300) }
                val total = noteLengths.sum() + gapSamples * (freqs.size - 1).coerceAtLeast(0)
                val pcm = ShortArray(total)
                var cursor = 0
                freqs.forEachIndexed { idx, (freq, _) ->
                    val len = noteLengths[idx]
                    for (i in 0 until len) {
                        val t = i.toDouble() / sampleRate
                        val attack = if (i < 260) i / 260.0 else 1.0
                        val decay = 1.0 - i.toDouble() / len
                        val sample = sin(2.0 * PI * freq * t) * 0.65 * safeVol * attack * decay
                        pcm[cursor + i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    cursor += len + gapSamples
                }

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(usage)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                delay((total * 1000L / sampleRate) + 120L)
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun vibrateShort() {
        try {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(180L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibratePattern() {
        try {
            val vibrator = getVibrator() ?: return
            val pattern = longArrayOf(0L, 280L, 180L, 280L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (_: Throwable) {
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun release() {
        stopTest()
        stopSiren()
        chimeJob?.cancel()
        scope.cancel()
    }
}
