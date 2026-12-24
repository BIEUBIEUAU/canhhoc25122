package com.example.domain

import com.example.vision.CameraHealth
import com.example.vision.FaceDetectionSnapshot
import kotlin.math.abs

/**
 * Pure, deterministic state machine controlling study monitoring rules:
 * - 2-second face presence stabilization (hysteresis) for both losing and regaining face
 * - Separate on-screen absent warning (after confirm) vs parent-configured siren delay & toggle
 * - Covered camera interruption & lost frames (never counted as absent)
 * - Low-light warning (separate from covered camera)
 * - Head down (pitch X), too close (width ratio), head tilt (roll Z), drowsiness (eye-open prob)
 * - Auto-alternating study & break cycle (separate from parent manual pause)
 * - Pomodoro eye-rest reminder, water/stretch reminder, session goal celebration
 * - Vietnamese voice cue dispatch triggers
 */
class StudyMonitorEngine {

    var phase: MonitorPhase = MonitorPhase.IDLE
        private set
    var postureAlert: PostureAlert = PostureAlert.NONE
        private set
    var facePresenceState: FacePresenceState = FacePresenceState.CONFIRMING
        private set

    var sessionActive: Boolean = false
        private set
    var sessionAutoStarted: Boolean = false
        private set

    var studyDurationMs: Long = 0L
        private set
    var breakDurationMs: Long = 0L
        private set
    var absentDurationMs: Long = 0L
        private set

    var absentAlertCount: Int = 0
        private set
    var postureAlertCount: Int = 0
        private set
    var headDownCount: Int = 0
        private set
    var tooCloseCount: Int = 0
        private set
    var headTiltCount: Int = 0
        private set
    var drowsyCount: Int = 0
        private set
    var lowLightCount: Int = 0
        private set
    var breakReminderCount: Int = 0
        private set
    var cameraInterruptCount: Int = 0
        private set

    private var autoStartAccumMs: Long = 0L
    private var absentAccumMs: Long = 0L
    private var headDownAccumMs: Long = 0L
    private var tooCloseAccumMs: Long = 0L
    private var headTiltAccumMs: Long = 0L
    private var drowsyAccumMs: Long = 0L
    private var lowLightAccumMs: Long = 0L
    private var coveredAccumMs: Long = 0L

    // Face confirmation hysteresis state
    private var faceConfirmAccumMs: Long = 0L
    private var pendingTargetPresence: FacePresenceState? = null
    private var faceInitializedInSession: Boolean = false

    // Auto study/break cycle accumulators
    private var cycleStudyAccumMs: Long = 0L
    private var cycleBreakAccumMs: Long = 0L

    private var headDownAlertedThisEpisode = false
    private var tooCloseAlertedThisEpisode = false
    private var headTiltAlertedThisEpisode = false
    private var drowsyAlertedThisEpisode = false
    private var lowLightAlertedThisEpisode = false
    private var cameraInterruptedLogged = false
    private var absentAlertedThisEpisode = false
    private var goalReachedLogged = false

    private var nextEyeBreakAtMs: Long = 0L
    private var nextWaterAtMs: Long = 0L
    private var lastPostureChimeMs: Long = -60_000L
    private var lastVoiceMs: Long = -60_000L

    var sirenMutedByUser: Boolean = false
        private set

    private val autoStartThresholdMs = 1500L
    private val coveredDebounceMs = 1500L
    private val lowLightDebounceMs = 4000L
    private val postureChimeCooldownMs = 18_000L
    private val voiceCooldownMs = 12_000L

    fun startManual(nowMs: Long): EngineEvent {
        resetCounters()
        sessionActive = true
        sessionAutoStarted = false
        phase = MonitorPhase.STUDYING
        facePresenceState = FacePresenceState.CONFIRMING
        faceInitializedInSession = false
        sirenMutedByUser = false
        return EngineEvent(MonitorEventType.SESSION_START, "Bắt đầu thủ công", nowMs)
    }

    fun pauseByParent(nowMs: Long): EngineEvent? {
        if (!sessionActive || phase == MonitorPhase.PAUSED_BY_PARENT) return null
        phase = MonitorPhase.PAUSED_BY_PARENT
        postureAlert = PostureAlert.NONE
        clearEpisodeAccumulators()
        sirenMutedByUser = false
        return EngineEvent(MonitorEventType.SESSION_PAUSE, "Phụ huynh tạm nghỉ giám sát", nowMs)
    }

    fun resumeByParent(nowMs: Long): EngineEvent? {
        if (!sessionActive || phase != MonitorPhase.PAUSED_BY_PARENT) return null
        phase = MonitorPhase.STUDYING
        facePresenceState = FacePresenceState.CONFIRMING
        faceInitializedInSession = false
        clearEpisodeAccumulators()
        sirenMutedByUser = false
        return EngineEvent(MonitorEventType.SESSION_RESUME, "Tiếp tục giám sát buổi học", nowMs)
    }

    fun endSession(nowMs: Long): EngineEvent? {
        if (!sessionActive) return null
        val event = EngineEvent(
            MonitorEventType.SESSION_END,
            "Học ${studyDurationMs / 1000}s • Nghỉ ${breakDurationMs / 1000}s • Rời $absentAlertCount lần",
            nowMs
        )
        sessionActive = false
        sessionAutoStarted = false
        phase = MonitorPhase.IDLE
        postureAlert = PostureAlert.NONE
        facePresenceState = FacePresenceState.CONFIRMING
        faceInitializedInSession = false
        clearEpisodeAccumulators()
        cycleStudyAccumMs = 0L
        cycleBreakAccumMs = 0L
        coveredAccumMs = 0L
        sirenMutedByUser = false
        cameraInterruptedLogged = false
        goalReachedLogged = false
        return event
    }

