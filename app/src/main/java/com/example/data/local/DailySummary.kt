package com.example.data.local

data class DailySummary(
    val dateKey: String,
    val sessionCount: Int,
    val totalStudySec: Long,
    val totalBreakSec: Long,
    val totalAbsentSec: Long,
    val totalAbsentAlerts: Int,
    val totalPostureAlerts: Int,
    val totalCameraInterrupts: Int,
)
