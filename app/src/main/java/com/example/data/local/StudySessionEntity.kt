package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val studyDurationSec: Long = 0L,
    val breakDurationSec: Long = 0L,
    val absentDurationSec: Long = 0L,
    val absentAlertCount: Int = 0,
    val postureAlertCount: Int = 0,
    val headDownCount: Int = 0,
    val tooCloseCount: Int = 0,
    val headTiltCount: Int = 0,
    val drowsyCount: Int = 0,
    val lowLightCount: Int = 0,
    val breakReminderCount: Int = 0,
    val cameraInterruptCount: Int = 0,
    val autoStarted: Boolean = false,
    val profileId: Long = 1L,
    val subject: String = "Tự do",
    val targetMinutes: Int = 0,
    val goalReached: Boolean = false,
    val starsEarned: Int = 0,
    val note: String = "",
)
