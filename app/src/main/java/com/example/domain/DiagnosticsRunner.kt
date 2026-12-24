package com.example.domain

import com.example.audio.VoiceEngineStatus
import com.example.vision.CameraHealth
import com.example.vision.FaceDetectionSnapshot
import com.example.vision.SceneDescriptor
import com.example.vision.SceneMonitor
import com.example.vision.SceneStatus

enum class CheckStatus {
    PENDING,
    PASSED,
    FAILED,
    WAITING_LIVE,
}

data class DiagnosticItem(
    val number: Int,
    val title: String,
    val description: String,
    val status: CheckStatus,
    val detail: String,
    val isLiveSensor: Boolean = false,
)

/**
 * Executes real automated checks for all original 10 + new advanced capabilities:
 * Vietnamese TTS status, head tilt, drowsiness, low-light distinction, and offline DB/manifest.
 */
object DiagnosticsRunner {

    fun runAllChecks(
        hasCameraPermission: Boolean,
        cameraHealth: CameraHealth,
        latestSnapshot: FaceDetectionSnapshot,
        hasInternetPermissionDeclared: Boolean,
        localDbRowCount: Int?,
        settings: StudySettings,
        voiceStatus: VoiceEngineStatus,
        liveSawFace: Boolean,
        liveSawCovered: Boolean,
        liveSawHeadDown: Boolean,
        liveSawTooClose: Boolean,
    ): List<DiagnosticItem> {
        val baseSettings = settings.copy(
            absentTimeoutSec = 10,
            headDownTimeoutSec = 15,
            headDownAngleDeg = 20f,
            calibratedPitchOffsetDeg = 0f,
            tooCloseTimeoutSec = 5,
            tooCloseRatio = 0.52f,
            headTiltEnabled = true,
            headTiltAngleDeg = 20f,
            headTiltTimeoutSec = 12,
            drowsyDetectionEnabled = true,
            drowsyTimeoutSec = 4,
            lowLightWarningEnabled = true,
            autoStartEnabled = true,
            postureSoundEnabled = true,
        )

        val test1 = when {
            !hasCameraPermission -> DiagnosticItem(
                1, "Camera hoạt động", "Kiểm tra camera trước đang cấp khung hình",
                CheckStatus.WAITING_LIVE, "Chưa cấp quyền Camera", isLiveSensor = true
            )
            cameraHealth == CameraHealth.ACTIVE && latestSnapshot.timestampMs > 0L -> DiagnosticItem(
                1, "Camera hoạt động", "Kiểm tra camera trước đang cấp khung hình",
                CheckStatus.PASSED, "Đang chạy (${"%.1f".format(latestSnapshot.fps)} FPS, sáng ${latestSnapshot.avgLuma.toInt()})", isLiveSensor = true
            )
            cameraHealth == CameraHealth.ERROR -> DiagnosticItem(
                1, "Camera hoạt động", "Kiểm tra camera trước đang cấp khung hình",
                CheckStatus.FAILED, "Camera gặp lỗi kết nối", isLiveSensor = true
            )
            else -> DiagnosticItem(
                1, "Camera hoạt động", "Kiểm tra camera trước đang cấp khung hình",
                CheckStatus.WAITING_LIVE, "Đang chờ khung hình đầu tiên từ camera trước", isLiveSensor = true
            )
        }

        val test2 = if (latestSnapshot.faceCount > 0 || liveSawFace) {
            DiagnosticItem(
                2, "Nhận diện khuôn mặt (ML Kit)", "Phát hiện mặt & độ mở mắt, không nhận diện danh tính",
                CheckStatus.PASSED, "Đã phát hiện khuôn mặt trực tiếp trên máy", isLiveSensor = true
            )
        } else {
            DiagnosticItem(
                2, "Nhận diện khuôn mặt (ML Kit)", "Phát hiện mặt & độ mở mắt, không nhận diện danh tính",
                CheckStatus.WAITING_LIVE, "Đưa khuôn mặt vào camera ở tab Giám sát để xác nhận", isLiveSensor = true
            )
        }

        val test3 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val stillFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.28f)
            var out: EngineOutput? = null
            repeat(20) { i ->
                out = engine.tick((i + 1) * 1000L, 1000L, stillFace, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = out?.phase == MonitorPhase.STUDYING && out?.studyDurationMs == 20_000L && out?.absentAlertCount == 0
            DiagnosticItem(
                3, "Ngồi yên vẫn tính có mặt", "Giữ nguyên tọa độ mặt 20 giây liên tục",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: tính đủ 20s học, 0 cảnh báo rời vị trí" else "Lỗi: sai trạng thái khi ngồi yên"
            )
        }

        val test4 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)
            var t = 0L
            var outAt9500: EngineOutput? = null
            repeat(19) {
                t += 500L
                outAt9500 = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, baseSettings, false)
            }
            t += 500L
            val outAt10000 = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, baseSettings, false)
            val ok = outAt9500?.phase == MonitorPhase.ABSENT_WARNING &&
                outAt9500?.sirenShouldRing == false &&
                outAt10000.phase == MonitorPhase.ABSENT_ALARM &&
                outAt10000.sirenShouldRing &&
                outAt10000.absentAlertCount == 1
            DiagnosticItem(
                4, "Xác nhận 2s & đủ 10s mới hú còi", "Cảnh báo màn hình sau 2s, không kêu ở 9.5s, hú còi ở 10.0s",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: 9.5s chỉ nhắc chờ, 10.0s hú còi (1 lần)" else "Lỗi logic xác nhận/đếm 10 giây"
            )
        }

        val test5 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)
            val faceBack = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.3f)
            var t = 0L
            repeat(11) {
                t += 1000L
                engine.tick(t, 1000L, noFace, CameraHealth.ACTIVE, baseSettings, false)
            }
            // Wait 2s stabilization on return to confirm PRESENT and stop siren
            var backOut: EngineOutput? = null
            repeat(4) {
                t += 500L
                backOut = engine.tick(t, 500L, faceBack, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = backOut?.sirenShouldRing == false &&
                backOut?.phase == MonitorPhase.STUDYING &&
                backOut?.facePresenceState == FacePresenceState.PRESENT
            DiagnosticItem(
                5, "Quay lại xác nhận 2s & tắt còi", "Khi mặt ổn định 2s, cập nhật có mặt và tắt còi",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: xác nhận ổn định 2s, cập nhật có mặt & tắt còi" else "Lỗi: còi không tự tắt sau 2s"
            )
        }

        val test6 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val covered = FaceDetectionSnapshot(faceCount = 0, avgLuma = 5f, lumaStdDev = 2f, isLikelyCovered = true)
            var t = 0L
            var out: EngineOutput? = null
            repeat(15) {
                t += 1000L
                out = engine.tick(t, 1000L, covered, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = out?.phase == MonitorPhase.CAMERA_INTERRUPTED &&
                out?.absentAlertCount == 0 &&
                out?.sirenShouldRing == false &&
                out?.cameraInterruptCount == 1
            val liveNote = if (liveSawCovered) " • Đã thử che tay thực tế ✓" else ""
            DiagnosticItem(
                6, "Che camera báo gián đoạn riêng", "Không tính rời vị trí và không hú còi khi bị che",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                (if (ok) "Đạt: báo CAMERA_INTERRUPTED, 0 rời vị trí" else "Lỗi phân biệt che camera") + liveNote
            )
        }

        val test7 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val down = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = -28f, largestFaceWidthRatio = 0.30f)
            val up = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = -2f, largestFaceWidthRatio = 0.30f)
            var t = 0L
            var briefOut: EngineOutput? = null
            repeat(4) {
                t += 1000L
                briefOut = engine.tick(t, 1000L, down, CameraHealth.ACTIVE, baseSettings, false)
            }
            repeat(3) {
                t += 1000L
                engine.tick(t, 1000L, up, CameraHealth.ACTIVE, baseSettings, false)
            }
            var longOut: EngineOutput? = null
            repeat(15) {
                t += 1000L
                longOut = engine.tick(t, 1000L, down, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = briefOut?.postureAlert != PostureAlert.HEAD_DOWN_WARNING &&
                briefOut?.headDownCount == 0 &&
                longOut?.postureAlert == PostureAlert.HEAD_DOWN_WARNING &&
                longOut?.headDownCount == 1
            val liveNote = if (liveSawHeadDown) " • Đã đo trực tiếp ✓" else ""
            DiagnosticItem(
                7, "Cúi đầu lâu có nhắc nhở", "Bỏ qua nhìn sách 4s, nhắc khi cúi liên tục 15s",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                (if (ok) "Đạt: 4s không báo, 15s phát nhắc nhở nhẹ" else "Lỗi ngưỡng cúi đầu") + liveNote
            )
        }

        val test8 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val close = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.62f)
            var t = 0L
            var out: EngineOutput? = null
            repeat(5) {
                t += 1000L
                out = engine.tick(t, 1000L, close, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = out?.postureAlert == PostureAlert.TOO_CLOSE_WARNING && out?.tooCloseCount == 1
            val liveNote = if (liveSawTooClose) " • Đã đo trực tiếp ✓" else ""
            DiagnosticItem(
                8, "Đưa mặt quá gần có nhắc nhở", "Nhắc ngồi xa khi mặt chiếm ≥52% khung hình trong 5s",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                (if (ok) "Đạt: cảnh báo ngồi quá gần sau 5s" else "Lỗi kiểm tra khoảng cách") + liveNote
            )
        }

        val test9 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val face = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.3f)
            engine.tick(1000L, 1000L, face, CameraHealth.ACTIVE, baseSettings, false)
            engine.pauseByParent(1000L)
            var out: EngineOutput? = null
            repeat(15) { i ->
                out = engine.tick(1000L + (i + 1) * 1000L, 1000L, face, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = out?.phase == MonitorPhase.PAUSED_BY_PARENT &&
                out?.studyDurationMs == 1000L &&
                out?.breakDurationMs == 15_000L &&
                out?.sirenShouldRing == false
            DiagnosticItem(
                9, "Tạm nghỉ không tính giờ học", "Không tự động học lại khi phụ huynh đang cho nghỉ",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: giữ nguyên 1s học, cộng 15s nghỉ, không tự chạy" else "Lỗi trạng thái tạm nghỉ"
            )
        }

        val offlineOk = !hasInternetPermissionDeclared && localDbRowCount != null
        val test10 = DiagnosticItem(
            10,
            "Hoạt động khi tắt Internet",
            "Không khai báo quyền mạng, ML Kit và Room chạy cục bộ",
            if (offlineOk) CheckStatus.PASSED else CheckStatus.FAILED,
            when {
                hasInternetPermissionDeclared -> "Phát hiện khai báo quyền INTERNET trong Manifest"
                localDbRowCount == null -> "Chưa kiểm tra được cơ sở dữ liệu Room cục bộ"
                else -> "Đạt: 0 quyền Internet • Room sẵn sàng ($localDbRowCount buổi đã lưu)"
            }
        )

        val test11 = DiagnosticItem(
            11,
            "Giọng nhắc tiếng Việt (TTS)",
            "Đọc lời nhắc ngoại tuyến bằng giọng tiếng Việt",
            when (voiceStatus) {
                VoiceEngineStatus.READY_VI -> CheckStatus.PASSED
                VoiceEngineStatus.INITIALIZING -> CheckStatus.WAITING_LIVE
                else -> CheckStatus.WAITING_LIVE
            },
            when (voiceStatus) {
                VoiceEngineStatus.READY_VI -> "Sẵn sàng đọc tiếng Việt ngoại tuyến"
                VoiceEngineStatus.MISSING_VI_PACK -> "Máy chưa tải gói giọng Việt — tự dùng chuông thay thế"
                VoiceEngineStatus.INITIALIZING -> "Đang khởi tạo TextToSpeech..."
                else -> "Dùng chuông êm dự phòng khi nhắc nhở"
            },
            isLiveSensor = true
        )

        val test12 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val tilt = FaceDetectionSnapshot(faceCount = 1, headEulerAngleZ = 28f, largestFaceWidthRatio = 0.30f)
            var t = 0L
            var tiltOut: EngineOutput? = null
            repeat(12) {
                t += 1000L
                tiltOut = engine.tick(t, 1000L, tilt, CameraHealth.ACTIVE, baseSettings, false)
            }
            val drowsy = FaceDetectionSnapshot(
                faceCount = 1, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.08f, largestFaceWidthRatio = 0.30f
            )
            var drowsyOut: EngineOutput? = null
            repeat(4) {
                t += 1000L
                drowsyOut = engine.tick(t, 1000L, drowsy, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = tiltOut?.headTiltCount == 1 && drowsyOut?.drowsyCount == 1
            DiagnosticItem(
                12, "Nghiêng đầu & buồn ngủ (mắt nhắm)", "Phát hiện nghiêng cổ lâu và nhắm mắt liên tục",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: nhận đủ cảnh báo nghiêng đầu và buồn ngủ" else "Lỗi kiểm tra nghiêng đầu/buồn ngủ"
            )
        }

        val test13 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val dim = FaceDetectionSnapshot(
                faceCount = 1, avgLuma = 32f, lumaStdDev = 18f, isLowLight = true, isLikelyCovered = false
            )
            var out: EngineOutput? = null
            repeat(5) { i ->
                out = engine.tick((i + 1) * 1000L, 1000L, dim, CameraHealth.ACTIVE, baseSettings, false)
            }
            val ok = out?.lowLightActive == true && out?.lowLightCount == 1 && out?.phase == MonitorPhase.STUDYING
            DiagnosticItem(
                13, "Cảnh báo thiếu sáng riêng biệt", "Nhắc bật đèn bàn, không báo nhầm che camera",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: báo thiếu sáng trong khi vẫn đang học bình thường" else "Lỗi phân biệt thiếu sáng"
            )
        }

        val test14 = run {
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val face = FaceDetectionSnapshot(faceCount = 1, avgLuma = 120f, lumaStdDev = 30f)
            val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)
            engine.tick(500L, 500L, face, CameraHealth.ACTIVE, baseSettings, false)
            val confirming = engine.tick(1500L, 1000L, noFace, CameraHealth.ACTIVE, baseSettings, false)
            val recovered = engine.tick(2000L, 500L, face, CameraHealth.ACTIVE, baseSettings, false)
            val ok = confirming.facePresenceState == FacePresenceState.CONFIRMING &&
                confirming.phase == MonitorPhase.STUDYING &&
                confirming.absentDurationMs == 0L &&
                recovered.facePresenceState == FacePresenceState.PRESENT &&
                recovered.absentDurationMs == 0L
            DiagnosticItem(
                14, "Chống báo nhầm mất mặt <2 giây", "Mất mặt ngắn do cúi/nghiêng đầu không ghi nhận vắng mặt",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: 1s mất mặt chỉ ở trạng thái Đang xác nhận, 0s vắng" else "Lỗi chống báo nhầm 2s"
            )
        }

        val test15 = run {
            val sm = SceneMonitor(calibrationDurationMs = 5_000L, diffThreshold = 0.26f)
            val roomA = SceneDescriptor(FloatArray(SceneDescriptor.CELL_COUNT) { idx ->
                val x = idx % SceneDescriptor.GRID_WIDTH
                val y = idx / SceneDescriptor.GRID_WIDTH
                if (x < 8) 40f + y * 2f else 200f - y * 2f
            })
            val roomB = SceneDescriptor(FloatArray(SceneDescriptor.CELL_COUNT) { idx ->
                val x = idx % SceneDescriptor.GRID_WIDTH
                if (x < 8) 210f else 35f
            })
            sm.startSession(0L, enabled = true)
            sm.onDescriptorCaptured(roomA, 0L, enabled = true, intervalMs = 300_000L)
            val calib = sm.onDescriptorCaptured(roomA, 5_000L, enabled = true, intervalMs = 300_000L)
            val check = sm.onDescriptorCaptured(roomB, 305_000L, enabled = true, intervalMs = 300_000L)
            val ok = calib?.calibratedNow == true && check?.status == SceneStatus.CHANGED
            DiagnosticItem(
                15, "Quét khung cảnh phát hiện dời máy", "Lưu mốc 5s đầu và kiểm tra lại mỗi 5 phút",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: phát hiện thay đổi khung cảnh khi chuyển vị trí máy" else "Lỗi so sánh khung cảnh"
            )
        }

        val test16 = run {
            val cycleSettings = baseSettings.copy(autoCycleEnabled = true, cycleStudyMinutes = 1, cycleBreakMinutes = 1)
            val engine = StudyMonitorEngine()
            engine.startManual(0L)
            val face = FaceDetectionSnapshot(faceCount = 1, avgLuma = 120f, lumaStdDev = 30f)
            var t = 0L
            var out: EngineOutput? = null
            repeat(60) {
                t += 1000L
                out = engine.tick(t, 1000L, face, CameraHealth.ACTIVE, cycleSettings, false)
            }
            val enteredBreak = out?.phase == MonitorPhase.AUTO_BREAK && out?.sirenShouldRing == false
            repeat(60) {
                t += 1000L
                out = engine.tick(t, 1000L, face, CameraHealth.ACTIVE, cycleSettings, false)
            }
            val backToStudy = out?.phase == MonitorPhase.STUDYING && out?.studyDurationMs == 60_000L && out?.breakDurationMs == 60_000L
            val ok = enteredBreak && backToStudy
            DiagnosticItem(
                16, "Chu kỳ học & nghỉ tự động", "Hết giờ học tự nghỉ, hết giờ nghỉ tự quay lại học",
                if (ok) CheckStatus.PASSED else CheckStatus.FAILED,
                if (ok) "Đạt: tự chuyển nghỉ 60s rồi quay lại học chính xác" else "Lỗi luân phiên học/nghỉ"
            )
        }

        return listOf(test1, test2, test3, test4, test5, test6, test7, test8, test9, test10, test11, test12, test13, test14, test15, test16)
    }
}