    fun setSirenMuted(muted: Boolean) {
        sirenMutedByUser = muted
    }

    fun computeStarsEarned(targetMinutes: Int): Int {
        val studyMin = studyDurationMs / 60_000L
        var stars = (studyMin / 15L).toInt()
        if (targetMinutes > 0 && goalReachedLogged) stars += 1
        if (studyMin >= 15L && absentAlertCount <= 1) stars += 1
        return stars
    }

    private fun clearEpisodeAccumulators() {
        autoStartAccumMs = 0L
        absentAccumMs = 0L
        faceConfirmAccumMs = 0L
        pendingTargetPresence = null
        headDownAccumMs = 0L
        tooCloseAccumMs = 0L
        headTiltAccumMs = 0L
        drowsyAccumMs = 0L
        lowLightAccumMs = 0L
        absentAlertedThisEpisode = false
        headDownAlertedThisEpisode = false
        tooCloseAlertedThisEpisode = false
        headTiltAlertedThisEpisode = false
        drowsyAlertedThisEpisode = false
        lowLightAlertedThisEpisode = false
    }

    fun resetCounters() {
        studyDurationMs = 0L
        breakDurationMs = 0L
        absentDurationMs = 0L
        absentAlertCount = 0
        postureAlertCount = 0
        headDownCount = 0
        tooCloseCount = 0
        headTiltCount = 0
        drowsyCount = 0
        lowLightCount = 0
        breakReminderCount = 0
        cameraInterruptCount = 0
        coveredAccumMs = 0L
        cycleStudyAccumMs = 0L
        cycleBreakAccumMs = 0L
        cameraInterruptedLogged = false
        goalReachedLogged = false
        nextEyeBreakAtMs = 0L
        nextWaterAtMs = 0L
        sirenMutedByUser = false
        postureAlert = PostureAlert.NONE
        facePresenceState = FacePresenceState.CONFIRMING
        faceInitializedInSession = false
        clearEpisodeAccumulators()
    }

