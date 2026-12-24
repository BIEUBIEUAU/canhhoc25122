package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.StudyScheduleEntity
import com.example.domain.StudySubjects

@Composable
fun AddProfileDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm hồ sơ bé") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text("Tên bé (ví dụ: Minh Anh)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text("Thêm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun AddScheduleDialog(
    onConfirm: (StudyScheduleEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember { mutableStateOf("Học tối") }
    var subject by remember { mutableStateOf(StudySubjects.defaults.first()) }
    var startHour by remember { mutableStateOf("19") }
    var startMin by remember { mutableStateOf("00") }
    var endHour by remember { mutableStateOf("20") }
    var endMin by remember { mutableStateOf("30") }
    var daysMask by remember { mutableIntStateOf(0b0111110) } // T2-T6

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm lịch học cố định") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(24) },
                    label = { Text("Tên lịch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = startHour,
                        onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Giờ đầu") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMin,
                        onValueChange = { startMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Phút") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour,
                        onValueChange = { endHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Giờ cuối") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endMin,
                        onValueChange = { endMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Phút") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Áp dụng:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = daysMask == 0b0111110,
                        onClick = { daysMask = 0b0111110 },
                        label = { Text("T2–T6") }
                    )
                    FilterChip(
                        selected = daysMask == 0b1111111,
                        onClick = { daysMask = 0b1111111 },
                        label = { Text("Mỗi ngày") }
                    )
                    FilterChip(
                        selected = daysMask == 0b1000001,
                        onClick = { daysMask = 0b1000001 },
                        label = { Text("Cuối tuần") }
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text("Môn mặc định: $subject", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Tự do", "Toán", "Tiếng Anh").forEach { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val sh = (startHour.toIntOrNull() ?: 19).coerceIn(0, 23)
                val sm = (startMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                val eh = (endHour.toIntOrNull() ?: 20).coerceIn(0, 23)
                val em = (endMin.toIntOrNull() ?: 30).coerceIn(0, 59)
                onConfirm(
                    StudyScheduleEntity(
                        label = label.ifBlank { "Lịch học" },
                        subject = subject,
                        startHour = sh,
                        startMinute = sm,
                        endHour = eh,
                        endMinute = em,
                        daysMask = daysMask,
                        enabled = true
                    )
                )
            }) { Text("Lưu lịch") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
