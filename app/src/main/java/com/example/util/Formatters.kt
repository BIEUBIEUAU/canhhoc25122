package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    private val dateKeyFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayDateFormat get() = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))
    private val shortDateFormat get() = SimpleDateFormat("dd/MM", Locale("vi", "VN"))
    private val timeFormat get() = SimpleDateFormat("HH:mm", Locale("vi", "VN"))
    private val timeWithSecFormat get() = SimpleDateFormat("HH:mm:ss", Locale("vi", "VN"))

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        dateKeyFormat.format(Date(nowMs))

    fun formatDateKeyVi(dateKey: String): String {
        val parsed = runCatching { dateKeyFormat.parse(dateKey) }.getOrNull() ?: return dateKey
        val today = todayKey()
        return if (dateKey == today) {
            "Hôm nay (${displayDateFormat.format(parsed)})"
        } else {
            displayDateFormat.format(parsed)
        }
    }

    fun formatShortDateVi(dateKey: String): String {
        val parsed = runCatching { dateKeyFormat.parse(dateKey) }.getOrNull() ?: return dateKey
        return shortDateFormat.format(parsed)
    }

    fun formatTime(ms: Long): String = timeFormat.format(Date(ms))

    fun formatTimeWithSec(ms: Long): String = timeWithSecFormat.format(Date(ms))

    fun formatClock(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val hours = s / 3600
        val minutes = (s % 3600) / 60
        val seconds = s % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatCompactDuration(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val hours = s / 3600
        val minutes = (s % 3600) / 60
        val seconds = s % 60
        return when {
            hours > 0 -> "${hours}g ${minutes}p"
            minutes > 0 -> "${minutes}p ${seconds}s"
            else -> "${seconds}s"
        }
    }
}