    fun tick(
        nowMs: Long,
        deltaMs: Long,
        snapshot: FaceDetectionSnapshot,
        cameraHealth: CameraHealth,
        settings: StudySettings,
        frameStale: Boolean,
    ): EngineOutput {
        val dt = deltaMs.coerceIn(0L, 2000L)
        val events = mutableListOf<EngineEvent>()
        var triggerPostureChime = false
        var triggerGoalChime = false
        var voiceCue: VoiceCueType? = null

        val hasFace = snapshot.faceCount > 0
        val confirmThresholdMs = settings.faceConfirmSec.coerceIn(1, 10) * 1000L
        val absentTimeoutMs = settings.absentTimeoutSec.coerceIn(2, 3600) * 1000L
        val cycleStudyLimitMs = settings.cycleStudyMinutes.coerceIn(1, 180) * 60_000L
        val cycleBreakLimitMs = settings.cycleBreakMinutes.coerceIn(1, 60) * 60_000L

        // Debounce covered camera frame detection (unless a face is actively visible)
        if (!hasFace && snapshot.isLikelyCovered && cameraHealth == CameraHealth.ACTIVE) {
            coveredAccumMs += dt
        } else if (hasFace || !snapshot.isLikelyCovered) {
            coveredAccumMs = 0L
        }

        val isCameraInterrupted =
            cameraHealth == CameraHealth.COVERED ||
                cameraHealth == CameraHealth.NO_FRAMES ||
                cameraHealth == CameraHealth.ERROR ||
                frameStale ||
                coveredAccumMs >= coveredDebounceMs

        // Rule 1: Parent manual break ALWAYS wins (never auto-resumes, freezes cycle timers)
        if (phase == MonitorPhase.PAUSED_BY_PARENT) {
            breakDurationMs += dt
            val remainCycle = if (settings.autoCycleEnabled) {
                (cycleStudyLimitMs - cycleStudyAccumMs).coerceAtLeast(0L)
            } else {
                0L
            }
            return buildOutput(
                sirenShouldRing = false,
                postureChimeTrigger = false,
                goalChimeTrigger = false,
                voiceCue = null,
                events = events,
                headline = "Đang tạm nghỉ",
                detail = "Phụ huynh cho phép nghỉ — không tính giờ học và không tự động bắt đầu lại",
                confirmThresholdMs = confirmThresholdMs,
                absentTimeoutMs = absentTimeoutMs,
                cycleRemainingMs = remainCycle,
                cycleModeActive = settings.autoCycleEnabled,
            )
        }

        // Rule 2: Idle state (optionally auto-start on face detection)
        if (!sessionActive || phase == MonitorPhase.IDLE) {
            if (!isCameraInterrupted && hasFace && settings.autoStartEnabled) {
                autoStartAccumMs += dt
                if (autoStartAccumMs >= autoStartThresholdMs) {
                    resetCounters()
                    sessionActive = true
                    sessionAutoStarted = true
                    phase = MonitorPhase.STUDYING
                    facePresenceState = FacePresenceState.PRESENT
                    faceInitializedInSession = true
                    events.add(
                        EngineEvent(
                            MonitorEventType.SESSION_START,
                            "Tự động bắt đầu khi phát hiện khuôn mặt",
                            nowMs
                        )
                    )
                }
            } else {
                autoStartAccumMs = 0L
            }

            facePresenceState = when {
                isCameraInterrupted -> FacePresenceState.CONFIRMING
                hasFace -> FacePresenceState.PRESENT
                else -> FacePresenceState.CONFIRMING
            }

            val (headline, detail) = when {
                isCameraInterrupted -> "Camera bị gián đoạn" to "Kiểm tra ống kính có bị che hoặc mất tín hiệu không"
                cameraHealth == CameraHealth.WAITING_PERMISSION -> "Chờ cấp quyền camera" to "Cấp quyền camera trước để bắt đầu giám sát"
                cameraHealth == CameraHealth.STARTING -> "Đang mở camera trước..." to "Vui lòng chờ trong giây lát"
                hasFace && settings.autoStartEnabled -> "Đã phát hiện khuôn mặt" to "Tự động bắt đầu buổi học sau giây lát..."
                hasFace -> "Đã sẵn sàng" to "Nhấn Bắt đầu để tính giờ học"
                else -> "Sẵn sàng giám sát" to "Đưa khuôn mặt vào khung hình để tự động học hoặc nhấn Bắt đầu"
            }

            return buildOutput(
                sirenShouldRing = false,
                postureChimeTrigger = false,
                goalChimeTrigger = false,
                voiceCue = null,
                events = events,
                headline = headline,
                detail = detail,
                confirmThresholdMs = confirmThresholdMs,
                absentTimeoutMs = absentTimeoutMs,
                cycleRemainingMs = if (settings.autoCycleEnabled) cycleStudyLimitMs else 0L,
                cycleModeActive = settings.autoCycleEnabled,
            )
        }

        // Rule 2b: Auto-alternating break phase (separate from PAUSED_BY_PARENT)
        if (phase == MonitorPhase.AUTO_BREAK) {
            if (!settings.autoCycleEnabled) {
                phase = MonitorPhase.STUDYING
                cycleBreakAccumMs = 0L
                cycleStudyAccumMs = 0L
                facePresenceState = if (hasFace) FacePresenceState.PRESENT else FacePresenceState.CONFIRMING
                faceInitializedInSession = hasFace
                clearEpisodeAccumulators()
            } else {
                breakDurationMs += dt
                cycleBreakAccumMs += dt
                postureAlert = PostureAlert.NONE
                sirenMutedByUser = false
                facePresenceState = if (isCameraInterrupted) FacePresenceState.CONFIRMING
                else if (hasFace) FacePresenceState.PRESENT
                else FacePresenceState.ABSENT

                if (cycleBreakAccumMs >= cycleBreakLimitMs) {
                    phase = MonitorPhase.STUDYING
                    cycleBreakAccumMs = 0L
                    cycleStudyAccumMs = 0L
                    clearEpisodeAccumulators()
                    facePresenceState = if (hasFace) FacePresenceState.PRESENT else FacePresenceState.CONFIRMING
                    faceInitializedInSession = hasFace
                    events.add(
                        EngineEvent(
                            MonitorEventType.AUTO_BREAK_END,
                            "Hết ${settings.cycleBreakMinutes} phút nghỉ, tự quay lại học",
                            nowMs
                        )
                    )
                    lastVoiceMs = nowMs
                    return buildOutput(
                        sirenShouldRing = false,
                        postureChimeTrigger = true,
                        goalChimeTrigger = false,
                        voiceCue = VoiceCueType.CYCLE_STUDY_START,
                        events = events,
                        headline = "Hết giờ nghỉ — quay lại học!",
                        detail = "Chu kỳ học ${settings.cycleStudyMinutes} phút bắt đầu lại",
                        confirmThresholdMs = confirmThresholdMs,
                        absentTimeoutMs = absentTimeoutMs,
                        cycleRemainingMs = cycleStudyLimitMs,
                        cycleModeActive = true,
                    )
                }

                val remainBreakMs = (cycleBreakLimitMs - cycleBreakAccumMs).coerceAtLeast(0L)
                val remMin = remainBreakMs / 60_000L
                val remSec = (remainBreakMs % 60_000L) / 1000L
                return buildOutput(
                    sirenShouldRing = false,
                    postureChimeTrigger = false,
                    goalChimeTrigger = false,
                    voiceCue = null,
                    events = events,
                    headline = "Nghỉ giải lao tự động",
                    detail = "Còn ${"%02d:%02d".format(remMin, remSec)} — tạm dừng theo dõi rời vị trí, không hú còi",
                    confirmThresholdMs = confirmThresholdMs,
                    absentTimeoutMs = absentTimeoutMs,
                    cycleRemainingMs = remainBreakMs,
                    cycleModeActive = true,
                )
            }
        }

        // Rule 3: Camera interruption is strictly separate from leaving seat
        if (isCameraInterrupted) {
            if (!cameraInterruptedLogged) {
                cameraInterruptedLogged = true
                cameraInterruptCount++
                events.add(
                    EngineEvent(
                        MonitorEventType.CAMERA_INTERRUPTED,
                        when {
                            coveredAccumMs >= coveredDebounceMs || cameraHealth == CameraHealth.COVERED ->
                                "Camera bị che hoặc quá tối"
                            frameStale || cameraHealth == CameraHealth.NO_FRAMES ->
                                "Mất khung hình từ camera"
                            else -> "Lỗi kết nối camera"
                        },
                        nowMs
                    )
                )
            }
            phase = MonitorPhase.CAMERA_INTERRUPTED
            postureAlert = PostureAlert.NONE
            facePresenceState = FacePresenceState.CONFIRMING
            faceConfirmAccumMs = 0L
            pendingTargetPresence = null
            absentAccumMs = 0L
            headDownAccumMs = 0L
            tooCloseAccumMs = 0L
            headTiltAccumMs = 0L
            drowsyAccumMs = 0L

            val detail = when {
                coveredAccumMs >= coveredDebounceMs || cameraHealth == CameraHealth.COVERED ->
                    "Camera đang bị che hoặc quá tối — KHÔNG tính là rời vị trí"
                frameStale || cameraHealth == CameraHealth.NO_FRAMES ->
                    "Camera không trả khung hình mới — KHÔNG tính là rời vị trí"
                else -> "Camera gặp sự cố tạm thời — KHÔNG tính là rời vị trí"
            }
            val remainCycle = if (settings.autoCycleEnabled) {
                (cycleStudyLimitMs - cycleStudyAccumMs).coerceAtLeast(0L)
            } else {
                0L
            }
            return buildOutput(
                sirenShouldRing = false,
                postureChimeTrigger = false,
                goalChimeTrigger = false,
                voiceCue = null,
                events = events,
                headline = "Camera gián đoạn",
                detail = detail,
                confirmThresholdMs = confirmThresholdMs,
                absentTimeoutMs = absentTimeoutMs,
                cycleRemainingMs = remainCycle,
                cycleModeActive = settings.autoCycleEnabled,
            )
        }

        if (cameraInterruptedLogged) {
            cameraInterruptedLogged = false
            events.add(EngineEvent(MonitorEventType.CAMERA_RECOVERED, "Camera đã hoạt động bình thường", nowMs))
        }

        // Low-light warning (separate from camera interruption!)
        if (settings.lowLightWarningEnabled && snapshot.isLowLight) {
            lowLightAccumMs += dt
            if (lowLightAccumMs >= lowLightDebounceMs && !lowLightAlertedThisEpisode) {
                lowLightAlertedThisEpisode = true
                lowLightCount++
                events.add(
                    EngineEvent(
                        MonitorEventType.LOW_LIGHT_WARNING,
                        "Độ sáng thấp (${snapshot.avgLuma.toInt()}/255)",
                        nowMs
                    )
                )
                if (nowMs - lastVoiceMs >= voiceCooldownMs) {
                    lastVoiceMs = nowMs
                    voiceCue = VoiceCueType.LOW_LIGHT
                }
            }
        } else {
            lowLightAccumMs = (lowLightAccumMs - dt * 2).coerceAtLeast(0L)
            if (lowLightAccumMs == 0L) lowLightAlertedThisEpisode = false
        }

        // Rule 4: 2-second face presence stabilization (hysteresis)
        var recoveredJustNow = false
        var confirmingAbsence = false
        var confirmingReturn = false
        var justConfirmedAbsent = false

        if (!faceInitializedInSession) {
            faceInitializedInSession = true
            if (hasFace) {
                facePresenceState = FacePresenceState.PRESENT
                pendingTargetPresence = null
                faceConfirmAccumMs = 0L
            } else {
                facePresenceState = FacePresenceState.CONFIRMING
                pendingTargetPresence = FacePresenceState.ABSENT
                faceConfirmAccumMs = dt
                if (faceConfirmAccumMs >= confirmThresholdMs) {
                    facePresenceState = FacePresenceState.ABSENT
                    pendingTargetPresence = null
                    absentAccumMs = faceConfirmAccumMs
                    faceConfirmAccumMs = 0L
                    justConfirmedAbsent = true
                } else {
                    confirmingAbsence = true
                }
            }
        } else {
            when (facePresenceState) {
                FacePresenceState.PRESENT -> {
                    if (hasFace) {
                        faceConfirmAccumMs = 0L
                        pendingTargetPresence = null
                    } else {
                        facePresenceState = FacePresenceState.CONFIRMING
                        pendingTargetPresence = FacePresenceState.ABSENT
                        faceConfirmAccumMs = dt
                        if (faceConfirmAccumMs >= confirmThresholdMs) {
                            facePresenceState = FacePresenceState.ABSENT
                            pendingTargetPresence = null
                            absentAccumMs = faceConfirmAccumMs
                            faceConfirmAccumMs = 0L
                            justConfirmedAbsent = true
                        } else {
                            confirmingAbsence = true
                        }
                    }
                }
                FacePresenceState.ABSENT -> {
                    if (!hasFace) {
                        faceConfirmAccumMs = 0L
                        pendingTargetPresence = null
                    } else {
                        facePresenceState = FacePresenceState.CONFIRMING
                        pendingTargetPresence = FacePresenceState.PRESENT
                        faceConfirmAccumMs = dt
                        if (faceConfirmAccumMs >= confirmThresholdMs) {
                            facePresenceState = FacePresenceState.PRESENT
                            pendingTargetPresence = null
                            faceConfirmAccumMs = 0L
                            recoveredJustNow = true
                        } else {
                            confirmingReturn = true
                        }
                    }
                }
                FacePresenceState.CONFIRMING -> {
                    if (pendingTargetPresence == FacePresenceState.PRESENT) {
                        if (!hasFace) {
                            // Flicker during return confirmation -> back to ABSENT
                            facePresenceState = FacePresenceState.ABSENT
                            pendingTargetPresence = null
                            faceConfirmAccumMs = 0L
                        } else {
                            faceConfirmAccumMs += dt
                            if (faceConfirmAccumMs >= confirmThresholdMs) {
                                facePresenceState = FacePresenceState.PRESENT
                                pendingTargetPresence = null
                                faceConfirmAccumMs = 0L
                                recoveredJustNow = true
                            } else {
                                confirmingReturn = true
                            }
                        }
                    } else {
                        // Pending ABSENT
                        if (hasFace) {
                            // Brief glance/jitter resolved inside 2s -> cancel warning, 0 absence!
                            facePresenceState = FacePresenceState.PRESENT
                            pendingTargetPresence = null
                            faceConfirmAccumMs = 0L
                        } else {
                            faceConfirmAccumMs += dt
                            if (faceConfirmAccumMs >= confirmThresholdMs) {
                                facePresenceState = FacePresenceState.ABSENT
                                pendingTargetPresence = null
                                absentAccumMs = faceConfirmAccumMs
                                faceConfirmAccumMs = 0L
                                justConfirmedAbsent = true
                            } else {
                                confirmingAbsence = true
                            }
                        }
                    }
                }
            }
        }

        // Case 4a: Confirmed PRESENT (or briefly confirming possible absence < 2s)
        if (facePresenceState == FacePresenceState.PRESENT || confirmingAbsence) {
            if (recoveredJustNow && (phase == MonitorPhase.ABSENT_ALARM || absentAlertedThisEpisode)) {
                events.add(EngineEvent(MonitorEventType.ABSENT_RECOVERED, "Đã xác nhận quay lại, còi tự động tắt", nowMs))
            }
            phase = MonitorPhase.STUDYING
            studyDurationMs += dt
            if (!confirmingAbsence) {
                absentAccumMs = 0L
                absentAlertedThisEpisode = false
                sirenMutedByUser = false
            }

            // Auto-alternating cycle countdown (only while actively studying)
            if (settings.autoCycleEnabled) {
                cycleStudyAccumMs += dt
                if (cycleStudyAccumMs >= cycleStudyLimitMs) {
                    phase = MonitorPhase.AUTO_BREAK
                    cycleStudyAccumMs = 0L
                    cycleBreakAccumMs = 0L
                    clearEpisodeAccumulators()
                    postureAlert = PostureAlert.NONE
                    events.add(
                        EngineEvent(
                            MonitorEventType.AUTO_BREAK_START,
                            "Hoàn thành ${settings.cycleStudyMinutes} phút học — chuyển sang nghỉ ${settings.cycleBreakMinutes} phút",
                            nowMs
                        )
                    )
                    lastVoiceMs = nowMs
                    return buildOutput(
                        sirenShouldRing = false,
                        postureChimeTrigger = true,
                        goalChimeTrigger = false,
                        voiceCue = VoiceCueType.CYCLE_BREAK_START,
                        events = events,
                        headline = "Đến giờ nghỉ giải lao!",
                        detail = "Nghỉ ${settings.cycleBreakMinutes} phút — không tính rời vị trí và không hú còi",
                        confirmThresholdMs = confirmThresholdMs,
                        absentTimeoutMs = absentTimeoutMs,
                        cycleRemainingMs = cycleBreakLimitMs,
                        cycleModeActive = true,
                    )
                }
            }

            // Goal check
            if (settings.targetMinutes > 0 && !goalReachedLogged &&
                studyDurationMs >= settings.targetMinutes * 60_000L
            ) {
                goalReachedLogged = true
                triggerGoalChime = true
                voiceCue = VoiceCueType.GOAL_REACHED
                lastVoiceMs = nowMs
                events.add(
                    EngineEvent(
                        MonitorEventType.GOAL_REACHED,
                        "Đạt mục tiêu ${settings.targetMinutes} phút",
                        nowMs
                    )
                )
            }

            // Pomodoro eye-rest reminder (avoid doubling up when autoCycleEnabled handles breaks)
            if (settings.eyeBreakEnabled && settings.eyeBreakIntervalMin > 0) {
                val intervalMs = settings.eyeBreakIntervalMin * 60_000L
                if (nextEyeBreakAtMs == 0L) nextEyeBreakAtMs = intervalMs
                if (studyDurationMs >= nextEyeBreakAtMs) {
                    nextEyeBreakAtMs = studyDurationMs + intervalMs
                    breakReminderCount++
                    events.add(
                        EngineEvent(
                            MonitorEventType.EYE_BREAK_REMINDER,
                            "Học liên tục ${settings.eyeBreakIntervalMin} phút",
                            nowMs
                        )
                    )
                    if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                        lastVoiceMs = nowMs
                        voiceCue = VoiceCueType.EYE_BREAK
                    }
                    triggerPostureChime = true
                }
            }

            // Water & stretch reminder
            if (settings.waterReminderEnabled && settings.waterReminderIntervalMin > 0) {
                val intervalMs = settings.waterReminderIntervalMin * 60_000L
                if (nextWaterAtMs == 0L) nextWaterAtMs = intervalMs
                if (studyDurationMs >= nextWaterAtMs) {
                    nextWaterAtMs = studyDurationMs + intervalMs
                    events.add(
                        EngineEvent(
                            MonitorEventType.WATER_REMINDER,
                            "Nhắc uống nước & vươn vai",
                            nowMs
                        )
                    )
                    if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                        lastVoiceMs = nowMs
                        voiceCue = VoiceCueType.WATER_STRETCH
                    }
                }
            }

