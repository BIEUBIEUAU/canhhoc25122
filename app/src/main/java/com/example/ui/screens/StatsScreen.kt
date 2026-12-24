package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InsertChartOutlined
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChildProfileEntity
import com.example.data.local.DailySummary
import com.example.data.local.StudyEventEntity
import com.example.data.local.StudySessionEntity
import com.example.domain.MonitorEventType
import com.example.ui.theme.JetBrainsMono
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun StatsScreen(
    sessions: List<StudySessionEntity>,
    dailySummaries: List<DailySummary>,
    recentEvents: List<StudyEventEntity>,
    profiles: List<ChildProfileEntity>,
    exportStatusBanner: String?,
    onDismissExportBanner: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDeleteAllSessions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Tổng quan/Ngày, 1 = Môn học, 2 = Lịch sử
    var selectedProfileFilter by remember { mutableStateOf<Long?>(null) } // null = all
    var showClearDialog by remember { mutableStateOf(false) }
    var expandedSessionId by remember { mutableStateOf<Long?>(null) }

    val filteredSessions = remember(sessions, selectedProfileFilter) {
        if (selectedProfileFilter == null) sessions else sessions.filter { it.profileId == selectedProfileFilter }
    }

    val filteredDaily = remember(filteredSessions) {
        filteredSessions.groupBy { it.dateKey }.entries
            .sortedByDescending { it.key }
            .map { (dateKey, list) ->
                DailySummary(
                    dateKey = dateKey,
                    sessionCount = list.size,
                    totalStudySec = list.sumOf { it.studyDurationSec },
                    totalBreakSec = list.sumOf { it.breakDurationSec },
                    totalAbsentSec = list.sumOf { it.absentDurationSec },
                    totalAbsentAlerts = list.sumOf { it.absentAlertCount },
                    totalPostureAlerts = list.sumOf { it.postureAlertCount },
                    totalCameraInterrupts = list.sumOf { it.cameraInterruptCount },
                )
            }
    }

    val totalStudy = filteredSessions.sumOf { it.studyDurationSec }
    val totalBreak = filteredSessions.sumOf { it.breakDurationSec }
    val totalAbsentSec = filteredSessions.sumOf { it.absentDurationSec }
    val totalAbsentCount = filteredSessions.sumOf { it.absentAlertCount }
    val totalPostureCount = filteredSessions.sumOf { it.postureAlertCount }
    val totalStars = filteredSessions.sumOf { it.starsEarned }
    val focusPct = if (totalStudy + totalAbsentSec > 0L) {
        ((totalStudy * 100f) / (totalStudy + totalAbsentSec)).toInt().coerceIn(0, 100)
    } else 100
    val streakDays = remember(filteredDaily) { computeStreakDays(filteredDaily.map { it.dateKey }) }
    val profileNames = remember(profiles) { profiles.associate { it.id to it.name } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Thống kê học tập",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row {
                    IconButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_csv_button")
                    ) {
                        Icon(Icons.Rounded.FileDownload, "Xuất báo cáo CSV", tint = MaterialTheme.colorScheme.primary)
                    }
                    if (sessions.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_all_stats_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, "Xóa toàn bộ lịch sử", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = exportStatusBanner != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exportStatusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissExportBanner) { Text("OK") }
                    }
                }
            }

            // Profile Filter Chips
            if (profiles.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedProfileFilter == null,
                        onClick = { selectedProfileFilter = null },
                        label = { Text("Tất cả bé") }
                    )
                    profiles.forEach { p ->
                        FilterChip(
                            selected = selectedProfileFilter == p.id,
                            onClick = { selectedProfileFilter = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // Streak & Stars Gamification Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFEA580C), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("$streakDays ngày", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("Chuỗi học đều", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("$totalStars sao", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("Thưởng tập trung", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("$focusPct%", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("Tập trung", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                    icon = { Icon(Icons.Rounded.InsertChartOutlined, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("stats_tab_daily")
                ) { Text("Ngày", maxLines = 1) }
                SegmentedButton(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                    icon = { Icon(Icons.Rounded.MenuBook, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("stats_tab_subjects")
                ) { Text("Môn học", maxLines = 1) }
                SegmentedButton(
                    selected = selectedMode == 2,
                    onClick = { selectedMode = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                    icon = { Icon(Icons.Rounded.History, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("stats_tab_history")
                ) { Text("Lịch sử", maxLines = 1) }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredSessions.isEmpty()) {
                EmptyStatsCard()
            } else {
                when (selectedMode) {
                    0 -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            SummaryTotalsCard(totalStudy, totalBreak, totalAbsentCount, totalAbsentSec, totalPostureCount)
                        }
                        item {
                            DailyBarChartCard(summaries = filteredDaily.take(7).reversed())
                        }
                        item {
                            BadgesRowCard(streakDays, filteredSessions, totalStars)
                        }
                        items(filteredDaily, key = { it.dateKey }) { day ->
                            DailySummaryCard(day = day)
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }

                    1 -> {
                        val subjectGroups = remember(filteredSessions) {
                            filteredSessions.groupBy { it.subject }
                                .map { (subject, list) ->
                                    val study = list.sumOf { it.studyDurationSec }
                                    val absent = list.sumOf { it.absentDurationSec }
                                    val rate = if (study + absent > 0L) ((study * 100f) / (study + absent)).toInt() else 100
                                    SubjectStat(subject, list.size, study, rate, list.sumOf { it.postureAlertCount })
                                }
                                .sortedByDescending { it.studySec }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(subjectGroups, key = { it.subject }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(item.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${item.focusPct}% tập trung", fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { (item.focusPct / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "${item.sessionCount} buổi • Học ${Formatters.formatCompactDuration(item.studySec)} • Nhắc tư thế: ${item.postureCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }

                    2 -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredSessions, key = { it.id }) { session ->
                            val events = remember(recentEvents, session.id) {
                                recentEvents.filter { it.sessionId == session.id }.sortedBy { it.timestampMs }
                            }
                            SessionHistoryCard(
                                session = session,
                                profileName = profileNames[session.profileId] ?: "Bé",
                                events = events,
                                expanded = expandedSessionId == session.id,
                                onToggleExpand = {
                                    expandedSessionId = if (expandedSessionId == session.id) null else session.id
                                },
                                onDelete = { onDeleteSession(session.id) }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Xóa toàn bộ thống kê?") },
            text = { Text("Tất cả lịch sử buổi học lưu trên điện thoại này sẽ bị xóa vĩnh viễn.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAllSessions()
                        showClearDialog = false
                    }
                ) {
                    Text("Xóa hết", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Hủy") } }
        )
    }
}

private data class SubjectStat(
    val subject: String,
    val sessionCount: Int,
    val studySec: Long,
    val focusPct: Int,
    val postureCount: Int,
)

private fun computeStreakDays(sortedDateKeysDesc: List<String>): Int {
    if (sortedDateKeysDesc.isEmpty()) return 0
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val set = sortedDateKeysDesc.toSet()
    val cal = Calendar.getInstance()
    if (!set.contains(sdf.format(cal.time))) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    var streak = 0
    while (set.contains(sdf.format(cal.time))) {
        streak++
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
}

@Composable
private fun SummaryTotalsCard(
    totalStudy: Long,
    totalBreak: Long,
    totalAbsentCount: Int,
    totalAbsentSec: Long,
    totalPostureCount: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatMiniTile("Tổng học", Formatters.formatCompactDuration(totalStudy), true, Modifier.weight(1f))
                StatMiniTile("Tổng nghỉ", Formatters.formatCompactDuration(totalBreak), false, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatMiniTile("Rời chỗ", "$totalAbsentCount lần", false, Modifier.weight(1f))
                StatMiniTile("Vắng mặt", Formatters.formatCompactDuration(totalAbsentSec), false, Modifier.weight(1f))
                StatMiniTile("Tư thế", "$totalPostureCount", false, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BadgesRowCard(streakDays: Int, sessions: List<StudySessionEntity>, totalStars: Int) {
    val badges = listOf(
        "Khởi đầu" to sessions.isNotEmpty(),
        "3 ngày đều" to (streakDays >= 3),
        "Chăm chỉ 10★" to (totalStars >= 10),
        "Đạt mục tiêu" to sessions.any { it.goalReached },
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Huy hiệu động viên", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                badges.forEach { (title, unlocked) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                null,
                                tint = if (unlocked) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniTile(label: String, value: String, accent: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DailyBarChartCard(summaries: List<DailySummary>) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxStudy = (summaries.maxOfOrNull { it.totalStudySec } ?: 60L).coerceAtLeast(60L)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Biểu đồ thời gian học 7 ngày gần nhất", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(14.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                val count = summaries.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.56f).coerceAtMost(64f)
                summaries.forEachIndexed { idx, day ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    drawRoundRect(trackColor, Offset(left, 0f), Size(barWidth, size.height), CornerRadius(14f, 14f))
                    val ratio = (day.totalStudySec.toFloat() / maxStudy.toFloat()).coerceIn(0.06f, 1f)
                    val barH = size.height * ratio
                    drawRoundRect(primaryColor, Offset(left, size.height - barH), Size(barWidth, barH), CornerRadius(14f, 14f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                summaries.forEach { day ->
                    Text(
                        text = Formatters.formatShortDateVi(day.dateKey),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun DailySummaryCard(day: DailySummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(Formatters.formatDateKeyVi(day.dateKey), style = MaterialTheme.typography.titleSmall)
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("${day.sessionCount} buổi", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Học: ${Formatters.formatCompactDuration(day.totalStudySec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text("Nghỉ: ${Formatters.formatCompactDuration(day.totalBreakSec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Rời: ${day.totalAbsentAlerts} • Tư thế: ${day.totalPostureAlerts}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    session: StudySessionEntity,
    profileName: String,
    events: List<StudyEventEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .testTag("session_card_${session.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${session.subject} • $profileName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val endStr = session.endedAtMs?.let { Formatters.formatTime(it) } ?: "Đang học"
                    Text(
                        text = "${Formatters.formatDateKeyVi(session.dateKey)} (${Formatters.formatTime(session.startedAtMs)} – $endStr)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (session.starsEarned > 0) {
                        Text("${session.starsEarned}★", color = Color(0xFFF59E0B), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete_session), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onToggleExpand) {
                        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, stringResource(R.string.cd_expand_session), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Học ${Formatters.formatCompactDuration(session.studyDurationSec)} • Nghỉ ${Formatters.formatCompactDuration(session.breakDurationSec)} • Rời ${session.absentAlertCount} • Tư thế ${session.postureAlertCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Cúi đầu ${session.headDownCount} • Ngồi gần ${session.tooCloseCount} • Nghiêng ${session.headTiltCount} • Buồn ngủ ${session.drowsyCount} • Thiếu sáng ${session.lowLightCount} • Che cam ${session.cameraInterruptCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (events.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        events.forEach { ev ->
                            val type = MonitorEventType.fromCode(ev.eventType)
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(Formatters.formatTimeWithSec(ev.timestampMs), fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("${type.labelVi}: ${ev.detail}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStatsCard() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Chưa có dữ liệu buổi học", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Bắt đầu một buổi học ở tab Giám sát để ứng dụng lưu thống kê theo ngày, theo môn, huy hiệu và xuất CSV.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
