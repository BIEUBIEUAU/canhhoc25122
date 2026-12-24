package com.example.domain

import com.example.vision.CameraHealth
import com.example.vision.FaceDetectionSnapshot
import com.example.vision.SceneStatus

enum class MonitorPhase {
    IDLE,
    STUDYING,
    AUTO_BREAK,
    PAUSED_BY_PARENT,
    ABSENT_WARNING,
    ABSENT_ALARM,
    CAMERA_INTERRUPTED,
}

enum class FacePresenceState(val labelVi: String) {
    CONFIRMING("Đang xác nhận"),
    PRESENT("Có mặt"),
    ABSENT("Không có mặt"),
}

enum class PostureAlert {
    NONE,
    HEAD_DOWN_PENDING,
    HEAD_DOWN_WARNING,
    TOO_CLOSE_PENDING,
    TOO_CLOSE_WARNING,
    HEAD_TILT_PENDING,
    HEAD_TILT_WARNING,
    DROWSY_PENDING,
    DROWSY_WARNING,
}

enum class VoiceCueType {
    ABSENT,
    HEAD_DOWN,
    TOO_CLOSE,
    HEAD_TILT,
    DROWSY,
    LOW_LIGHT,
    EYE_BREAK,
    WATER_STRETCH,
    GOAL_REACHED,
    SCENE_MOVED,
    CYCLE_BREAK_START,
    CYCLE_STUDY_START,
}

enum class MonitorEventType(val code: String, val labelVi: String) {
    SESSION_START("SESSION_START", "Bắt đầu buổi học"),
    SESSION_PAUSE("SESSION_PAUSE", "Phụ huynh cho nghỉ"),
    SESSION_RESUME("SESSION_RESUME", "Tiếp tục học"),
    SESSION_END("SESSION_END", "Kết thúc buổi học"),
    ABSENT_ALERT("ABSENT_ALERT", "Cảnh báo rời vị trí"),
    ABSENT_RECOVERED("ABSENT_RECOVERED", "Đã quay lại bàn học"),
    POSTURE_HEAD_DOWN("POSTURE_HEAD_DOWN", "Nhắc cúi đầu quá lâu"),
    POSTURE_TOO_CLOSE("POSTURE_TOO_CLOSE", "Nhắc ngồi quá gần"),
    POSTURE_HEAD_TILT("POSTURE_HEAD_TILT", "Nhắc nghiêng đầu lâu"),
    POSTURE_DROWSY("POSTURE_DROWSY", "Nhắc buồn ngủ / nhắm mắt"),
    LOW_LIGHT_WARNING("LOW_LIGHT_WARNING", "Nhắc bật đèn (thiếu sáng)"),
    EYE_BREAK_REMINDER("EYE_BREAK_REMINDER", "Nhắc giải lao bảo vệ mắt"),
    WATER_REMINDER("WATER_REMINDER", "Nhắc uống nước & vươn vai"),
    GOAL_REACHED("GOAL_REACHED", "Hoàn thành mục tiêu buổi học"),
    CAMERA_INTERRUPTED("CAMERA_INTERRUPTED", "Camera bị che / gián đoạn"),
    CAMERA_RECOVERED("CAMERA_RECOVERED", "Camera hoạt động lại"),
    SCENE_CALIBRATED("SCENE_CALIBRATED", "Đã lưu mốc khung cảnh"),
    SCENE_MOVED("SCENE_MOVED", "Khung cảnh: Phát hiện thay đổi"),
    AUTO_BREAK_START("AUTO_BREAK_START", "Bắt đầu nghỉ giải lao tự động"),
    AUTO_BREAK_END("AUTO_BREAK_END", "Hết giờ nghỉ, quay lại học");

    companion object {
        fun fromCode(code: String): MonitorEventType =
            entries.firstOrNull { it.code == code } ?: SESSION_START
    }
}

