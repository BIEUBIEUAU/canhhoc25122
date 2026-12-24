package com.example

import android.app.Application
import com.example.data.local.CanhHocDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.StudyRepository

class CanhHocApplication : Application() {
    val database: CanhHocDatabase by lazy { CanhHocDatabase.getInstance(this) }
    val studyRepository: StudyRepository by lazy { StudyRepository(database.studyDao()) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
}
