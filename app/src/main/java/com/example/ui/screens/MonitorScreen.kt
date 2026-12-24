package com.example.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ChildProfileEntity
import com.example.domain.MonitorPhase
import com.example.domain.MonitorUiState
import com.example.domain.StudySettings
import com.example.domain.StudySubjects
import com.example.ui.components.CameraPreviewPanel
import com.example.ui.components.MetricChip
import com.example.ui.components.MonitorStatusPillStrip
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.JetBrainsMono
import com.example.util.Formatters
import kotlin.math.abs

@Composable
fun MonitorScreen(
    state: MonitorUiState,
    settings: StudySettings,
    profiles: List<ChildProfileEntity>,
    previewView: PreviewView,
    onRequestPermission: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onTestSiren5s: () -> Unit,
    onCalibratePosture: () -> Unit,
    onToggleNightMode: () -> Unit,
    onRequestTouchUnlock: () -> Unit,
    onToggleTouchLock: () -> Unit,
    onSelectProfile: (Long) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectTargetMinutes: (Int) -> Unit,
    onDismissSavedBanner: () -> Unit,
    onDismissReminderBanner: () -> Unit,
    onDismissCalibration: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSessionActive = state.phase != MonitorPhase.IDLE
    val isPaused = state.phase == MonitorPhase.PAUSED_BY_PARENT
    val isAutoBreak = state.phase == MonitorPhase.AUTO_BREAK
    val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.firstOrNull()
    var showProfileMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                // Top Header: Title + Child Switcher + Quick Tools (Night Mode, Touch Lock, Mute)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clickable { showProfileMenu = true }
                                    .testTag("active_profile_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChildCare,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = activeProfile?.name ?: "Bé học chăm",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false }
                            ) {
                                profiles.forEach { profile ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = profile.name,
                                                fontWeight = if (profile.id == activeProfile?.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.ChildCare, contentDescription = null)
                                        },
                                        onClick = {
                                            onSelectProfile(profile.id)
                                            showProfileMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onToggleNightMode,
                            modifier = Modifier.testTag("night_mode_button")
                        ) {
                            Icon(
                                imageVector = if (settings.nightFocusMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Chế độ đêm dịu mắt",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleTouchLock,
                            modifier = Modifier.testTag("touch_lock_button")
                        ) {
                            Icon(
                                imageVector = if (state.touchLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Khóa chạm nhầm",
                                tint = if (state.touchLocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("header_siren_mute_button")
                        ) {
                            Icon(
                                imageVector = if (state.sirenMutedByUser) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_siren_status),
                                tint = if (state.sirenActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Active schedule pill
                AnimatedVisibility(visible = state.activeScheduleLabel != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Đang trong lịch học: ${state.activeScheduleLabel.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Voice/Break/Water/Goal reminder toast banner
                AnimatedVisibility(visible = state.reminderBannerVi != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.reminderBannerVi.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissReminderBanner) {
                                Icon(Icons.Rounded.Close, "Đóng", tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }

                // Saved session confirmation banner
                AnimatedVisibility(visible = state.lastSessionSavedBanner != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.lastSessionSavedBanner.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissSavedBanner) {
                                Icon(Icons.Rounded.Close, "Đóng", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Camera Preview Hero
                CameraPreviewPanel(
                    state = state,
                    previewView = previewView,
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                )

                Spacer(Modifier.height(10.dp))

                StatusBannerCard(state = state, settings = settings)

                Spacer(Modifier.height(8.dp))

                MonitorStatusPillStrip(state = state)

                Spacer(Modifier.height(10.dp))

                // Hero Timer + Goal Progress + Live Metrics
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isPaused -> "ĐANG TẠM NGHỈ"
                                    isAutoBreak -> "NGHỈ GIẢI LAO TỰ ĐỘNG"
                                    else -> "MÔN: ${settings.lastSubject.uppercase()}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAutoBreak) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${state.starsPreview} sao",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Formatters.formatClock(state.studyDurationSec),
                            style = MaterialTheme.typography.displayMedium,
                            fontFamily = JetBrainsMono,
                            color = when {
                                isPaused -> MaterialTheme.colorScheme.onSurfaceVariant
                                isAutoBreak -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )

                        if (state.cycleModeActive || settings.autoCycleEnabled) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isAutoBreak) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                }
                            ) {
                                Text(
                                    text = if (isAutoBreak) {
                                        "Nghỉ giải lao còn: ${Formatters.formatClock(state.cycleRemainingSec)}"
                                    } else {
                                        "Chu kỳ học còn: ${Formatters.formatClock(state.cycleRemainingSec)} (nghỉ ${settings.cycleBreakMinutes}p)"
                                    },
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isAutoBreak) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (settings.targetMinutes > 0) {
                            Spacer(Modifier.height(8.dp))
                            val goalSec = settings.targetMinutes * 60f
                            val progress = (state.studyDurationSec / goalSec).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (state.goalReached) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (state.goalReached) {
                                    "Đã đạt mục tiêu ${settings.targetMinutes} phút!"
                                } else {
                                    "Mục tiêu: ${state.studyDurationSec / 60}/${settings.targetMinutes} phút"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.goalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricChip(
                                label = "Nghỉ",
                                value = Formatters.formatCompactDuration(state.breakDurationSec),
                                modifier = Modifier.weight(1f)
                            )
                            MetricChip(
                                label = "Rời chỗ",
                                value = "${state.absentAlertCount}",
                                highlight = state.absentAlertCount > 0,
                                modifier = Modifier.weight(1f)
                            )
                            MetricChip(
                                label = "Tư thế",
                                value = "${state.postureAlertCount}",
                                modifier = Modifier.weight(1f)
                            )
                            MetricChip(
                                label = "Che cam",
                                value = "${state.cameraInterruptCount}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Quick Subject & Goal Picker chips (when idle or switching)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudySubjects.defaults.forEach { subject ->
                        FilterChip(
                            selected = settings.lastSubject == subject,
                            onClick = { onSelectSubject(subject) },
                            label = { Text(subject, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Không giới hạn", 25 to "25 phút", 45 to "45 phút", 60 to "60 phút", 90 to "90 phút").forEach { (mins, label) ->
                        FilterChip(
                            selected = settings.targetMinutes == mins,
                            onClick = { onSelectTargetMinutes(mins) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Primary Session Control Buttons
                if (!isSessionActive) {
                    Button(
                        onClick = onStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("start_session_button"),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_start),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isPaused) {
                            Button(
                                onClick = onResume,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("resume_session_button"),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(24.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("pause_session_button"),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Icon(Icons.Rounded.Pause, null, Modifier.size(24.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_pause), style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Button(
                            onClick = onEnd,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("end_session_button"),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, null, Modifier.size(24.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_end), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Secondary Audio Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mute_siren_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            if (state.sirenMutedByUser) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            null,
                            Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.sirenMutedByUser) stringResource(R.string.btn_unmute_siren) else stringResource(R.string.btn_mute_siren),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    FilledTonalButton(
                        onClick = onTestSiren5s,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_siren_5s_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.VolumeUp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.sirenTestSecondsLeft > 0) "Dừng (${state.sirenTestSecondsLeft}s)" else stringResource(R.string.btn_test_siren),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Expanded Posture & Eye Telemetry Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.AccessibilityNew,
                                    stringResource(R.string.cd_posture_status),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Tư thế & mắt trực tiếp", style = MaterialTheme.typography.titleSmall)
                            }
                            TextButton(
                                onClick = onCalibratePosture,
                                modifier = Modifier.testTag("calibrate_posture_button")
                            ) {
                                Icon(Icons.Rounded.Tune, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.btn_calibrate_posture))
                            }
                        }

                        val snap = state.latestSnapshot
                        val pitchDrop = (activeProfile?.calibratedPitchOffsetDeg ?: settings.calibratedPitchOffsetDeg) - snap.headEulerAngleX
                        val rollAbs = abs(snap.headEulerAngleZ)
                        val distPercent = (snap.largestFaceWidthRatio * 100f).toInt()
                        val eyesAvg = if (snap.leftEyeOpenProb != null && snap.rightEyeOpenProb != null) {
                            (((snap.leftEyeOpenProb + snap.rightEyeOpenProb) / 2f) * 100f).toInt()
                        } else null

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryMiniTile("Cúi đầu", if (snap.faceCount > 0) "${pitchDrop.toInt()}°" else "--", Modifier.weight(1f))
                            TelemetryMiniTile("Nghiêng", if (snap.faceCount > 0) "${rollAbs.toInt()}°" else "--", Modifier.weight(1f))
                            TelemetryMiniTile("Gần cam", if (snap.faceCount > 0) "$distPercent%" else "--", Modifier.weight(1f))
                            TelemetryMiniTile("Mở mắt", if (snap.faceCount > 0 && eyesAvg != null) "$eyesAvg%" else "--", Modifier.weight(1f))
                        }

                        AnimatedVisibility(visible = state.calibrationMessage != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.calibrationMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissCalibration) { Text("OK") }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        // Night Focus Mode ultra-low-glare overlay
        if (settings.nightFocusMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF050808))
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val dotColor = when {
                        state.phase == MonitorPhase.ABSENT_ALARM -> Color(0xFFEF4444)
                        state.phase == MonitorPhase.CAMERA_INTERRUPTED -> Color(0xFFA78BFA)
                        state.phase == MonitorPhase.ABSENT_WARNING -> Color(0xFFF59E0B)
                        state.phase == MonitorPhase.STUDYING -> Color(0xFF14B8A6)
                        else -> Color(0xFF64748B)
                    }
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = Formatters.formatClock(state.studyDurationSec),
                        fontFamily = JetBrainsMono,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.statusHeadlineVi,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                    if (settings.targetMinutes > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Mục tiêu: ${state.studyDurationSec / 60}/${settings.targetMinutes} phút • ${state.starsPreview} ★",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF475569)
                        )
                    }
                    Spacer(Modifier.height(36.dp))
                    OutlinedButton(
                        onClick = onToggleNightMode,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exit_night_mode_button")
                    ) {
                        Icon(Icons.Rounded.LightMode, null, tint = Color(0xFF94A3B8))
                        Spacer(Modifier.width(8.dp))
                        Text("Thoát chế độ đêm", color = Color(0xFF94A3B8))
                    }
                }
            }
        }

        // Touch Lock accidental-tap shield
        if (state.touchLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Đã khóa nút cảm ứng phụ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Giám sát vẫn đang chạy bình thường, tránh bé chạm nhầm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onRequestTouchUnlock,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("unlock_touch_button")
                        ) {
                            Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (settings.isPinEnabled) "Mở khóa (cần PIN)" else "Mở khóa")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
