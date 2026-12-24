package com.example.ui.components

import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.domain.MonitorPhase
import com.example.domain.MonitorUiState
import com.example.domain.PostureAlert
import com.example.ui.theme.JetBrainsMono
import com.example.vision.CameraHealth

@Composable
fun CameraPreviewPanel(
    state: MonitorUiState,
    previewView: PreviewView,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            state.phase == MonitorPhase.ABSENT_ALARM -> MaterialTheme.colorScheme.error
            state.phase == MonitorPhase.CAMERA_INTERRUPTED -> Color(0xFF7C3AED)
            state.phase == MonitorPhase.ABSENT_WARNING -> MaterialTheme.colorScheme.tertiary
            state.postureAlert == PostureAlert.HEAD_DOWN_WARNING ||
                state.postureAlert == PostureAlert.TOO_CLOSE_WARNING -> MaterialTheme.colorScheme.tertiary
            state.phase == MonitorPhase.STUDYING -> MaterialTheme.colorScheme.primary
            state.phase == MonitorPhase.PAUSED_BY_PARENT -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(260),
        label = "camera_border_color"
    )

    val cdCamera = stringResource(R.string.cd_camera_preview)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0B1413))
            .border(3.dp, borderColor, RoundedCornerShape(24.dp))
            .semantics { contentDescription = cdCamera }
    ) {
        if (state.hasCameraPermission) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Geometric face-tracking frame (zero identity data, pure bounding-box presence guide)
            val snap = state.latestSnapshot
            val boxColor = when {
                state.postureAlert == PostureAlert.HEAD_DOWN_WARNING ||
                    state.postureAlert == PostureAlert.TOO_CLOSE_WARNING -> Color(0xFFFBBF24)
                snap.faceCount > 0 -> Color(0xFF2DD4BF)
                else -> Color.Transparent
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val box = snap.normalizedBox
                if (box != null && snap.faceCount > 0) {
                    val left = box.left * size.width
                    val top = box.top * size.height
                    val w = (box.right - box.left) * size.width
                    val h = (box.bottom - box.top) * size.height
                    drawRoundRect(
                        color = boxColor,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(24f, 24f),
                        style = Stroke(width = 6f)
                    )
                }
            }

            // Subtle top & bottom gradient scrims for crisp overlay pills
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                        )
                    )
            )

            // Top overlay chips: Live status + Camera health
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dotColor = when {
                            state.cameraHealth == CameraHealth.COVERED ||
                                state.cameraHealth == CameraHealth.NO_FRAMES ||
                                state.cameraHealth == CameraHealth.ERROR -> Color(0xFFA78BFA)
                            snap.faceCount > 0 -> Color(0xFF2DD4BF)
                            else -> Color(0xFFFBBF24)
                        }
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                state.cameraHealth == CameraHealth.COVERED -> "Bị che / tối"
                                state.cameraHealth == CameraHealth.NO_FRAMES -> "Mất khung hình"
                                state.cameraHealth == CameraHealth.ERROR -> "Lỗi camera"
                                state.phase == MonitorPhase.PAUSED_BY_PARENT -> "Đã tạm nghỉ"
                                snap.faceCount > 0 -> "Có mặt (${snap.faceCount})"
                                else -> "Chưa thấy mặt"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (snap.fps > 0f && state.cameraHealth == CameraHealth.ACTIVE) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.52f),
                    ) {
                        Text(
                            text = "${"%.1f".format(snap.fps)} FPS",
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            color = Color.White.copy(alpha = 0.9f),
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            // Bottom hint bar showing camera type + privacy assurance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (snap.isFrontCamera) "Camera trước • Xử lý tại máy" else "Camera sau (dự phòng)",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = "Sáng ${snap.avgLuma.toInt()}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            // Overlay banner when camera is occluded/interrupted
            if (state.cameraHealth == CameraHealth.COVERED ||
                state.cameraHealth == CameraHealth.NO_FRAMES ||
                state.cameraHealth == CameraHealth.ERROR
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2E1065).copy(alpha = 0.78f))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.VideocamOff,
                            contentDescription = null,
                            tint = Color(0xFFEDE9FE),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = when (state.cameraHealth) {
                                CameraHealth.COVERED -> "Camera đang bị che hoặc quá tối"
                                CameraHealth.NO_FRAMES -> "Camera tạm mất khung hình"
                                else -> "Camera gặp sự cố"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.cameraErrorMessage
                                ?: "Hệ thống tạm ngưng đếm rời vị trí để không báo nhầm.",
                            color = Color(0xFFDDD6FE),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // Permission Request Card inside preview frame
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NoPhotography,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.permission_camera_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.permission_camera_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("grant_camera_permission_button")
                ) {
                    Text(stringResource(R.string.permission_camera_button))
                }
            }
        }
    }
}
