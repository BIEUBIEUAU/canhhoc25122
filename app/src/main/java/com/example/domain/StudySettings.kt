package com.example.domain

import com.example.audio.AlarmStyle

data class StudySettings(
    val autoStartEnabled: Boolean = true,
    val faceConfirmSec: Int = 2,
    val sirenEnabled: Boolean = true,
    val absentTimeoutSec: Int = 10,
    val headDownTimeoutSec: Int = 15,
    val headDownAngleDeg: Float = 20f,
    val calibratedPitchOffsetDeg: Float = 0f,
    val tooCloseTimeoutSec: Int = 5,
    val tooCloseRatio: Float = 0.52f,
    // Scene scan anti-move settings
    val sceneScanEnabled: Boolean = true,
    val sceneScanIntervalMin: Int = 5,
    // Auto-alternating study & break cycle
    val autoCycleEnabled: Boolean = false,
    val cycleStudyMinutes: Int = 25,
    val cycleBreakMinutes: Int = 5,
    // New posture & environment detection
    val headTiltEnabled: Boolean = true,
    val headTiltAngleDeg: Float = 20f,
    val headTiltTimeoutSec: Int = 12,
    val drowsyDetectionEnabled: Boolean = true,
    val drowsyTimeoutSec: Int = 4,
    val lowLightWarningEnabled: Boolean = true,
    // Audio & alarm styles
    val alarmStyleCode: String = AlarmStyle.CLASSIC_SIREN.code,
    val alarmVolume: Float = 0.85f,
    val postureSoundEnabled: Boolean = true,
    val postureVolume: Float = 0.55f,
    val vibrationEnabled: Boolean = true,
    // Vietnamese Voice (TextToSpeech)
    val voiceEnabled: Boolean = true,
    val voiceRate: Float = 0.96f,
    val voicePitch: Float = 1.05f,
    val voiceAbsentPhrase: String = "Con đi đâu rồi, quay lại bàn học nhé!",
    val voiceHeadDownPhrase: String = "Con ngồi thẳng lưng và ngẩng đầu lên nhé!",
    val voiceTooClosePhrase: String = "Con ngồi xa màn hình một chút để bảo vệ mắt nhé!",
    val voiceHeadTiltPhrase: String = "Con giữ thẳng đầu khi viết bài nhé!",
    val voiceDrowsyPhrase: String = "Con hơi buồn ngủ rồi, hít thở sâu hoặc nghỉ một chút nhé!",
    val voiceLowLightPhrase: String = "Phòng hơi tối rồi, con nhờ ba mẹ bật thêm đèn bàn nhé!",
    val voiceBreakPhrase: String = "Con học rất tốt rồi, đến giờ nghỉ giải lao thư giãn mắt nhé!",
    val voiceWaterPhrase: String = "Con nhớ uống một ngụm nước và vươn vai cho thoải mái nhé!",
    val voiceGoalPhrase: String = "Chúc mừng con đã hoàn thành mục tiêu buổi học hôm nay!",
    val voiceSceneMovedPhrase: String = "Khung cảnh có thay đổi, có thể điện thoại đã bị di chuyển!",
    val voiceCycleBreakStartPhrase: String = "Hết giờ học rồi, đến giờ nghỉ giải lao theo chu kỳ nhé!",
    val voiceCycleStudyStartPhrase: String = "Hết giờ nghỉ giải lao rồi, con quay lại bàn học tiếp nhé!",
    // Study rhythm reminders
    val targetMinutes: Int = 0, // 0 = unlimited, else 25/45/60/90
    val eyeBreakIntervalMin: Int = 25, // 0 = disabled
    val eyeBreakEnabled: Boolean = true,
    val waterReminderIntervalMin: Int = 35,
    val waterReminderEnabled: Boolean = true,
    // Power & display
    val powerSaverMode: Boolean = true,
    val keepScreenOn: Boolean = true,
    val nightFocusMode: Boolean = false,
    // Parent security
    val parentPinHash: String = "",
    // Active child profile
    val activeProfileId: Long = 1L,
    val lastSubject: String = "Tự do",
) {
    val isPinEnabled: Boolean get() = parentPinHash.isNotBlank()
    val alarmStyle: AlarmStyle get() = AlarmStyle.fromCode(alarmStyleCode)
}

object StudySubjects {
    val defaults = listOf(
        "Tự do",
        "Toán",
        "Tiếng Việt",
        "Tiếng Anh",
        "Đọc sách",
        "Khoa học",
        "Luyện chữ",
    )
}