            val rollAbs = abs(snapshot.headEulerAngleZ)
            val pitchDropDeg = settings.calibratedPitchOffsetDeg - snapshot.headEulerAngleX

            if (hasFace) {
                // Posture 1: Head down
                val isHeadDownNow = pitchDropDeg >= settings.headDownAngleDeg
                if (isHeadDownNow) {
                    headDownAccumMs += dt
                } else {
                    headDownAccumMs = (headDownAccumMs - dt * 2).coerceAtLeast(0L)
                    if (headDownAccumMs == 0L) headDownAlertedThisEpisode = false
                }

                // Posture 2: Too close
                val isTooCloseNow = snapshot.largestFaceWidthRatio >= settings.tooCloseRatio
                if (isTooCloseNow) {
                    tooCloseAccumMs += dt
                } else {
                    tooCloseAccumMs = (tooCloseAccumMs - dt * 2).coerceAtLeast(0L)
                    if (tooCloseAccumMs == 0L) tooCloseAlertedThisEpisode = false
                }

                // Posture 3: Head tilt left/right (roll Z)
                val isHeadTiltNow = settings.headTiltEnabled && rollAbs >= settings.headTiltAngleDeg
                if (isHeadTiltNow) {
                    headTiltAccumMs += dt
                } else {
                    headTiltAccumMs = (headTiltAccumMs - dt * 2).coerceAtLeast(0L)
                    if (headTiltAccumMs == 0L) headTiltAlertedThisEpisode = false
                }

                // Posture 4: Drowsiness / eyes closed continuously
                val leftEye = snapshot.leftEyeOpenProb
                val rightEye = snapshot.rightEyeOpenProb
                val bothEyesClosed = settings.drowsyDetectionEnabled &&
                    leftEye != null && rightEye != null &&
                    leftEye < 0.25f && rightEye < 0.25f
                if (bothEyesClosed) {
                    drowsyAccumMs += dt
                } else {
                    drowsyAccumMs = (drowsyAccumMs - dt * 2).coerceAtLeast(0L)
                    if (drowsyAccumMs == 0L) drowsyAlertedThisEpisode = false
                }
            }

