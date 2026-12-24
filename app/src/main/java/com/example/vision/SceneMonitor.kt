package com.example.vision

import androidx.camera.core.ImageProxy
import kotlin.math.abs
import kotlin.math.sqrt

enum class SceneStatus(val labelVi: String) {
    DISABLED("Tắt"),
    IDLE("Chờ bắt đầu"),
    CALIBRATING("Đang quét mốc (5s)"),
    NORMAL("Bình thường"),
    CHANGED("Phát hiện thay đổi"),
}

data class SceneCheckResult(
    val status: SceneStatus,
    val diffScore: Float,
    val calibratedNow: Boolean = false,
    val changedNow: Boolean = false,
)

/**
 * Compact 16x12 luminance fingerprint computed strictly in memory from CameraX Y-plane.
 * No photo or video is ever stored or transmitted.
 * Border/upper background pixels receive strong weights while the center desk/student area
 * is heavily down-weighted to tolerate child movement, writing, books, or passing figures.
 */
class SceneDescriptor(val grid: FloatArray) {

    init {
        require(grid.size == GRID_WIDTH * GRID_HEIGHT) {
            "SceneDescriptor grid must have size ${GRID_WIDTH * GRID_HEIGHT}"
        }
    }

    val width: Int get() = GRID_WIDTH
    val height: Int get() = GRID_HEIGHT

