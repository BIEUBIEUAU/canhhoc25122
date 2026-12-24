package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {

    // Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Update
    suspend fun updateSession(session: StudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: StudyEventEntity): Long

    @Query("SELECT * FROM study_sessions ORDER BY startedAtMs DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query(
        """
        SELECT 
            dateKey,
            COUNT(*) AS sessionCount,
            COALESCE(SUM(studyDurationSec), 0) AS totalStudySec,
            COALESCE(SUM(breakDurationSec), 0) AS totalBreakSec,
            COALESCE(SUM(absentDurationSec), 0) AS totalAbsentSec,
            COALESCE(SUM(absentAlertCount), 0) AS totalAbsentAlerts,
            COALESCE(SUM(postureAlertCount), 0) AS totalPostureAlerts,
            COALESCE(SUM(cameraInterruptCount), 0) AS totalCameraInterrupts
        FROM study_sessions
        GROUP BY dateKey
        ORDER BY dateKey DESC
        """
    )
    fun observeDailySummaries(): Flow<List<DailySummary>>

    @Query("SELECT * FROM study_events WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeEventsForSession(sessionId: Long): Flow<List<StudyEventEntity>>

    @Query("SELECT * FROM study_events ORDER BY timestampMs DESC LIMIT 600")
    fun observeRecentEvents(): Flow<List<StudyEventEntity>>

    @Query("SELECT COUNT(*) FROM study_sessions")
    suspend fun countSessions(): Int

    @Query("DELETE FROM study_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM study_sessions")
    suspend fun deleteAllSessions()

    // Child Profiles
    @Query("SELECT * FROM child_profiles ORDER BY id ASC")
    fun observeProfiles(): Flow<List<ChildProfileEntity>>

    @Query("SELECT COUNT(*) FROM child_profiles")
    suspend fun countProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ChildProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ChildProfileEntity)

    @Query("DELETE FROM child_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)

    // Study Schedules
    @Query("SELECT * FROM study_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeSchedules(): Flow<List<StudyScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: StudyScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: StudyScheduleEntity)

    @Query("DELETE FROM study_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)
}
