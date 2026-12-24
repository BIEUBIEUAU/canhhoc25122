package com.example.vision

import android.content.Context
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Safely manages CameraX lifecycle, front-camera selection (with rear fallback),
 * battery-optimized low-resolution analysis, and clean teardown.
 */
class CameraController(
    private val context: Context,
    private val powerSaverProvider: () -> Boolean,
    private val onSnapshot: (FaceDetectionSnapshot) -> Unit,
    private val onHealthChanged: (CameraHealth, String?) -> Unit,
    private val shouldCaptureSceneProvider: () -> Boolean = { false },
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var analyzer: FaceFrameAnalyzer? = null
    @Volatile
    private var isFrontCamera: Boolean = true
    @Volatile
    private var isBound: Boolean = false

    fun bind(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        onHealthChanged(CameraHealth.STARTING, null)
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider

                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                        isFrontCamera = true
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                        isFrontCamera = false
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    else -> {
                        isBound = false
                        onHealthChanged(CameraHealth.ERROR, "Không tìm thấy camera trên thiết bị.")
                        return@addListener
                    }
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(480, 640),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                analyzer?.close()
                val newAnalyzer = FaceFrameAnalyzer(
                    isFrontCameraProvider = { isFrontCamera },
                    minIntervalMsProvider = { if (powerSaverProvider()) 210L else 120L },
                    onSnapshot = onSnapshot,
                    onFrameError = { msg -> onHealthChanged(CameraHealth.ERROR, msg) },
                    shouldCaptureSceneProvider = shouldCaptureSceneProvider,
                )
                analyzer = newAnalyzer

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(analysisExecutor, newAnalyzer)
                    }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                isBound = true
                onHealthChanged(CameraHealth.ACTIVE, null)
            } catch (t: Throwable) {
                isBound = false
                onHealthChanged(
                    CameraHealth.ERROR,
                    "Lỗi khởi động camera: ${t.localizedMessage ?: "Không xác định"}"
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        isBound = false
        try {
            cameraProvider?.unbindAll()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        unbind()
        analyzer?.close()
        analyzer = null
        try {
            analysisExecutor.shutdown()
        } catch (_: Throwable) {
        }
    }

    fun isCameraBound(): Boolean = isBound
}