    companion object {
        const val GRID_WIDTH = 16
        const val GRID_HEIGHT = 12
        const val CELL_COUNT = GRID_WIDTH * GRID_HEIGHT

        /**
         * Spatial weight mask focusing on the upper wall & side frame surroundings.
         * Center area (child, head, hands, notebook) has near-zero weight.
         */
        val SPATIAL_WEIGHTS: FloatArray = FloatArray(CELL_COUNT).also { weights ->
            for (y in 0 until GRID_HEIGHT) {
                for (x in 0 until GRID_WIDTH) {
                    val isTopBand = y <= 2
                    val isSideBand = x <= 2 || x >= GRID_WIDTH - 3
                    val isBottomEdge = y == GRID_HEIGHT - 1
                    val isCenterZone = x in 3..(GRID_WIDTH - 4) && y in 3..(GRID_HEIGHT - 2)
                    weights[y * GRID_WIDTH + x] = when {
                        isTopBand -> 1.0f
                        isSideBand -> 0.85f
                        isBottomEdge -> 0.20f
                        isCenterZone -> 0.04f
                        else -> 0.15f
                    }
                }
            }
        }

        fun extractFromImageProxy(imageProxy: ImageProxy): SceneDescriptor? {
            val plane = imageProxy.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val capacity = buffer.capacity()
            val srcW = imageProxy.width
            val srcH = imageProxy.height
            if (srcW <= 0 || srcH <= 0) return null

            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val rotation = imageProxy.imageInfo.rotationDegrees

            val uprightW = if (rotation == 90 || rotation == 270) srcH else srcW
            val uprightH = if (rotation == 90 || rotation == 270) srcW else srcH

            val grid = FloatArray(CELL_COUNT)
            val counts = IntArray(CELL_COUNT)

            // Sample up to 3x3 points per target grid cell for noise resilience at minimal CPU cost
            for (gy in 0 until GRID_HEIGHT) {
                for (gx in 0 until GRID_WIDTH) {
                    var sum = 0f
                    var cnt = 0
                    for (sy in 0 until 2) {
                        for (sx in 0 until 2) {
                            val u = ((gx + (sx + 0.5f) / 2f) / GRID_WIDTH).coerceIn(0f, 0.999f)
                            val v = ((gy + (sy + 0.5f) / 2f) / GRID_HEIGHT).coerceIn(0f, 0.999f)
                            val ux = (u * uprightW).toInt().coerceIn(0, uprightW - 1)
                            val uy = (v * uprightH).toInt().coerceIn(0, uprightH - 1)

                            val (px, py) = when (rotation) {
                                90 -> uy to (srcH - 1 - ux)
                                180 -> (srcW - 1 - ux) to (srcH - 1 - uy)
                                270 -> (srcW - 1 - uy) to ux
                                else -> ux to uy
                            }
                            val idx = py.coerceIn(0, srcH - 1) * rowStride + px.coerceIn(0, srcW - 1) * pixelStride
                            if (idx in 0 until capacity) {
                                sum += (buffer.get(idx).toInt() and 0xFF).toFloat()
                                cnt++
                            }
                        }
                    }
                    val cellIdx = gy * GRID_WIDTH + gx
                    if (cnt > 0) {
                        grid[cellIdx] = sum / cnt
                        counts[cellIdx] = cnt
                    }
                }
            }
            return SceneDescriptor(grid)
        }

        fun averageOf(samples: List<SceneDescriptor>): SceneDescriptor? {
            if (samples.isEmpty()) return null
            val avg = FloatArray(CELL_COUNT)
            val inv = 1f / samples.size.toFloat()
            for (s in samples) {
                for (i in 0 until CELL_COUNT) {
                    avg[i] += s.grid[i] * inv
                }
            }
            return SceneDescriptor(avg)
        }

        /**
         * Lighting-tolerant, border-weighted structural difference score in [0f..1f].
         * Subtracts weighted mean and normalizes contrast so lamp/window brightness shifts
         * do not trigger false alarms, while moving the phone to another room/angle scores high.
         */
        fun computeDiffScore(reference: SceneDescriptor, sample: SceneDescriptor): Float {
            var wSum = 0.0
            var rMean = 0.0
            var sMean = 0.0
            for (i in 0 until CELL_COUNT) {
                val w = SPATIAL_WEIGHTS[i].toDouble()
                wSum += w
                rMean += w * reference.grid[i]
                sMean += w * sample.grid[i]
            }
            if (wSum <= 0.0) return 0f
            rMean /= wSum
            sMean /= wSum

            var rVar = 0.0
            var sVar = 0.0
            var cov = 0.0
            for (i in 0 until CELL_COUNT) {
                val w = SPATIAL_WEIGHTS[i].toDouble()
                val rd = reference.grid[i] - rMean
                val sd = sample.grid[i] - sMean
                rVar += w * rd * rd
                sVar += w * sd * sd
                cov += w * rd * sd
            }
            val rStd = sqrt((rVar / wSum).coerceAtLeast(0.0))
            val sStd = sqrt((sVar / wSum).coerceAtLeast(0.0))

            // Flat uniform frame vs textured room background
            if (rStd < 5.0 && sStd < 5.0) {
                return (abs(rMean - sMean) / 180.0).toFloat().coerceIn(0f, 1f)
            }
            if ((rStd < 4.5 && sStd > 14.0) || (sStd < 4.5 && rStd > 14.0)) {
                return 0.85f
            }

            // Combine normalized cosine distance + weighted normalized absolute difference
            val denom = (rStd * sStd).coerceAtLeast(1.0)
            val ncc = (cov / (wSum * denom)).coerceIn(-1.0, 1.0)
            val cosineDist = 0.5 * (1.0 - ncc)

            var madNorm = 0.0
            val rScale = rStd.coerceAtLeast(8.0)
            val sScale = sStd.coerceAtLeast(8.0)
            for (i in 0 until CELL_COUNT) {
                val w = SPATIAL_WEIGHTS[i].toDouble()
                val rn = (reference.grid[i] - rMean) / rScale
                val sn = (sample.grid[i] - sMean) / sScale
                madNorm += w * abs(rn - sn)
            }
            val normalizedMad = (madNorm / wSum * 0.45).coerceIn(0.0, 1.0)

            return (cosineDist * 0.65 + normalizedMad * 0.35).toFloat().coerceIn(0f, 1f)
        }
    }
}

/**
 * Coordinates the 5-second initial background calibration and periodic (default 5-minute)
 * single-frame scene comparisons. Thread-safe for CameraX analyzer & UI coroutine access.
 */
