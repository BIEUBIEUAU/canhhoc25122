package com.example.data.local

import kotlinx.coroutines.flow.Flow

class StudyRepository(private val studyDao: StudyDao) {

    val allSessions: Flow<List<StudySessionEntity>> = studyDao.observeAllSessions()
    val dailySummaries: Flow<List<DailySummary>> = studyDao.observeDailySummaries()
    val recentEvents: Flow<List<StudyEventEntity>> = studyDao.observeRecentEvents()
    val allProfiles: Flow<List<ChildProfileEntity>> = studyDao.observeProfiles()
    val allSchedules: Flow<List<StudyScheduleEntity>> = studyDao.observeSchedules()

    fun eventsForSession(sessionId: Long): Flow<List<StudyEventEntity>> =
        studyDao.observeEventsForSession(sessionId)

    suspend fun insertSession(session: StudySessionEntity): Long =
        studyDao.insertSession(session)

    suspend fun updateSession(session: StudySessionEntity) =
        studyDao.updateSession(session)

    suspend fun insertEvent(event: StudyEventEntity): Long =
        studyDao.insertEvent(event)

    suspend fun countSessions(): Int = studyDao.countSessions()

    suspend fun deleteSession(sessionId: Long) = studyDao.deleteSessionById(sessionId)

    suspend fun deleteAllSessions() = studyDao.deleteAllSessions()

    // Profiles
    suspend fun ensureDefaultProfile() {
        if (studyDao.countProfiles() == 0) {
            studyDao.insertProfile(
                ChildProfileEntity(name = "Bé học chăm", colorIndex = 0)
            )
        }
    }

    suspend fun insertProfile(profile: ChildProfileEntity): Long =
        studyDao.insertProfile(profile)

    suspend fun updateProfile(profile: ChildProfileEntity) =
        studyDao.updateProfile(profile)

    suspend fun deleteProfile(id: Long) = studyDao.deleteProfileById(id)

    // Schedules
    suspend fun insertSchedule(schedule: StudyScheduleEntity): Long =
        studyDao.insertSchedule(schedule)

    suspend fun updateSchedule(schedule: StudyScheduleEntity) =
        studyDao.updateSchedule(schedule)

    suspend fun deleteSchedule(id: Long) = studyDao.deleteScheduleById(id)
}
