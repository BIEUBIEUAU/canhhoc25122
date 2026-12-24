package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceEngineStatus {
    INITIALIZING,
    READY_VI,
    FALLBACK_DEFAULT,
    MISSING_VI_PACK,
    ERROR,
}

/**
 * Offline Vietnamese voice reminder engine backed by Android TextToSpeech.
 * Never crashes if TTS engine or Vietnamese language pack is missing; reports live status
 * so AlertAudioManager can fall back cleanly to synthesized chimes.
 */
class VietnameseVoiceManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _status = MutableStateFlow(VoiceEngineStatus.INITIALIZING)
    val status: StateFlow<VoiceEngineStatus> = _status.asStateFlow()

    private val _statusTextVi = MutableStateFlow("Đang khởi tạo giọng đọc tiếng Việt...")
    val statusTextVi: StateFlow<String> = _statusTextVi.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (_: Throwable) {
            _status.value = VoiceEngineStatus.ERROR
            _statusTextVi.value = "Thiết bị chưa hỗ trợ TextToSpeech"
        }
    }

    override fun onInit(initStatus: Int) {
        if (initStatus != TextToSpeech.SUCCESS) {
            isInitialized = false
            _status.value = VoiceEngineStatus.ERROR
            _statusTextVi.value = "Không khởi tạo được bộ đọc giọng nói"
            return
        }

        val engine = tts ?: return
        try {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        } catch (_: Throwable) {
        }

        val viLocale = Locale.forLanguageTag("vi-VN")
        val langResult = try {
            engine.setLanguage(viLocale)
        } catch (_: Throwable) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }

        when (langResult) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                isInitialized = true
                _status.value = VoiceEngineStatus.READY_VI
                _statusTextVi.value = "Giọng tiếng Việt sẵn sàng (ngoại tuyến)"
            }
            TextToSpeech.LANG_MISSING_DATA,
            TextToSpeech.LANG_NOT_SUPPORTED -> {
                isInitialized = false
                _status.value = VoiceEngineStatus.MISSING_VI_PACK
                _statusTextVi.value = "Chưa có gói giọng tiếng Việt trên máy (tự dùng chuông thay thế)"
            }
            else -> {
                isInitialized = false
                _status.value = VoiceEngineStatus.FALLBACK_DEFAULT
                _statusTextVi.value = "Đang dùng giọng dự phòng của hệ thống"
            }
        }
    }

    /**
     * Speaks a Vietnamese prompt immediately (flushing prior reminder).
     * Returns true if TTS accepted the utterance, false if caller should play chime fallback.
     */
    fun speak(
        text: String,
        rate: Float = 0.96f,
        pitch: Float = 1.05f,
        interrupt: Boolean = true,
    ): Boolean {
        if (text.isBlank() || !isInitialized) return false
        val engine = tts ?: return false
        return try {
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
            engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
            val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val res = engine.speak(text, mode, null, "canh_hoc_${System.currentTimeMillis()}")
            res == TextToSpeech.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun openTtsSettings() {
        try {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    fun isVietnameseReady(): Boolean = _status.value == VoiceEngineStatus.READY_VI

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
        isInitialized = false
    }
}