class SceneMonitor(
    val calibrationDurationMs: Long = 5_000L,
    val diffThreshold: Float = 0.26f,
    private val calibrationSampleIntervalMs: Long = 450L,
) {
    private var status: SceneStatus = SceneStatus.IDLE
    private var reference: SceneDescriptor? = null
    private val calibrationSamples = mutableListOf<SceneDescriptor>()
    private var calibrationStartMs: Long = -1L
    private var lastCalibrationSampleMs: Long = -1L
    private var nextCheckAtMs: Long = -1L
    private var lastDiffScore: Float = 0f
    private var awaitingSingleCheckFrame: Boolean = false

    @Synchronized
    fun currentStatus(): SceneStatus = status

    @Synchronized
    fun currentDiffScore(): Float = lastDiffScore

    @Synchronized
    fun calibrationSecondsLeft(nowMs: Long): Int {
        if (status != SceneStatus.CALIBRATING || calibrationStartMs < 0L) return 0
        val remainMs = (calibrationDurationMs - (nowMs - calibrationStartMs)).coerceAtLeast(0L)
        return ((remainMs + 999L) / 1000L).toInt()
    }

    @Synchronized
    fun hasReference(): Boolean = reference != null

    @Synchronized
    fun startSession(nowMs: Long, enabled: Boolean) {
        calibrationSamples.clear()
        lastDiffScore = 0f
        awaitingSingleCheckFrame = false
        if (!enabled) {
            status = SceneStatus.DISABLED
            reference = null
            calibrationStartMs = -1L
            nextCheckAtMs = -1L
            return
        }
        status = SceneStatus.CALIBRATING
        reference = null
        calibrationStartMs = nowMs
        lastCalibrationSampleMs = -1L
        nextCheckAtMs = -1L
    }

    @Synchronized
    fun recalibrate(nowMs: Long, enabled: Boolean) {
        startSession(nowMs, enabled)
    }

    @Synchronized
    fun reset(enabled: Boolean) {
        calibrationSamples.clear()
        reference = null
        calibrationStartMs = -1L
        lastCalibrationSampleMs = -1L
        nextCheckAtMs = -1L
        lastDiffScore = 0f
        awaitingSingleCheckFrame = false
        status = if (enabled) SceneStatus.IDLE else SceneStatus.DISABLED
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        if (!enabled) {
            reset(enabled = false)
        } else if (status == SceneStatus.DISABLED) {
            status = SceneStatus.IDLE
        }
    }

    /**
     * Tells FaceFrameAnalyzer whether to extract a Y-plane descriptor on the current frame.
     * Outside the 5s calibration window and the single periodic check, always returns false.
     */
    @Synchronized
    fun shouldCaptureFrame(
        nowMs: Long,
        isActivelyStudying: Boolean,
        enabled: Boolean,
        intervalMs: Long,
    ): Boolean {
        if (!enabled || !isActivelyStudying) return false
        if (status == SceneStatus.CALIBRATING) {
            if (calibrationStartMs < 0L) calibrationStartMs = nowMs
            val elapsed = nowMs - calibrationStartMs
            if (elapsed <= calibrationDurationMs + 500L) {
                return lastCalibrationSampleMs < 0L ||
                    nowMs - lastCalibrationSampleMs >= calibrationSampleIntervalMs
            }
            return true // finalize calibration with one more frame
        }
        if (reference != null && nextCheckAtMs > 0L && nowMs >= nextCheckAtMs) {
            awaitingSingleCheckFrame = true
            return true
        }
        return awaitingSingleCheckFrame
    }

    /**
     * Processes a captured frame descriptor during calibration or a scheduled check.
     */
    @Synchronized
    fun onDescriptorCaptured(
        descriptor: SceneDescriptor,
        nowMs: Long,
        enabled: Boolean,
        intervalMs: Long,
    ): SceneCheckResult? {
        if (!enabled) {
            status = SceneStatus.DISABLED
            return null
        }

        if (status == SceneStatus.CALIBRATING) {
            if (calibrationStartMs < 0L) calibrationStartMs = nowMs
            calibrationSamples.add(descriptor)
            lastCalibrationSampleMs = nowMs
            if (nowMs - calibrationStartMs >= calibrationDurationMs && calibrationSamples.isNotEmpty()) {
                reference = SceneDescriptor.averageOf(calibrationSamples)
                calibrationSamples.clear()
                status = SceneStatus.NORMAL
                lastDiffScore = 0f
                nextCheckAtMs = nowMs + intervalMs.coerceAtLeast(1_000L)
                awaitingSingleCheckFrame = false
                return SceneCheckResult(
                    status = SceneStatus.NORMAL,
                    diffScore = 0f,
                    calibratedNow = true,
                )
            }
            return SceneCheckResult(status = SceneStatus.CALIBRATING, diffScore = 0f)
        }

        val ref = reference ?: return null
        if (!awaitingSingleCheckFrame && (nextCheckAtMs <= 0L || nowMs < nextCheckAtMs)) {
            return null
        }

        awaitingSingleCheckFrame = false
        val score = SceneDescriptor.computeDiffScore(ref, descriptor)
        lastDiffScore = score
        nextCheckAtMs = nowMs + intervalMs.coerceAtLeast(1_000L)
        val prevStatus = status
        val changed = score >= diffThreshold
        status = if (changed) SceneStatus.CHANGED else SceneStatus.NORMAL
        return SceneCheckResult(
            status = status,
            diffScore = score,
            changedNow = changed && prevStatus != SceneStatus.CHANGED,
        )
    }
}
