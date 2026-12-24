package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StudySessionEntity::class,
        StudyEventEntity::class,
        ChildProfileEntity::class,
        StudyScheduleEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class CanhHocDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao

    companion object {
        @Volatile
        private var INSTANCE: CanhHocDatabase? = null

        fun getInstance(context: Context): CanhHocDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CanhHocDatabase::class.java,
                    "canh_hoc.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