data class EngineEvent(
    val type: MonitorEventType,
    val detail: String,
    val timestampMs: Long,
)

data class EngineOutput(
    val phase: MonitorPhase,
    val postureAlert: PostureAlert,
    val studyDurationMs: Long,
    val breakDurationMs: Long,
    val absentDurationMs: Long,
    val absentAlertCount: Int,
    val postureAlertCount: Int,
    val headDownCount: Int,
    val tooCloseCount: Int,
    val headTiltCount: Int,
    val drowsyCount: Int,
    val lowLightCount: Int,
    val breakReminderCount: Int,
    val cameraInterruptCount: Int,
    val absentCountdownMs: Long,
    val sirenRemainingMs: Long,
    val facePresenceState: FacePresenceState,
    val faceConfirmProgress: Float,
    val cycleRemainingMs: Long,
    val cycleModeActive: Boolean,
    val headDownElapsedMs: Long,
    val tooCloseElapsedMs: Long,
    val headTiltElapsedMs: Long,
    val drowsyElapsedMs: Long,
    val autoStartProgress: Float,
    val lowLightActive: Boolean,
    val goalReached: Boolean,
    val sirenShouldRing: Boolean,
    val postureChimeTrigger: Boolean,
    val goalChimeTrigger: Boolean,
    val voiceCue: VoiceCueType?,
    val events: List<EngineEvent>,
    val statusHeadlineVi: String,
    val statusDetailVi: String,
)

data class MonitorUiState(
    val phase: MonitorPhase = MonitorPhase.IDLE,
    val postureAlert: PostureAlert = PostureAlert.NONE,
    val cameraHealth: CameraHealth = CameraHealth.WAITING_PERMISSION,
    val cameraErrorMessage: String? = null,
    val latestSnapshot: FaceDetectionSnapshot = FaceDetectionSnapshot(),
    val hasCameraPermission: Boolean = false,
    val currentSessionId: Long? = null,
    val sessionStartedAtMs: Long = 0L,
    val sessionAutoStarted: Boolean = false,
    val studyDurationSec: Long = 0L,
    val breakDurationSec: Long = 0L,
    val absentDurationSec: Long = 0L,
    val absentAlertCount: Int = 0,
    val postureAlertCount: Int = 0,
    val headDownCount: Int = 0,
    val tooCloseCount: Int = 0,
    val headTiltCount: Int = 0,
    val drowsyCount: Int = 0,
    val lowLightCount: Int = 0,
    val breakReminderCount: Int = 0,
    val cameraInterruptCount: Int = 0,
    val absentElapsedSec: Float = 0f,
    val sirenRemainingSec: Float = 0f,
    val facePresenceState: FacePresenceState = FacePresenceState.CONFIRMING,
    val faceConfirmProgress: Float = 0f,
    val sceneStatus: SceneStatus = SceneStatus.IDLE,
    val sceneDiffPercent: Int = 0,
    val sceneCalibSecondsLeft: Int = 0,
    val cycleRemainingSec: Long = 0L,
    val cycleModeActive: Boolean = false,
    val headDownElapsedSec: Float = 0f,
    val tooCloseElapsedSec: Float = 0f,
    val headTiltElapsedSec: Float = 0f,
    val drowsyElapsedSec: Float = 0f,
    val autoStartProgress: Float = 0f,
    val lowLightActive: Boolean = false,
    val goalReached: Boolean = false,
    val sirenActive: Boolean = false,
    val sirenMutedByUser: Boolean = false,
    val sirenTestSecondsLeft: Int = 0,
    val touchLocked: Boolean = false,
    val activeScheduleLabel: String? = null,
    val reminderBannerVi: String? = null,
    val statusHeadlineVi: String = "Sẵn sàng giám sát",
    val statusDetailVi: String = "Hướng camera trước về bàn học để bắt đầu",
    val lastSessionSavedBanner: String? = null,
    val calibrationMessage: String? = null,
    val starsPreview: Int = 0,
)
