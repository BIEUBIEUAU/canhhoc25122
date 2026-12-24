package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.AlarmStyle
import com.example.domain.StudySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "canh_hoc_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val AUTO_START = booleanPreferencesKey("auto_start_enabled")
        val FACE_CONFIRM_SEC = intPreferencesKey("face_confirm_sec")
        val SIREN_ENABLED = booleanPreferencesKey("siren_enabled")
        val ABSENT_TIMEOUT_SEC = intPreferencesKey("absent_timeout_sec")
        val HEAD_DOWN_TIMEOUT_SEC = intPreferencesKey("head_down_timeout_sec")
        val HEAD_DOWN_ANGLE_DEG = floatPreferencesKey("head_down_angle_deg")
        val CALIBRATED_PITCH_OFFSET = floatPreferencesKey("calibrated_pitch_offset_deg")
        val TOO_CLOSE_TIMEOUT_SEC = intPreferencesKey("too_close_timeout_sec")
        val TOO_CLOSE_RATIO = floatPreferencesKey("too_close_ratio")

        val SCENE_SCAN_ENABLED = booleanPreferencesKey("scene_scan_enabled")
        val SCENE_SCAN_INTERVAL_MIN = intPreferencesKey("scene_scan_interval_min")
        val AUTO_CYCLE_ENABLED = booleanPreferencesKey("auto_cycle_enabled")
        val CYCLE_STUDY_MINUTES = intPreferencesKey("cycle_study_minutes")
        val CYCLE_BREAK_MINUTES = intPreferencesKey("cycle_break_minutes")

        val HEAD_TILT_ENABLED = booleanPreferencesKey("head_tilt_enabled")
        val HEAD_TILT_ANGLE_DEG = floatPreferencesKey("head_tilt_angle_deg")
        val HEAD_TILT_TIMEOUT_SEC = intPreferencesKey("head_tilt_timeout_sec")
        val DROWSY_ENABLED = booleanPreferencesKey("drowsy_detection_enabled")
        val DROWSY_TIMEOUT_SEC = intPreferencesKey("drowsy_timeout_sec")
        val LOW_LIGHT_ENABLED = booleanPreferencesKey("low_light_warning_enabled")

        val ALARM_STYLE_CODE = stringPreferencesKey("alarm_style_code")
        val ALARM_VOLUME = floatPreferencesKey("alarm_volume")
        val POSTURE_SOUND_ENABLED = booleanPreferencesKey("posture_sound_enabled")
        val POSTURE_VOLUME = floatPreferencesKey("posture_volume")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")

        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_ABSENT_PHRASE = stringPreferencesKey("voice_absent_phrase")
        val VOICE_HEAD_DOWN_PHRASE = stringPreferencesKey("voice_head_down_phrase")
        val VOICE_TOO_CLOSE_PHRASE = stringPreferencesKey("voice_too_close_phrase")
        val VOICE_HEAD_TILT_PHRASE = stringPreferencesKey("voice_head_tilt_phrase")
        val VOICE_DROWSY_PHRASE = stringPreferencesKey("voice_drowsy_phrase")
        val VOICE_LOW_LIGHT_PHRASE = stringPreferencesKey("voice_low_light_phrase")
        val VOICE_BREAK_PHRASE = stringPreferencesKey("voice_break_phrase")
        val VOICE_WATER_PHRASE = stringPreferencesKey("voice_water_phrase")
        val VOICE_GOAL_PHRASE = stringPreferencesKey("voice_goal_phrase")

        val TARGET_MINUTES = intPreferencesKey("target_minutes")
        val EYE_BREAK_INTERVAL_MIN = intPreferencesKey("eye_break_interval_min")
        val EYE_BREAK_ENABLED = booleanPreferencesKey("eye_break_enabled")
        val WATER_INTERVAL_MIN = intPreferencesKey("water_reminder_interval_min")
        val WATER_ENABLED = booleanPreferencesKey("water_reminder_enabled")

        val POWER_SAVER_MODE = booleanPreferencesKey("power_saver_mode")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val NIGHT_FOCUS_MODE = booleanPreferencesKey("night_focus_mode")

        val PARENT_PIN_HASH = stringPreferencesKey("parent_pin_hash")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val LAST_SUBJECT = stringPreferencesKey("last_subject")
    }

    private fun readFrom(prefs: Preferences): StudySettings {
        val d = StudySettings()
        return StudySettings(
            autoStartEnabled = prefs[Keys.AUTO_START] ?: d.autoStartEnabled,
            faceConfirmSec = (prefs[Keys.FACE_CONFIRM_SEC] ?: d.faceConfirmSec).coerceIn(1, 10),
            sirenEnabled = prefs[Keys.SIREN_ENABLED] ?: d.sirenEnabled,
            absentTimeoutSec = (prefs[Keys.ABSENT_TIMEOUT_SEC] ?: d.absentTimeoutSec).coerceIn(2, 3600),
            headDownTimeoutSec = (prefs[Keys.HEAD_DOWN_TIMEOUT_SEC] ?: d.headDownTimeoutSec).coerceIn(5, 45),
            headDownAngleDeg = (prefs[Keys.HEAD_DOWN_ANGLE_DEG] ?: d.headDownAngleDeg).coerceIn(10f, 40f),
            calibratedPitchOffsetDeg = (prefs[Keys.CALIBRATED_PITCH_OFFSET] ?: d.calibratedPitchOffsetDeg).coerceIn(-35f, 35f),
            tooCloseTimeoutSec = (prefs[Keys.TOO_CLOSE_TIMEOUT_SEC] ?: d.tooCloseTimeoutSec).coerceIn(3, 20),
            tooCloseRatio = (prefs[Keys.TOO_CLOSE_RATIO] ?: d.tooCloseRatio).coerceIn(0.38f, 0.72f),
            sceneScanEnabled = prefs[Keys.SCENE_SCAN_ENABLED] ?: d.sceneScanEnabled,
            sceneScanIntervalMin = (prefs[Keys.SCENE_SCAN_INTERVAL_MIN] ?: d.sceneScanIntervalMin).coerceIn(1, 30),
            autoCycleEnabled = prefs[Keys.AUTO_CYCLE_ENABLED] ?: d.autoCycleEnabled,
            cycleStudyMinutes = (prefs[Keys.CYCLE_STUDY_MINUTES] ?: d.cycleStudyMinutes).coerceIn(1, 180),
            cycleBreakMinutes = (prefs[Keys.CYCLE_BREAK_MINUTES] ?: d.cycleBreakMinutes).coerceIn(1, 60),
            headTiltEnabled = prefs[Keys.HEAD_TILT_ENABLED] ?: d.headTiltEnabled,
            headTiltAngleDeg = (prefs[Keys.HEAD_TILT_ANGLE_DEG] ?: d.headTiltAngleDeg).coerceIn(12f, 35f),
            headTiltTimeoutSec = (prefs[Keys.HEAD_TILT_TIMEOUT_SEC] ?: d.headTiltTimeoutSec).coerceIn(5, 30),
            drowsyDetectionEnabled = prefs[Keys.DROWSY_ENABLED] ?: d.drowsyDetectionEnabled,
            drowsyTimeoutSec = (prefs[Keys.DROWSY_TIMEOUT_SEC] ?: d.drowsyTimeoutSec).coerceIn(2, 12),
            lowLightWarningEnabled = prefs[Keys.LOW_LIGHT_ENABLED] ?: d.lowLightWarningEnabled,
            alarmStyleCode = prefs[Keys.ALARM_STYLE_CODE] ?: AlarmStyle.CLASSIC_SIREN.code,
            alarmVolume = (prefs[Keys.ALARM_VOLUME] ?: d.alarmVolume).coerceIn(0f, 1f),
            postureSoundEnabled = prefs[Keys.POSTURE_SOUND_ENABLED] ?: d.postureSoundEnabled,
            postureVolume = (prefs[Keys.POSTURE_VOLUME] ?: d.postureVolume).coerceIn(0f, 1f),
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: d.vibrationEnabled,
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: d.voiceEnabled,
            voiceRate = (prefs[Keys.VOICE_RATE] ?: d.voiceRate).coerceIn(0.6f, 1.4f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: d.voicePitch).coerceIn(0.6f, 1.4f),
            voiceAbsentPhrase = prefs[Keys.VOICE_ABSENT_PHRASE] ?: d.voiceAbsentPhrase,
            voiceHeadDownPhrase = prefs[Keys.VOICE_HEAD_DOWN_PHRASE] ?: d.voiceHeadDownPhrase,
            voiceTooClosePhrase = prefs[Keys.VOICE_TOO_CLOSE_PHRASE] ?: d.voiceTooClosePhrase,
            voiceHeadTiltPhrase = prefs[Keys.VOICE_HEAD_TILT_PHRASE] ?: d.voiceHeadTiltPhrase,
            voiceDrowsyPhrase = prefs[Keys.VOICE_DROWSY_PHRASE] ?: d.voiceDrowsyPhrase,
            voiceLowLightPhrase = prefs[Keys.VOICE_LOW_LIGHT_PHRASE] ?: d.voiceLowLightPhrase,
            voiceBreakPhrase = prefs[Keys.VOICE_BREAK_PHRASE] ?: d.voiceBreakPhrase,
            voiceWaterPhrase = prefs[Keys.VOICE_WATER_PHRASE] ?: d.voiceWaterPhrase,
            voiceGoalPhrase = prefs[Keys.VOICE_GOAL_PHRASE] ?: d.voiceGoalPhrase,
            targetMinutes = prefs[Keys.TARGET_MINUTES] ?: d.targetMinutes,
            eyeBreakIntervalMin = (prefs[Keys.EYE_BREAK_INTERVAL_MIN] ?: d.eyeBreakIntervalMin).coerceIn(5, 60),
            eyeBreakEnabled = prefs[Keys.EYE_BREAK_ENABLED] ?: d.eyeBreakEnabled,
            waterReminderIntervalMin = (prefs[Keys.WATER_INTERVAL_MIN] ?: d.waterReminderIntervalMin).coerceIn(10, 90),
            waterReminderEnabled = prefs[Keys.WATER_ENABLED] ?: d.waterReminderEnabled,
            powerSaverMode = prefs[Keys.POWER_SAVER_MODE] ?: d.powerSaverMode,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: d.keepScreenOn,
            nightFocusMode = prefs[Keys.NIGHT_FOCUS_MODE] ?: d.nightFocusMode,
            parentPinHash = prefs[Keys.PARENT_PIN_HASH] ?: d.parentPinHash,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: d.activeProfileId,
            lastSubject = prefs[Keys.LAST_SUBJECT] ?: d.lastSubject,
        )
    }

    val settingsFlow: Flow<StudySettings> = context.settingsDataStore.data.map { readFrom(it) }

    suspend fun updateSettings(transform: (StudySettings) -> StudySettings) {
        context.settingsDataStore.edit { prefs ->
            val next = transform(readFrom(prefs))
            prefs[Keys.AUTO_START] = next.autoStartEnabled
            prefs[Keys.FACE_CONFIRM_SEC] = next.faceConfirmSec.coerceIn(1, 10)
            prefs[Keys.SIREN_ENABLED] = next.sirenEnabled
            prefs[Keys.ABSENT_TIMEOUT_SEC] = next.absentTimeoutSec.coerceIn(2, 3600)
            prefs[Keys.HEAD_DOWN_TIMEOUT_SEC] = next.headDownTimeoutSec.coerceIn(5, 45)
            prefs[Keys.HEAD_DOWN_ANGLE_DEG] = next.headDownAngleDeg.coerceIn(10f, 40f)
            prefs[Keys.CALIBRATED_PITCH_OFFSET] = next.calibratedPitchOffsetDeg.coerceIn(-35f, 35f)
            prefs[Keys.TOO_CLOSE_TIMEOUT_SEC] = next.tooCloseTimeoutSec.coerceIn(3, 20)
            prefs[Keys.TOO_CLOSE_RATIO] = next.tooCloseRatio.coerceIn(0.38f, 0.72f)
            prefs[Keys.SCENE_SCAN_ENABLED] = next.sceneScanEnabled
            prefs[Keys.SCENE_SCAN_INTERVAL_MIN] = next.sceneScanIntervalMin.coerceIn(1, 30)
            prefs[Keys.AUTO_CYCLE_ENABLED] = next.autoCycleEnabled
            prefs[Keys.CYCLE_STUDY_MINUTES] = next.cycleStudyMinutes.coerceIn(1, 180)
            prefs[Keys.CYCLE_BREAK_MINUTES] = next.cycleBreakMinutes.coerceIn(1, 60)
            prefs[Keys.HEAD_TILT_ENABLED] = next.headTiltEnabled
            prefs[Keys.HEAD_TILT_ANGLE_DEG] = next.headTiltAngleDeg.coerceIn(12f, 35f)
            prefs[Keys.HEAD_TILT_TIMEOUT_SEC] = next.headTiltTimeoutSec.coerceIn(5, 30)
            prefs[Keys.DROWSY_ENABLED] = next.drowsyDetectionEnabled
            prefs[Keys.DROWSY_TIMEOUT_SEC] = next.drowsyTimeoutSec.coerceIn(2, 12)
            prefs[Keys.LOW_LIGHT_ENABLED] = next.lowLightWarningEnabled
            prefs[Keys.ALARM_STYLE_CODE] = next.alarmStyleCode
            prefs[Keys.ALARM_VOLUME] = next.alarmVolume.coerceIn(0f, 1f)
            prefs[Keys.POSTURE_SOUND_ENABLED] = next.postureSoundEnabled
            prefs[Keys.POSTURE_VOLUME] = next.postureVolume.coerceIn(0f, 1f)
            prefs[Keys.VIBRATION_ENABLED] = next.vibrationEnabled
            prefs[Keys.VOICE_ENABLED] = next.voiceEnabled
            prefs[Keys.VOICE_RATE] = next.voiceRate.coerceIn(0.6f, 1.4f)
            prefs[Keys.VOICE_PITCH] = next.voicePitch.coerceIn(0.6f, 1.4f)
            prefs[Keys.VOICE_ABSENT_PHRASE] = next.voiceAbsentPhrase
            prefs[Keys.VOICE_HEAD_DOWN_PHRASE] = next.voiceHeadDownPhrase
            prefs[Keys.VOICE_TOO_CLOSE_PHRASE] = next.voiceTooClosePhrase
            prefs[Keys.VOICE_HEAD_TILT_PHRASE] = next.voiceHeadTiltPhrase
            prefs[Keys.VOICE_DROWSY_PHRASE] = next.voiceDrowsyPhrase
            prefs[Keys.VOICE_LOW_LIGHT_PHRASE] = next.voiceLowLightPhrase
            prefs[Keys.VOICE_BREAK_PHRASE] = next.voiceBreakPhrase
            prefs[Keys.VOICE_WATER_PHRASE] = next.voiceWaterPhrase
            prefs[Keys.VOICE_GOAL_PHRASE] = next.voiceGoalPhrase
            prefs[Keys.TARGET_MINUTES] = next.targetMinutes.coerceIn(0, 240)
            prefs[Keys.EYE_BREAK_INTERVAL_MIN] = next.eyeBreakIntervalMin.coerceIn(5, 60)
            prefs[Keys.EYE_BREAK_ENABLED] = next.eyeBreakEnabled
            prefs[Keys.WATER_INTERVAL_MIN] = next.waterReminderIntervalMin.coerceIn(10, 90)
            prefs[Keys.WATER_ENABLED] = next.waterReminderEnabled
            prefs[Keys.POWER_SAVER_MODE] = next.powerSaverMode
            prefs[Keys.KEEP_SCREEN_ON] = next.keepScreenOn
            prefs[Keys.NIGHT_FOCUS_MODE] = next.nightFocusMode
            prefs[Keys.PARENT_PIN_HASH] = next.parentPinHash
            prefs[Keys.ACTIVE_PROFILE_ID] = next.activeProfileId
            prefs[Keys.LAST_SUBJECT] = next.lastSubject
        }
    }
}
