package com.example.vision

import android.graphics.RectF

enum class CameraHealth {
    WAITING_PERMISSION,
    STARTING,
    ACTIVE,
    COVERED,
    NO_FRAMES,
    ERROR,
}

data class FaceDetectionSnapshot(
    val faceCount: Int = 0,
    val largestFaceWidthRatio: Float = 0f,
    val largestFaceHeightRatio: Float = 0f,
    val headEulerAngleX: Float = 0f, // negative = looking down (cúi đầu)
    val headEulerAngleY: Float = 0f, // horizontal turn
    val headEulerAngleZ: Float = 0f, // roll / tilt left-right (nghiêng đầu)
    val leftEyeOpenProb: Float? = null, // 0..1 from ML Kit Classification
    val rightEyeOpenProb: Float? = null, // 0..1 from ML Kit Classification
    val normalizedBox: RectF? = null, // 0..1 coordinates, mirrored for front camera
    val avgLuma: Float = 128f,
    val lumaStdDev: Float = 32f,
    val isLikelyCovered: Boolean = false,
    val isLowLight: Boolean = false,
    val isFrontCamera: Boolean = true,
    val fps: Float = 0f,
    val timestampMs: Long = 0L,
    val sceneDescriptor: SceneDescriptor? = null,
)
