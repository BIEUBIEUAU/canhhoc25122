package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AlarmStyle
import com.example.audio.VoiceEngineStatus
import com.example.data.local.ChildProfileEntity
import com.example.data.local.StudyScheduleEntity
import com.example.domain.StudySettings
import com.example.ui.components.PinDialog
import com.example.ui.theme.JetBrainsMono
import com.example.vision.SceneStatus
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: StudySettings,
    profiles: List<ChildProfileEntity>,
    schedules: List<StudyScheduleEntity>,
    voiceStatus: VoiceEngineStatus,
    voiceStatusTextVi: String,
    sirenTestSecondsLeft: Int,
    onUpdateSettings: ((StudySettings) -> StudySettings) -> Unit,
    onTestSiren5s: (AlarmStyle?) -> Unit,
    onTestPostureChime: () -> Unit,
    onTestVietnameseVoice: (String?) -> Unit,
    onOpenTtsSettings: () -> Unit,
    onSetParentPin: (String) -> Unit,
    onVerifyParentPin: (String) -> Boolean,
    onAddProfile: (String) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onDeleteProfile: (ChildProfileEntity) -> Unit,
    onAddSchedule: (StudyScheduleEntity) -> Unit,
    onToggleSchedule: (StudyScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onRecalibrateScene: () -> Unit = {},
    sceneStatus: SceneStatus = SceneStatus.IDLE,
    modifier: Modifier = Modifier,
) {
    var showAddProfile by remember { mutableStateOf(false) }
    var showAddSchedule by remember { mutableStateOf(false) }
    var showCreatePin by remember { mutableStateOf(false) }
    var showRemovePin by remember { mutableStateOf(false) }

    var useMinutesForSiren by remember { mutableStateOf(settings.absentTimeoutSec >= 60 && settings.absentTimeoutSec % 60 == 0) }
    var sirenDelayText by remember(settings.absentTimeoutSec, useMinutesForSiren) {
        mutableStateOf(
            if (useMinutesForSiren) {
                (settings.absentTimeoutSec / 60).coerceAtLeast(1).toString()
            } else {
                settings.absentTimeoutSec.toString()
            }
        )
    }
    var cycleStudyText by remember(settings.cycleStudyMinutes) {
        mutableStateOf(settings.cycleStudyMinutes.toString())
    }
    var cycleBreakText by remember(settings.cycleBreakMinutes) {
        mutableStateOf(settings.cycleBreakMinutes.toString())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cài đặt giám sát", style = MaterialTheme.typography.headlineSmall)

            // 1. Vietnamese Voice (TTS)
            SettingsSectionCard(Icons.Rounded.RecordVoiceOver, "Giọng nhắc tiếng Việt (TextToSpeech)") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (voiceStatus == VoiceEngineStatus.READY_VI) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = voiceStatusTextVi,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "Bật nhắc nhở bằng giọng tiếng Việt",
                    subtitle = "Tự động đọc câu nhắc khi rời chỗ, tư thế sai, buồn ngủ, nghỉ mắt...",
                    checked = settings.voiceEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(voiceEnabled = c) } },
                    testTag = "switch_voice_enabled"
                )
                SettingsSliderRow(
                    title = "Tốc độ đọc",
                    valueLabel = "${"%.2f".format(settings.voiceRate)}x",
                    value = settings.voiceRate,
                    valueRange = 0.7f..1.35f,
                    steps = 12,
                    onValueChange = { v -> onUpdateSettings { it.copy(voiceRate = v) } },
                    testTag = "slider_voice_rate"
                )
                SettingsSliderRow(
                    title = "Cao độ giọng",
                    valueLabel = "${"%.2f".format(settings.voicePitch)}x",
                    value = settings.voicePitch,
                    valueRange = 0.7f..1.35f,
                    steps = 12,
                    onValueChange = { v -> onUpdateSettings { it.copy(voicePitch = v) } },
                    testTag = "slider_voice_pitch"
                )
                OutlinedTextField(
                    value = settings.voiceAbsentPhrase,
                    onValueChange = { t -> onUpdateSettings { it.copy(voiceAbsentPhrase = t) } },
                    label = { Text("Câu nhắc rời vị trí") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = settings.voiceHeadDownPhrase,
                    onValueChange = { t -> onUpdateSettings { it.copy(voiceHeadDownPhrase = t) } },
                    label = { Text("Câu nhắc cúi đầu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = settings.voiceTooClosePhrase,
                    onValueChange = { t -> onUpdateSettings { it.copy(voiceTooClosePhrase = t) } },
                    label = { Text("Câu nhắc ngồi quá gần") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onTestVietnameseVoice(settings.voiceHeadDownPhrase) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("test_voice_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Nghe thử giọng Việt") }
                    OutlinedButton(
                        onClick = onOpenTtsSettings,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Gói giọng") }
                }
            }

            // 2. Multi-Child Profiles
            SettingsSectionCard(Icons.Rounded.ChildCare, "Hồ sơ nhiều bé") {
                profiles.forEach { profile ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = profile.id == settings.activeProfileId,
                            onClick = { onSelectProfile(profile.id) },
                            label = { Text("${profile.name} (chuẩn ${profile.calibratedPitchOffsetDeg.toInt()}°)") }
                        )
                        if (profiles.size > 1) {
                            IconButton(onClick = { onDeleteProfile(profile) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Xóa hồ sơ", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { showAddProfile = true },
                    modifier = Modifier.testTag("add_profile_button")
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm hồ sơ bé mới")
                }
            }

            // 3. Parent PIN Security
            SettingsSectionCard(Icons.Rounded.Lock, "Khóa PIN phụ huynh") {
                Text(
                    text = if (settings.isPinEnabled) {
                        "Đang BẬT mã PIN 4 số bảo vệ Tạm nghỉ, Kết thúc, Tắt còi, Cài đặt và Khóa chạm."
                    } else {
                        "Chưa đặt mã PIN. Bật PIN để bé không tự tắt còi hoặc đổi cài đặt."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { showCreatePin = true },
                        modifier = Modifier.height(48.dp).testTag("set_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (settings.isPinEnabled) "Đổi mã PIN" else "Đặt mã PIN 4 số") }
                    if (settings.isPinEnabled) {
                        OutlinedButton(
                            onClick = { showRemovePin = true },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Tắt PIN") }
                    }
                }
            }

            // 4. Study Schedules
            SettingsSectionCard(Icons.Rounded.Schedule, "Lịch học cố định") {
                if (schedules.isEmpty()) {
                    Text("Chưa có lịch học nào.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    schedules.forEach { sc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${sc.label} • ${"%02d:%02d".format(sc.startHour, sc.startMinute)}–${"%02d:%02d".format(sc.endHour, sc.endMinute)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text("${sc.formatDaysVi()} • ${sc.subject}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = sc.enabled, onCheckedChange = { onToggleSchedule(sc, it) })
                            IconButton(onClick = { onDeleteSchedule(sc.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Xóa lịch", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                TextButton(onClick = { showAddSchedule = true }, modifier = Modifier.testTag("add_schedule_button")) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm lịch học mới")
                }
            }

            // 5. Pomodoro Eye Break & Water Reminder
            SettingsSectionCard(Icons.Rounded.WaterDrop, "Nghỉ mắt, uống nước & vươn vai") {
                SettingsSwitchRow(
                    title = "Nhắc giải lao bảo vệ mắt",
                    subtitle = "Tự nhắc thư giãn mắt định kỳ trong buổi học",
                    checked = settings.eyeBreakEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(eyeBreakEnabled = c) } },
                    testTag = "switch_eye_break"
                )
                if (settings.eyeBreakEnabled) {
                    SettingsSliderRow(
                        title = "Chu kỳ nhắc nghỉ mắt",
                        valueLabel = "${settings.eyeBreakIntervalMin} phút",
                        value = settings.eyeBreakIntervalMin.toFloat(),
                        valueRange = 10f..60f,
                        steps = 9,
                        onValueChange = { v -> onUpdateSettings { it.copy(eyeBreakIntervalMin = v.roundToInt()) } },
                        testTag = "slider_eye_break_min"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Nhắc uống nước & vươn vai",
                    subtitle = "Giọng Việt nhắc bé vận động nhẹ chống mỏi vai",
                    checked = settings.waterReminderEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(waterReminderEnabled = c) } },
                    testTag = "switch_water_reminder"
                )
                if (settings.waterReminderEnabled) {
                    SettingsSliderRow(
                        title = "Chu kỳ nhắc uống nước",
                        valueLabel = "${settings.waterReminderIntervalMin} phút",
                        value = settings.waterReminderIntervalMin.toFloat(),
                        valueRange = 15f..90f,
                        steps = 14,
                        onValueChange = { v -> onUpdateSettings { it.copy(waterReminderIntervalMin = v.roundToInt()) } },
                        testTag = "slider_water_min"
                    )
                }
            }

            // 6. Alarm Style, Face Confirm & Custom Siren Delay
            SettingsSectionCard(Icons.Rounded.NotificationsActive, "Cảnh báo rời vị trí & còi báo động") {
                SettingsSwitchRow(
                    title = "Bật còi báo động khi vắng mặt",
                    subtitle = "Tắt nếu chỉ muốn cảnh báo trên màn hình và giọng nói",
                    checked = settings.sirenEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(sirenEnabled = c) } },
                    testTag = "switch_siren_enabled"
                )
                SettingsSliderRow(
                    title = "Xác nhận ổn định khuôn mặt (chống báo nhầm)",
                    valueLabel = "${settings.faceConfirmSec} giây",
                    value = settings.faceConfirmSec.toFloat(),
                    valueRange = 1f..5f,
                    steps = 3,
                    onValueChange = { v -> onUpdateSettings { it.copy(faceConfirmSec = v.roundToInt()) } },
                    testTag = "slider_face_confirm_sec"
                )
                Text(
                    text = "Cảnh báo trên màn hình chỉ hiện sau ${settings.faceConfirmSec}s mất mặt liên tục. Còi chỉ hú khi vắng mặt đạt thời gian chờ bên dưới.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text("Thời gian chờ trước khi hú còi:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = sirenDelayText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            sirenDelayText = clean
                            val parsed = clean.toIntOrNull()
                            if (parsed != null && parsed > 0) {
                                val sec = if (useMinutesForSiren) {
                                    (parsed * 60).coerceIn(2, 3600)
                                } else {
                                    parsed.coerceIn(2, 3600)
                                }
                                onUpdateSettings { it.copy(absentTimeoutSec = sec) }
                            }
                        },
                        label = { Text(if (useMinutesForSiren) "Số phút" else "Số giây") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_absent_timeout")
                    )
                    FilterChip(
                        selected = !useMinutesForSiren,
                        onClick = {
                            useMinutesForSiren = false
                            sirenDelayText = settings.absentTimeoutSec.toString()
                        },
                        label = { Text("Giây") },
                        modifier = Modifier.testTag("unit_seconds_chip")
                    )
                    FilterChip(
                        selected = useMinutesForSiren,
                        onClick = {
                            useMinutesForSiren = true
                            val mins = (settings.absentTimeoutSec / 60).coerceAtLeast(1)
                            sirenDelayText = mins.toString()
                            onUpdateSettings { it.copy(absentTimeoutSec = mins * 60) }
                        },
                        label = { Text("Phút") },
                        modifier = Modifier.testTag("unit_minutes_chip")
                    )
                }
                Text(
                    text = "Đang áp dụng: ${settings.absentTimeoutSec} giây" +
                        if (settings.absentTimeoutSec >= 60) " (${settings.absentTimeoutSec / 60} phút ${settings.absentTimeoutSec % 60}s)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                Text("Chọn kiểu âm báo:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlarmStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.alarmStyle == style,
                            onClick = { onUpdateSettings { it.copy(alarmStyleCode = style.code) } },
                            label = { Text(style.labelVi) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                SettingsSliderRow(
                    title = "Âm lượng còi báo động",
                    valueLabel = "${(settings.alarmVolume * 100).roundToInt()}%",
                    value = settings.alarmVolume,
                    valueRange = 0.1f..1f,
                    steps = 8,
                    onValueChange = { v -> onUpdateSettings { it.copy(alarmVolume = v) } },
                    testTag = "slider_alarm_volume"
                )
                FilledTonalButton(
                    onClick = { onTestSiren5s(null) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_test_siren_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.VolumeUp, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (sirenTestSecondsLeft > 0) "Dừng (${sirenTestSecondsLeft}s)" else "Thử còi 5 giây (${settings.alarmStyle.labelVi})")
                }
                Spacer(Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "Rung khi cảnh báo",
                    subtitle = "Kết hợp rung nhẹ cùng còi và nhắc nhở",
                    checked = settings.vibrationEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(vibrationEnabled = c) } },
                    testTag = "switch_vibration"
                )
            }

            // 6b. Periodic Scene Scan (anti phone-moved)
            SettingsSectionCard(Icons.Rounded.CenterFocusStrong, "Quét khung cảnh (chống di chuyển máy)") {
                SettingsSwitchRow(
                    title = "Bật quét khung cảnh định kỳ",
                    subtitle = "Lấy mốc trong 5 giây đầu, sau đó chỉ kiểm tra 1 lần mỗi ${settings.sceneScanIntervalMin} phút (không lưu ảnh).",
                    checked = settings.sceneScanEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(sceneScanEnabled = c) } },
                    testTag = "switch_scene_scan"
                )
                Text(
                    text = "Trạng thái hiện tại: ${sceneStatus.labelVi}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 5, 10, 15).forEach { min ->
                        FilterChip(
                            selected = settings.sceneScanIntervalMin == min,
                            onClick = { onUpdateSettings { it.copy(sceneScanIntervalMin = min) } },
                            label = { Text("Mỗi $min phút") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRecalibrateScene,
                    enabled = settings.sceneScanEnabled,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("recalibrate_scene_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hiệu chỉnh lại khung cảnh mốc")
                }
            }

            // 6c. Auto-alternating Study & Break Cycle
            SettingsSectionCard(Icons.Rounded.Autorenew, "Chu kỳ học & nghỉ giải lao tự động") {
                SettingsSwitchRow(
                    title = "Tự động luân phiên học và nghỉ",
                    subtitle = "Hết giờ học tự chuyển sang nghỉ giải lao (không hú còi, không tính giờ vắng mặt), hết nghỉ tự quay lại học.",
                    checked = settings.autoCycleEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoCycleEnabled = c) } },
                    testTag = "switch_auto_cycle"
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = cycleStudyText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(3)
                            cycleStudyText = clean
                            clean.toIntOrNull()?.let { v ->
                                if (v > 0) onUpdateSettings { it.copy(cycleStudyMinutes = v.coerceIn(1, 180)) }
                            }
                        },
                        label = { Text("Thời gian học (phút)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_cycle_study_min")
                    )
                    OutlinedTextField(
                        value = cycleBreakText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(2)
                            cycleBreakText = clean
                            clean.toIntOrNull()?.let { v ->
                                if (v > 0) onUpdateSettings { it.copy(cycleBreakMinutes = v.coerceIn(1, 60)) }
                            }
                        },
                        label = { Text("Thời gian nghỉ (phút)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_cycle_break_min")
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Lưu ý: Nghỉ giải lao tự động tách biệt hoàn toàn với nút Tạm nghỉ của phụ huynh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 7. Posture, Tilt, Drowsiness & Low Light
            SettingsSectionCard(Icons.Rounded.AccessibilityNew, "Tư thế, nghiêng đầu, buồn ngủ & ánh sáng") {
                SettingsSliderRow("Thời gian cúi đầu trước khi nhắc", "${settings.headDownTimeoutSec} giây", settings.headDownTimeoutSec.toFloat(), 5f..45f, 7, { v -> onUpdateSettings { it.copy(headDownTimeoutSec = v.roundToInt()) } }, "slider_head_down_timeout")
                SettingsSliderRow("Ngưỡng góc cúi đầu", "${settings.headDownAngleDeg.roundToInt()}°", settings.headDownAngleDeg, 10f..40f, 5, { v -> onUpdateSettings { it.copy(headDownAngleDeg = v.roundToInt().toFloat()) } }, "slider_head_down_angle")
                SettingsSliderRow("Thời gian ngồi gần trước khi nhắc", "${settings.tooCloseTimeoutSec} giây", settings.tooCloseTimeoutSec.toFloat(), 3f..20f, 16, { v -> onUpdateSettings { it.copy(tooCloseTimeoutSec = v.roundToInt()) } }, "slider_too_close_timeout")
                SettingsSliderRow("Ngưỡng khuôn mặt gần", "${(settings.tooCloseRatio * 100).roundToInt()}%", settings.tooCloseRatio, 0.38f..0.72f, 6, { v -> onUpdateSettings { it.copy(tooCloseRatio = v) } }, "slider_too_close_ratio")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow("Phát hiện nghiêng đầu trái/phải", "Nhắc giữ cổ thẳng khi viết bài lâu", settings.headTiltEnabled, { c -> onUpdateSettings { it.copy(headTiltEnabled = c) } }, "switch_head_tilt")
                SettingsSwitchRow("Phát hiện buồn ngủ / nhắm mắt lâu", "Dùng phân loại độ mở mắt của ML Kit", settings.drowsyDetectionEnabled, { c -> onUpdateSettings { it.copy(drowsyDetectionEnabled = c) } }, "switch_drowsy")
                SettingsSwitchRow("Cảnh báo thiếu sáng (bật đèn bàn)", "Phân biệt phòng tối với camera bị che", settings.lowLightWarningEnabled, { c -> onUpdateSettings { it.copy(lowLightWarningEnabled = c) } }, "switch_low_light")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow("Chuông nhắc tư thế nhẹ nhàng", "Dự phòng khi không bật giọng đọc tiếng Việt", settings.postureSoundEnabled, { c -> onUpdateSettings { it.copy(postureSoundEnabled = c) } }, "switch_posture_sound")
                if (settings.postureSoundEnabled) {
                    SettingsSliderRow("Âm lượng chuông nhắc", "${(settings.postureVolume * 100).roundToInt()}%", settings.postureVolume, 0.1f..1f, 8, { v -> onUpdateSettings { it.copy(postureVolume = v) } }, "slider_posture_volume")
                    OutlinedButton(onClick = onTestPostureChime, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nghe thử chuông nhắc nhẹ")
                    }
                }
            }

            // 8. Power & Display
            SettingsSectionCard(Icons.Rounded.BatterySaver, "Pin & hiển thị") {
                SettingsSwitchRow("Tự động bắt đầu khi thấy khuôn mặt", "Không tự bật khi phụ huynh cho nghỉ", settings.autoStartEnabled, { c -> onUpdateSettings { it.copy(autoStartEnabled = c) } }, "switch_auto_start")
                SettingsSwitchRow("Tiết kiệm pin (~5 FPS)", "Giảm tải CPU/ML Kit khi học lâu", settings.powerSaverMode, { c -> onUpdateSettings { it.copy(powerSaverMode = c) } }, "switch_power_saver")
                SettingsSwitchRow("Giữ màn hình luôn sáng", "Tránh tắt màn hình giữa buổi học", settings.keepScreenOn, { c -> onUpdateSettings { it.copy(keepScreenOn = c) } }, "switch_keep_screen_on")
            }

            // 9. Privacy & Limitations
            SettingsSectionCard(Icons.Rounded.Shield, "Bảo mật & lưu ý thực tế") {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ứng dụng không khai báo quyền Internet, không lưu ảnh/video. Đeo kính dày hoặc ngược sáng có thể ảnh hưởng độ chính xác nhận diện mắt nhắm của ML Kit. Để giọng tiếng Việt đọc mượt ngoại tuyến, hãy đảm bảo máy đã tải gói dữ liệu giọng Tiếng Việt trong Cài đặt TTS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (showAddProfile) {
        AddProfileDialog(
            onConfirm = { name ->
                onAddProfile(name)
                showAddProfile = false
            },
            onDismiss = { showAddProfile = false }
        )
    }

    if (showAddSchedule) {
        AddScheduleDialog(
            onConfirm = { sc ->
                onAddSchedule(sc)
                showAddSchedule = false
            },
            onDismiss = { showAddSchedule = false }
        )
    }

    if (showCreatePin) {
        PinDialog(
            title = if (settings.isPinEnabled) "Đổi mã PIN phụ huynh" else "Tạo mã PIN 4 số",
            subtitle = "Dùng khi Tạm nghỉ, Kết thúc, Tắt còi, mở Khóa chạm hoặc vào Cài đặt.",
            confirmLabel = "Lưu PIN",
            onVerify = { true },
            onSuccess = { pin ->
                onSetParentPin(pin)
                showCreatePin = false
            },
            onDismiss = { showCreatePin = false }
        )
    }

    if (showRemovePin) {
        PinDialog(
            title = "Tắt khóa PIN phụ huynh",
            subtitle = "Nhập mã PIN hiện tại để xác nhận tắt bảo vệ.",
            confirmLabel = "Tắt PIN",
            onVerify = onVerifyParentPin,
            onSuccess = {
                onSetParentPin("")
                showRemovePin = false
            },
            onDismiss = { showRemovePin = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, testTag: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}

@Composable
private fun SettingsSliderRow(title: String, valueLabel: String, value: Float, valueRange: ClosedFloatingPointRange<Float>, steps: Int, onValueChange: (Float) -> Unit, testTag: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(valueLabel, fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps, modifier = Modifier.testTag(testTag))
    }
}
