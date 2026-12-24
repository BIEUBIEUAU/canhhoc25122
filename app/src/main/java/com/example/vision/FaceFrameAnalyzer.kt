package com.example.vision

import android.graphics.RectF
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

/**
 * Offline, zero-storage CameraX analyzer using ML Kit Face Detection.
 * Enables CLASSIFICATION_MODE_ALL for eye-open probability (drowsiness detection),
 * tracks head Euler angles (pitch X & roll Z), and distinguishes covered lens vs low light.
 */
class FaceFrameAnalyzer(
    private val isFrontCameraProvider: () -> Boolean,
    private val minIntervalMsProvider: () -> Long,
    private val onSnapshot: (FaceDetectionSnapshot) -> Unit,
    private val onFrameError: (String) -> Unit,
    private val shouldCaptureSceneProvider: () -> Boolean = { false },
) : ImageAnalysis.Analyzer {

    private val detector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.12f)
            .enableTracking()
            .build()
    )

    private val isProcessing = AtomicBoolean(false)
    private val lastAnalyzedMs = AtomicLong(0L)
    private val lastEmitMs = AtomicLong(0L)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        val minInterval = minIntervalMsProvider()
        if (isProcessing.get() || now - lastAnalyzedMs.get() < minInterval) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        lastAnalyzedMs.set(now)

        val lumaStats = computeLumaStats(imageProxy)
        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
        val isFront = isFrontCameraProvider()

        val prevEmit = lastEmitMs.getAndSet(now)
        val measuredFps = if (prevEmit > 0L && now > prevEmit) {
            (1000f / (now - prevEmit)).coerceIn(0.2f, 30f)
        } else {
            0f
        }

        // Distinguish completely covered lens (very dark uniform or flat solid cover) vs dim study room
        val isCoveredFrame =
            (lumaStats.mean < 12f && lumaStats.stdDev < 7.5f) ||
                (lumaStats.stdDev < 3.5f)
        val isLowLightFrame = !isCoveredFrame && lumaStats.mean < 52f
        val sceneDescriptor = if (!isCoveredFrame && shouldCaptureSceneProvider()) {
            SceneDescriptor.extractFromImageProxy(imageProxy)
        } else {
            null
        }

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, rotation)
        } catch (t: Throwable) {
            isProcessing.set(false)
            imageProxy.close()
            onFrameError("Không đọc được khung hình camera.")
            return
        }

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                val largest = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                val safeW = uprightWidth.coerceAtLeast(1).toFloat()
                val safeH = uprightHeight.coerceAtLeast(1).toFloat()

                val box = largest?.boundingBox?.let { r ->
                    val leftRaw = (r.left / safeW).coerceIn(0f, 1f)
                    val rightRaw = (r.right / safeW).coerceIn(0f, 1f)
                    val top = (r.top / safeH).coerceIn(0f, 1f)
                    val bottom = (r.bottom / safeH).coerceIn(0f, 1f)
                    if (isFront) {
                        RectF(1f - rightRaw, top, 1f - leftRaw, bottom)
                    } else {
                        RectF(leftRaw, top, rightRaw, bottom)
                    }
                }

                val widthRatio = largest?.let { (it.boundingBox.width() / safeW).coerceIn(0f, 1f) } ?: 0f
                val heightRatio = largest?.let { (it.boundingBox.height() / safeH).coerceIn(0f, 1f) } ?: 0f

                // If a valid face is detected clearly, lens is not covered
                val finalCovered = if (faces.isNotEmpty()) false else isCoveredFrame

                onSnapshot(
                    FaceDetectionSnapshot(
                        faceCount = faces.size,
                        largestFaceWidthRatio = widthRatio,
                        largestFaceHeightRatio = heightRatio,
                        headEulerAngleX = largest?.headEulerAngleX ?: 0f,
                        headEulerAngleY = largest?.headEulerAngleY ?: 0f,
                        headEulerAngleZ = largest?.headEulerAngleZ ?: 0f,
                        leftEyeOpenProb = largest?.leftEyeOpenProbability,
                        rightEyeOpenProb = largest?.rightEyeOpenProbability,
                        normalizedBox = box,
                        avgLuma = lumaStats.mean,
                        lumaStdDev = lumaStats.stdDev,
                        isLikelyCovered = finalCovered,
                        isLowLight = isLowLightFrame,
                        isFrontCamera = isFront,
                        fps = measuredFps,
                        timestampMs = now,
                        sceneDescriptor = sceneDescriptor,
                    )
                )
            }
            .addOnFailureListener {
                onSnapshot(
                    FaceDetectionSnapshot(
                        faceCount = 0,
                        avgLuma = lumaStats.mean,
                        lumaStdDev = lumaStats.stdDev,
                        isLikelyCovered = isCoveredFrame,
                        isLowLight = isLowLightFrame,
                        isFrontCamera = isFront,
                        fps = measuredFps,
                        timestampMs = now,
                        sceneDescriptor = sceneDescriptor,
                    )
                )
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        try {
            detector.close()
        } catch (_: Throwable) {
        }
    }

    private data class LumaStats(val mean: Float, val stdDev: Float)

    private fun computeLumaStats(imageProxy: ImageProxy): LumaStats {
        val plane = imageProxy.planes.firstOrNull() ?: return LumaStats(128f, 32f)
        val buffer = plane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val stepX = (width / 16).coerceAtLeast(1)
        val stepY = (height / 16).coerceAtLeast(1)

        var count = 0
        var sum = 0.0
        var sumSq = 0.0

        val capacity = buffer.capacity()
        var y = 0
        while (y < height) {
            var x = 0
            val rowOffset = y * rowStride
            while (x < width) {
                val idx = rowOffset + x * pixelStride
                if (idx in 0 until capacity) {
                    val value = (buffer.get(idx).toInt() and 0xFF).toDouble()
                    sum += value
                    sumSq += value * value
                    count++
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0) return LumaStats(128f, 32f)
        val mean = sum / count
        val variance = (sumSq / count - mean * mean).coerceAtLeast(0.0)
        return LumaStats(mean.toFloat(), sqrt(variance).toFloat())
    }
}
