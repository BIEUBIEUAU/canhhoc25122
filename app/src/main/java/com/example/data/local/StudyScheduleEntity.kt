package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_schedules")
data class StudyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val subject: String = "Tự do",
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysMask: Int = 0b0111110, // bit 0 = CN, bit 1 = T2 ... bit 6 = T7 (default T2-T6)
    val enabled: Boolean = true,
) {
    fun isActiveNow(dayOfWeekCalendar: Int, hour: Int, minute: Int): Boolean {
        if (!enabled) return false
        val bitIndex = (dayOfWeekCalendar - 1).coerceIn(0, 6) // Calendar.SUNDAY=1 -> bit 0
        if ((daysMask and (1 shl bitIndex)) == 0) return false
        val nowMin = hour * 60 + minute
        val startMin = startHour * 60 + startMinute
        val endMin = endHour * 60 + endMinute
        return if (endMin >= startMin) {
            nowMin in startMin..endMin
        } else {
            nowMin >= startMin || nowMin <= endMin
        }
    }

    fun formatDaysVi(): String {
        val labels = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
        val chosen = labels.filterIndexed { idx, _ -> (daysMask and (1 shl idx)) != 0 }
        return when {
            chosen.size == 7 -> "Mỗi ngày"
            daysMask == 0b0111110 -> "T2 – T6"
            daysMask == 0b1000001 -> "Cuối tuần"
            chosen.isEmpty() -> "Chưa chọn ngày"
            else -> chosen.joinToString(", ")
        }
    }
}
