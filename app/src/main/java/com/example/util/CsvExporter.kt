package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.ChildProfileEntity
import com.example.data.local.StudySessionEntity

object CsvExporter {

    fun buildCsvContent(
        sessions: List<StudySessionEntity>,
        profiles: List<ChildProfileEntity>,
    ): String {
        val profileMap = profiles.associate { it.id to it.name }
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel / Google Sheets renders Vietnamese diacritics properly
        sb.append('\uFEFF')
        sb.appendLine(
            "Ngày,Bắt đầu,Kết thúc,Hồ sơ bé,Môn học,Giây học,Giây nghỉ,Giây vắng,Số lần rời chỗ,Cúi đầu,Ngồi gần,Nghiêng đầu,Buồn ngủ,Thiếu sáng,Nhắc giải lao,Che camera,Mục tiêu (phút),Hoàn thành,Sao thưởng,Chế độ"
        )
        sessions.forEach { s ->
            val profileName = profileMap[s.profileId] ?: "Bé học chăm"
            val endStr = s.endedAtMs?.let { Formatters.formatTimeWithSec(it) } ?: "Đang học"
            val mode = if (s.autoStarted) "Tự động" else "Thủ công"
            val fields = listOf(
                s.dateKey,
                Formatters.formatTimeWithSec(s.startedAtMs),
                endStr,
                escapeCsv(profileName),
                escapeCsv(s.subject),
                s.studyDurationSec.toString(),
                s.breakDurationSec.toString(),
                s.absentDurationSec.toString(),
                s.absentAlertCount.toString(),
                s.headDownCount.toString(),
                s.tooCloseCount.toString(),
                s.headTiltCount.toString(),
                s.drowsyCount.toString(),
                s.lowLightCount.toString(),
                s.breakReminderCount.toString(),
                s.cameraInterruptCount.toString(),
                s.targetMinutes.toString(),
                if (s.goalReached) "Có" else "Không",
                s.starsEarned.toString(),
                mode,
            )
            sb.appendLine(fields.joinToString(","))
        }
        return sb.toString()
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Không mở được nơi lưu file")
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