            val headDownLimitMs = settings.headDownTimeoutSec * 1000L
            val tooCloseLimitMs = settings.tooCloseTimeoutSec * 1000L
            val headTiltLimitMs = settings.headTiltTimeoutSec * 1000L
            val drowsyLimitMs = settings.drowsyTimeoutSec * 1000L

            postureAlert = if (confirmingAbsence) {
                postureAlert
            } else when {
                drowsyAccumMs >= drowsyLimitMs -> {
                    if (!drowsyAlertedThisEpisode) {
                        drowsyAlertedThisEpisode = true
                        drowsyCount++
                        postureAlertCount++
                        events.add(
                            EngineEvent(
                                MonitorEventType.POSTURE_DROWSY,
                                "Nhắm mắt liên tục ${settings.drowsyTimeoutSec}s",
                                nowMs
                            )
                        )
                        if (nowMs - lastPostureChimeMs >= postureChimeCooldownMs) {
                            lastPostureChimeMs = nowMs
                            triggerPostureChime = true
                        }
                        if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                            lastVoiceMs = nowMs
                            voiceCue = VoiceCueType.DROWSY
                        }
                    }
                    PostureAlert.DROWSY_WARNING
                }
                headDownAccumMs >= headDownLimitMs -> {
                    if (!headDownAlertedThisEpisode) {
                        headDownAlertedThisEpisode = true
                        headDownCount++
                        postureAlertCount++
                        events.add(
                            EngineEvent(
                                MonitorEventType.POSTURE_HEAD_DOWN,
                                "Cúi đầu liên tục ${settings.headDownTimeoutSec}s (${pitchDropDeg.toInt()}°)",
                                nowMs
                            )
                        )
                        if (settings.postureSoundEnabled && nowMs - lastPostureChimeMs >= postureChimeCooldownMs) {
                            lastPostureChimeMs = nowMs
                            triggerPostureChime = true
                        }
                        if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                            lastVoiceMs = nowMs
                            voiceCue = VoiceCueType.HEAD_DOWN
                        }
                    }
                    PostureAlert.HEAD_DOWN_WARNING
                }
                tooCloseAccumMs >= tooCloseLimitMs -> {
                    if (!tooCloseAlertedThisEpisode) {
                        tooCloseAlertedThisEpisode = true
                        tooCloseCount++
                        postureAlertCount++
                        events.add(
                            EngineEvent(
                                MonitorEventType.POSTURE_TOO_CLOSE,
                                "Ngồi quá gần (${(snapshot.largestFaceWidthRatio * 100).toInt()}% khung hình)",
                                nowMs
                            )
                        )
                        if (settings.postureSoundEnabled && nowMs - lastPostureChimeMs >= postureChimeCooldownMs) {
                            lastPostureChimeMs = nowMs
                            triggerPostureChime = true
                        }
                        if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                            lastVoiceMs = nowMs
                            voiceCue = VoiceCueType.TOO_CLOSE
                        }
                    }
                    PostureAlert.TOO_CLOSE_WARNING
                }
                headTiltAccumMs >= headTiltLimitMs -> {
                    if (!headTiltAlertedThisEpisode) {
                        headTiltAlertedThisEpisode = true
                        headTiltCount++
                        postureAlertCount++
                        events.add(
                            EngineEvent(
                                MonitorEventType.POSTURE_HEAD_TILT,
                                "Nghiêng đầu ${rollAbs.toInt()}° trong ${settings.headTiltTimeoutSec}s",
                                nowMs
                            )
                        )
                        if (settings.postureSoundEnabled && nowMs - lastPostureChimeMs >= postureChimeCooldownMs) {
                            lastPostureChimeMs = nowMs
                            triggerPostureChime = true
                        }
                        if (voiceCue == null && nowMs - lastVoiceMs >= voiceCooldownMs) {
                            lastVoiceMs = nowMs
                            voiceCue = VoiceCueType.HEAD_TILT
                        }
                    }
                    PostureAlert.HEAD_TILT_WARNING
                }
                drowsyAccumMs >= 1000L -> PostureAlert.DROWSY_PENDING
                headDownAccumMs >= 1000L -> PostureAlert.HEAD_DOWN_PENDING
                tooCloseAccumMs >= 800L -> PostureAlert.TOO_CLOSE_PENDING
                headTiltAccumMs >= 1200L -> PostureAlert.HEAD_TILT_PENDING
                else -> PostureAlert.NONE
            }

            val (headline, detail) = if (confirmingAbsence) {
                val remSec = ((confirmThresholdMs - faceConfirmAccumMs) / 1000f).coerceAtLeast(0f)
                "Đang xác nhận khuôn mặt..." to "Chờ ${"%.1f".format(remSec)}s để tránh báo nhầm khi cúi hoặc nghiêng đầu"
            } else when (postureAlert) {
                PostureAlert.DROWSY_WARNING ->
                    "Nhắc nhở: Con hơi buồn ngủ" to "Nhắm mắt lâu ${settings.drowsyTimeoutSec}s — nghỉ nhẹ hoặc rửa mặt nhé"
                PostureAlert.HEAD_DOWN_WARNING ->
                    "Nhắc nhở: Ngẩng đầu lên nhé" to "Đã cúi đầu quá ${settings.headDownTimeoutSec} giây liên tục"
                PostureAlert.TOO_CLOSE_WARNING ->
                    "Nhắc nhở: Ngồi xa hơn một chút" to "Khuôn mặt đang quá gần camera trước"
                PostureAlert.HEAD_TILT_WARNING ->
                    "Nhắc nhở: Giữ thẳng đầu nhé" to "Đang nghiêng đầu ${rollAbs.toInt()}° quá ${settings.headTiltTimeoutSec} giây"
                PostureAlert.DROWSY_PENDING ->
                    "Đang học • Lưu ý mắt nhắm" to "Mắt nhắm ${drowsyAccumMs / 1000}s / ${settings.drowsyTimeoutSec}s"
                PostureAlert.HEAD_DOWN_PENDING ->
                    "Đang học • Lưu ý cúi đầu" to "Cúi ${headDownAccumMs / 1000}s / ${settings.headDownTimeoutSec}s (nhìn sách ngắn không báo)"
                PostureAlert.TOO_CLOSE_PENDING ->
                    "Đang học • Hơi gần camera" to "Giữ khoảng cách ${tooCloseAccumMs / 1000}s / ${settings.tooCloseTimeoutSec}s"
                PostureAlert.HEAD_TILT_PENDING ->
                    "Đang học • Lưu ý nghiêng đầu" to "Nghiêng ${headTiltAccumMs / 1000}s / ${settings.headTiltTimeoutSec}s"
                PostureAlert.NONE -> if (lowLightAlertedThisEpisode) {
                    "Đang học • Phòng hơi tối" to "Nên bật thêm đèn bàn để bảo vệ mắt cho bé"
                } else {
                    "Đang học tập trung" to "Phát hiện khuôn mặt ổn định — ngồi yên vẫn tính có mặt"
                }
            }

            val remainCycle = if (settings.autoCycleEnabled) {
                (cycleStudyLimitMs - cycleStudyAccumMs).coerceAtLeast(0L)
            } else {
                0L
            }

            return buildOutput(
                sirenShouldRing = false,
                postureChimeTrigger = triggerPostureChime,
                goalChimeTrigger = triggerGoalChime,
                voiceCue = voiceCue,
                events = events,
                headline = headline,
                detail = detail,
                confirmThresholdMs = confirmThresholdMs,
                absentTimeoutMs = absentTimeoutMs,
                cycleRemainingMs = remainCycle,
                cycleModeActive = settings.autoCycleEnabled,
            )
        }

        // Rule 5: Confirmed ABSENT (or confirming return to PRESENT inside 2s window)
        if (!confirmingReturn) {
            if (!justConfirmedAbsent) {
                absentAccumMs += dt
            }
            absentDurationMs += dt
        }
        headDownAccumMs = 0L
        tooCloseAccumMs = 0L
        headTiltAccumMs = 0L
        drowsyAccumMs = 0L
        postureAlert = PostureAlert.NONE

        val remainCycle = if (settings.autoCycleEnabled) {
            (cycleStudyLimitMs - cycleStudyAccumMs).coerceAtLeast(0L)
        } else {
            0L
        }

        if (absentAccumMs >= absentTimeoutMs) {
            phase = MonitorPhase.ABSENT_ALARM
            if (!absentAlertedThisEpisode && !confirmingReturn) {
                absentAlertedThisEpisode = true
                absentAlertCount++
                events.add(
                    EngineEvent(
                        MonitorEventType.ABSENT_ALERT,
                        "Không thấy khuôn mặt liên tục ${settings.absentTimeoutSec} giây",
                        nowMs
                    )
                )
                voiceCue = VoiceCueType.ABSENT
                lastVoiceMs = nowMs
            }
            val shouldRing = settings.sirenEnabled && !sirenMutedByUser
            val detail = when {
                confirmingReturn -> {
                    val rem = ((confirmThresholdMs - faceConfirmAccumMs) / 1000f).coerceAtLeast(0f)
                    "Đang xác nhận có mặt lại (${"%.1f".format(rem)}s) để tắt còi"
                }
                !settings.sirenEnabled ->
                    "Đã đến mốc cảnh báo — còi báo động đang tắt trong Cài đặt"
                shouldRing ->
                    "Còi đang kêu — quay lại bàn học ổn định ${settings.faceConfirmSec}s để tự tắt"
                else ->
                    "Còi đang tạm tắt thủ công — quay lại bàn học để tiếp tục"
            }
            return buildOutput(
                sirenShouldRing = shouldRing,
                postureChimeTrigger = false,
                goalChimeTrigger = false,
                voiceCue = voiceCue,
                events = events,
                headline = "CẢNH BÁO: Rời vị trí!",
                detail = detail,
                confirmThresholdMs = confirmThresholdMs,
                absentTimeoutMs = absentTimeoutMs,
                cycleRemainingMs = remainCycle,
                cycleModeActive = settings.autoCycleEnabled,
            )
        }

        phase = MonitorPhase.ABSENT_WARNING
        val remainSec = ((absentTimeoutMs - absentAccumMs) / 1000f).coerceAtLeast(0f)
        val detail = when {
            confirmingReturn -> {
                val rem = ((confirmThresholdMs - faceConfirmAccumMs) / 1000f).coerceAtLeast(0f)
                "Đang xác nhận khuôn mặt trở lại (${"%.1f".format(rem)}s)..."
            }
            !settings.sirenEnabled ->
                "Xác nhận không có mặt (còi báo động đang tắt)"
            else ->
                "Còn ${"%.1f".format(remainSec)} giây trước khi hú còi rời vị trí"
        }
        return buildOutput(
            sirenShouldRing = false,
            postureChimeTrigger = false,
            goalChimeTrigger = false,
            voiceCue = null,
            events = events,
            headline = "Cảnh báo: Không có mặt!",
            detail = detail,
            confirmThresholdMs = confirmThresholdMs,
            absentTimeoutMs = absentTimeoutMs,
            cycleRemainingMs = remainCycle,
            cycleModeActive = settings.autoCycleEnabled,
        )
    }

    private fun buildOutput(
        sirenShouldRing: Boolean,
        postureChimeTrigger: Boolean,
        goalChimeTrigger: Boolean,
        voiceCue: VoiceCueType?,
        events: List<EngineEvent>,
        headline: String,
        detail: String,
        confirmThresholdMs: Long,
        absentTimeoutMs: Long,
        cycleRemainingMs: Long,
        cycleModeActive: Boolean,
    ): EngineOutput {
        val sirenRemain = if (phase == MonitorPhase.ABSENT_WARNING) {
            (absentTimeoutMs - absentAccumMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val confirmProgress = if (facePresenceState == FacePresenceState.CONFIRMING && confirmThresholdMs > 0L) {
            (faceConfirmAccumMs.toFloat() / confirmThresholdMs).coerceIn(0f, 1f)
        } else {
            0f
        }
        return EngineOutput(
            phase = phase,
            postureAlert = postureAlert,
            studyDurationMs = studyDurationMs,
            breakDurationMs = breakDurationMs,
            absentDurationMs = absentDurationMs,
            absentAlertCount = absentAlertCount,
            postureAlertCount = postureAlertCount,
            headDownCount = headDownCount,
            tooCloseCount = tooCloseCount,
            headTiltCount = headTiltCount,
            drowsyCount = drowsyCount,
            lowLightCount = lowLightCount,
            breakReminderCount = breakReminderCount,
            cameraInterruptCount = cameraInterruptCount,
            absentCountdownMs = absentAccumMs,
            sirenRemainingMs = sirenRemain,
            facePresenceState = facePresenceState,
            faceConfirmProgress = confirmProgress,
            cycleRemainingMs = cycleRemainingMs,
            cycleModeActive = cycleModeActive,
            headDownElapsedMs = headDownAccumMs,
            tooCloseElapsedMs = tooCloseAccumMs,
            headTiltElapsedMs = headTiltAccumMs,
            drowsyElapsedMs = drowsyAccumMs,
            autoStartProgress = (autoStartAccumMs.toFloat() / autoStartThresholdMs).coerceIn(0f, 1f),
            lowLightActive = lowLightAlertedThisEpisode,
            goalReached = goalReachedLogged,
            sirenShouldRing = sirenShouldRing,
            postureChimeTrigger = postureChimeTrigger,
            goalChimeTrigger = goalChimeTrigger,
            voiceCue = voiceCue,
            events = events,
            statusHeadlineVi = headline,
            statusDetailVi = detail,
        )
    }
}
