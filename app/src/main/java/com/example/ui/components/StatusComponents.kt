package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FacePresenceState
import com.example.domain.MonitorPhase
import com.example.domain.MonitorUiState
import com.example.domain.PostureAlert
import com.example.domain.StudySettings
import com.example.ui.theme.CameraWarnContainerDark
import com.example.ui.theme.CameraWarnContainerLight
import com.example.ui.theme.CameraWarnDark
import com.example.ui.theme.CameraWarnLight
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OnCameraWarnContainerDark
import com.example.ui.theme.OnCameraWarnContainerLight
import com.example.vision.CameraHealth
import com.example.vision.SceneStatus

@Composable
fun StatusBannerCard(
    state: MonitorUiState,
    settings: StudySettings,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val isPostureWarn = state.postureAlert == PostureAlert.HEAD_DOWN_WARNING ||
        state.postureAlert == PostureAlert.TOO_CLOSE_WARNING ||
        state.postureAlert == PostureAlert.HEAD_TILT_WARNING ||
        state.postureAlert == PostureAlert.DROWSY_WARNING

    val targetContainer = when {
        state.phase == MonitorPhase.ABSENT_ALARM -> MaterialTheme.colorScheme.errorContainer
        state.phase == MonitorPhase.CAMERA_INTERRUPTED ->
            if (isDark) CameraWarnContainerDark else CameraWarnContainerLight
        state.phase == MonitorPhase.AUTO_BREAK -> MaterialTheme.colorScheme.secondaryContainer
        state.phase == MonitorPhase.ABSENT_WARNING || isPostureWarn || state.lowLightActive ->
            MaterialTheme.colorScheme.tertiaryContainer
        state.phase == MonitorPhase.STUDYING -> MaterialTheme.colorScheme.primaryContainer
        state.phase == MonitorPhase.PAUSED_BY_PARENT -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }

    val targetContent = when {
        state.phase == MonitorPhase.ABSENT_ALARM -> MaterialTheme.colorScheme.onErrorContainer
        state.phase == MonitorPhase.CAMERA_INTERRUPTED ->
            if (isDark) OnCameraWarnContainerDark else OnCameraWarnContainerLight
        state.phase == MonitorPhase.AUTO_BREAK -> MaterialTheme.colorScheme.onSecondaryContainer
        state.phase == MonitorPhase.ABSENT_WARNING || isPostureWarn || state.lowLightActive ->
            MaterialTheme.colorScheme.onTertiaryContainer
        state.phase == MonitorPhase.STUDYING -> MaterialTheme.colorScheme.onPrimaryContainer
        state.phase == MonitorPhase.PAUSED_BY_PARENT -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    val iconTint = when {
        state.phase == MonitorPhase.ABSENT_ALARM -> MaterialTheme.colorScheme.error
        state.phase == MonitorPhase.CAMERA_INTERRUPTED ->
            if (isDark) CameraWarnDark else CameraWarnLight
        state.phase == MonitorPhase.AUTO_BREAK -> MaterialTheme.colorScheme.secondary
        state.phase == MonitorPhase.ABSENT_WARNING || isPostureWarn || state.lowLightActive ->
            MaterialTheme.colorScheme.tertiary
        state.phase == MonitorPhase.STUDYING -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val icon = when {
        state.phase == MonitorPhase.ABSENT_ALARM -> Icons.Rounded.NotificationsActive
        state.phase == MonitorPhase.CAMERA_INTERRUPTED -> Icons.Rounded.VideocamOff
        state.phase == MonitorPhase.AUTO_BREAK -> Icons.Rounded.PauseCircle
        state.phase == MonitorPhase.ABSENT_WARNING -> Icons.Rounded.WarningAmber
        state.postureAlert == PostureAlert.DROWSY_WARNING -> Icons.Rounded.Bedtime
        isPostureWarn -> Icons.Rounded.AccessibilityNew
        state.lowLightActive -> Icons.Rounded.LightMode
        state.phase == MonitorPhase.STUDYING -> Icons.Rounded.CheckCircle
        state.phase == MonitorPhase.PAUSED_BY_PARENT -> Icons.Rounded.PauseCircle
        else -> Icons.Rounded.Schedule
    }

    val containerColor by animateColorAsState(targetContainer, tween(240), label = "status_bg")
    val contentColor by animateColorAsState(targetContent, tween(240), label = "status_fg")

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.statusHeadlineVi,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.statusDetailVi,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.88f)
                    )
                }
            }

            when {
                state.phase == MonitorPhase.IDLE && state.autoStartProgress > 0.05f -> {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.autoStartProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = contentColor.copy(alpha = 0.14f)
                    )
                }
                state.phase == MonitorPhase.STUDYING && state.facePresenceState == FacePresenceState.CONFIRMING && state.faceConfirmProgress > 0f -> {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.faceConfirmProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = contentColor.copy(alpha = 0.14f)
                    )
                }
                state.phase == MonitorPhase.ABSENT_WARNING -> {
                    Spacer(Modifier.height(10.dp))
                    val progress = (state.absentElapsedSec / settings.absentTimeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = contentColor.copy(alpha = 0.18f)
                        )
                        Spacer(Modifier.width(10.dp))
                        val label = if (settings.sirenEnabled) {
                            "Còi sau ${state.sirenRemainingSec.toInt()}s"
                        } else {
                            "Còi tắt"
                        }
                        Text(
                            text = label,
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor
                        )
                    }
                }
                state.postureAlert == PostureAlert.DROWSY_PENDING -> {
                    Spacer(Modifier.height(10.dp))
                    val p = (state.drowsyElapsedSec / settings.drowsyTimeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = contentColor.copy(alpha = 0.16f)
                    )
                }
                state.postureAlert == PostureAlert.HEAD_DOWN_PENDING -> {
                    Spacer(Modifier.height(10.dp))
                    val p = (state.headDownElapsedSec / settings.headDownTimeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = contentColor.copy(alpha = 0.16f)
                    )
                }
                state.postureAlert == PostureAlert.TOO_CLOSE_PENDING -> {
                    Spacer(Modifier.height(10.dp))
                    val p = (state.tooCloseElapsedSec / settings.tooCloseTimeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = contentColor.copy(alpha = 0.16f)
                    )
                }
                state.postureAlert == PostureAlert.HEAD_TILT_PENDING -> {
                    Spacer(Modifier.height(10.dp))
                    val p = (state.headTiltElapsedSec / settings.headTiltTimeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = contentColor.copy(alpha = 0.16f)
                    )
                }
            }
        }
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (highlight) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
fun MonitorStatusPillStrip(
    state: MonitorUiState,
    modifier: Modifier = Modifier,
) {
    val camLabel = when (state.cameraHealth) {
        CameraHealth.ACTIVE -> "Ổn định"
        CameraHealth.COVERED -> "Bị che"
        CameraHealth.NO_FRAMES -> "Mất tín hiệu"
        CameraHealth.ERROR -> "Lỗi"
        CameraHealth.STARTING -> "Đang mở"
        CameraHealth.WAITING_PERMISSION -> "Chờ quyền"
    }
    val sceneLabel = when (state.sceneStatus) {
        SceneStatus.CALIBRATING -> "Quét mốc ${state.sceneCalibSecondsLeft}s"
        SceneStatus.CHANGED -> "Thay đổi ${state.sceneDiffPercent}%"
        SceneStatus.NORMAL -> "Bình thường"
        SceneStatus.DISABLED -> "Tắt"
        SceneStatus.IDLE -> "Chờ học"
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusPillTile(
            title = "Khuôn mặt",
            value = state.facePresenceState.labelVi,
            isWarning = state.facePresenceState == FacePresenceState.ABSENT,
            isPending = state.facePresenceState == FacePresenceState.CONFIRMING,
            modifier = Modifier.weight(1f)
        )
        StatusPillTile(
            title = "Camera",
            value = camLabel,
            isWarning = state.cameraHealth == CameraHealth.COVERED ||
                state.cameraHealth == CameraHealth.ERROR ||
                state.cameraHealth == CameraHealth.NO_FRAMES,
            isPending = state.cameraHealth == CameraHealth.STARTING ||
                state.cameraHealth == CameraHealth.WAITING_PERMISSION,
            modifier = Modifier.weight(1f)
        )
        StatusPillTile(
            title = "Khung cảnh",
            value = sceneLabel,
            isWarning = state.sceneStatus == SceneStatus.CHANGED,
            isPending = state.sceneStatus == SceneStatus.CALIBRATING,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatusPillTile(
    title: String,
    value: String,
    isWarning: Boolean,
    isPending: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        isWarning -> MaterialTheme.colorScheme.errorContainer
        isPending -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        isWarning -> MaterialTheme.colorScheme.onErrorContainer
        isPending -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        tonalElevation = if (isWarning || isPending) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.72f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}
