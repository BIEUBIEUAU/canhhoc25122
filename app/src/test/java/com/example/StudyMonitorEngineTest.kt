package com.example

import com.example.domain.FacePresenceState
import com.example.domain.MonitorPhase
import com.example.domain.PostureAlert
import com.example.domain.StudyMonitorEngine
import com.example.domain.StudySettings
import com.example.domain.VoiceCueType
import com.example.vision.CameraHealth
import com.example.vision.FaceDetectionSnapshot
import com.example.vision.SceneDescriptor
import com.example.vision.SceneMonitor
import com.example.vision.SceneStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMonitorEngineTest {

    private val defaultSettings = StudySettings(
        autoStartEnabled = true,
        faceConfirmSec = 2,
        sirenEnabled = true,
        absentTimeoutSec = 10,
        headDownTimeoutSec = 15,
        headDownAngleDeg = 20f,
        calibratedPitchOffsetDeg = 0f,
        tooCloseTimeoutSec = 5,
        tooCloseRatio = 0.52f,
        postureSoundEnabled = true,
        sceneScanEnabled = true,
        sceneScanIntervalMin = 5,
    )

    @Test
    fun sittingStillCountsAsStudying() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val stillFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.28f)
        var out = engine.tick(1000L, 1000L, stillFace, CameraHealth.ACTIVE, defaultSettings, false)
        repeat(19) { i ->
            out = engine.tick((i + 2) * 1000L, 1000L, stillFace, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(MonitorPhase.STUDYING, out.phase)
        assertEquals(FacePresenceState.PRESENT, out.facePresenceState)
        assertEquals(20_000L, out.studyDurationMs)
        assertEquals(0, out.absentAlertCount)
        assertFalse(out.sirenShouldRing)
    }

    @Test
    fun scenario1And2_briefLookDownAndHeadTiltMovementNoFalseAlarm() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val normalFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, headEulerAngleZ = 0f, largestFaceWidthRatio = 0.30f)
        val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f, isLikelyCovered = false)
        val downFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = -26f, largestFaceWidthRatio = 0.30f)
        val tiltFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleZ = 25f, largestFaceWidthRatio = 0.30f)

        var t = 0L
        engine.tick(t + 500L, 500L, normalFace, CameraHealth.ACTIVE, defaultSettings, false).also { t += 500L }

        // Brief look down (3s) -> no posture warning
        repeat(3) {
            t += 1000L
            val o = engine.tick(t, 1000L, downFace, CameraHealth.ACTIVE, defaultSettings, false)
            assertEquals(0, o.headDownCount)
            assertTrue(o.postureAlert != PostureAlert.HEAD_DOWN_WARNING)
        }

        // Brief loss of face during head tilt/movement (1.5s < 2s) -> CONFIRMING only, 0 absence!
        repeat(3) {
            t += 500L
            val o = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, defaultSettings, false)
            assertEquals(FacePresenceState.CONFIRMING, o.facePresenceState)
            assertEquals(MonitorPhase.STUDYING, o.phase)
            assertEquals(0L, o.absentDurationMs)
            assertFalse(o.sirenShouldRing)
        }

        // Face returns inside 2s -> cancelled cleanly, 0 absence recorded
        t += 500L
        val recovered = engine.tick(t, 500L, tiltFace, CameraHealth.ACTIVE, defaultSettings, false)
        assertEquals(FacePresenceState.PRESENT, recovered.facePresenceState)
        assertEquals(MonitorPhase.STUDYING, recovered.phase)
        assertEquals(0L, recovered.absentDurationMs)
        assertEquals(0, recovered.absentAlertCount)
    }

    @Test
    fun scenario3_4_5_confirm2sThenSirenAtConfiguredDelayThenConfirm2sStopSiren() {
        val customSettings = defaultSettings.copy(absentTimeoutSec = 30, faceConfirmSec = 2, sirenEnabled = true)
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val face = FaceDetectionSnapshot(faceCount = 1, avgLuma = 120f, lumaStdDev = 30f)
        val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)

        var t = 0L
        t += 500L
        engine.tick(t, 500L, face, CameraHealth.ACTIVE, customSettings, false)

        // First 1.5s without face -> CONFIRMING, no warning yet
        repeat(3) {
            t += 500L
            val o = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, customSettings, false)
            assertEquals(FacePresenceState.CONFIRMING, o.facePresenceState)
            assertEquals(MonitorPhase.STUDYING, o.phase)
            assertFalse(o.sirenShouldRing)
        }

        // At 2.0s -> confirmed ABSENT, screen warning visible, siren NOT ringing yet (28s left)
        t += 500L
        val warn2s = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, customSettings, false)
        assertEquals(FacePresenceState.ABSENT, warn2s.facePresenceState)
        assertEquals(MonitorPhase.ABSENT_WARNING, warn2s.phase)
        assertEquals(28_000L, warn2s.sirenRemainingMs)
        assertFalse(warn2s.sirenShouldRing)

        // Advance to 29.5s total absence -> still warning, no siren
        repeat(55) {
            t += 500L
            val o = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, customSettings, false)
            assertEquals(MonitorPhase.ABSENT_WARNING, o.phase)
            assertFalse(o.sirenShouldRing)
        }

        // At 30.0s -> siren rings!
        t += 500L
        val alarm = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, customSettings, false)
        assertEquals(MonitorPhase.ABSENT_ALARM, alarm.phase)
        assertTrue(alarm.sirenShouldRing)
        assertEquals(1, alarm.absentAlertCount)

        // Child returns: 1.5s stable face -> still CONFIRMING return
        repeat(3) {
            t += 500L
            val o = engine.tick(t, 500L, face, CameraHealth.ACTIVE, customSettings, false)
            assertEquals(FacePresenceState.CONFIRMING, o.facePresenceState)
        }

        // At 2.0s stable face -> confirmed PRESENT and siren stops!
        t += 500L
        val backConfirmed = engine.tick(t, 500L, face, CameraHealth.ACTIVE, customSettings, false)
        assertEquals(FacePresenceState.PRESENT, backConfirmed.facePresenceState)
        assertEquals(MonitorPhase.STUDYING, backConfirmed.phase)
        assertFalse(backConfirmed.sirenShouldRing)
    }

    @Test
    fun sirenDisabledNeverRingsEvenAfterDelay() {
        val mutedSettings = defaultSettings.copy(sirenEnabled = false, absentTimeoutSec = 5)
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)
        var t = 0L
        var out = engine.tick(500L, 500L, noFace, CameraHealth.ACTIVE, mutedSettings, false)
        t = 500L
        repeat(15) {
            t += 500L
            out = engine.tick(t, 500L, noFace, CameraHealth.ACTIVE, mutedSettings, false)
        }
        assertEquals(MonitorPhase.ABSENT_ALARM, out.phase)
        assertFalse(out.sirenShouldRing)
    }

    @Test
    fun scenario6_coveredAndDisconnectedCameraNotCountedAsAbsent() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val covered = FaceDetectionSnapshot(faceCount = 0, avgLuma = 5f, lumaStdDev = 2f, isLikelyCovered = true)
        var t = 0L
        var out = engine.tick(1000L, 1000L, covered, CameraHealth.ACTIVE, defaultSettings, false)
        repeat(14) {
            t += 1000L
            out = engine.tick(t + 1000L, 1000L, covered, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(MonitorPhase.CAMERA_INTERRUPTED, out.phase)
        assertEquals(0, out.absentAlertCount)
        assertEquals(0L, out.absentDurationMs)
        assertEquals(1, out.cameraInterruptCount)
        assertFalse(out.sirenShouldRing)

        // Lost frame / disconnected camera also must not count as absent
        val staleOut = engine.tick(t + 2000L, 1000L, FaceDetectionSnapshot(faceCount = 0), CameraHealth.NO_FRAMES, defaultSettings, true)
        assertEquals(MonitorPhase.CAMERA_INTERRUPTED, staleOut.phase)
        assertEquals(0L, staleOut.absentDurationMs)
        assertFalse(staleOut.sirenShouldRing)
    }

    @Test
    fun scenario7_sceneScanDetectsPhoneMovedAndIgnoresCenterAndLighting() {
        val sm = SceneMonitor(calibrationDurationMs = 5_000L, diffThreshold = 0.26f)
        val baseRoom = SceneDescriptor(FloatArray(SceneDescriptor.CELL_COUNT) { idx ->
            val x = idx % SceneDescriptor.GRID_WIDTH
            val y = idx / SceneDescriptor.GRID_WIDTH
            when {
                x < 4 -> 35f + y * 2f
                x > 11 -> 195f - y * 2f
                else -> 110f
            }
        })
        // Brighter lamp + child moved in center area -> should remain NORMAL
        val shiftedLightAndChild = SceneDescriptor(FloatArray(SceneDescriptor.CELL_COUNT) { idx ->
            val x = idx % SceneDescriptor.GRID_WIDTH
            val y = idx / SceneDescriptor.GRID_WIDTH
            val isCenter = x in 3..12 && y in 4..10
            if (isCenter) 220f else (baseRoom.grid[idx] + 35f).coerceAtMost(255f)
        })
        // Completely different room/wall background -> should trigger CHANGED
        val movedRoom = SceneDescriptor(FloatArray(SceneDescriptor.CELL_COUNT) { idx ->
            val x = idx % SceneDescriptor.GRID_WIDTH
            when {
                x < 4 -> 220f
                x > 11 -> 30f
                else -> 130f
            }
        })

        sm.startSession(0L, enabled = true)
        assertTrue(sm.shouldCaptureFrame(0L, isActivelyStudying = true, enabled = true, intervalMs = 300_000L))
        sm.onDescriptorCaptured(baseRoom, 0L, enabled = true, intervalMs = 300_000L)
        val calib = sm.onDescriptorCaptured(baseRoom, 5_000L, enabled = true, intervalMs = 300_000L)
        assertTrue(calib?.calibratedNow == true)

        // Between 5s and 5min: must NOT capture frames continuously!
        assertFalse(sm.shouldCaptureFrame(60_000L, isActivelyStudying = true, enabled = true, intervalMs = 300_000L))
        assertFalse(sm.shouldCaptureFrame(299_000L, isActivelyStudying = true, enabled = true, intervalMs = 300_000L))

        // At 5min (305_000ms): triggers single check frame
        assertTrue(sm.shouldCaptureFrame(305_000L, isActivelyStudying = true, enabled = true, intervalMs = 300_000L))
        val lightCheck = sm.onDescriptorCaptured(shiftedLightAndChild, 305_000L, enabled = true, intervalMs = 300_000L)
        assertEquals(SceneStatus.NORMAL, lightCheck?.status)

        // Next 5min check with phone moved to another room
        assertTrue(sm.shouldCaptureFrame(605_000L, isActivelyStudying = true, enabled = true, intervalMs = 300_000L))
        val movedCheck = sm.onDescriptorCaptured(movedRoom, 605_000L, enabled = true, intervalMs = 300_000L)
        assertEquals(SceneStatus.CHANGED, movedCheck?.status)
        assertTrue(movedCheck?.changedNow == true)
    }

    @Test
    fun scenario8And9_autoCycleSwitchesToBreakThenBackToStudy() {
        val cycleSettings = defaultSettings.copy(
            autoCycleEnabled = true,
            cycleStudyMinutes = 1,
            cycleBreakMinutes = 1,
        )
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val face = FaceDetectionSnapshot(faceCount = 1, avgLuma = 120f, lumaStdDev = 30f)
        val noFace = FaceDetectionSnapshot(faceCount = 0, avgLuma = 120f, lumaStdDev = 30f)

        var t = 0L
        var out = engine.tick(1000L, 1000L, face, CameraHealth.ACTIVE, cycleSettings, false)
        t = 1000L
        repeat(59) {
            t += 1000L
            out = engine.tick(t, 1000L, face, CameraHealth.ACTIVE, cycleSettings, false)
        }
        assertEquals(MonitorPhase.AUTO_BREAK, out.phase)
        assertEquals(VoiceCueType.CYCLE_BREAK_START, out.voiceCue)
        assertFalse(out.sirenShouldRing)
        assertEquals(60_000L, out.studyDurationMs)

        // During AUTO_BREAK, child leaving desk MUST NOT ring siren or count absent time!
        repeat(59) {
            t += 1000L
            out = engine.tick(t, 1000L, noFace, CameraHealth.ACTIVE, cycleSettings, false)
            assertEquals(MonitorPhase.AUTO_BREAK, out.phase)
            assertFalse(out.sirenShouldRing)
            assertEquals(0L, out.absentDurationMs)
            assertEquals(60_000L, out.studyDurationMs)
        }

        // Break ends -> automatically back to STUDYING!
        t += 1000L
        out = engine.tick(t, 1000L, face, CameraHealth.ACTIVE, cycleSettings, false)
        assertEquals(MonitorPhase.STUDYING, out.phase)
        assertEquals(VoiceCueType.CYCLE_STUDY_START, out.voiceCue)
        assertEquals(60_000L, out.studyDurationMs)
        assertEquals(60_000L, out.breakDurationMs)
    }

    @Test
    fun scenario10_pauseAndResumePreserveStatistics() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val face = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.30f)
        repeat(5) { i ->
            engine.tick((i + 1) * 1000L, 1000L, face, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(5_000L, engine.studyDurationMs)

        engine.pauseByParent(5_000L)
        var out = engine.tick(6_000L, 1000L, face, CameraHealth.ACTIVE, defaultSettings, false)
        repeat(19) { i ->
            out = engine.tick(6_000L + (i + 1) * 1000L, 1000L, face, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(MonitorPhase.PAUSED_BY_PARENT, out.phase)
        assertEquals(5_000L, out.studyDurationMs)
        assertEquals(20_000L, out.breakDurationMs)
        assertFalse(out.sirenShouldRing)

        // Resume and study 3 more seconds -> totals must accumulate cleanly
        engine.resumeByParent(25_000L)
        repeat(3) { i ->
            out = engine.tick(25_000L + (i + 1) * 1000L, 1000L, face, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(MonitorPhase.STUDYING, out.phase)
        assertEquals(8_000L, out.studyDurationMs)
        assertEquals(20_000L, out.breakDurationMs)
    }

    @Test
    fun briefBookGlanceIgnoredWhileSustainedHeadDownWarns() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val down = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = -28f, largestFaceWidthRatio = 0.30f)
        val up = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.30f)
        var t = 0L
        repeat(4) {
            t += 1000L
            val o = engine.tick(t, 1000L, down, CameraHealth.ACTIVE, defaultSettings, false)
            assertEquals(0, o.headDownCount)
            assertTrue(o.postureAlert != PostureAlert.HEAD_DOWN_WARNING)
        }
        repeat(3) {
            t += 1000L
            engine.tick(t, 1000L, up, CameraHealth.ACTIVE, defaultSettings, false)
        }
        var longOut = engine.tick(t + 1000L, 1000L, down, CameraHealth.ACTIVE, defaultSettings, false)
        repeat(14) {
            t += 1000L
            longOut = engine.tick(t + 1000L, 1000L, down, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(PostureAlert.HEAD_DOWN_WARNING, longOut.postureAlert)
        assertEquals(1, longOut.headDownCount)
        assertTrue(longOut.postureChimeTrigger)
    }

    @Test
    fun tooCloseAndHeadTiltAndDrowsyAndLowLightStillWork() {
        val engine = StudyMonitorEngine()
        engine.startManual(0L)
        val close = FaceDetectionSnapshot(faceCount = 1, headEulerAngleX = 0f, largestFaceWidthRatio = 0.62f)
        var t = 0L
        var out = engine.tick(1000L, 1000L, close, CameraHealth.ACTIVE, defaultSettings, false)
        t = 1000L
        repeat(4) {
            t += 1000L
            out = engine.tick(t, 1000L, close, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(PostureAlert.TOO_CLOSE_WARNING, out.postureAlert)
        assertEquals(1, out.tooCloseCount)

        val tiltFace = FaceDetectionSnapshot(faceCount = 1, headEulerAngleZ = 28f, largestFaceWidthRatio = 0.30f)
        repeat(12) {
            t += 1000L
            out = engine.tick(t, 1000L, tiltFace, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(PostureAlert.HEAD_TILT_WARNING, out.postureAlert)
        assertEquals(1, out.headTiltCount)

        val drowsyFace = FaceDetectionSnapshot(
            faceCount = 1, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.08f, largestFaceWidthRatio = 0.30f,
            avgLuma = 30f, lumaStdDev = 18f, isLowLight = true, isLikelyCovered = false
        )
        repeat(4) {
            t += 1000L
            out = engine.tick(t, 1000L, drowsyFace, CameraHealth.ACTIVE, defaultSettings, false)
        }
        assertEquals(PostureAlert.DROWSY_WARNING, out.postureAlert)
        assertEquals(1, out.drowsyCount)
        assertTrue(out.lowLightActive)
        assertEquals(1, out.lowLightCount)
    }

    @Test
    fun pinHashingVerifiesCorrectly() {
        val hash = com.example.util.SecurityUtil.hashPin("2580")
        assertTrue(com.example.util.SecurityUtil.verifyPin("2580", hash))
        assertFalse(com.example.util.SecurityUtil.verifyPin("1234", hash))
    }
}
